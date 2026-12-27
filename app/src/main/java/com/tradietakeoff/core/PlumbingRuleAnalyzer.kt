package com.tradietakeoff.core

/**
 * Deterministic plumbing plan rule analyzer ported from
 * artifacts/api-server/src/lib/plumbingAnalysis.ts.
 */
object PlumbingRuleAnalyzer {

    data class TextSnippet(
        val pageNumber: Int,
        val text: String,
        val boundsX: Float? = null,
        val boundsY: Float? = null,
        val boundsWidth: Float? = null,
        val boundsHeight: Float? = null
    )

    data class Candidate(
        val pageNumber: Int,
        val evidence: String,
        val boundsX: Float?,
        val boundsY: Float?,
        val boundsWidth: Float?,
        val boundsHeight: Float?,
        val sourceMethod: String,
        val confidence: Double,
        val category: String,
        val detectedItem: String,
        val pipeSize: String?,
        val measurementValue: Double?,
        val measurementUnit: String?
    )

    private val termsRegex = Regex(
        """\b(DN(?:40|50|65|80|100|150)|sewer|sanitary drainage|stormwater|water|gas|stack(?:s)?|floor waste(?:s)?|downpipe(?:s)?|pit(?:s)?|fixture(?:s)?|legend|note(?:s)?)\b""",
        RegexOption.IGNORE_CASE
    )
    private val pipeSizeRegex = Regex("""\bDN(40|50|65|80|100|150)\b""", RegexOption.IGNORE_CASE)
    private val dimensionsRegex = Regex("""\b(\d+(?:\.\d+)?)\s*(mm|cm|m)\b""", RegexOption.IGNORE_CASE)
    private val scaleRegex = Regex("""\b1\s*:\s*(20|50|100|200)\b""", RegexOption.IGNORE_CASE)

    fun isScaleCategory(category: String): Boolean =
        category.trim().equals("scale", ignoreCase = true)

    fun hasWrittenScaleEvidence(evidence: String): Boolean =
        scaleRegex.containsMatchIn(evidence)

    fun isOriginalScaleFinding(category: String, evidence: String): Boolean =
        isScaleCategory(category) || hasWrittenScaleEvidence(evidence)

    fun extractCandidates(snippets: List<TextSnippet>): List<Candidate> {
        return snippets.flatMap { entry ->
            val trimmed = entry.text.trim()
            if (trimmed.isEmpty()) return@flatMap emptyList()

            val pipeSize = pipeSizeRegex.find(trimmed)?.value?.uppercase()
            val measure = dimensionsRegex.find(trimmed)

            if (scaleRegex.containsMatchIn(trimmed)) {
                return@flatMap listOf(
                    Candidate(
                        pageNumber = entry.pageNumber,
                        evidence = trimmed,
                        boundsX = entry.boundsX,
                        boundsY = entry.boundsY,
                        boundsWidth = entry.boundsWidth,
                        boundsHeight = entry.boundsHeight,
                        sourceMethod = "rule",
                        confidence = 0.98,
                        category = "scale",
                        detectedItem = "written scale (${scaleRegex.find(trimmed)?.value?.replace(" ", "")})",
                        pipeSize = null,
                        measurementValue = null,
                        measurementUnit = null
                    )
                )
            }

            val termMatch = termsRegex.find(trimmed)
            if (termMatch == null && pipeSize == null && measure == null) {
                return@flatMap emptyList()
            }

            val parsedValue = measure?.groupValues?.getOrNull(1)?.toDoubleOrNull()
            val parsedUnit = measure?.groupValues?.getOrNull(2)?.lowercase()

            listOf(
                Candidate(
                    pageNumber = entry.pageNumber,
                    evidence = trimmed,
                    boundsX = entry.boundsX,
                    boundsY = entry.boundsY,
                    boundsWidth = entry.boundsWidth,
                    boundsHeight = entry.boundsHeight,
                    sourceMethod = "rule",
                    confidence = 0.72,
                    category = if (pipeSize != null) "pipe" else "plumbing_note",
                    detectedItem = pipeSize ?: termMatch?.value?.lowercase() ?: "written dimension",
                    pipeSize = pipeSize,
                    measurementValue = parsedValue,
                    measurementUnit = parsedUnit
                )
            )
        }
    }

    /**
     * Built-in sample annotations matching the pre-bundled residential plumbing schematic
     * drawable (`img_sample_plumbing_plan.jpg`).
     */
    fun sampleResidentialPlanSnippets(): List<TextSnippet> = listOf(
        TextSnippet(1, "SCALE 1:100 — Residential Floor Plan & Plumbing Schematic", 0.78f, 0.93f, 0.08f, 0.05f),
        TextSnippet(1, "DN100 SEWER main to street connection", 0.42f, 0.50f, 0.16f, 0.10f),
        TextSnippet(1, "DN50 WATER cold water supply branch", 0.28f, 0.36f, 0.34f, 0.12f),
        TextSnippet(1, "SW DN90 stormwater downpipe run", 0.85f, 0.18f, 0.08f, 0.62f),
        TextSnippet(1, "Overall slab span 12.0 m", 0.20f, 0.03f, 0.66f, 0.07f),
        TextSnippet(1, "Overall slab depth 8.0 m", 0.14f, 0.16f, 0.06f, 0.60f),
        TextSnippet(1, "Laundry 2.8m x 2.5m floor waste & tub", 0.30f, 0.20f, 0.15f, 0.20f),
        TextSnippet(1, "Bathroom 3.0m x 2.5m shower, toilet & vanity basin", 0.46f, 0.20f, 0.16f, 0.22f)
    )

    /**
     * Curated sheet callouts extracted from the bundled 27-page PDF:
     * 8 Boonara Avenue, Bondi NSW 2026 (DA-520/2022/A, Common Office, Project 2210).
     */
    fun boonaraPlanSnippets(): List<TextSnippet> = listOf(
        TextSnippet(1, "BASIX rainwater tank 2,000 L connected to 100% of roof — garden, WC, laundry"),
        TextSnippet(1, "Gas instantaneous 6 star hot water; 4 star toilets, basin & kitchen taps; 3 star showerheads"),
        TextSnippet(2, "General Notes: 110 mm concrete slab on ground; stormwater & drainage per AS3500"),
        TextSnippet(3, "Site Plan A001 SCALE 1:250 — Lot 41 DP9503 boundary 21.19 m x 45.72 m"),
        TextSnippet(7, "Basement GA A100 SCALE 1:100 — pump-out drainage & garage floor waste, RL 66.00"),
        TextSnippet(8, "Ground Floor GA A101 SCALE 1:100 — House A & B kitchens, laundries & WC wet areas, RL 68.54"),
        TextSnippet(9, "First Floor GA A102 SCALE 1:100 — House A & B bathrooms & ensuites, RL 71.85"),
        TextSnippet(11, "Rear Garden A104 SCALE 1:100 — Swimming pool drainage & overflow discharged to sewer"),
        TextSnippet(12, "Basement Wall Setout A200 — 20045 mm x 10885 mm overall footprint"),
        TextSnippet(19, "Section 1 A400 — pump-out 100 mm stormwater line to tank structure; rainwater outlet in slab"),
        TextSnippet(22, "Wall Types A550 — 200 mm Dincel separating party wall, FRL 60/60/60, services per NCC Part 9.3.2")
    )
}
