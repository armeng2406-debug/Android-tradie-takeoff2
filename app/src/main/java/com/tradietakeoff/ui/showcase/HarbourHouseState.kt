package com.tradietakeoff.ui.showcase

import androidx.compose.ui.graphics.Color
import com.tradietakeoff.ui.theme.TradieColors

enum class WizardStep(val label: String) {
    SCALE("Scale"),
    FIXTURES("Fixtures"),
    PIPEWORK("Pipework"),
    ESTIMATE("Estimate")
}

data class SampleFixture(
    val id: Int,
    val name: String,
    val normX: Float,
    val normY: Float,
    val selected: Boolean = true
)

data class HarbourHouseState(
    val selectedScaleMm: Int = 6000,
    val fixtures: List<SampleFixture> = defaultFixtures(),
    val offcutPercent: Int = 10,
    val pipeRatePerM: String = "22",
    val fixtureAllowance: String = "180"
) {
    val pipeSegmentA = 2.28
    val pipeSegmentB = 5.12
    val pipeSegmentC = 1.00
    val measuredRunM: Double get() = pipeSegmentA + pipeSegmentB + pipeSegmentC // 8.40 m

    val pipeToAllowM: Double
        get() = measuredRunM * (1.0 + offcutPercent / 100.0)

    val selectedFixtureCount: Int
        get() = fixtures.count { it.selected }

    val pipeRateValue: Double
        get() = pipeRatePerM.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0

    val fixtureAllowanceValue: Double
        get() = fixtureAllowance.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0

    val subtotalAud: Double
        get() = (pipeToAllowM * pipeRateValue) + (selectedFixtureCount * fixtureAllowanceValue)

    companion object {
        fun defaultFixtures(): List<SampleFixture> = listOf(
            SampleFixture(1, "Bath", 0.43f, 0.25f, true),
            SampleFixture(2, "Basin 1", 0.48f, 0.25f, true),
            SampleFixture(3, "Toilet 1", 0.56f, 0.25f, true),
            SampleFixture(4, "Basin 2", 0.48f, 0.52f, true),
            SampleFixture(5, "Toilet 2", 0.56f, 0.52f, true),
            SampleFixture(6, "Sink", 0.72f, 0.34f, true)
        )
    }
}

data class PipeKeyItem(
    val label: String,
    val spec: String? = null,
    val color: Color
)

data class SampleDrawingSpec(
    val id: String,
    val tabLabel: String,
    val title: String,
    val code: String,
    val pipeKeys: List<PipeKeyItem>
)

val sampleDrawings: List<SampleDrawingSpec> = listOf(
    SampleDrawingSpec(
        id = "commercial",
        tabLabel = "Commercial",
        title = "Shopping centre hydraulics",
        code = "H-101",
        pipeKeys = listOf(
            PipeKeyItem("Cold water", "32 mm copper", TradieColors.ColdWater),
            PipeKeyItem("Hot water", "32 mm copper", TradieColors.HotWater),
            PipeKeyItem("Gas main", "40 mm copper", TradieColors.Gas),
            PipeKeyItem("Sanitary waste", "DN100", TradieColors.Sewer),
            PipeKeyItem("Vent", "DN50 to roof", TradieColors.Vent)
        )
    ),
    SampleDrawingSpec(
        id = "residential",
        tabLabel = "Residential",
        title = "Residential services",
        code = "H-102",
        pipeKeys = listOf(
            PipeKeyItem("Cold water", null, TradieColors.ColdWater),
            PipeKeyItem("Hot water", null, TradieColors.HotWater),
            PipeKeyItem("Gas main", null, TradieColors.Gas),
            PipeKeyItem("Sanitary drainage", null, TradieColors.Sewer)
        )
    ),
    SampleDrawingSpec(
        id = "water_gas",
        tabLabel = "Water & Gas",
        title = "Units 101–106",
        code = "H-103",
        pipeKeys = listOf(
            PipeKeyItem("Cold water", null, TradieColors.ColdWater),
            PipeKeyItem("Hot water", null, TradieColors.HotWater),
            PipeKeyItem("Gas main", null, TradieColors.Gas),
            PipeKeyItem("Sanitary drainage", null, TradieColors.Sewer),
            PipeKeyItem("Rainwater", null, TradieColors.Rainwater)
        )
    ),
    SampleDrawingSpec(
        id = "townhouses",
        tabLabel = "Townhouses",
        title = "Three townhouses · Building services",
        code = "H-104",
        pipeKeys = listOf(
            PipeKeyItem("Building outline", null, Color(0xFF9C9383)),
            PipeKeyItem("Cold water", null, TradieColors.ColdWater),
            PipeKeyItem("Hot water", null, TradieColors.HotWater),
            PipeKeyItem("Gas main", null, TradieColors.Gas),
            PipeKeyItem("Sanitary drainage", null, TradieColors.Sewer),
            PipeKeyItem("Stormwater", null, TradieColors.Stormwater)
        )
    ),
    SampleDrawingSpec(
        id = "below_ground",
        tabLabel = "Below ground",
        title = "Sewer and stormwater",
        code = "D-201",
        pipeKeys = listOf(
            PipeKeyItem("Sanitary drainage", null, TradieColors.Sewer),
            PipeKeyItem("Stormwater", null, TradieColors.Stormwater)
        )
    )
)

data class FaqEntry(
    val id: String,
    val question: String,
    val answer: String
)

val tradeFaqs: List<FaqEntry> = listOf(
    FaqEntry(
        id = "plans",
        question = "Can I use my own plans?",
        answer = "Yes — open Your Projects to attach any PDF, JPEG, or PNG plan directly from your phone. You can calibrate two known points, trace pipe runs, and run local rule checks offline."
    ),
    FaqEntry(
        id = "rates",
        question = "Can I set my own rates?",
        answer = "Yes. Open Estimate in the sample job to enter your pipe rate per metre and allowance per fixture — or edit any takeoff line item rate, waste %, and override inside your saved projects."
    ),
    FaqEntry(
        id = "scales",
        question = "What if the scales differ?",
        answer = "Check each view separately. A floor plan and a detail can use different scales. If two dimensions in one view disagree, confirm them before quoting."
    ),
    FaqEntry(
        id = "cover",
        question = "What does the price cover?",
        answer = "The sample subtotal covers one pipe run, offcuts, and the fixtures you select. Allow separately for fittings, risers, labour, and GST."
    ),
    FaqEntry(
        id = "trades",
        question = "Is it just for plumbers?",
        answer = "This sample is a plumbing job. Other trades also measure runs, count items, and apply rates — their symbols and allowances differ, and you can pick any trade when creating a project."
    ),
    FaqEntry(
        id = "storage",
        question = "Where are my jobs saved?",
        answer = "All projects, measurements, calibrations, traces, and imported plans are saved privately on your device so everything works even on site without mobile reception."
    )
)
