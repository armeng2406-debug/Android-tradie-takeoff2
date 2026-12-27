package com.tradietakeoff.ui.project

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.tradietakeoff.core.Formatters
import com.tradietakeoff.data.ProjectDetail
import com.tradietakeoff.data.StageEntity
import com.tradietakeoff.data.TakeoffItemDetail
import com.tradietakeoff.ui.components.DropdownField
import com.tradietakeoff.ui.components.EmptyStateCard
import com.tradietakeoff.ui.components.MonoBadge
import com.tradietakeoff.ui.components.PillTone
import com.tradietakeoff.ui.components.StatusPill
import com.tradietakeoff.ui.components.tradieTextFieldColors
import com.tradietakeoff.ui.theme.SplineSansMono
import com.tradietakeoff.ui.theme.TradieColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProjectTakeoffTab(
    detail: ProjectDetail,
    isBusy: Boolean,
    onGenerateTakeoff: () -> Unit,
    onCreateStage: (name: String, sortOrder: Int) -> Unit,
    onUpdateItem: (String, String?, Double, Double?, Double?, String) -> Unit
) {
    var stageName by remember { mutableStateOf("") }
    var stageOrderText by remember(detail.stages.size) { mutableStateOf((detail.stages.size + 1).toString()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Deterministic Takeoff Engine CTA card
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = TradieColors.PrimaryWash,
                border = BorderStroke(1.dp, TradieColors.Primary.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Calculate,
                            contentDescription = null,
                            tint = TradieColors.Primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Deterministic Takeoff Engine",
                                style = MaterialTheme.typography.titleMedium,
                                color = TradieColors.Foreground
                            )
                            Text(
                                "Recalculates concrete volume & pipe stock lengths from your measurements, preserving rates and overrides.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TradieColors.MutedForeground
                            )
                        }
                    }
                    Button(
                        onClick = onGenerateTakeoff,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TradieColors.Primary,
                            contentColor = TradieColors.PrimaryForeground
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("button_generate_takeoff")
                    ) {
                        Text(
                            if (isBusy) "GENERATING..." else "GENERATE TAKEOFF",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }

        // Stages card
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
                    Text("Stages", style = MaterialTheme.typography.titleMedium, color = TradieColors.Foreground)
                    if (detail.stages.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            detail.stages.forEach { s ->
                                MonoBadge(
                                    text = "${s.sortOrder}. ${s.name}",
                                    tint = TradieColors.Foreground
                                )
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = stageName,
                            onValueChange = { stageName = it },
                            label = { Text("New Stage") },
                            placeholder = { Text("e.g. Ground Floor") },
                            singleLine = true,
                            colors = tradieTextFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = stageOrderText,
                            onValueChange = { stageOrderText = it },
                            label = { Text("#") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = tradieTextFieldColors(),
                            modifier = Modifier.width(64.dp)
                        )
                        Button(
                            onClick = {
                                if (stageName.isBlank()) return@Button
                                onCreateStage(stageName, stageOrderText.toIntOrNull() ?: (detail.stages.size + 1))
                                stageName = ""
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TradieColors.Secondary,
                                contentColor = TradieColors.Primary
                            ),
                            border = BorderStroke(1.dp, TradieColors.Border),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                            modifier = Modifier.height(52.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add stage", modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }

        // Line items header / empty state
        if (detail.takeoffItems.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.Inventory2,
                    title = "No Takeoff Items",
                    message = "Add slab and pipe measurements in the Brief tab, then tap Generate Takeoff."
                )
            }
        } else {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "LINE ITEMS (${detail.takeoffItems.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = TradieColors.MutedForeground
                    )
                    Text(
                        "Total: ${Formatters.currencyExact(detail.project.estimatedMaterialCost)}",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = SplineSansMono,
                            fontWeight = FontWeight.Bold
                        ),
                        color = TradieColors.Emerald
                    )
                }
            }

            items(detail.takeoffItems, key = { it.item.id }) { itemDetail ->
                TakeoffItemCard(
                    itemDetail = itemDetail,
                    stages = detail.stages,
                    isBusy = isBusy,
                    onSave = { stageId, waste, override, rate, notes ->
                        onUpdateItem(itemDetail.item.id, stageId, waste, override, rate, notes)
                    }
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TakeoffItemCard(
    itemDetail: TakeoffItemDetail,
    stages: List<StageEntity>,
    isBusy: Boolean,
    onSave: (String?, Double, Double?, Double?, String) -> Unit
) {
    val item = itemDetail.item
    var isEditing by remember { mutableStateOf(false) }
    var selectedStage by remember(item.stageId, stages) {
        mutableStateOf(stages.firstOrNull { it.id == item.stageId })
    }
    var wasteText by remember(item.wastePercentage) { mutableStateOf(Formatters.number(item.wastePercentage)) }
    var overrideText by remember(item.orderQuantityOverride) {
        mutableStateOf(item.orderQuantityOverride?.let { Formatters.number(it) } ?: "")
    }
    var rateText by remember(item.unitRate) {
        mutableStateOf(item.unitRate?.let { Formatters.number(it) } ?: "")
    }
    var notes by remember(item.notes) { mutableStateOf(item.notes) }

    val stageOptions = remember(stages) { listOf<StageEntity?>(null) + stages }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = TradieColors.Card,
        border = BorderStroke(1.dp, TradieColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            // Card Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(TradieColors.Secondary)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPill(label = item.category, tone = PillTone.GOLD)
                        if (itemDetail.stageName != null) {
                            StatusPill(label = itemDetail.stageName, tone = PillTone.NEUTRAL)
                        }
                    }
                    Text(
                        text = item.description,
                        style = MaterialTheme.typography.titleMedium,
                        color = TradieColors.Foreground
                    )
                }
                if (!isEditing) {
                    OutlinedButton(
                        onClick = { isEditing = true },
                        border = BorderStroke(1.dp, TradieColors.InputBorder),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("button_edit_item_${item.category}")
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(15.dp), tint = TradieColors.Foreground)
                        Spacer(Modifier.width(4.dp))
                        Text("Edit", color = TradieColors.Foreground)
                    }
                }
            }

            HorizontalDivider(color = TradieColors.Border)

            if (isEditing) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DropdownField(
                        label = "Stage",
                        selected = selectedStage,
                        options = stageOptions,
                        optionLabel = { it?.name ?: "No Stage" },
                        onSelect = { selectedStage = it }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = wasteText,
                            onValueChange = { wasteText = it },
                            label = { Text("Waste (%)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = SplineSansMono),
                            singleLine = true,
                            colors = tradieTextFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = rateText,
                            onValueChange = { rateText = it },
                            label = { Text("Unit Rate ($)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = SplineSansMono),
                            singleLine = true,
                            colors = tradieTextFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = overrideText,
                        onValueChange = { overrideText = it },
                        label = { Text("Order Override (${item.finalOrderUnit})") },
                        placeholder = { Text("Leave empty for auto") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = SplineSansMono),
                        singleLine = true,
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
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { isEditing = false }) {
                            Text("Cancel", color = TradieColors.MutedForeground)
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                onSave(
                                    selectedStage?.id,
                                    wasteText.toDoubleOrNull() ?: item.wastePercentage,
                                    overrideText.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull(),
                                    rateText.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull(),
                                    notes
                                )
                                isEditing = false
                            },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TradieColors.Primary,
                                contentColor = TradieColors.PrimaryForeground
                            )
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save Item")
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("CALCULATION FORMULA", style = MaterialTheme.typography.labelSmall, color = TradieColors.MutedForeground)
                    MonoBadge(text = item.formula, tint = TradieColors.Primary)

                    if (itemDetail.sourceMeasurements.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            itemDetail.sourceMeasurements.forEach { sm ->
                                MonoBadge(
                                    text = "${sm.label}: ${Formatters.quantity(sm.normalizedValue, sm.normalizedUnit)}",
                                    tint = TradieColors.MutedForeground
                                )
                            }
                        }
                    }

                    MetricRow("Base Quantity", Formatters.quantity(item.baseQuantity, item.baseUnit))
                    MetricRow(
                        "Waste (${Formatters.number(item.wastePercentage)}%)",
                        "+${Formatters.quantity(item.quantityAfterWaste - item.baseQuantity, item.baseUnit)}",
                        valueColor = TradieColors.Destructive
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(TradieColors.PrimaryWash)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("CALCULATED QTY", style = MaterialTheme.typography.labelMedium, color = TradieColors.Foreground)
                        Text(
                            Formatters.quantity(item.quantityAfterWaste, item.baseUnit),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = SplineSansMono,
                                fontWeight = FontWeight.Bold
                            ),
                            color = TradieColors.Primary
                        )
                    }

                    // Order & Cost summary panel
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = TradieColors.Background,
                        border = BorderStroke(1.dp, TradieColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("FINAL ORDER QTY", style = MaterialTheme.typography.labelSmall, color = TradieColors.MutedForeground)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (item.orderQuantityOverride != null) {
                                        Icon(
                                            Icons.Rounded.WarningAmber,
                                            contentDescription = "Manual override active",
                                            tint = TradieColors.Primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Text(
                                        Formatters.quantity(itemDetail.effectiveOrderQuantity, item.finalOrderUnit),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = SplineSansMono,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (item.orderQuantityOverride != null) TradieColors.Primary else TradieColors.Foreground
                                    )
                                }
                            }
                            MetricRow("Unit Rate", Formatters.currencyExact(item.unitRate))
                            HorizontalDivider(color = TradieColors.Border)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("LINE COST", style = MaterialTheme.typography.labelLarge, color = TradieColors.Foreground)
                                Text(
                                    Formatters.currencyExact(itemDetail.effectiveEstimatedCost),
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = SplineSansMono,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = TradieColors.Emerald
                                )
                            }
                        }
                    }

                    if (item.notes.isNotBlank()) {
                        Text(
                            text = item.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = TradieColors.MutedForeground
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = TradieColors.Foreground
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TradieColors.MutedForeground)
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = SplineSansMono,
                fontWeight = FontWeight.Bold
            ),
            color = valueColor
        )
    }
}
