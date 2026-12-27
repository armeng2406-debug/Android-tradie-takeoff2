package com.tradietakeoff.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TakeoffDao {

    // Projects
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    fun observeProject(id: String): Flow<ProjectEntity?>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getProject(id: String): ProjectEntity?

    @Query("SELECT COUNT(*) FROM projects")
    suspend fun countProjects(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(project: ProjectEntity)

    @Update
    suspend fun updateProject(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteProject(id: String)

    // Stages
    @Query("SELECT * FROM stages WHERE projectId = :projectId ORDER BY sortOrder ASC, createdAt ASC")
    fun observeStages(projectId: String): Flow<List<StageEntity>>

    @Query("SELECT * FROM stages WHERE projectId = :projectId ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getStages(projectId: String): List<StageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStages(stages: List<StageEntity>)

    // Measurements
    @Query("SELECT * FROM measurements WHERE projectId = :projectId AND takeoffItemId IS NULL")
    fun observeProjectMeasurements(projectId: String): Flow<List<MeasurementEntity>>

    @Query("SELECT * FROM measurements WHERE projectId = :projectId AND takeoffItemId IS NULL")
    suspend fun getProjectMeasurements(projectId: String): List<MeasurementEntity>

    @Query("SELECT * FROM measurements WHERE projectId = :projectId AND takeoffItemId IS NOT NULL")
    fun observeTakeoffSourceMeasurements(projectId: String): Flow<List<MeasurementEntity>>

    @Query("SELECT * FROM measurements WHERE takeoffItemId = :takeoffItemId")
    suspend fun getMeasurementsForTakeoffItem(takeoffItemId: String): List<MeasurementEntity>

    @Query(
        "DELETE FROM measurements WHERE projectId = :projectId " +
            "AND takeoffItemId IS NULL AND sourceFindingId IS NULL AND sourceTraceId IS NULL"
    )
    suspend fun deleteManualProjectMeasurements(projectId: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMeasurementsIgnore(measurements: List<MeasurementEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeasurements(measurements: List<MeasurementEntity>)

    // Takeoffs & Items
    @Query("SELECT * FROM takeoffs WHERE projectId = :projectId ORDER BY revision DESC, calculatedAt DESC LIMIT 1")
    fun observeLatestTakeoff(projectId: String): Flow<TakeoffEntity?>

    @Query("SELECT * FROM takeoffs WHERE projectId = :projectId ORDER BY revision DESC, calculatedAt DESC LIMIT 1")
    suspend fun getLatestTakeoff(projectId: String): TakeoffEntity?

    @Query("DELETE FROM takeoffs WHERE projectId = :projectId")
    suspend fun deleteTakeoffsForProject(projectId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTakeoff(takeoff: TakeoffEntity)

    @Query("SELECT * FROM takeoff_items WHERE takeoffId = :takeoffId")
    fun observeTakeoffItems(takeoffId: String): Flow<List<TakeoffItemEntity>>

    @Query("SELECT * FROM takeoff_items WHERE takeoffId = :takeoffId")
    suspend fun getTakeoffItems(takeoffId: String): List<TakeoffItemEntity>

    @Query("SELECT * FROM takeoff_items WHERE id = :id LIMIT 1")
    suspend fun getTakeoffItem(id: String): TakeoffItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTakeoffItems(items: List<TakeoffItemEntity>)

    @Update
    suspend fun updateTakeoffItem(item: TakeoffItemEntity)

    @Query("SELECT * FROM assumptions WHERE takeoffId = :takeoffId")
    fun observeAssumptions(takeoffId: String): Flow<List<AssumptionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAssumptions(assumptions: List<AssumptionEntity>)

    // Files & Calibrations
    @Query("SELECT * FROM project_files WHERE projectId = :projectId ORDER BY uploadDate DESC")
    fun observeProjectFiles(projectId: String): Flow<List<ProjectFileEntity>>

    @Query("SELECT * FROM project_files WHERE id = :fileId LIMIT 1")
    suspend fun getProjectFile(fileId: String): ProjectFileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProjectFile(file: ProjectFileEntity)

    @Query("DELETE FROM project_files WHERE id = :fileId")
    suspend fun deleteProjectFile(fileId: String)

    @Query("SELECT * FROM plan_calibrations WHERE projectFileId IN (SELECT id FROM project_files WHERE projectId = :projectId)")
    fun observeCalibrationsForProject(projectId: String): Flow<List<PlanCalibrationEntity>>

    @Query("SELECT * FROM plan_calibrations WHERE projectFileId = :fileId AND pageNumber = :pageNumber LIMIT 1")
    suspend fun getCalibration(fileId: String, pageNumber: Int): PlanCalibrationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCalibration(calibration: PlanCalibrationEntity)

    @Query("DELETE FROM plan_calibrations WHERE projectFileId = :fileId AND pageNumber = :pageNumber")
    suspend fun deleteCalibration(fileId: String, pageNumber: Int)

    // Polyline Traces
    @Query("SELECT * FROM polyline_traces WHERE projectFileId = :fileId AND pageNumber = :pageNumber ORDER BY createdAt ASC")
    fun observeTraces(fileId: String, pageNumber: Int): Flow<List<PolylineTraceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrace(trace: PolylineTraceEntity)

    @Query("DELETE FROM polyline_traces WHERE id = :traceId")
    suspend fun deleteTrace(traceId: String)

    // Analysis Runs & Proposed Findings
    @Query("SELECT * FROM analysis_runs WHERE projectId = :projectId ORDER BY createdAt DESC")
    fun observeAnalysisRuns(projectId: String): Flow<List<AnalysisRunEntity>>

    @Query("SELECT * FROM analysis_runs WHERE projectFileId = :fileId ORDER BY createdAt DESC LIMIT 1")
    fun observeLatestRunForFile(fileId: String): Flow<AnalysisRunEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAnalysisRun(run: AnalysisRunEntity)

    @Query("SELECT * FROM proposed_findings WHERE analysisRunId = :runId ORDER BY pageNumber ASC, confidence DESC")
    fun observeFindings(runId: String): Flow<List<ProposedFindingEntity>>

    @Query("SELECT * FROM proposed_findings WHERE analysisRunId = :runId")
    suspend fun getFindings(runId: String): List<ProposedFindingEntity>

    @Query("SELECT * FROM proposed_findings WHERE id = :findingId LIMIT 1")
    suspend fun getFinding(findingId: String): ProposedFindingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFindings(findings: List<ProposedFindingEntity>)

    @Update
    suspend fun updateFinding(finding: ProposedFindingEntity)

    @Query("UPDATE projects SET estimatedMaterialCost = :cost, updatedAt = :updatedAt WHERE id = :projectId")
    suspend fun updateProjectCost(projectId: String, cost: Double, updatedAt: Long = System.currentTimeMillis())
}
