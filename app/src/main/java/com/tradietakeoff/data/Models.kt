package com.tradietakeoff.data

import com.tradietakeoff.core.NormalizedPoint
import com.tradietakeoff.core.PlumbingService
import kotlinx.serialization.Serializable

@Serializable
data class SerializablePoint(val x: Float, val y: Float)

data class DashboardSummary(
    val totalProjects: Int = 0,
    val activeProjects: Int = 0,
    val totalEstimatedCost: Double = 0.0,
    val projects: List<ProjectEntity> = emptyList()
)

data class TakeoffItemDetail(
    val item: TakeoffItemEntity,
    val stageName: String?,
    val effectiveOrderQuantity: Double,
    val effectiveEstimatedCost: Double?,
    val sourceMeasurements: List<MeasurementEntity>
)

data class ProjectFileDetail(
    val file: ProjectFileEntity,
    val calibrations: List<PlanCalibrationEntity>
) {
    fun calibrationForPage(pageNumber: Int): PlanCalibrationEntity? =
        calibrations.firstOrNull { it.pageNumber == pageNumber }
}

data class PolylineTraceDetail(
    val entity: PolylineTraceEntity,
    val points: List<NormalizedPoint>,
    val service: PlumbingService
)

data class AnalysisRunWithFindings(
    val run: AnalysisRunEntity,
    val findings: List<ProposedFindingEntity>
)

data class ProjectDetail(
    val project: ProjectEntity,
    val stages: List<StageEntity>,
    val measurements: List<MeasurementEntity>,
    val takeoffItems: List<TakeoffItemDetail>,
    val assumptions: List<AssumptionEntity>,
    val files: List<ProjectFileDetail>,
    val analysisRuns: List<AnalysisRunEntity>
)

data class ApplyFindingsResult(
    val appliedCount: Int,
    val skippedCount: Int
)

data class MeasurementDraft(
    val id: String? = null,
    val label: String,
    val role: String,
    val value: Double,
    val unit: String,
    val isSourced: Boolean = false
)
