package com.tradietakeoff.ui.project

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tradietakeoff.data.MeasurementDraft
import com.tradietakeoff.data.ProjectDetail
import com.tradietakeoff.data.ProjectEntity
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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ProjectTab(val label: String) {
    BRIEF("Brief"),
    TAKEOFF("Takeoff"),
    FILES("Files")
}

data class ProjectDetailUiState(
    val detail: ProjectDetail? = null,
    val latestFindings: List<ProposedFindingEntity> = emptyList(),
    val isLoading: Boolean = true,
    val activeTab: ProjectTab = ProjectTab.BRIEF,
    val isBusy: Boolean = false
)

class ProjectDetailViewModel(
    private val projectId: String,
    private val repository: TakeoffRepository
) : ViewModel() {

    private val activeTab = MutableStateFlow(ProjectTab.BRIEF)
    private val isBusy = MutableStateFlow(false)
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val latestFindingsFlow = repository.observeProjectDetail(projectId).flatMapLatest { detail ->
        val latestRunId = detail?.analysisRuns?.firstOrNull()?.id
        if (latestRunId == null) flowOf(emptyList()) else repository.observeFindings(latestRunId)
    }

    val uiState: StateFlow<ProjectDetailUiState> = combine(
        repository.observeProjectDetail(projectId),
        latestFindingsFlow,
        activeTab,
        isBusy
    ) { detail, findings, tab, busy ->
        ProjectDetailUiState(
            detail = detail,
            latestFindings = findings,
            isLoading = false,
            activeTab = tab,
            isBusy = busy
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ProjectDetailUiState()
    )

    fun selectTab(tab: ProjectTab) {
        activeTab.value = tab
    }

    fun toggleStatus() {
        viewModelScope.launch {
            repository.toggleProjectStatus(projectId)
            _messages.tryEmit("Project status updated")
        }
    }

    fun deleteProject(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteProject(projectId)
            onDeleted()
        }
    }

    fun saveDetails(updated: ProjectEntity) {
        viewModelScope.launch {
            isBusy.value = true
            repository.updateProject(updated)
            isBusy.value = false
            _messages.tryEmit("Brief updated")
        }
    }

    fun saveMeasurements(drafts: List<MeasurementDraft>) {
        viewModelScope.launch {
            isBusy.value = true
            repository.replaceManualMeasurements(projectId, drafts)
            isBusy.value = false
            _messages.tryEmit("Measurements saved")
        }
    }

    fun generateTakeoff() {
        viewModelScope.launch {
            isBusy.value = true
            val result = repository.generateTakeoff(projectId)
            isBusy.value = false
            result.onSuccess {
                _messages.tryEmit("Takeoff generated")
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Failed to generate takeoff")
            }
        }
    }

    fun createStage(name: String, sortOrder: Int) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.createStage(projectId, name, sortOrder)
            _messages.tryEmit("Stage added")
        }
    }

    fun updateTakeoffItem(
        itemId: String,
        stageId: String?,
        wastePercentage: Double,
        orderQuantityOverride: Double?,
        unitRate: Double?,
        notes: String
    ) {
        viewModelScope.launch {
            isBusy.value = true
            val result = repository.updateTakeoffItem(
                projectId = projectId,
                itemId = itemId,
                stageId = stageId,
                wastePercentage = wastePercentage,
                orderQuantityOverride = orderQuantityOverride,
                unitRate = unitRate,
                notes = notes
            )
            isBusy.value = false
            result.onSuccess {
                _messages.tryEmit("Item updated")
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Failed to update item")
            }
        }
    }

    fun importFile(uri: Uri, category: String) {
        viewModelScope.launch {
            isBusy.value = true
            val result = repository.importLocalFile(projectId, uri, category)
            isBusy.value = false
            result.onSuccess {
                _messages.tryEmit("Plan uploaded: ${it.fileName}")
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not upload file")
            }
        }
    }

    fun deleteFile(fileId: String) {
        viewModelScope.launch {
            repository.deleteProjectFile(fileId)
            _messages.tryEmit("File removed")
        }
    }

    fun runAnalysis(fileId: String, customText: String? = null) {
        viewModelScope.launch {
            isBusy.value = true
            val result = repository.runRuleAnalysis(projectId, fileId, customText)
            isBusy.value = false
            result.onSuccess {
                _messages.tryEmit("Analysis completed")
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Analysis failed")
            }
        }
    }

    fun updateFindingStatus(findingId: String, status: String) {
        viewModelScope.launch {
            repository.updateFinding(findingId = findingId, status = status)
                .onSuccess { _messages.tryEmit("Finding marked as $status") }
                .onFailure { _messages.tryEmit(it.message ?: "Update failed") }
        }
    }

    fun applyConfirmedFindings(runId: String) {
        viewModelScope.launch {
            isBusy.value = true
            val result = repository.applyConfirmedFindings(projectId, runId)
            isBusy.value = false
            result.onSuccess { summary ->
                _messages.tryEmit(
                    "Applied ${summary.appliedCount} measurement(s) (${summary.skippedCount} skipped)"
                )
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not apply findings")
            }
        }
    }

    class Factory(
        private val projectId: String,
        private val repository: TakeoffRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ProjectDetailViewModel(projectId, repository) as T
    }
}
