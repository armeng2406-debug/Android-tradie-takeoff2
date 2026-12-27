package com.tradietakeoff.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tradietakeoff.data.DashboardSummary
import com.tradietakeoff.data.ProjectEntity
import com.tradietakeoff.data.TakeoffRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DashboardUiState(
    val isReady: Boolean = false,
    val summary: DashboardSummary = DashboardSummary(),
    val searchQuery: String = "",
    val filteredProjects: List<ProjectEntity> = emptyList(),
    val showCreateDialog: Boolean = false
)

class DashboardViewModel(private val repository: TakeoffRepository) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val showCreateDialog = MutableStateFlow(false)
    private val seeded = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            seeded.value = true
        }
    }

    val uiState: StateFlow<DashboardUiState> = combine(
        repository.observeDashboard(),
        searchQuery,
        showCreateDialog,
        seeded
    ) { summary, query, showDialog, isReady ->
        val filtered = if (query.isBlank()) {
            summary.projects
        } else {
            val q = query.trim().lowercase()
            summary.projects.filter { project ->
                project.name.lowercase().contains(q) ||
                    project.clientName.lowercase().contains(q) ||
                    project.siteAddress.lowercase().contains(q) ||
                    project.tradeCode.lowercase().contains(q)
            }
        }
        DashboardUiState(
            isReady = isReady,
            summary = summary,
            searchQuery = query,
            filteredProjects = filtered,
            showCreateDialog = showDialog
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DashboardUiState()
    )

    fun onSearchChange(value: String) {
        searchQuery.value = value
    }

    fun setCreateDialogVisible(visible: Boolean) {
        showCreateDialog.value = visible
    }

    fun createProject(
        name: String,
        clientName: String,
        siteAddress: String,
        tradeCode: String,
        projectType: String,
        description: String,
        notes: String,
        status: String,
        onCreated: (String) -> Unit
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val id = repository.createProject(
                name = name,
                clientName = clientName,
                siteAddress = siteAddress,
                tradeCode = tradeCode,
                projectType = projectType,
                description = description,
                notes = notes,
                status = status
            )
            showCreateDialog.value = false
            onCreated(id)
        }
    }

    class Factory(private val repository: TakeoffRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            DashboardViewModel(repository) as T
    }
}
