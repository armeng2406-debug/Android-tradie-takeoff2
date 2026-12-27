package com.tradietakeoff.ui.planviewer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.tradietakeoff.core.Formatters
import com.tradietakeoff.core.PlumbingRuleAnalyzer
import com.tradietakeoff.data.ProposedFindingEntity
import com.tradietakeoff.ui.components.MonoBadge
import com.tradietakeoff.ui.components.PillTone
import com.tradietakeoff.ui.components.StatusPill
import com.tradietakeoff.ui.components.tradieTextFieldColors
import com.tradietakeoff.ui.theme.TradieColors
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FindingsReviewSheet(
    findings: List<ProposedFindingEntity>,
    activePage: Int,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onJumpToPage: (Int) -> Unit,
    onUpdateStatus: (String, String) -> Unit,
    onEditFinding: (String, String, String, String?, Double?, String?) -> Unit,
    onApplyConfirmed: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var filter by remember { mutableStateOf("all") }

    val filtered = remember(findings, filter) {
        if (filter == "all") findings else findings.filter { it.status == filter }
    }
    val confirmedCount = findings.count { it.status == "confirmed" }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = TradieColors.Background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "REVIEW FINDINGS",
                        style = MaterialTheme.typography.labelSmall,
                        color = TradieColors.Primary
                    )
                    Text(
                        "${findings.size} extracted candidates",
                        style = MaterialTheme.typography.titleLarge,
                        color = TradieColors.Foreground
                    )
                }
                if (confirmedCount > 0) {
                    Button(
                        onClick = onApplyConfirmed,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TradieColors.Primary,
                            contentColor = TradieColors.PrimaryForeground
                        )
                    ) {
                        Text("Apply ($confirmedCount)")
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("all", "proposed", "confirmed", "rejected").forEach { key ->
                    FilterChip(
                        selected = filter == key,
                        onClick = { filter = key },
                        label = {
                            Text(
                                key.replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = TradieColors.Primary,
                            selectedLabelColor = TradieColors.PrimaryForeground,
                            containerColor = TradieColors.Card,
                            labelColor = TradieColors.MutedForeground
                        )
                    )
                }
            }

            if (filtered.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = TradieColors.Card,
                    border = BorderStroke(1.dp, TradieColors.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "No findings match this filter.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TradieColors.MutedForeground,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { finding ->
                        SheetFindingCard(
                            finding = finding,
                            isActivePage = finding.pageNumber == activePage,
                            onJumpToPage = {
                                onJumpToPage(finding.pageNumber)
                                onDismiss()
                            },
                            onUpdateStatus = { status -> onUpdateStatus(finding.id, status) },
                            onSaveEdit = { cat, item, pipe, valNum, unit ->
                                onEditFinding(finding.id, cat, item, pipe, valNum, unit)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetFindingCard(
    finding: ProposedFindingEntity,
    isActivePage: Boolean,
    onJumpToPage: () -> Unit,
    onUpdateStatus: (String) -> Unit,
    onSaveEdit: (String, String, String?, Double?, String?) -> Unit
) {
    val isScale = PlumbingRuleAnalyzer.isOriginalScaleFinding(finding.category, finding.evidence)
    var editing by remember { mutableStateOf(false) }
    var category by remember(finding.category) { mutableStateOf(finding.category) }
    var detectedItem by remember(finding.detectedItem) { mutableStateOf(finding.detectedItem) }
    var pipeSize by remember(finding.pipeSize) { mutableStateOf(finding.pipeSize.orEmpty()) }
    var valueText by remember(finding.measurementValue) {
        mutableStateOf(finding.measurementValue?.let { Formatters.number(it) }.orEmpty())
    }
    var unitText by remember(finding.measurementUnit) { mutableStateOf(finding.measurementUnit.orEmpty()) }

    val tone = when (finding.status) {
        "confirmed" -> PillTone.TEAL
        "rejected" -> PillTone.RED
        else -> PillTone.AMBER
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TradieColors.Card,
        border = BorderStroke(1.dp, if (isActivePage) TradieColors.Primary else TradieColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(label = finding.status, tone = tone)
                    Text(
                        "Pg ${finding.pageNumber} · ${(finding.confidence * 100).roundToInt()}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = TradieColors.MutedForeground
                    )
                }
                if (!isActivePage) {
                    TextButton(onClick = onJumpToPage) {
                        Text("Go to page", color = TradieColors.Primary)
                    }
                }
            }

            if (editing) {
                OutlinedTextField(
                    value = category, onValueChange = { category = it },
                    enabled = !isScale, label = { Text("Category") }, singleLine = true,
                    colors = tradieTextFieldColors(), modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = detectedItem, onValueChange = { detectedItem = it },
                    label = { Text("Detected Item") }, singleLine = true,
                    colors = tradieTextFieldColors(), modifier = Modifier.fillMaxWidth()
                )
                if (!isScale) {
                    OutlinedTextField(
                        value = pipeSize, onValueChange = { pipeSize = it },
                        label = { Text("Pipe Size") }, singleLine = true,
                        colors = tradieTextFieldColors(), modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = valueText, onValueChange = { valueText = it },
                            label = { Text("Value") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            colors = tradieTextFieldColors(), modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = unitText, onValueChange = { unitText = it },
                            label = { Text("Unit") }, singleLine = true,
                            colors = tradieTextFieldColors(), modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = { editing = false }) { Text("Cancel") }
                    Spacer(Modifier.width(6.dp))
                    Button(
                        onClick = {
                            onSaveEdit(
                                category.trim().ifEmpty { finding.category },
                                detectedItem.trim().ifEmpty { finding.detectedItem },
                                pipeSize.trim().takeIf { it.isNotEmpty() },
                                valueText.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull(),
                                unitText.trim().takeIf { it.isNotEmpty() }
                            )
                            editing = false
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TradieColors.Primary,
                            contentColor = TradieColors.PrimaryForeground
                        )
                    ) {
                        Text("Save")
                    }
                }
            } else {
                Text(finding.category.uppercase(), style = MaterialTheme.typography.labelSmall, color = TradieColors.Primary)
                Text(finding.detectedItem, style = MaterialTheme.typography.titleSmall, color = TradieColors.Foreground)
                Text("\"${finding.evidence}\"", style = MaterialTheme.typography.bodySmall, color = TradieColors.MutedForeground)

                if (isScale) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = TradieColors.PrimaryWash,
                        border = BorderStroke(1.dp, TradieColors.Primary.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = TradieColors.Primary, modifier = Modifier.size(16.dp))
                            Text(
                                "Scale detected as reference only. Use manual calibration tool on the plan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TradieColors.Foreground
                            )
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (!finding.pipeSize.isNullOrBlank()) MonoBadge(finding.pipeSize, tint = TradieColors.Primary)
                        if (finding.measurementValue != null && !finding.measurementUnit.isNullOrBlank()) {
                            MonoBadge(
                                Formatters.quantity(finding.measurementValue, finding.measurementUnit),
                                tint = TradieColors.Emerald
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(onClick = { editing = true }) {
                        Icon(
                            Icons.Rounded.Edit,
                            contentDescription = "Edit finding",
                            tint = TradieColors.MutedForeground,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    if (finding.status != "rejected") {
                        OutlinedButton(
                            onClick = { onUpdateStatus("rejected") },
                            border = BorderStroke(1.dp, TradieColors.Destructive.copy(alpha = 0.6f))
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = null, tint = TradieColors.Destructive, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reject", color = TradieColors.Destructive, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (finding.status != "confirmed") {
                        Button(
                            onClick = { onUpdateStatus("confirmed") },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TradieColors.Accent,
                                contentColor = TradieColors.AccentForeground
                            )
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Confirm", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
