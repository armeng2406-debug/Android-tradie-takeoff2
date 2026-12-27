package com.tradietakeoff.core

import kotlin.math.ceil
import kotlin.math.hypot

/**
 * Deterministic Kotlin port of @workspace/takeoff-core (units, engine, calibrated-polyline).
 */
object TakeoffEngine {

    private fun assertFiniteNonNegative(value: Double, label: String) {
        if (!value.isFinite() || value < 0.0) {
            throw CalculationException(
                "$label must be a finite, non-negative number",
                "INVALID_VALUE"
            )
        }
    }

    fun normalizeMeasurement(measurement: MeasurementInputValue): NormalizedMeasurement {
        assertFiniteNonNegative(measurement.value, measurement.label ?: "Measurement")
        return NormalizedMeasurement(
            original = measurement,
            value = measurement.value * measurement.unit.factor,
            unitCode = measurement.unit.baseUnitCode,
            dimension = measurement.unit.dimension
        )
    }

    private fun requireDimensions(
        measurements: List<NormalizedMeasurement>,
        expected: List<Dimension>
    ) {
        if (measurements.size != expected.size) {
            throw CalculationException(
                "Expected ${expected.size} measurements, received ${measurements.size}",
                "INVALID_MEASUREMENT_COUNT"
            )
        }
        measurements.forEachIndexed { index, measurement ->
            if (measurement.dimension != expected[index]) {
                throw CalculationException(
                    "Measurement ${index + 1} must be ${expected[index].code}, received ${measurement.dimension.code}",
                    "DIMENSION_MISMATCH"
                )
            }
        }
    }

    private fun calculateBaseQuantity(
        operation: GeometryOperation,
        measurements: List<NormalizedMeasurement>
    ): CalculatedQuantity = when (operation) {
        GeometryOperation.LENGTH -> {
            if (measurements.isEmpty()) {
                throw CalculationException(
                    "Expected at least one measurement, received 0",
                    "INVALID_MEASUREMENT_COUNT"
                )
            }
            measurements.forEachIndexed { index, measurement ->
                if (measurement.dimension != Dimension.LENGTH) {
                    throw CalculationException(
                        "Measurement ${index + 1} must be length, received ${measurement.dimension.code}",
                        "DIMENSION_MISMATCH"
                    )
                }
            }
            CalculatedQuantity(
                value = measurements.sumOf { it.value },
                unitCode = "m"
            )
        }

        GeometryOperation.AREA -> {
            requireDimensions(measurements, listOf(Dimension.LENGTH, Dimension.LENGTH))
            CalculatedQuantity(
                value = measurements[0].value * measurements[1].value,
                unitCode = "m2"
            )
        }

        GeometryOperation.VOLUME -> {
            requireDimensions(
                measurements,
                listOf(Dimension.LENGTH, Dimension.LENGTH, Dimension.LENGTH)
            )
            CalculatedQuantity(
                value = measurements[0].value * measurements[1].value * measurements[2].value,
                unitCode = "m3"
            )
        }

        GeometryOperation.QUANTITY -> {
            requireDimensions(measurements, listOf(Dimension.COUNT))
            CalculatedQuantity(
                value = measurements[0].value,
                unitCode = "each"
            )
        }
    }

    fun applyWaste(quantity: CalculatedQuantity, wastePercentage: Double): CalculatedQuantity {
        if (!wastePercentage.isFinite() || wastePercentage < 0.0) {
            throw CalculationException(
                "Waste percentage must be a finite, non-negative number",
                "INVALID_WASTE"
            )
        }
        return CalculatedQuantity(
            value = quantity.value * (1.0 + wastePercentage / 100.0),
            unitCode = quantity.unitCode
        )
    }

    fun calculateWholeUnits(requiredQuantity: Double, quantityPerPurchase: Double): Double {
        if (
            !requiredQuantity.isFinite() || requiredQuantity < 0.0 ||
            !quantityPerPurchase.isFinite() || quantityPerPurchase <= 0.0
        ) {
            throw CalculationException(
                "Required quantity must be non-negative and quantity per purchase must be positive",
                "INVALID_PURCHASE_RULE"
            )
        }
        return ceil(requiredQuantity / quantityPerPurchase)
    }

    fun calculateEstimatedCost(quantity: Double, unitRate: Double): Double {
        if (!quantity.isFinite() || quantity < 0.0 || !unitRate.isFinite() || unitRate < 0.0) {
            throw CalculationException(
                "Quantity and unit rate must be finite, non-negative numbers",
                "INVALID_VALUE"
            )
        }
        return quantity * unitRate
    }

    fun calculateTakeoff(input: CalculationPipelineInput): CalculationPipelineResult {
        val normalized = input.measurements.map(::normalizeMeasurement)
        val base = calculateBaseQuantity(input.operation, normalized)
        val afterWaste = applyWaste(base, input.wastePercentage)

        var finalValue = afterWaste.value
        var finalUnit = afterWaste.unitCode

        if (input.purchaseRule != null) {
            finalValue = calculateWholeUnits(afterWaste.value, input.purchaseRule.quantityPerPurchase)
            finalUnit = input.purchaseRule.purchaseUnit.code
        }

        if (input.rate != null && input.rate.perUnitCode != finalUnit) {
            throw CalculationException(
                "Rate is per ${input.rate.perUnitCode}, but final order quantity is in $finalUnit",
                "RATE_UNIT_MISMATCH"
            )
        }

        val estimatedCost = input.rate?.let { calculateEstimatedCost(finalValue, it.amount) }

        return CalculationPipelineResult(
            originalMeasurements = input.measurements,
            normalizedMeasurements = normalized,
            baseCalculatedQuantity = base,
            quantityAfterWaste = afterWaste,
            finalOrderQuantity = CalculatedQuantity(finalValue, finalUnit),
            unitRate = input.rate,
            estimatedCost = estimatedCost
        )
    }

    fun calculateMillimetresPerCoordinateUnit(
        sourcePoint1X: Double,
        sourcePoint1Y: Double,
        sourcePoint2X: Double,
        sourcePoint2Y: Double,
        knownDistanceMm: Double
    ): Double {
        if (!knownDistanceMm.isFinite() || knownDistanceMm <= 0.0) {
            throw CalculationException(
                "Known reference distance must be a positive number",
                "INVALID_VALUE"
            )
        }
        val coordinateDistance = hypot(sourcePoint2X - sourcePoint1X, sourcePoint2Y - sourcePoint1Y)
        if (!coordinateDistance.isFinite() || coordinateDistance <= 0.0) {
            throw CalculationException(
                "Calibration points must not be coincident",
                "INVALID_VALUE"
            )
        }
        return knownDistanceMm / coordinateDistance
    }

    fun calculateCalibratedPolylineLength(
        points: List<NormalizedPoint>,
        coordinateSpaceWidth: Double,
        coordinateSpaceHeight: Double,
        mmPerCoordinateUnit: Double
    ): CalibratedPolylineLength {
        if (points.size < 2) {
            throw CalculationException("A polyline requires at least two points", "INVALID_VALUE")
        }
        if (
            !coordinateSpaceWidth.isFinite() || coordinateSpaceWidth <= 0.0 ||
            !coordinateSpaceHeight.isFinite() || coordinateSpaceHeight <= 0.0 ||
            !mmPerCoordinateUnit.isFinite() || mmPerCoordinateUnit <= 0.0
        ) {
            throw CalculationException(
                "Calibration space and scale must be finite positive numbers",
                "INVALID_VALUE"
            )
        }
        points.forEach { pt ->
            if (
                !pt.x.isFinite() || !pt.y.isFinite() ||
                pt.x < 0f || pt.x > 1f || pt.y < 0f || pt.y > 1f
            ) {
                throw CalculationException(
                    "Polyline points must be normalized coordinates between 0 and 1",
                    "INVALID_VALUE"
                )
            }
        }

        var coordinateLength = 0.0
        for (i in 1 until points.size) {
            val prev = points[i - 1]
            val curr = points[i]
            coordinateLength += hypot(
                (curr.x - prev.x) * coordinateSpaceWidth,
                (curr.y - prev.y) * coordinateSpaceHeight
            )
        }
        if (!coordinateLength.isFinite() || coordinateLength <= 0.0) {
            throw CalculationException("Polyline length must be greater than zero", "INVALID_VALUE")
        }
        val mmLength = coordinateLength * mmPerCoordinateUnit
        if (!mmLength.isFinite() || mmLength <= 0.0) {
            throw CalculationException("Calibrated polyline length is invalid", "INVALID_VALUE")
        }
        return CalibratedPolylineLength(
            coordinateLength = coordinateLength,
            mmLength = mmLength
        )
    }
}
