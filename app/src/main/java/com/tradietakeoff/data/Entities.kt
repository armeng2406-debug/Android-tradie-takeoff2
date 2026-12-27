package com.tradietakeoff.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val clientName: String = "",
    val siteAddress: String = "",
    val tradeCode: String = "plumbing",
    val projectType: String = "Residential",
    val status: String = "draft",
    val description: String = "",
    val notes: String = "",
    val scope: String = "",
    val specifications: String = "",
    val wastePercentage: Double = 7.0,
    val estimatedMaterialCost: Double = 0.0,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "stages",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("projectId")]
)
data class StageEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val name: String,
    val tradeCode: String,
    val sortOrder: Int,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "measurements",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = PolylineTraceEntity::class,
            parentColumns = ["id"],
            childColumns = ["sourceTraceId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("projectId"),
        Index("takeoffItemId"),
        Index(value = ["sourceFindingId"], unique = true),
        Index(value = ["sourceTraceId"], unique = true)
    ]
)
data class MeasurementEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val takeoffItemId: String? = null,
    val label: String,
    val role: String,
    val originalValue: Double,
    val originalUnit: String,
    val normalizedValue: Double,
    val normalizedUnit: String,
    val sourceFindingId: String? = null,
    val sourceTraceId: String? = null,
    val sourceNote: String? = null
)

@Entity(
    tableName = "takeoffs",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("projectId")]
)
data class TakeoffEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val name: String,
    val revision: Int = 1,
    val status: String = "calculated",
    val calculatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "takeoff_items",
    foreignKeys = [
        ForeignKey(
            entity = TakeoffEntity::class,
            parentColumns = ["id"],
            childColumns = ["takeoffId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("takeoffId"), Index("stageId")]
)
data class TakeoffItemEntity(
    @PrimaryKey val id: String,
    val takeoffId: String,
    val name: String,
    val category: String,
    val description: String,
    val formula: String,
    val operation: String,
    val baseQuantity: Double,
    val baseUnit: String,
    val wastePercentage: Double,
    val quantityAfterWaste: Double,
    val finalOrderQuantity: Double,
    val finalOrderUnit: String,
    val orderQuantityOverride: Double? = null,
    val unitRate: Double? = null,
    val ratePerUnit: String? = null,
    val estimatedCost: Double? = null,
    val stageId: String? = null,
    val notes: String = ""
)

@Entity(
    tableName = "assumptions",
    foreignKeys = [
        ForeignKey(
            entity = TakeoffEntity::class,
            parentColumns = ["id"],
            childColumns = ["takeoffId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("takeoffId")]
)
data class AssumptionEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val takeoffId: String,
    val category: String,
    val statement: String
)

@Entity(
    tableName = "project_files",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("projectId")]
)
data class ProjectFileEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val fileName: String,
    val localPath: String,
    val contentType: String,
    val sizeBytes: Long,
    val category: String,
    val pageCount: Int? = null,
    val isBundledSample: Boolean = false,
    val uploadDate: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "plan_calibrations",
    foreignKeys = [
        ForeignKey(
            entity = ProjectFileEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectFileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["projectFileId", "pageNumber"], unique = true)]
)
data class PlanCalibrationEntity(
    @PrimaryKey val id: String,
    val projectFileId: String,
    val pageNumber: Int,
    val sourcePoint1X: Double,
    val sourcePoint1Y: Double,
    val sourcePoint2X: Double,
    val sourcePoint2Y: Double,
    val coordinateSpaceWidth: Double,
    val coordinateSpaceHeight: Double,
    val knownDistanceMm: Double,
    val mmPerCoordinateUnit: Double,
    val sourceMethod: String = "manual_calibration",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "polyline_traces",
    foreignKeys = [
        ForeignKey(
            entity = ProjectFileEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectFileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("projectFileId"), Index("pageNumber")]
)
data class PolylineTraceEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val projectFileId: String,
    val pageNumber: Int,
    val geometryVersion: Int = 1,
    val pointsJson: String,
    val service: String,
    val pipeSize: String = "",
    val label: String = "",
    val notes: String = "",
    val calibrationId: String,
    val calibrationMmPerUnit: Double,
    val calibrationWidth: Double,
    val calibrationHeight: Double,
    val coordinateLength: Double,
    val lengthMm: Double,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "analysis_runs",
    foreignKeys = [
        ForeignKey(
            entity = ProjectFileEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectFileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("projectId"), Index("projectFileId")]
)
data class AnalysisRunEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val projectFileId: String,
    val status: String = "completed",
    val pageCount: Int = 1,
    val warning: String? = null,
    val error: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = System.currentTimeMillis()
)

@Entity(
    tableName = "proposed_findings",
    foreignKeys = [
        ForeignKey(
            entity = AnalysisRunEntity::class,
            parentColumns = ["id"],
            childColumns = ["analysisRunId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("analysisRunId")]
)
data class ProposedFindingEntity(
    @PrimaryKey val id: String,
    val analysisRunId: String,
    val pageNumber: Int,
    val evidence: String,
    val boundsX: Float? = null,
    val boundsY: Float? = null,
    val boundsWidth: Float? = null,
    val boundsHeight: Float? = null,
    val sourceMethod: String = "rule",
    val confidence: Double,
    val category: String,
    val detectedItem: String,
    val pipeSize: String? = null,
    val measurementValue: Double? = null,
    val measurementUnit: String? = null,
    val status: String = "proposed",
    val updatedAt: Long = System.currentTimeMillis()
)
