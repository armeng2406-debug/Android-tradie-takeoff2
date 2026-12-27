package com.tradietakeoff.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.tradietakeoff.R
import com.tradietakeoff.core.Formatters
import com.tradietakeoff.core.ProjectStatus
import com.tradietakeoff.core.Trade
import com.tradietakeoff.data.ProjectEntity
import com.tradietakeoff.ui.components.DropdownField
import com.tradietakeoff.ui.components.EmptyStateCard
import com.tradietakeoff.ui.components.KpiCard
import com.tradietakeoff.ui.components.LogoMark
import com.tradietakeoff.ui.components.PillTone
import com.tradietakeoff.ui.components.SectionHeading
import com.tradietakeoff.ui.components.StatusPill
import com.tradietakeoff.ui.components.tradieTextFieldColors
import com.tradietakeoff.ui.theme.SplineSansMono
import com.tradietakeoff.ui.theme.TradieColors

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onOpenProject: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = TradieColors.Background,
        floatingActionButton = {
            Button(
                onClick = { viewModel.setCreateDialogVisible(true) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = TradieColors.Primary,
                    contentColor = TradieColors.PrimaryForeground
                ),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                modifier = Modifier
                    .navigationBarsPadding()
                    .testTag("button_new_project")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "NEW PROJECT",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    ) { innerPadding ->
        if (!state.isReady && state.summary.projects.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = TradieColors.Primary)
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Preparing your field desk...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TradieColors.MutedForeground
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = 104.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        DashboardHeader()
                    }

                    item {
                        FieldHeroBanner(
                            onNewProject = { viewModel.setCreateDialogVisible(true) }
                        )
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            KpiCard(
                                label = "Projects",
                                value = state.summary.totalProjects.toString(),
                                icon = Icons.Rounded.Analytics,
                                accentColor = TradieColors.Primary,
                                modifier = Modifier.weight(1f)
                            )
                            KpiCard(
                                label = "Active",
                                value = state.summary.activeProjects.toString(),
                                icon = Icons.Outlined.Description,
                                accentColor = TradieColors.AccentForeground,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    item {
                        KpiCard(
                            label = "Total Est. Material Cost (AUD)",
                            value = Formatters.currency(state.summary.totalEstimatedCost),
                            icon = Icons.Rounded.Calculate,
                            accentColor = TradieColors.Emerald,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    item {
                        OutlinedTextField(
                            value = state.searchQuery,
                            onValueChange = viewModel::onSearchChange,
                            placeholder = { Text("Search projects, clients, or sites") },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Search,
                                    contentDescription = "Search",
                                    tint = TradieColors.MutedForeground
                                )
                            },
                            trailingIcon = {
                                if (state.searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { viewModel.onSearchChange("") },
                                        modifier = Modifier.testTag("clear_search")
                                    ) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Clear search",
                                            tint = TradieColors.MutedForeground,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = tradieTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("project_search_input")
                        )
                    }

                    item {
                        Spacer(Modifier.height(4.dp))
                        SectionHeading(
                            eyebrow = "RECENT JOBS",
                            title = "Your projects",
                            actionLabel = "${state.filteredProjects.size} total",
                            onAction = null
                        )
                    }

                    if (state.filteredProjects.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = if (state.searchQuery.isNotBlank()) Icons.Rounded.Search else Icons.Outlined.FolderOpen,
                                title = if (state.searchQuery.isNotBlank()) "No matching jobs" else "No projects yet",
                                message = if (state.searchQuery.isNotBlank()) {
                                    "Try a different project name, client, or site address."
                                } else {
                                    "Create your first project to start measuring and running takeoffs."
                                },
                                action = if (state.searchQuery.isBlank()) {
                                    {
                                        Button(
                                            onClick = { viewModel.setCreateDialogVisible(true) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = TradieColors.Primary,
                                                contentColor = TradieColors.PrimaryForeground
                                            )
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Start First Project")
                                        }
                                    }
                                } else null
                            )
                        }
                    } else {
                        items(state.filteredProjects, key = { it.id }) { project ->
                            ProjectCard(
                                project = project,
                                onClick = { onOpenProject(project.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (state.showCreateDialog) {
        CreateProjectDialog(
            onDismiss = { viewModel.setCreateDialogVisible(false) },
            onCreate = { name, client, address, trade, type, desc, notes, status ->
                viewModel.createProject(
                    name = name,
                    clientName = client,
                    siteAddress = address,
                    tradeCode = trade,
                    projectType = type,
                    description = desc,
                    notes = notes,
                    status = status,
                    onCreated = onOpenProject
                )
            }
        )
    }
}

@Composable
private fun DashboardHeader() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        LogoMark()
        StatusPill(label = "LOCAL DESK", tone = PillTone.TEAL)
    }
}

@Composable
private fun FieldHeroBanner(onNewProject: () -> Unit) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_field_hero)
    } else null

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = TradieColors.Card,
        border = BorderStroke(1.dp, TradieColors.Border),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onNewProject)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 7.8f)
        ) {
            AsyncImage(
                model = R.drawable.img_field_hero,
                contentDescription = "Drafting plans, brass scale ruler, and copper fitting on workbench",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colorStops = arrayOf(
                                0.0f to TradieColors.Background.copy(alpha = 0.94f),
                                0.58f to TradieColors.Background.copy(alpha = 0.78f),
                                1.0f to Color.Transparent
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(horizontal = 18.dp, vertical = 14.dp)
                    .fillMaxWidth(0.72f)
            ) {
                Text(
                    text = "FIELD DASHBOARD",
                    style = MaterialTheme.typography.labelSmall,
                    color = TradieColors.Primary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Measure plans.\nLock quantities.",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TradieColors.Foreground
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Deterministic takeoff & plumbing trace desk.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TradieColors.MutedForeground,
                    maxLines = 2
                )
            }
        }
    }
}

@Composable
private fun ProjectCard(
    project: ProjectEntity,
    onClick: () -> Unit
) {
    val statusTone = when (project.status) {
        "active" -> PillTone.GOLD
        "archived" -> PillTone.NEUTRAL
        else -> PillTone.AMBER
    }
    val trade = Trade.fromCode(project.tradeCode)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("project_card_${project.id}")
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = TradieColors.Card,
        border = BorderStroke(1.dp, TradieColors.Border)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(label = project.status, tone = statusTone)
                Text(
                    text = Formatters.date(project.updatedAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = TradieColors.MutedForeground
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = project.name,
                style = MaterialTheme.typography.titleLarge,
                color = TradieColors.Foreground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (project.clientName.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = project.clientName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TradieColors.MutedForeground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocationOn,
                    contentDescription = null,
                    tint = TradieColors.Primary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = project.siteAddress.ifBlank { "Site address not set" },
                    style = MaterialTheme.typography.bodySmall,
                    color = TradieColors.MutedForeground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = TradieColors.Border)
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = trade.displayName.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = TradieColors.Primary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = Formatters.currency(project.estimatedMaterialCost),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = SplineSansMono,
                        fontWeight = FontWeight.Bold
                    ),
                    color = TradieColors.Foreground
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "Open project",
                    tint = TradieColors.MutedForeground,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun CreateProjectDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String, String, String, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var clientName by remember { mutableStateOf("") }
    var siteAddress by remember { mutableStateOf("") }
    var trade by remember { mutableStateOf(Trade.PLUMBING) }
    var projectType by remember { mutableStateOf("Residential") }
    var status by remember { mutableStateOf(ProjectStatus.DRAFT) }
    var description by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var nameError by remember { mutableStateOf(false) }

    val projectTypes = listOf("Residential", "Commercial", "Industrial", "Civil")

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            shape = RoundedCornerShape(18.dp),
            color = TradieColors.Card,
            border = BorderStroke(1.dp, TradieColors.Border)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Start New Project",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TradieColors.Foreground
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Close dialog",
                            tint = TradieColors.MutedForeground
                        )
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (nameError && it.isNotBlank()) nameError = false
                    },
                    label = { Text("Project Name *") },
                    placeholder = { Text("e.g. 124 Smith St Renovation") },
                    isError = nameError,
                    supportingText = if (nameError) {
                        { Text("Project name is required") }
                    } else null,
                    singleLine = true,
                    colors = tradieTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_project_name")
                )

                OutlinedTextField(
                    value = clientName,
                    onValueChange = { clientName = it },
                    label = { Text("Client Name") },
                    placeholder = { Text("e.g. BuildCorp Pty Ltd") },
                    singleLine = true,
                    colors = tradieTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = siteAddress,
                    onValueChange = { siteAddress = it },
                    label = { Text("Site Address") },
                    placeholder = { Text("e.g. 124 Smith St, Sydney") },
                    singleLine = true,
                    colors = tradieTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DropdownField(
                        label = "Trade *",
                        selected = trade,
                        options = Trade.entries,
                        optionLabel = { it.displayName },
                        onSelect = { trade = it },
                        modifier = Modifier.weight(1f)
                    )
                    DropdownField(
                        label = "Type *",
                        selected = projectType,
                        options = projectTypes,
                        optionLabel = { it },
                        onSelect = { projectType = it },
                        modifier = Modifier.weight(1f)
                    )
                }

                DropdownField(
                    label = "Status *",
                    selected = status,
                    options = ProjectStatus.entries,
                    optionLabel = { it.displayName },
                    onSelect = { status = it }
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    minLines = 2,
                    colors = tradieTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    minLines = 2,
                    colors = tradieTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = TradieColors.MutedForeground)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (name.isBlank()) {
                                nameError = true
                                return@Button
                            }
                            onCreate(
                                name,
                                clientName,
                                siteAddress,
                                trade.code,
                                projectType,
                                description,
                                notes,
                                status.code
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TradieColors.Primary,
                            contentColor = TradieColors.PrimaryForeground
                        ),
                        modifier = Modifier.testTag("button_submit_project")
                    ) {
                        Text("Create Project", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
