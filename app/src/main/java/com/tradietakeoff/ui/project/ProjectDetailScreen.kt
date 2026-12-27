package com.tradietakeoff.ui.project

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tradietakeoff.core.Formatters
import com.tradietakeoff.core.Trade
import com.tradietakeoff.ui.components.MonoBadge
import com.tradietakeoff.ui.components.PillTone
import com.tradietakeoff.ui.components.StatusPill
import com.tradietakeoff.ui.theme.TradieColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectDetailScreen(
    viewModel: ProjectDetailViewModel,
    onBack: () -> Unit,
    onOpenPlan: (fileId: String, openFindings: Boolean) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    Scaffold(
        containerColor = TradieColors.Background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = TradieColors.Card,
                    titleContentColor = TradieColors.Foreground
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("button_back_dashboard")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to dashboard",
                            tint = TradieColors.Foreground
                        )
                    }
                },
                title = {
                    val code = state.detail?.project?.id?.let { Formatters.projectCode(it) } ?: "PROJECT"
                    MonoBadge(text = code, tint = TradieColors.Primary)
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.toggleStatus() },
                        modifier = Modifier.testTag("button_toggle_status")
                    ) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = "Toggle project status",
                            tint = TradieColors.Foreground
                        )
                    }
                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.testTag("button_delete_project")
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete project",
                            tint = TradieColors.Destructive
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        val detail = state.detail
        when {
            state.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = TradieColors.Primary)
                }
            }
            detail == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "Project not found",
                            style = MaterialTheme.typography.titleLarge,
                            color = TradieColors.Foreground
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(onClick = onBack) {
                            Text("Return to Dashboard")
                        }
                    }
                }
            }
            else -> {
                val project = detail.project
                val statusTone = when (project.status) {
                    "active" -> PillTone.GOLD
                    "archived" -> PillTone.NEUTRAL
                    else -> PillTone.AMBER
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp)
                    ) {
                        // Compact project hero header
                        Surface(
                            color = TradieColors.Card,
                            border = BorderStroke(1.dp, TradieColors.Border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = project.name,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = TradieColors.Foreground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatusPill(label = project.status, tone = statusTone)
                                }
                                Text(
                                    text = buildString {
                                        if (project.clientName.isNotBlank()) append("${project.clientName} · ")
                                        if (project.siteAddress.isNotBlank()) append("${project.siteAddress} · ")
                                        append(Trade.fromCode(project.tradeCode).displayName)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TradieColors.MutedForeground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                // Segmented industrial 3-tab strip
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = TradieColors.Background,
                                    border = BorderStroke(1.dp, TradieColors.Border),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        ProjectTabButton(
                                            label = "BRIEF",
                                            icon = Icons.Outlined.Description,
                                            selected = state.activeTab == ProjectTab.BRIEF,
                                            onClick = { viewModel.selectTab(ProjectTab.BRIEF) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("tab_brief")
                                        )
                                        ProjectTabButton(
                                            label = "TAKEOFF",
                                            icon = Icons.Outlined.Calculate,
                                            selected = state.activeTab == ProjectTab.TAKEOFF,
                                            onClick = { viewModel.selectTab(ProjectTab.TAKEOFF) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("tab_takeoff")
                                        )
                                        ProjectTabButton(
                                            label = "FILES",
                                            icon = Icons.Outlined.FolderOpen,
                                            selected = state.activeTab == ProjectTab.FILES,
                                            onClick = { viewModel.selectTab(ProjectTab.FILES) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("tab_files")
                                        )
                                    }
                                }
                            }
                        }

                        // Active tab body
                        Box(modifier = Modifier.weight(1f)) {
                            when (state.activeTab) {
                                ProjectTab.BRIEF -> ProjectBriefTab(
                                    detail = detail,
                                    isBusy = state.isBusy,
                                    onSaveDetails = viewModel::saveDetails,
                                    onSaveMeasurements = viewModel::saveMeasurements
                                )
                                ProjectTab.TAKEOFF -> ProjectTakeoffTab(
                                    detail = detail,
                                    isBusy = state.isBusy,
                                    onGenerateTakeoff = viewModel::generateTakeoff,
                                    onCreateStage = viewModel::createStage,
                                    onUpdateItem = viewModel::updateTakeoffItem
                                )
                                ProjectTab.FILES -> ProjectFilesTab(
                                    detail = detail,
                                    latestFindings = state.latestFindings,
                                    isBusy = state.isBusy,
                                    onImportFile = viewModel::importFile,
                                    onDeleteFile = viewModel::deleteFile,
                                    onOpenPlan = onOpenPlan,
                                    onRunAnalysis = viewModel::runAnalysis,
                                    onUpdateFindingStatus = viewModel::updateFindingStatus,
                                    onApplyConfirmed = viewModel::applyConfirmedFindings
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = TradieColors.Card,
            title = { Text("Delete project?", color = TradieColors.Foreground) },
            text = {
                Text(
                    "This removes all measurements, takeoffs, plans, calibrations, and traces for this project.",
                    color = TradieColors.MutedForeground
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteProject(onBack)
                    }
                ) {
                    Text("Delete", color = TradieColors.Destructive, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel", color = TradieColors.MutedForeground)
                }
            }
        )
    }
}

@Composable
private fun ProjectTabButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (selected) TradieColors.Primary else TradieColors.Background
    val fg = if (selected) TradieColors.PrimaryForeground else TradieColors.MutedForeground

    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
