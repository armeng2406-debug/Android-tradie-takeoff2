package com.tradietakeoff.data

import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.room.withTransaction
import com.tradietakeoff.core.CalculationPipelineInput
import com.tradietakeoff.core.GeometryOperation
import com.tradietakeoff.core.MeasurementInputValue
import com.tradietakeoff.core.NormalizedPoint
import com.tradietakeoff.core.PlumbingRuleAnalyzer
import com.tradietakeoff.core.PlumbingService
import com.tradietakeoff.core.ProjectStatus
import com.tradietakeoff.core.PurchaseRule
import com.tradietakeoff.core.QuantityUnit
import com.tradietakeoff.core.Rate
import com.tradietakeoff.core.TakeoffEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

class TakeoffRepository(
    private val context: Context,
    private val db: AppDatabase
) {
    private val dao = db.takeoffDao()
    private val json = Json { ignoreUnknownKeys = true }

    companion object {
        const val MAX_PDF_BYTES = 25L * 1024L * 1024L
        const val SAMPLE_DRAWABLE_KEY = "img_sample_plumbing_plan"
        const val BOONARA_ASSET_KEY = "asset://plans/boonara_ave_bondi_plans.pdf"
        private const val SAMPLE_PROJECT_ID = "sample-residential-build-001"
        private const val SAMPLE_FILE_ID = "sample-plumbing-plan-001"
        private const val BOONARA_PROJECT_ID = "boonara-ave-bondi-001"
        private const val BOONARA_FILE_ID = "boonara-plans-pdf-001"
        private const val BOONARA_FILE_BYTES = 15_973_918L
        private const val BOYCE_PROJECT_ID = "boyce-rd-maroubra-001"
        private const val SEED_PREFS = "tradie_takeoff_seed"
        private const val KEY_SEEDED_PLANS_V1 = "seeded_boonara_boyce_v1"
    }

    fun observeDashboard(): Flow<DashboardSummary> =
        dao.observeProjects().map { projects ->
            DashboardSummary(
                totalProjects = projects.size,
                activeProjects = projects.count { it.status == ProjectStatus.ACTIVE.code },
                totalEstimatedCost = projects.sumOf { it.estimatedMaterialCost },
                projects = projects
            )
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeProjectDetail(projectId: String): Flow<ProjectDetail?> {
        val coreFlow = combine(
            dao.observeProject(projectId),
            dao.observeStages(projectId),
            dao.observeProjectMeasurements(projectId),
            dao.observeLatestTakeoff(projectId),
            dao.observeProjectFiles(projectId)
        ) { project, stages, measurements, latestTakeoff, files ->
            if (project == null) return@combine null
            CoreSnapshot(project, stages, measurements, latestTakeoff, files)
        }

        val takeoffItemsFlow = dao.observeLatestTakeoff(projectId).flatMapLatest { takeoff ->
            if (takeoff == null) flowOf(emptyList()) else dao.observeTakeoffItems(takeoff.id)
        }
        val assumptionsFlow = dao.observeLatestTakeoff(projectId).flatMapLatest { takeoff ->
            if (takeoff == null) flowOf(emptyList()) else dao.observeAssumptions(takeoff.id)
        }

        val extraFlow = combine(
            takeoffItemsFlow,
            assumptionsFlow,
            dao.observeTakeoffSourceMeasurements(projectId),
            dao.observeCalibrationsForProject(projectId),
            dao.observeAnalysisRuns(projectId)
        ) { items, assumptions, sources, calibrations, runs ->
            ExtraSnapshot(items, assumptions, sources, calibrations, runs)
        }

        return combine(coreFlow, extraFlow) { core, extra ->
            if (core == null) return@combine null
            val stageNames = core.stages.associate { it.id to it.name }
            val sourcesByItem = extra.sources.groupBy { it.takeoffItemId }
            val calibrationsByFile = extra.calibrations.groupBy { it.projectFileId }

            ProjectDetail(
                project = core.project,
                stages = core.stages,
                measurements = core.measurements,
                takeoffItems = extra.items.map { item ->
                    val effectiveQty = item.orderQuantityOverride ?: item.finalOrderQuantity
                    val effectiveCost = item.unitRate?.let {
                        TakeoffEngine.calculateEstimatedCost(effectiveQty, it)
                    }
                    TakeoffItemDetail(
                        item = item,
                        stageName = item.stageId?.let { stageNames[it] },
                        effectiveOrderQuantity = effectiveQty,
                        effectiveEstimatedCost = effectiveCost,
                        sourceMeasurements = sourcesByItem[item.id].orEmpty()
                    )
                },
                assumptions = extra.assumptions,
                files = core.files.map { file ->
                    ProjectFileDetail(
                        file = file,
                        calibrations = calibrationsByFile[file.id].orEmpty()
                    )
                },
                analysisRuns = extra.runs
            )
        }
    }

    fun observeTraces(fileId: String, pageNumber: Int): Flow<List<PolylineTraceDetail>> =
        dao.observeTraces(fileId, pageNumber).map { rows ->
            rows.map { entity ->
                val pts = runCatching {
                    json.decodeFromString<List<SerializablePoint>>(entity.pointsJson)
                        .map { NormalizedPoint(it.x, it.y) }
                }.getOrDefault(emptyList())
                PolylineTraceDetail(
                    entity = entity,
                    points = pts,
                    service = PlumbingService.fromCode(entity.service)
                )
            }
        }

    fun observeLatestRunForFile(fileId: String): Flow<AnalysisRunEntity?> =
        dao.observeLatestRunForFile(fileId)

    fun observeFindings(runId: String): Flow<List<ProposedFindingEntity>> =
        dao.observeFindings(runId)

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(SEED_PREFS, Context.MODE_PRIVATE)
        val shouldSeedSample = dao.countProjects() == 0
        val shouldSeedUserPlans = !prefs.getBoolean(KEY_SEEDED_PLANS_V1, false)
        if (!shouldSeedSample && !shouldSeedUserPlans) return@withContext

        db.withTransaction {
            val now = System.currentTimeMillis()
            if (shouldSeedSample) {
            val project = ProjectEntity(
                id = SAMPLE_PROJECT_ID,
                name = "Sample Residential Build",
                clientName = "Harbour Homes",
                siteAddress = "18 Banksia Street, Brisbane",
                tradeCode = "concrete",
                projectType = "Residential",
                status = "active",
                description = "Residential slab and underground pipe allowance.",
                notes = "Confirm pour access before ordering.",
                scope = "Ground slab and pipe rough-in.",
                specifications = "25 MPa concrete; pipe supplied in 6 m lengths.",
                wastePercentage = 7.0,
                updatedAt = now
            )
            dao.upsertProject(project)

            val stage1 = StageEntity(
                id = UUID.randomUUID().toString(),
                projectId = project.id,
                name = "Slab preparation",
                tradeCode = project.tradeCode,
                sortOrder = 1
            )
            val stage2 = StageEntity(
                id = UUID.randomUUID().toString(),
                projectId = project.id,
                name = "Services rough-in",
                tradeCode = project.tradeCode,
                sortOrder = 2
            )
            dao.insertStages(listOf(stage1, stage2))

            val seedMeasurements = listOf(
                Triple("slab.length", "length", 12.0 to QuantityUnit.M),
                Triple("slab.width", "width", 8.0 to QuantityUnit.M),
                Triple("slab.depth", "depth", 100.0 to QuantityUnit.MM),
                Triple("pipe.run", "length", 25.0 to QuantityUnit.M),
                Triple("pipe.stock_length", "length", 6.0 to QuantityUnit.M)
            ).map { (label, role, valUnit) ->
                val norm = TakeoffEngine.normalizeMeasurement(
                    MeasurementInputValue(valUnit.first, valUnit.second, label)
                )
                MeasurementEntity(
                    id = UUID.randomUUID().toString(),
                    projectId = project.id,
                    label = label,
                    role = role,
                    originalValue = valUnit.first,
                    originalUnit = valUnit.second.code,
                    normalizedValue = norm.value,
                    normalizedUnit = norm.unitCode
                )
            }
            dao.insertMeasurements(seedMeasurements)

            val sampleFile = ProjectFileEntity(
                id = SAMPLE_FILE_ID,
                projectId = project.id,
                fileName = "Residential_Plumbing_Plan_A101.jpg",
                localPath = SAMPLE_DRAWABLE_KEY,
                contentType = "image/jpeg",
                sizeBytes = 0L,
                category = "Plans",
                pageCount = 1,
                isBundledSample = true,
                uploadDate = now
            )
            dao.insertProjectFile(sampleFile)

                generateTakeoffInternal(project.id)
            }

            if (shouldSeedUserPlans) {
                seedBoonaraAveBondi(now)
                seedBoyceRdMaroubra(now + 1000L)
            }
        }

        if (shouldSeedUserPlans) {
            prefs.edit().putBoolean(KEY_SEEDED_PLANS_V1, true).apply()
        }
    }

    private suspend fun seedBoonaraAveBondi(now: Long) {
        if (dao.getProject(BOONARA_PROJECT_ID) != null) return

        val project = ProjectEntity(
            id = BOONARA_PROJECT_ID,
            name = "8 Boonara Ave, Bondi",
            clientName = "Lot 41 DP9503 (DA-520/2022/A)",
            siteAddress = "8 Boonara Avenue, Bondi NSW 2026",
            tradeCode = "plumbing",
            projectType = "Residential Dual Occupancy",
            status = "active",
            description = "Dual-occupancy House A & House B with basement garages, lifts, 2 rear swimming pools (~26,012 L each), and 200 mm Dincel separating party wall. Architect: Common Office (Project 2210, 25 Jun 2024, For Construction Certificate).",
            notes = "Site boundary: 21.19 m x 45.72 m. Levels: Basement RL 66.00, Ground RL 68.54, First RL 71.85, Parapet RL 74.75. First floor wall setout: 15.855 m x 10.885 m. Landscape area: 120 m². Verify pipe runs by calibrating and tracing sheets A100/A101/A104.",
            scope = "Ground/basement slab allowance plus full dual-occupancy hydraulic rough-in, basement pump-out stormwater, rainwater tank, and swimming pool drainage/overflow to sewer.",
            specifications = "BASIX: 2,000 L rainwater tank (100% roof; garden, WC, laundry); Gas instantaneous 6-star hot water; 3-star showerheads (≤9.0 L/min), 4-star toilets, basin & kitchen taps. 110 mm slab-on-ground ref (confirm structural eng.); cavity brick walls; Colorbond roof (Anticon 60 mm R1.3); 200 mm Dincel party wall FRL 60/60/60.",
            wastePercentage = 7.0,
            updatedAt = now
        )
        dao.upsertProject(project)

        val stages = listOf(
            StageEntity(UUID.randomUUID().toString(), project.id, "Basement & Ground slab", "concrete", 1),
            StageEntity(UUID.randomUUID().toString(), project.id, "Dual-occ drainage & pump-out", "plumbing", 2),
            StageEntity(UUID.randomUUID().toString(), project.id, "BASIX rainwater & pools", "plumbing", 3)
        )
        dao.insertStages(stages)

        val measurements = listOf(
            Triple("slab.length", "length", 20.045 to QuantityUnit.M) to "A200 basement wall setout length",
            Triple("slab.width", "width", 10.885 to QuantityUnit.M) to "A200 basement wall setout width",
            Triple("slab.depth", "depth", 110.0 to QuantityUnit.MM) to "A000B general note ref — confirm eng.",
            Triple("pipe.run", "length", 45.72 to QuantityUnit.M) to "Site length allowance — trace on A100/A104",
            Triple("pipe.stock_length", "length", 6.0 to QuantityUnit.M) to "Standard 6 m stock length"
        ).map { (item, note) ->
            val (label, role, valUnit) = item
            val norm = TakeoffEngine.normalizeMeasurement(
                MeasurementInputValue(valUnit.first, valUnit.second, label)
            )
            MeasurementEntity(
                id = UUID.randomUUID().toString(),
                projectId = project.id,
                label = label,
                role = role,
                originalValue = valUnit.first,
                originalUnit = valUnit.second.code,
                normalizedValue = norm.value,
                normalizedUnit = norm.unitCode,
                sourceNote = note
            )
        }
        dao.insertMeasurements(measurements)

        dao.insertProjectFile(
            ProjectFileEntity(
                id = BOONARA_FILE_ID,
                projectId = project.id,
                fileName = "8_Boonara_Ave_Bondi_Architectural_Plans.pdf",
                localPath = BOONARA_ASSET_KEY,
                contentType = "application/pdf",
                sizeBytes = BOONARA_FILE_BYTES,
                category = "Plans",
                pageCount = 27,
                isBundledSample = true,
                uploadDate = now
            )
        )

        generateTakeoffInternal(project.id)
    }

    private suspend fun seedBoyceRdMaroubra(now: Long) {
        if (dao.getProject(BOYCE_PROJECT_ID) != null) return

        val project = ProjectEntity(
            id = BOYCE_PROJECT_ID,
            name = "208 Boyce Rd, Maroubra",
            clientName = "Haroon David",
            siteAddress = "208 Boyce Road, Maroubra NSW (Lot 8 DP 5813)",
            tradeCode = "plumbing",
            projectType = "Residential",
            status = "active",
            description = "Proposed new 3-level dwelling (basement, ground, first floor) with lift, garage, and 6.5 m x 2.2 m outdoor swimming pool (22 kL, 1.6 m deep). Designer: Davi & Chiara (Drawing 2026-02, Issue E DA Plans, 03/02/2026).",
            notes = "Site area: 331.1 m² calc (328.8 m² title), R2 zoning. Lot boundary: 10.06 m x 32.92 m. FSR 0.72:1 (GFA 239.82 m²), height 8.78 m, site coverage 53% (178.31 m²), deep soil 35.3% (117.02 m²), private open space 42.5 m². Levels: Basement FFL RL 57.090 (Garage RL 57.390), Ground FFL RL 60.190, First FFL RL 63.290, Ridge RL 66.090. Note: attach the 21-page PDF via Files -> Choose File if you want to browse/calibrate pages inside the Plan Viewer.",
            scope = "Basement slab allowance plus single-dwelling hydraulic rough-in, rainwater harvesting, 22 kL outdoor pool plumbing, and stormwater box guttering.",
            specifications = "BASIX 1831868S (05 Feb 2026): min 2,000 L rainwater tank (≥90 m² roof; toilets, laundry cold tap, outdoor tap); Gas instantaneous 6-star hot water; 3-star showerheads (≤9.0 L/min), 4-star toilets, 5-star kitchen & basin taps; min 2 kW solar PV; 22 kL max unheated outdoor pool with 3-star pump & timer. Dincel rendered walls (R2.7), slab on ground (R1.0), Colorbond Shale Grey roof (3° pitch).",
            wastePercentage = 7.0,
            updatedAt = now
        )
        dao.upsertProject(project)

        val stages = listOf(
            StageEntity(UUID.randomUUID().toString(), project.id, "Basement slab & garage", "concrete", 1),
            StageEntity(UUID.randomUUID().toString(), project.id, "Hydraulic & wet areas", "plumbing", 2),
            StageEntity(UUID.randomUUID().toString(), project.id, "Rainwater tank & 22 kL pool", "plumbing", 3)
        )
        dao.insertStages(stages)

        val measurements = listOf(
            Triple("slab.length", "length", 14.15 to QuantityUnit.M) to "Sheet 6/21 basement main zone length",
            Triple("slab.width", "width", 7.66 to QuantityUnit.M) to "Sheet 6/21 basement overall width",
            Triple("slab.depth", "depth", 110.0 to QuantityUnit.MM) to "Allowance pending structural eng. detail",
            Triple("pipe.run", "length", 32.92 to QuantityUnit.M) to "Lot boundary length allowance",
            Triple("pipe.stock_length", "length", 6.0 to QuantityUnit.M) to "Standard 6 m stock length"
        ).map { (item, note) ->
            val (label, role, valUnit) = item
            val norm = TakeoffEngine.normalizeMeasurement(
                MeasurementInputValue(valUnit.first, valUnit.second, label)
            )
            MeasurementEntity(
                id = UUID.randomUUID().toString(),
                projectId = project.id,
                label = label,
                role = role,
                originalValue = valUnit.first,
                originalUnit = valUnit.second.code,
                normalizedValue = norm.value,
                normalizedUnit = norm.unitCode,
                sourceNote = note
            )
        }
        dao.insertMeasurements(measurements)

        generateTakeoffInternal(project.id)
    }

    suspend fun createProject(
        name: String,
        clientName: String,
        siteAddress: String,
        tradeCode: String,
        projectType: String,
        description: String,
        notes: String,
        status: String
    ): String = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val entity = ProjectEntity(
            id = id,
            name = name.trim(),
            clientName = clientName.trim(),
            siteAddress = siteAddress.trim(),
            tradeCode = tradeCode,
            projectType = projectType.trim().ifEmpty { "Residential" },
            status = status,
            description = description.trim(),
            notes = notes.trim(),
            wastePercentage = 7.0,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertProject(entity)
        id
    }

    suspend fun updateProject(updated: ProjectEntity) = withContext(Dispatchers.IO) {
        dao.updateProject(updated.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun toggleProjectStatus(projectId: String) = withContext(Dispatchers.IO) {
        val current = dao.getProject(projectId) ?: return@withContext
        val next = ProjectStatus.fromCode(current.status).next()
        dao.updateProject(current.copy(status = next.code, updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteProject(projectId: String) = withContext(Dispatchers.IO) {
        dao.deleteProject(projectId)
    }

    suspend fun replaceManualMeasurements(
        projectId: String,
        drafts: List<MeasurementDraft>
    ) = withContext(Dispatchers.IO) {
        db.withTransaction {
            val existingSourcedIds = dao.getProjectMeasurements(projectId)
                .filter { it.sourceFindingId != null || it.sourceTraceId != null }
                .map { it.id }
                .toSet()

            dao.deleteManualProjectMeasurements(projectId)

            val newManual = drafts
                .filter { it.id == null || it.id !in existingSourcedIds }
                .filter { it.label.isNotBlank() && it.value.isFinite() && it.value >= 0.0 }
                .mapNotNull { draft ->
                    val unit = QuantityUnit.fromCode(draft.unit) ?: return@mapNotNull null
                    val norm = TakeoffEngine.normalizeMeasurement(
                        MeasurementInputValue(draft.value, unit, draft.label.trim())
                    )
                    MeasurementEntity(
                        id = UUID.randomUUID().toString(),
                        projectId = projectId,
                        label = draft.label.trim(),
                        role = draft.role,
                        originalValue = draft.value,
                        originalUnit = unit.code,
                        normalizedValue = norm.value,
                        normalizedUnit = norm.unitCode
                    )
                }

            if (newManual.isNotEmpty()) {
                dao.insertMeasurements(newManual)
            }
            val project = dao.getProject(projectId)
            if (project != null) {
                dao.updateProject(project.copy(updatedAt = System.currentTimeMillis()))
            }
        }
    }

    suspend fun createStage(projectId: String, name: String, sortOrder: Int) =
        withContext(Dispatchers.IO) {
            val project = dao.getProject(projectId) ?: return@withContext
            val stage = StageEntity(
                id = UUID.randomUUID().toString(),
                projectId = projectId,
                name = name.trim(),
                tradeCode = project.tradeCode,
                sortOrder = sortOrder
            )
            dao.insertStages(listOf(stage))
        }

    suspend fun generateTakeoff(projectId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            db.withTransaction {
                generateTakeoffInternal(projectId)
            }
        }
    }

    private suspend fun generateTakeoffInternal(projectId: String) {
        val project = dao.getProject(projectId)
            ?: throw IllegalStateException("Project not found")
        val inputs = dao.getProjectMeasurements(projectId)

        fun findOne(key: String) = inputs.firstOrNull {
            it.label.equals(key, ignoreCase = true) ||
                it.label.lowercase().contains(key.substringAfter('.'))
        }

        fun findAll(key: String) = inputs.filter {
            it.label.equals(key, ignoreCase = true) ||
                it.label.lowercase().contains(key.substringAfter('.'))
        }

        val slabLength = findOne("slab.length")
        val slabWidth = findOne("slab.width")
        val slabDepth = findOne("slab.depth")
        val pipeRuns = findAll("pipe.run")
        val pipeStock = findOne("pipe.stock_length")

        if (slabLength == null || slabWidth == null || slabDepth == null ||
            pipeRuns.isEmpty() || pipeStock == null
        ) {
            throw IllegalArgumentException(
                "Slab (length, width, depth) and pipe (run, stock_length) measurements are required."
            )
        }

        val latest = dao.getLatestTakeoff(projectId)
        val preserved = if (latest != null) dao.getTakeoffItems(latest.id) else emptyList()
        val preservedSlab = preserved.firstOrNull { it.category == "concrete" }
        val preservedPipe = preserved.firstOrNull { it.category == "plumbing" }

        dao.deleteTakeoffsForProject(projectId)

        val takeoffId = UUID.randomUUID().toString()
        val nextRevision = (latest?.revision ?: 0) + 1
        dao.insertTakeoff(
            TakeoffEntity(
                id = takeoffId,
                projectId = projectId,
                name = "Deterministic material takeoff",
                revision = nextRevision,
                status = "calculated",
                calculatedAt = System.currentTimeMillis()
            )
        )

        val slabWaste = preservedSlab?.wastePercentage ?: project.wastePercentage
        val slabRate = if (preservedSlab != null) preservedSlab.unitRate else 250.0
        val pipeWaste = preservedPipe?.wastePercentage ?: 0.0
        val pipeRate = preservedPipe?.unitRate

        val slabResult = TakeoffEngine.calculateTakeoff(
            CalculationPipelineInput(
                operation = GeometryOperation.VOLUME,
                measurements = listOf(slabLength, slabWidth, slabDepth).map {
                    MeasurementInputValue(it.originalValue, QuantityUnit.fromCodeOrThrow(it.originalUnit), it.label)
                },
                wastePercentage = slabWaste,
                rate = slabRate?.let { Rate(it, "m3") }
            )
        )

        val stockMeters = TakeoffEngine.normalizeMeasurement(
            MeasurementInputValue(pipeStock.originalValue, QuantityUnit.fromCodeOrThrow(pipeStock.originalUnit))
        ).value

        val pipeResult = TakeoffEngine.calculateTakeoff(
            CalculationPipelineInput(
                operation = GeometryOperation.LENGTH,
                measurements = pipeRuns.map {
                    MeasurementInputValue(it.originalValue, QuantityUnit.fromCodeOrThrow(it.originalUnit), it.label)
                },
                wastePercentage = pipeWaste,
                purchaseRule = PurchaseRule(QuantityUnit.STOCK_LENGTHS, stockMeters),
                rate = pipeRate?.let { Rate(it, "stock_lengths") }
            )
        )

        val slabItem = TakeoffItemEntity(
            id = UUID.randomUUID().toString(),
            takeoffId = takeoffId,
            name = "Concrete slab",
            category = "concrete",
            description = "25 MPa ready-mix concrete for slab",
            formula = "slab.length × slab.width × slab.depth + waste",
            operation = "volume",
            baseQuantity = slabResult.baseCalculatedQuantity.value,
            baseUnit = slabResult.baseCalculatedQuantity.unitCode,
            wastePercentage = slabWaste,
            quantityAfterWaste = slabResult.quantityAfterWaste.value,
            finalOrderQuantity = slabResult.finalOrderQuantity.value,
            finalOrderUnit = slabResult.finalOrderQuantity.unitCode,
            orderQuantityOverride = preservedSlab?.orderQuantityOverride,
            unitRate = slabRate,
            ratePerUnit = slabRate?.let { "m3" },
            estimatedCost = slabRate?.let {
                TakeoffEngine.calculateEstimatedCost(
                    preservedSlab?.orderQuantityOverride ?: slabResult.finalOrderQuantity.value,
                    it
                )
            },
            stageId = preservedSlab?.stageId,
            notes = preservedSlab?.notes.orEmpty()
        )

        val pipeItem = TakeoffItemEntity(
            id = UUID.randomUUID().toString(),
            takeoffId = takeoffId,
            name = "Pipe stock lengths",
            category = "plumbing",
            description = "${com.tradietakeoff.core.Formatters.number(stockMeters)} m pipe stock lengths for run",
            formula = "ceil(pipe.run ÷ pipe.stock_length)",
            operation = "length",
            baseQuantity = pipeResult.baseCalculatedQuantity.value,
            baseUnit = pipeResult.baseCalculatedQuantity.unitCode,
            wastePercentage = pipeWaste,
            quantityAfterWaste = pipeResult.quantityAfterWaste.value,
            finalOrderQuantity = pipeResult.finalOrderQuantity.value,
            finalOrderUnit = pipeResult.finalOrderQuantity.unitCode,
            orderQuantityOverride = preservedPipe?.orderQuantityOverride,
            unitRate = pipeRate,
            ratePerUnit = pipeRate?.let { "stock_lengths" },
            estimatedCost = pipeRate?.let {
                TakeoffEngine.calculateEstimatedCost(
                    preservedPipe?.orderQuantityOverride ?: pipeResult.finalOrderQuantity.value,
                    it
                )
            },
            stageId = preservedPipe?.stageId,
            notes = preservedPipe?.notes.orEmpty()
        )

        dao.insertTakeoffItems(listOf(slabItem, pipeItem))

        val slabSources = listOf(slabLength, slabWidth, slabDepth).map { m ->
            m.copy(id = UUID.randomUUID().toString(), takeoffItemId = slabItem.id, sourceFindingId = null, sourceTraceId = null)
        }
        val pipeSources = (pipeRuns + pipeStock).map { m ->
            m.copy(id = UUID.randomUUID().toString(), takeoffItemId = pipeItem.id, sourceFindingId = null, sourceTraceId = null)
        }
        dao.insertMeasurements(slabSources + pipeSources)

        dao.insertAssumptions(
            listOf(
                AssumptionEntity(
                    id = UUID.randomUUID().toString(),
                    projectId = projectId,
                    takeoffId = takeoffId,
                    category = "waste",
                    statement = "Concrete allowance includes ${com.tradietakeoff.core.Formatters.number(slabWaste)}% waste."
                ),
                AssumptionEntity(
                    id = UUID.randomUUID().toString(),
                    projectId = projectId,
                    takeoffId = takeoffId,
                    category = "pipe",
                    statement = "Pipe is ordered in whole ${com.tradietakeoff.core.Formatters.number(stockMeters)} m stock lengths."
                )
            )
        )

        refreshProjectCostInternal(projectId, takeoffId)
    }

    suspend fun updateTakeoffItem(
        projectId: String,
        itemId: String,
        stageId: String?,
        wastePercentage: Double,
        orderQuantityOverride: Double?,
        unitRate: Double?,
        notes: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            db.withTransaction {
                val current = dao.getTakeoffItem(itemId)
                    ?: throw IllegalStateException("Takeoff item not found")
                val sources = dao.getMeasurementsForTakeoffItem(current.id)
                val stockSource = sources.firstOrNull { it.label.lowercase().contains("stock_length") }
                val calcSources = if (stockSource != null) {
                    sources.filter { it.id != stockSource.id }
                } else {
                    sources
                }

                val safeWaste = wastePercentage.coerceIn(0.0, 100.0)
                val result = TakeoffEngine.calculateTakeoff(
                    CalculationPipelineInput(
                        operation = GeometryOperation.fromCode(current.operation),
                        measurements = calcSources.map {
                            MeasurementInputValue(it.originalValue, QuantityUnit.fromCodeOrThrow(it.originalUnit), it.label)
                        },
                        wastePercentage = safeWaste,
                        purchaseRule = stockSource?.let {
                            PurchaseRule(
                                QuantityUnit.STOCK_LENGTHS,
                                TakeoffEngine.normalizeMeasurement(
                                    MeasurementInputValue(it.originalValue, QuantityUnit.fromCodeOrThrow(it.originalUnit))
                                ).value
                            )
                        }
                    )
                )

                val effectiveQty = orderQuantityOverride ?: result.finalOrderQuantity.value
                val cost = unitRate?.let { TakeoffEngine.calculateEstimatedCost(effectiveQty, it) }

                dao.updateTakeoffItem(
                    current.copy(
                        stageId = stageId,
                        wastePercentage = safeWaste,
                        baseQuantity = result.baseCalculatedQuantity.value,
                        baseUnit = result.baseCalculatedQuantity.unitCode,
                        quantityAfterWaste = result.quantityAfterWaste.value,
                        finalOrderQuantity = result.finalOrderQuantity.value,
                        finalOrderUnit = result.finalOrderQuantity.unitCode,
                        orderQuantityOverride = orderQuantityOverride,
                        unitRate = unitRate,
                        ratePerUnit = unitRate?.let { result.finalOrderQuantity.unitCode },
                        estimatedCost = cost,
                        notes = notes.trim()
                    )
                )
                refreshProjectCostInternal(projectId, current.takeoffId)
            }
        }
    }

    private suspend fun refreshProjectCostInternal(projectId: String, takeoffId: String) {
        val items = dao.getTakeoffItems(takeoffId)
        val total = items.sumOf { item ->
            val qty = item.orderQuantityOverride ?: item.finalOrderQuantity
            item.unitRate?.let { TakeoffEngine.calculateEstimatedCost(qty, it) } ?: 0.0
        }
        dao.updateProjectCost(projectId, total, System.currentTimeMillis())
    }

    suspend fun importLocalFile(
        projectId: String,
        uri: Uri,
        category: String
    ): Result<ProjectFileEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            var displayName = "plan_upload"
            var reportedSize = 0L
            resolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) reportedSize = cursor.getLong(sizeIdx)
                }
            }

            val mimeType = resolver.getType(uri)?.lowercase().orEmpty()
            val resolvedType = when {
                mimeType == "application/pdf" || displayName.endsWith(".pdf", true) -> "application/pdf"
                mimeType == "image/png" || displayName.endsWith(".png", true) -> "image/png"
                mimeType == "image/jpeg" || mimeType == "image/jpg" ||
                    displayName.endsWith(".jpg", true) || displayName.endsWith(".jpeg", true) -> "image/jpeg"
                else -> throw IllegalArgumentException("Only PDF, JPEG, or PNG plan files are supported.")
            }

            if (resolvedType == "application/pdf" && reportedSize > MAX_PDF_BYTES) {
                throw IllegalArgumentException("PDF exceeds the 25 MB safety limit.")
            }

            val ext = when (resolvedType) {
                "application/pdf" -> "pdf"
                "image/png" -> "png"
                else -> "jpg"
            }

            val plansDir = File(context.filesDir, "plans").apply { mkdirs() }
            val fileId = UUID.randomUUID().toString()
            val destFile = File(plansDir, "$fileId.$ext")

            resolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: throw IllegalStateException("Could not read selected file.")

            val actualSize = destFile.length()
            if (resolvedType == "application/pdf" && actualSize > MAX_PDF_BYTES) {
                destFile.delete()
                throw IllegalArgumentException("PDF exceeds the 25 MB safety limit.")
            }

            val pageCount = if (resolvedType == "application/pdf") {
                runCatching {
                    ParcelFileDescriptor.open(destFile, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                        PdfRenderer(fd).use { renderer -> renderer.pageCount }
                    }
                }.getOrDefault(1)
            } else {
                1
            }

            val entity = ProjectFileEntity(
                id = fileId,
                projectId = projectId,
                fileName = displayName,
                localPath = destFile.absolutePath,
                contentType = resolvedType,
                sizeBytes = actualSize,
                category = category,
                pageCount = pageCount,
                isBundledSample = false,
                uploadDate = System.currentTimeMillis()
            )
            dao.insertProjectFile(entity)
            entity
        }
    }

    suspend fun deleteProjectFile(fileId: String) = withContext(Dispatchers.IO) {
        val file = dao.getProjectFile(fileId) ?: return@withContext
        if (!file.isBundledSample) {
            runCatching { File(file.localPath).delete() }
        }
        dao.deleteProjectFile(fileId)
    }

    suspend fun upsertCalibration(
        fileId: String,
        pageNumber: Int,
        p1X: Double,
        p1Y: Double,
        p2X: Double,
        p2Y: Double,
        spaceWidth: Double,
        spaceHeight: Double,
        knownDistanceMm: Double
    ): Result<PlanCalibrationEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val mmPerUnit = TakeoffEngine.calculateMillimetresPerCoordinateUnit(
                p1X, p1Y, p2X, p2Y, knownDistanceMm
            )
            val existing = dao.getCalibration(fileId, pageNumber)
            val entity = PlanCalibrationEntity(
                id = existing?.id ?: UUID.randomUUID().toString(),
                projectFileId = fileId,
                pageNumber = pageNumber,
                sourcePoint1X = p1X,
                sourcePoint1Y = p1Y,
                sourcePoint2X = p2X,
                sourcePoint2Y = p2Y,
                coordinateSpaceWidth = spaceWidth,
                coordinateSpaceHeight = spaceHeight,
                knownDistanceMm = knownDistanceMm,
                mmPerCoordinateUnit = mmPerUnit,
                sourceMethod = "manual_calibration",
                updatedAt = System.currentTimeMillis()
            )
            dao.upsertCalibration(entity)
            entity
        }
    }

    suspend fun resetCalibration(fileId: String, pageNumber: Int) = withContext(Dispatchers.IO) {
        dao.deleteCalibration(fileId, pageNumber)
    }

    suspend fun savePolylineTrace(
        projectId: String,
        fileId: String,
        pageNumber: Int,
        points: List<NormalizedPoint>,
        service: PlumbingService,
        pipeSize: String,
        label: String,
        notes: String
    ): Result<PolylineTraceEntity> = withContext(Dispatchers.IO) {
        runCatching {
            db.withTransaction {
                val calibration = dao.getCalibration(fileId, pageNumber)
                    ?: throw IllegalStateException("Please calibrate scale on page $pageNumber first.")
                val length = TakeoffEngine.calculateCalibratedPolylineLength(
                    points = points,
                    coordinateSpaceWidth = calibration.coordinateSpaceWidth,
                    coordinateSpaceHeight = calibration.coordinateSpaceHeight,
                    mmPerCoordinateUnit = calibration.mmPerCoordinateUnit
                )
                val normalized = TakeoffEngine.normalizeMeasurement(
                    MeasurementInputValue(length.mmLength, QuantityUnit.MM, label.ifBlank { null })
                )
                val traceId = UUID.randomUUID().toString()
                val pointsJson = json.encodeToString(points.map { SerializablePoint(it.x, it.y) })
                val trace = PolylineTraceEntity(
                    id = traceId,
                    projectId = projectId,
                    projectFileId = fileId,
                    pageNumber = pageNumber,
                    geometryVersion = 1,
                    pointsJson = pointsJson,
                    service = service.code,
                    pipeSize = pipeSize.trim(),
                    label = label.trim(),
                    notes = notes.trim(),
                    calibrationId = calibration.id,
                    calibrationMmPerUnit = calibration.mmPerCoordinateUnit,
                    calibrationWidth = calibration.coordinateSpaceWidth,
                    calibrationHeight = calibration.coordinateSpaceHeight,
                    coordinateLength = length.coordinateLength,
                    lengthMm = length.mmLength,
                    createdAt = System.currentTimeMillis()
                )
                dao.insertTrace(trace)

                val measurement = MeasurementEntity(
                    id = UUID.randomUUID().toString(),
                    projectId = projectId,
                    label = "pipe.run",
                    role = "length",
                    originalValue = length.mmLength,
                    originalUnit = QuantityUnit.MM.code,
                    normalizedValue = normalized.value,
                    normalizedUnit = normalized.unitCode,
                    sourceTraceId = traceId,
                    sourceNote = "${service.displayName} trace${if (pipeSize.isNotBlank()) " ($pipeSize)" else ""}"
                )
                dao.insertMeasurements(listOf(measurement))
                trace
            }
        }
    }

    suspend fun deletePolylineTrace(traceId: String) = withContext(Dispatchers.IO) {
        // ForeignKey CASCADE deletes only this trace's linked sourced measurement.
        dao.deleteTrace(traceId)
    }

    suspend fun runRuleAnalysis(
        projectId: String,
        fileId: String,
        customPlanText: String? = null
    ): Result<AnalysisRunEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val file = dao.getProjectFile(fileId)
                ?: throw IllegalStateException("Project file not found.")

            val snippets = when {
                !customPlanText.isNullOrBlank() -> customPlanText
                    .lines()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .map { PlumbingRuleAnalyzer.TextSnippet(pageNumber = 1, text = it) }
                file.localPath == BOONARA_ASSET_KEY -> PlumbingRuleAnalyzer.boonaraPlanSnippets()
                file.isBundledSample -> PlumbingRuleAnalyzer.sampleResidentialPlanSnippets()
                else -> emptyList()
            }

            val candidates = PlumbingRuleAnalyzer.extractCandidates(snippets)
            val warning = when {
                !customPlanText.isNullOrBlank() && candidates.isEmpty() ->
                    "No plumbing keywords, pipe sizes, scales, or dimensions were matched in the provided notes."
                customPlanText.isNullOrBlank() && !file.isBundledSample ->
                    "Local rule analyzer ready. Paste plan callouts or legend text to extract findings automatically. Cloud LLM vision classification is not enabled in offline mode."
                else ->
                    "Matched ${candidates.size} findings using local deterministic plumbing rules. Review and confirm before applying."
            }

            val now = System.currentTimeMillis()
            val run = AnalysisRunEntity(
                id = UUID.randomUUID().toString(),
                projectId = projectId,
                projectFileId = fileId,
                status = "completed",
                pageCount = file.pageCount ?: 1,
                warning = warning,
                createdAt = now,
                completedAt = now
            )

            db.withTransaction {
                dao.insertAnalysisRun(run)
                if (candidates.isNotEmpty()) {
                    dao.insertFindings(
                        candidates.map { c ->
                            val isScale = PlumbingRuleAnalyzer.isScaleCategory(c.category)
                            ProposedFindingEntity(
                                id = UUID.randomUUID().toString(),
                                analysisRunId = run.id,
                                pageNumber = c.pageNumber,
                                evidence = c.evidence,
                                boundsX = c.boundsX,
                                boundsY = c.boundsY,
                                boundsWidth = c.boundsWidth,
                                boundsHeight = c.boundsHeight,
                                sourceMethod = c.sourceMethod,
                                confidence = c.confidence,
                                category = c.category,
                                detectedItem = c.detectedItem,
                                pipeSize = if (isScale) null else c.pipeSize,
                                measurementValue = if (isScale) null else c.measurementValue,
                                measurementUnit = if (isScale) null else c.measurementUnit,
                                status = "proposed",
                                updatedAt = now
                            )
                        }
                    )
                }
            }
            run
        }
    }

    suspend fun updateFinding(
        findingId: String,
        status: String? = null,
        category: String? = null,
        detectedItem: String? = null,
        pipeSize: String? = null,
        measurementValue: Double? = null,
        measurementUnit: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val current = dao.getFinding(findingId) ?: throw IllegalStateException("Finding not found")
            val isOrigScale = PlumbingRuleAnalyzer.isOriginalScaleFinding(current.category, current.evidence)
            val nextCategory = category ?: current.category
            val nextValue = if (isOrigScale || PlumbingRuleAnalyzer.isScaleCategory(nextCategory)) {
                null
            } else {
                measurementValue
            }
            val nextUnit = if (isOrigScale || PlumbingRuleAnalyzer.isScaleCategory(nextCategory)) {
                null
            } else {
                measurementUnit
            }

            if (isOrigScale && category != null && !PlumbingRuleAnalyzer.isScaleCategory(category)) {
                throw IllegalArgumentException("Scale findings cannot be reclassified as measurements.")
            }

            dao.updateFinding(
                current.copy(
                    status = status ?: current.status,
                    category = nextCategory,
                    detectedItem = detectedItem ?: current.detectedItem,
                    pipeSize = if (isOrigScale) null else pipeSize,
                    measurementValue = nextValue,
                    measurementUnit = nextUnit,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun applyConfirmedFindings(
        projectId: String,
        runId: String
    ): Result<ApplyFindingsResult> = withContext(Dispatchers.IO) {
        runCatching {
            db.withTransaction {
                val findings = dao.getFindings(runId)
                var skipped = 0
                val inserts = mutableListOf<MeasurementEntity>()

                for (finding in findings) {
                    val isScale = PlumbingRuleAnalyzer.isOriginalScaleFinding(finding.category, finding.evidence)
                    val value = finding.measurementValue
                    val unitCode = finding.measurementUnit
                    if (finding.status != "confirmed" || isScale || value == null || unitCode == null) {
                        skipped++
                        continue
                    }
                    val unit = QuantityUnit.fromCode(unitCode)
                    if (unit == null || !value.isFinite() || value < 0.0) {
                        skipped++
                        continue
                    }
                    val norm = TakeoffEngine.normalizeMeasurement(
                        MeasurementInputValue(value, unit, finding.detectedItem)
                    )
                    inserts.add(
                        MeasurementEntity(
                            id = UUID.randomUUID().toString(),
                            projectId = projectId,
                            label = finding.detectedItem,
                            role = com.tradietakeoff.core.MeasurementRole.forDimension(norm.dimension).code,
                            originalValue = value,
                            originalUnit = unit.code,
                            normalizedValue = norm.value,
                            normalizedUnit = norm.unitCode,
                            sourceFindingId = finding.id,
                            sourceNote = "Finding Pg ${finding.pageNumber}"
                        )
                    )
                }

                val results = if (inserts.isNotEmpty()) dao.insertMeasurementsIgnore(inserts) else emptyList()
                val applied = results.count { it != -1L }
                val dupSkipped = inserts.size - applied
                ApplyFindingsResult(appliedCount = applied, skippedCount = skipped + dupSkipped)
            }
        }
    }

    private data class CoreSnapshot(
        val project: ProjectEntity,
        val stages: List<StageEntity>,
        val measurements: List<MeasurementEntity>,
        val latestTakeoff: TakeoffEntity?,
        val files: List<ProjectFileEntity>
    )

    private data class ExtraSnapshot(
        val items: List<TakeoffItemEntity>,
        val assumptions: List<AssumptionEntity>,
        val sources: List<MeasurementEntity>,
        val calibrations: List<PlanCalibrationEntity>,
        val runs: List<AnalysisRunEntity>
    )
}
