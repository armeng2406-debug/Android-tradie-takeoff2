package com.tradietakeoff.ui.planviewer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tradietakeoff.core.NormalizedPoint
import com.tradietakeoff.core.PlumbingService
import com.tradietakeoff.core.TakeoffEngine
import com.tradietakeoff.data.AnalysisRunEntity
import com.tradietakeoff.data.PlanCalibrationEntity
import com.tradietakeoff.data.PolylineTraceDetail
import com.tradietakeoff.data.ProjectFileDetail
import com.tradietakeoff.data.ProposedFindingEntity
import com.tradietakeoff.data.TakeoffRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.hypot

enum class MarkupMode {
    IDLE, CALIBRATE, TRACE
}

data class PlanViewerUiState(
    val fileDetail: ProjectFileDetail? = null,
    val pageNumber: Int = 1,
    val totalPages: Int = 1,
    val zoom: Float = 1f,
    val mode: MarkupMode = MarkupMode.IDLE,
    val calibrationPoints: List<NormalizedPoint> = emptyList(),
    val tracePoints: List<NormalizedPoint> = emptyList(),
    val showTraceSaveDialog: Boolean = false,
    val selectedTraceId: String? = null,
    val traces: List<PolylineTraceDetail> = emptyList(),
    val latestRun: AnalysisRunEntity? = null,
    val findings: List<ProposedFindingEntity> = emptyList(),
    val showFindingsSheet: Boolean = false,
    val isBusy: Boolean = false
) {
    val activeCalibration: PlanCalibrationEntity?
        get() = fileDetail?.calibrationForPage(pageNumber)

    val liveTraceLengthMm: Double
        get() {
            val cal = activeCalibration ?: return 0.0
            if (tracePoints.size < 2) return 0.0
            return runCatching {
                TakeoffEngine.calculateCalibratedPolylineLength(
                    points = tracePoints,
                    coordinateSpaceWidth = cal.coordinateSpaceWidth,
                    coordinateSpaceHeight = cal.coordinateSpaceHeight,
                    mmPerCoordinateUnit = cal.mmPerCoordinateUnit
                ).mmLength
            }.getOrDefault(0.0)
        }
}

class PlanViewerViewModel(
    private val projectId: String,
    private val fileId: String,
    openFindingsInitially: Boolean,
    private val repository: TakeoffRepository
) : ViewModel() {

    private val pageNumber = MutableStateFlow(1)
    private val totalPages = MutableStateFlow(1)
    private val zoom = MutableStateFlow(1f)
    private val mode = MutableStateFlow(MarkupMode.IDLE)
    private val calibrationPoints = MutableStateFlow<List<NormalizedPoint>>(emptyList())
    private val tracePoints = MutableStateFlow<List<NormalizedPoint>>(emptyList())
    private val showTraceSaveDialog = MutableStateFlow(false)
    private val selectedTraceId = MutableStateFlow<String?>(null)
    private val showFindingsSheet = MutableStateFlow(openFindingsInitially)
    private val isBusy = MutableStateFlow(false)

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val fileDetailFlow = repository.observeProjectDetail(projectId).map { detail ->
        detail?.files?.firstOrNull { it.file.id == fileId }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val tracesFlow = pageNumber.flatMapLatest { page ->
        repository.observeTraces(fileId, page)
    }

    private val latestRunFlow = repository.observeLatestRunForFile(fileId)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val findingsFlow = latestRunFlow.flatMapLatest { run ->
        if (run == null) flowOf(emptyList()) else repository.observeFindings(run.id)
    }

    private val markupStateFlow = combine(
        pageNumber,
        totalPages,
        zoom,
        mode,
        combine(calibrationPoints, tracePoints, showTraceSaveDialog, selectedTraceId) { cPts, tPts, dlg, selId ->
            MarkupSubState(cPts, tPts, dlg, selId)
        }
    ) { page, total, z, m, sub ->
        Triple(Triple(page, total, z), m, sub)
    }

    val uiState: StateFlow<PlanViewerUiState> = combine(
        fileDetailFlow,
        markupStateFlow,
        tracesFlow,
        combine(latestRunFlow, findingsFlow, showFindingsSheet, isBusy) { run, finds, sheet, busy ->
            FindingsSubState(run, finds, sheet, busy)
        }
    ) { fileDetail, markup, traces, findSub ->
        val (pageInfo, m, sub) = markup
        val (page, total, z) = pageInfo
        val resolvedTotal = maxOf(total, fileDetail?.file?.pageCount ?: 1)
        PlanViewerUiState(
            fileDetail = fileDetail,
            pageNumber = page,
            totalPages = resolvedTotal,
            zoom = z,
            mode = m,
            calibrationPoints = sub.calibrationPoints,
            tracePoints = sub.tracePoints,
            showTraceSaveDialog = sub.showTraceSaveDialog,
            selectedTraceId = sub.selectedTraceId,
            traces = traces,
            latestRun = findSub.run,
            findings = findSub.findings,
            showFindingsSheet = findSub.showSheet,
            isBusy = findSub.isBusy
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = PlanViewerUiState(showFindingsSheet = openFindingsInitially)
    )

    fun setLoadedTotalPages(count: Int) {
        totalPages.value = count.coerceAtLeast(1)
    }

    fun setPage(next: Int) {
        val clamped = next.coerceIn(1, totalPages.value.coerceAtLeast(1))
        if (clamped != pageNumber.value) {
            pageNumber.value = clamped
            resetInteractionState()
        }
    }

    fun adjustZoom(delta: Float) {
        zoom.value = (zoom.value + delta).coerceIn(0.75f, 3.0f)
    }

    fun setZoom(next: Float) {
        zoom.value = next.coerceIn(0.75f, 3.0f)
    }

    fun resetInteractionState() {
        mode.value = MarkupMode.IDLE
        calibrationPoints.value = emptyList()
        tracePoints.value = emptyList()
        showTraceSaveDialog.value = false
        selectedTraceId.value = null
    }

    fun startCalibration() {
        mode.value = MarkupMode.CALIBRATE
        calibrationPoints.value = emptyList()
        tracePoints.value = emptyList()
        showTraceSaveDialog.value = false
        selectedTraceId.value = null
    }

    fun startTrace() {
        if (uiState.value.activeCalibration == null) {
            _messages.tryEmit("Calibrate scale on this page before tracing a pipe run.")
            return
        }
        mode.value = MarkupMode.TRACE
        tracePoints.value = emptyList()
        calibrationPoints.value = emptyList()
        showTraceSaveDialog.value = false
        selectedTraceId.value = null
    }

    fun onCanvasTap(normalized: NormalizedPoint, surfaceWidth: Float, surfaceHeight: Float) {
        when (mode.value) {
            MarkupMode.CALIBRATE -> {
                val current = calibrationPoints.value
                if (current.size < 2) {
                    calibrationPoints.value = current + normalized
                }
            }
            MarkupMode.TRACE -> {
                val current = tracePoints.value
                if (current.isNotEmpty()) {
                    val last = current.last()
                    val distPx = hypot(
                        (normalized.x - last.x) * surfaceWidth,
                        (normalized.y - last.y) * surfaceHeight
                    )
                    if (distPx < 8f) return
                }
                tracePoints.value = current + normalized
            }
            MarkupMode.IDLE -> {
                selectedTraceId.value = null
            }
        }
    }

    fun undoLastPoint() {
        when (mode.value) {
            MarkupMode.CALIBRATE -> {
                calibrationPoints.value = calibrationPoints.value.dropLast(1)
            }
            MarkupMode.TRACE -> {
                tracePoints.value = tracePoints.value.dropLast(1)
            }
            MarkupMode.IDLE -> Unit
        }
    }

    fun saveCalibration(
        distanceText: String,
        isMetres: Boolean,
        spaceWidth: Double,
        spaceHeight: Double
    ) {
        val pts = calibrationPoints.value
        val raw = distanceText.toDoubleOrNull()
        val knownMm = if (raw != null) raw * (if (isMetres) 1000.0 else 1.0) else Double.NaN
        if (pts.size != 2 || !knownMm.isFinite() || knownMm <= 0.0 || spaceWidth <= 0.0 || spaceHeight <= 0.0) {
            _messages.tryEmit("Mark two distinct points and enter a positive known distance.")
            return
        }
        viewModelScope.launch {
            isBusy.value = true
            val result = repository.upsertCalibration(
                fileId = fileId,
                pageNumber = pageNumber.value,
                p1X = pts[0].x * spaceWidth,
                p1Y = pts[0].y * spaceHeight,
                p2X = pts[1].x * spaceWidth,
                p2Y = pts[1].y * spaceHeight,
                spaceWidth = spaceWidth,
                spaceHeight = spaceHeight,
                knownDistanceMm = knownMm
            )
            isBusy.value = false
            result.onSuccess {
                mode.value = MarkupMode.IDLE
                calibrationPoints.value = emptyList()
                _messages.tryEmit("Manual plan scale saved.")
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not save calibration.")
            }
        }
    }

    fun resetCalibration() {
        viewModelScope.launch {
            repository.resetCalibration(fileId, pageNumber.value)
            _messages.tryEmit("Page calibration reset.")
        }
    }

    fun openTraceSaveDialog() {
        if (tracePoints.value.size < 2) {
            _messages.tryEmit("Tap at least two points along the pipe run.")
            return
        }
        showTraceSaveDialog.value = true
    }

    fun dismissTraceSaveDialog() {
        showTraceSaveDialog.value = false
    }

    fun saveTrace(service: PlumbingService, pipeSize: String, label: String, notes: String) {
        val pts = tracePoints.value
        if (pts.size < 2) return
        viewModelScope.launch {
            isBusy.value = true
            val result = repository.savePolylineTrace(
                projectId = projectId,
                fileId = fileId,
                pageNumber = pageNumber.value,
                points = pts,
                service = service,
                pipeSize = pipeSize,
                label = label,
                notes = notes
            )
            isBusy.value = false
            result.onSuccess {
                showTraceSaveDialog.value = false
                mode.value = MarkupMode.IDLE
                tracePoints.value = emptyList()
                _messages.tryEmit("Trace saved & linked to project measurements.")
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Failed to save trace.")
            }
        }
    }

    fun selectTrace(traceId: String?) {
        selectedTraceId.value = traceId
    }

    fun deleteTrace(traceId: String) {
        viewModelScope.launch {
            repository.deletePolylineTrace(traceId)
            if (selectedTraceId.value == traceId) selectedTraceId.value = null
            _messages.tryEmit("Trace and linked measurement deleted.")
        }
    }

    fun setFindingsSheetVisible(visible: Boolean) {
        showFindingsSheet.value = visible
    }

    fun updateFindingStatus(findingId: String, status: String) {
        viewModelScope.launch {
            repository.updateFinding(findingId = findingId, status = status)
                .onSuccess { _messages.tryEmit("Finding marked as $status") }
                .onFailure { _messages.tryEmit(it.message ?: "Failed to update finding") }
        }
    }

    fun updateFindingDetails(
        findingId: String,
        category: String,
        detectedItem: String,
        pipeSize: String?,
        measurementValue: Double?,
        measurementUnit: String?
    ) {
        viewModelScope.launch {
            repository.updateFinding(
                findingId = findingId,
                category = category,
                detectedItem = detectedItem,
                pipeSize = pipeSize,
                measurementValue = measurementValue,
                measurementUnit = measurementUnit
            ).onSuccess {
                _messages.tryEmit("Finding updated")
            }.onFailure {
                _messages.tryEmit(it.message ?: "Could not update finding")
            }
        }
    }

    fun applyConfirmedFindings() {
        val runId = uiState.value.latestRun?.id ?: return
        viewModelScope.launch {
            isBusy.value = true
            val result = repository.applyConfirmedFindings(projectId, runId)
            isBusy.value = false
            result.onSuccess { summary ->
                _messages.tryEmit("Applied ${summary.appliedCount} measurement(s) (${summary.skippedCount} skipped)")
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Failed to apply findings")
            }
        }
    }

    private data class MarkupSubState(
        val calibrationPoints: List<NormalizedPoint>,
        val tracePoints: List<NormalizedPoint>,
        val showTraceSaveDialog: Boolean,
        val selectedTraceId: String?
    )

    private data class FindingsSubState(
        val run: AnalysisRunEntity?,
        val findings: List<ProposedFindingEntity>,
        val showSheet: Boolean,
        val isBusy: Boolean
    )

    class Factory(
        private val projectId: String,
        private val fileId: String,
        private val openFindingsInitially: Boolean,
        private val repository: TakeoffRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            PlanViewerViewModel(projectId, fileId, openFindingsInitially, repository) as T
    }
}
