package com.tradietakeoff.ui.project

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.tradietakeoff.core.Formatters
import com.tradietakeoff.core.MeasurementRole
import com.tradietakeoff.core.ProjectStatus
import com.tradietakeoff.core.QuantityUnit
import com.tradietakeoff.core.Trade
import com.tradietakeoff.data.MeasurementDraft
import com.tradietakeoff.data.ProjectDetail
import com.tradietakeoff.data.ProjectEntity
import com.tradietakeoff.ui.components.DropdownField
import com.tradietakeoff.ui.components.PillTone
import com.tradietakeoff.ui.components.StatusPill
import com.tradietakeoff.ui.components.tradieTextFieldColors
import com.tradietakeoff.ui.theme.SplineSansMono
import com.tradietakeoff.ui.theme.TradieColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProjectBriefTab(
    detail: ProjectDetail,
    isBusy: Boolean,
    onSaveDetails: (ProjectEntity) -> Unit,
    onSaveMeasurements: (List<MeasurementDraft>) -> Unit
) {
    val project = detail.project
    var name by remember(project.id, project.updatedAt) { mutableStateOf(project.name) }
    var clientName by remember(project.id, project.updatedAt) { mutableStateOf(project.clientName) }
    var siteAddress by remember(project.id, project.updatedAt) { mutableStateOf(project.siteAddress) }
    var trade by remember(project.id, project.updatedAt) { mutableStateOf(Trade.fromCode(project.tradeCode)) }
    var projectType by remember(project.id, project.updatedAt) { mutableStateOf(project.projectType) }
    var status by remember(project.id, project.updatedAt) { mutableStateOf(ProjectStatus.fromCode(project.status)) }
    var description by remember(project.id, project.updatedAt) { mutableStateOf(project.description) }
    var scope by remember(project.id, project.updatedAt) { mutableStateOf(project.scope) }
    var specs by remember(project.id, project.updatedAt) { mutableStateOf(project.specifications) }
    var notes by remember(project.id, project.updatedAt) { mutableStateOf(project.notes) }
    var wasteText by remember(project.id, project.updatedAt) {
        mutableStateOf(Formatters.number(project.wastePercentage))
    }

    val measurementKey = remember(detail.measurements) {
        detail.measurements.joinToString("|") { "${it.id}:${it.label}:${it.originalValue}:${it.originalUnit}" }
    }
    val drafts = remember(measurementKey) {
        mutableStateListOf<EditableMeasurement>().apply {
            detail.measurements.forEach { m ->
                add(
                    EditableMeasurement(
                        id = m.id,
                        label = m.label,
                        role = MeasurementRole.fromCode(m.role),
                        valueText = Formatters.number(m.originalValue, 4),
                        unit = QuantityUnit.fromCode(m.originalUnit) ?: QuantityUnit.M,
                        isSourced = m.sourceFindingId != null || m.sourceTraceId != null,
                        sourceNote = m.sourceNote
                    )
                )
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = TradieColors.Card,
                border = BorderStroke(1.dp, TradieColors.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Project Details", style = MaterialTheme.typography.titleMedium, color = TradieColors.Foreground)
                            Text("Scope, specs, and default waste.", style = MaterialTheme.typography.bodySmall, color = TradieColors.MutedForeground)
                        }
                        Button(
                            onClick = {
                                if (name.isBlank()) return@Button
                                onSaveDetails(
                                    project.copy(
                                        name = name.trim(),
                                        clientName = clientName.trim(),
                                        siteAddress = siteAddress.trim(),
                                        tradeCode = trade.code,
                                        projectType = projectType.trim().ifEmpty { "Residential" },
                                        status = status.code,
                                        description = description.trim(),
                                        scope = scope.trim(),
                                        specifications = specs.trim(),
                                        notes = notes.trim(),
                                        wastePercentage = (wasteText.toDoubleOrNull() ?: project.wastePercentage).coerceIn(0.0, 100.0)
                                    )
                                )
                            },
                            enabled = !isBusy && name.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TradieColors.Primary,
                                contentColor = TradieColors.PrimaryForeground
                            ),
                            modifier = Modifier.testTag("button_save_details")
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save")
                        }
                    }

                    OutlinedTextField(
                        value = name, onValueChange = { name = it },
                        label = { Text("Project Name *") }, singleLine = true,
                        colors = tradieTextFieldColors(), modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = clientName, onValueChange = { clientName = it },
                        label = { Text("Client Name") }, singleLine = true,
                        colors = tradieTextFieldColors(), modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = siteAddress, onValueChange = { siteAddress = it },
                        label = { Text("Site Address") }, singleLine = true,
                        colors = tradieTextFieldColors(), modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        DropdownField(
                            label = "Trade",
                            selected = trade,
                            options = Trade.entries,
                            optionLabel = { it.displayName },
                            onSelect = { trade = it },
                            modifier = Modifier.weight(1f)
                        )
                        DropdownField(
                            label = "Status",
                            selected = status,
                            options = ProjectStatus.entries,
                            optionLabel = { it.displayName },
                            onSelect = { status = it },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = projectType, onValueChange = { projectType = it },
                            label = { Text("Project Type") }, singleLine = true,
                            colors = tradieTextFieldColors(), modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = wasteText, onValueChange = { wasteText = it },
                            label = { Text("Default Waste (%)") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = SplineSansMono),
                            colors = tradieTextFieldColors(), modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = description, onValueChange = { description = it },
                        label = { Text("Description") }, minLines = 2,
                        colors = tradieTextFieldColors(), modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = scope, onValueChange = { scope = it },
                        label = { Text("Scope of Works") }, minLines = 2,
                        colors = tradieTextFieldColors(), modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = specs, onValueChange = { specs = it },
                        label = { Text("Specifications") }, minLines = 2,
                        colors = tradieTextFieldColors(), modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = notes, onValueChange = { notes = it },
                        label = { Text("Internal Notes") }, minLines = 2,
                        colors = tradieTextFieldColors(), modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Measurements editor
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = TradieColors.Card,
                border = BorderStroke(1.dp, TradieColors.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Measurements", style = MaterialTheme.typography.titleMedium, color = TradieColors.Foreground)
                            Text("Raw inputs normalized automatically for takeoff.", style = MaterialTheme.typography.bodySmall, color = TradieColors.MutedForeground)
                        }
                        Button(
                            onClick = {
                                onSaveMeasurements(
                                    drafts.mapNotNull { row ->
                                        val v = row.valueText.toDoubleOrNull() ?: return@mapNotNull null
                                        MeasurementDraft(
                                            id = row.id,
                                            label = row.label,
                                            role = row.role.code,
                                            value = v,
                                            unit = row.unit.code,
                                            isSourced = row.isSourced
                                        )
                                    }
                                )
                            },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TradieColors.Primary,
                                contentColor = TradieColors.PrimaryForeground
                            ),
                            modifier = Modifier.testTag("button_save_measurements")
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save")
                        }
                    }

                    if (drafts.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = TradieColors.Background,
                            border = BorderStroke(1.dp, TradieColors.Border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No measurements added yet. Add keys manually or use Add Standard Keys below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TradieColors.MutedForeground,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        drafts.forEachIndexed { index, row ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = TradieColors.Secondary,
                                border = BorderStroke(1.dp, TradieColors.Border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = row.label,
                                            onValueChange = { drafts[index] = row.copy(label = it) },
                                            enabled = !row.isSourced,
                                            label = { Text("Label") },
                                            singleLine = true,
                                            colors = tradieTextFieldColors(),
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (row.isSourced) {
                                            StatusPill(label = "LINKED", tone = PillTone.TEAL)
                                            Icon(
                                                Icons.Rounded.Lock,
                                                contentDescription = "Sourced measurement lineage is immutable",
                                                tint = TradieColors.AccentForeground,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        } else {
                                            IconButton(
                                                onClick = { drafts.removeAt(index) },
                                                modifier = Modifier.testTag("button_remove_measurement_$index")
                                            ) {
                                                Icon(
                                                    Icons.Rounded.DeleteOutline,
                                                    contentDescription = "Remove measurement",
                                                    tint = TradieColors.Destructive,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (!row.sourceNote.isNullOrBlank()) {
                                        Text(
                                            text = "Source: ${row.sourceNote}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TradieColors.AccentForeground
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = row.valueText,
                                            onValueChange = { drafts[index] = row.copy(valueText = it) },
                                            enabled = !row.isSourced,
                                            label = { Text("Value") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = SplineSansMono),
                                            colors = tradieTextFieldColors(),
                                            modifier = Modifier.weight(1f)
                                        )
                                        DropdownField(
                                            label = "Unit",
                                            selected = row.unit,
                                            options = QuantityUnit.entries,
                                            optionLabel = { it.code },
                                            onSelect = { if (!row.isSourced) drafts[index] = row.copy(unit = it) },
                                            modifier = Modifier.weight(0.85f)
                                        )
                                        DropdownField(
                                            label = "Role",
                                            selected = row.role,
                                            options = MeasurementRole.entries,
                                            optionLabel = { it.displayName },
                                            onSelect = { if (!row.isSourced) drafts[index] = row.copy(role = it) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                drafts.add(
                                    EditableMeasurement(
                                        label = "slab.length",
                                        role = MeasurementRole.LENGTH,
                                        valueText = "0",
                                        unit = QuantityUnit.M
                                    )
                                )
                            },
                            border = BorderStroke(1.dp, TradieColors.InputBorder),
                            modifier = Modifier.testTag("button_add_measurement")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Measurement", color = TradieColors.Foreground)
                        }
                        OutlinedButton(
                            onClick = {
                                drafts.addAll(
                                    listOf(
                                        EditableMeasurement(label = "slab.length", role = MeasurementRole.LENGTH, valueText = "12", unit = QuantityUnit.M),
                                        EditableMeasurement(label = "slab.width", role = MeasurementRole.WIDTH, valueText = "8", unit = QuantityUnit.M),
                                        EditableMeasurement(label = "slab.depth", role = MeasurementRole.DEPTH, valueText = "100", unit = QuantityUnit.MM),
                                        EditableMeasurement(label = "pipe.run", role = MeasurementRole.LENGTH, valueText = "25", unit = QuantityUnit.M),
                                        EditableMeasurement(label = "pipe.stock_length", role = MeasurementRole.LENGTH, valueText = "6", unit = QuantityUnit.M)
                                    )
                                )
                            },
                            border = BorderStroke(1.dp, TradieColors.Primary),
                            modifier = Modifier.testTag("button_add_standard_keys")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = TradieColors.Primary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Standard Keys", color = TradieColors.Primary)
                        }
                    }

                    if (detail.measurements.isNotEmpty()) {
                        HorizontalDivider(color = TradieColors.Border)
                        Text(
                            "NORMALIZED CURRENT STATE",
                            style = MaterialTheme.typography.labelSmall,
                            color = TradieColors.MutedForeground
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            detail.measurements.forEach { m ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = TradieColors.Background,
                                    border = BorderStroke(1.dp, TradieColors.Border)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Column {
                                            Text(m.label, style = MaterialTheme.typography.labelMedium, color = TradieColors.Foreground)
                                            Text(m.role, style = MaterialTheme.typography.bodySmall, color = TradieColors.MutedForeground)
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                Formatters.quantity(m.normalizedValue, m.normalizedUnit),
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontFamily = SplineSansMono,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = TradieColors.Primary
                                            )
                                            Text(
                                                Formatters.quantity(m.originalValue, m.originalUnit),
                                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = SplineSansMono),
                                                color = TradieColors.MutedForeground
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (detail.assumptions.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = TradieColors.Card,
                    border = BorderStroke(1.dp, TradieColors.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Assumptions", style = MaterialTheme.typography.titleMedium, color = TradieColors.Foreground)
                        detail.assumptions.forEach { a ->
                            Text(
                                text = "• ${a.category.replaceFirstChar { it.uppercase() }}: ${a.statement}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TradieColors.MutedForeground
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

private data class EditableMeasurement(
    val id: String? = null,
    val label: String,
    val role: MeasurementRole,
    val valueText: String,
    val unit: QuantityUnit,
    val isSourced: Boolean = false,
    val sourceNote: String? = null
)
