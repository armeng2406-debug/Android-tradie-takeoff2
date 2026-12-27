package com.tradietakeoff.core

enum class Trade(val code: String, val displayName: String) {
    PLUMBING("plumbing", "Plumbing"),
    DRAINAGE("drainage", "Drainage"),
    STORMWATER("stormwater", "Stormwater"),
    CONCRETE("concrete", "Concrete"),
    GENERAL_CONSTRUCTION("general_construction", "General Construction"),
    OTHER("other", "Other");

    companion object {
        fun fromCode(code: String): Trade =
            entries.firstOrNull { it.code == code } ?: OTHER
    }
}

enum class ProjectStatus(val code: String, val displayName: String) {
    DRAFT("draft", "Draft"),
    ACTIVE("active", "Active"),
    ARCHIVED("archived", "Archived");

    fun next(): ProjectStatus = when (this) {
        DRAFT -> ACTIVE
        ACTIVE -> ARCHIVED
        ARCHIVED -> DRAFT
    }

    companion object {
        fun fromCode(code: String): ProjectStatus =
            entries.firstOrNull { it.code == code } ?: DRAFT
    }
}

enum class MeasurementRole(val code: String, val displayName: String) {
    LENGTH("length", "Length"),
    WIDTH("width", "Width"),
    DEPTH("depth", "Depth"),
    HEIGHT("height", "Height"),
    AREA("area", "Area"),
    VOLUME("volume", "Volume"),
    QUANTITY("quantity", "Quantity"),
    WEIGHT("weight", "Weight");

    companion object {
        fun fromCode(code: String): MeasurementRole =
            entries.firstOrNull { it.code == code } ?: LENGTH

        fun forDimension(dimension: Dimension): MeasurementRole = when (dimension) {
            Dimension.LENGTH -> LENGTH
            Dimension.AREA -> AREA
            Dimension.VOLUME -> VOLUME
            Dimension.COUNT -> QUANTITY
            Dimension.MASS -> WEIGHT
        }
    }
}

enum class Dimension(val code: String) {
    LENGTH("length"),
    AREA("area"),
    VOLUME("volume"),
    COUNT("count"),
    MASS("mass")
}

enum class QuantityUnit(
    val code: String,
    val dimension: Dimension,
    val baseUnitCode: String,
    val factor: Double
) {
    MM("mm", Dimension.LENGTH, "m", 0.001),
    CM("cm", Dimension.LENGTH, "m", 0.01),
    M("m", Dimension.LENGTH, "m", 1.0),
    KM("km", Dimension.LENGTH, "m", 1_000.0),
    MM2("mm2", Dimension.AREA, "m2", 0.000001),
    CM2("cm2", Dimension.AREA, "m2", 0.0001),
    M2("m2", Dimension.AREA, "m2", 1.0),
    KM2("km2", Dimension.AREA, "m2", 1_000_000.0),
    MM3("mm3", Dimension.VOLUME, "m3", 0.000000001),
    CM3("cm3", Dimension.VOLUME, "m3", 0.000001),
    M3("m3", Dimension.VOLUME, "m3", 1.0),
    LITRES("litres", Dimension.VOLUME, "litres", 1.0),
    EACH("each", Dimension.COUNT, "each", 1.0),
    KG("kg", Dimension.MASS, "kg", 1.0),
    SHEETS("sheets", Dimension.COUNT, "each", 1.0),
    PACKS("packs", Dimension.COUNT, "each", 1.0),
    STOCK_LENGTHS("stock_lengths", Dimension.COUNT, "each", 1.0);

    companion object {
        fun fromCode(code: String): QuantityUnit? =
            entries.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) }

        fun fromCodeOrThrow(code: String): QuantityUnit =
            fromCode(code) ?: throw CalculationException(
                "Unsupported unit: $code",
                "UNSUPPORTED_UNIT"
            )
    }
}

enum class GeometryOperation(val code: String) {
    LENGTH("length"),
    AREA("area"),
    VOLUME("volume"),
    QUANTITY("quantity");

    companion object {
        fun fromCode(code: String): GeometryOperation =
            entries.firstOrNull { it.code == code } ?: LENGTH
    }
}

enum class PlumbingService(val code: String, val displayName: String) {
    SEWER("sewer", "Sewer"),
    STORMWATER("stormwater", "Stormwater"),
    WATER("water", "Water"),
    GAS("gas", "Gas");

    companion object {
        fun fromCode(code: String): PlumbingService =
            entries.firstOrNull { it.code == code } ?: WATER
    }
}

enum class FindingStatus(val code: String, val displayName: String) {
    PROPOSED("proposed", "Proposed"),
    CONFIRMED("confirmed", "Confirmed"),
    REJECTED("rejected", "Rejected");

    companion object {
        fun fromCode(code: String): FindingStatus =
            entries.firstOrNull { it.code == code } ?: PROPOSED
    }
}

enum class AnalysisStatus(val code: String) {
    QUEUED("queued"),
    PROCESSING("processing"),
    COMPLETED("completed"),
    FAILED("failed");

    companion object {
        fun fromCode(code: String): AnalysisStatus =
            entries.firstOrNull { it.code == code } ?: COMPLETED
    }
}

class CalculationException(message: String, val code: String) : IllegalArgumentException(message)

data class MeasurementInputValue(
    val value: Double,
    val unit: QuantityUnit,
    val label: String? = null
)

data class NormalizedMeasurement(
    val original: MeasurementInputValue,
    val value: Double,
    val unitCode: String,
    val dimension: Dimension
)

data class CalculatedQuantity(
    val value: Double,
    val unitCode: String
)

data class PurchaseRule(
    val purchaseUnit: QuantityUnit,
    val quantityPerPurchase: Double
)

data class Rate(
    val amount: Double,
    val perUnitCode: String
)

data class CalculationPipelineInput(
    val operation: GeometryOperation,
    val measurements: List<MeasurementInputValue>,
    val wastePercentage: Double = 0.0,
    val purchaseRule: PurchaseRule? = null,
    val rate: Rate? = null
)

data class CalculationPipelineResult(
    val originalMeasurements: List<MeasurementInputValue>,
    val normalizedMeasurements: List<NormalizedMeasurement>,
    val baseCalculatedQuantity: CalculatedQuantity,
    val quantityAfterWaste: CalculatedQuantity,
    val finalOrderQuantity: CalculatedQuantity,
    val unitRate: Rate?,
    val estimatedCost: Double?
)

data class NormalizedPoint(
    val x: Float,
    val y: Float
)

data class CalibratedPolylineLength(
    val coordinateLength: Double,
    val mmLength: Double
)
