package com.tradietakeoff.ui.project

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tradietakeoff.core.Formatters
import com.tradietakeoff.core.PlumbingRuleAnalyzer
import com.tradietakeoff.data.ProjectDetail
import com.tradietakeoff.data.ProjectFileDetail
import com.tradietakeoff.data.ProposedFindingEntity
import com.tradietakeoff.ui.components.DropdownField
import com.tradietakeoff.ui.components.EmptyStateCard
import com.tradietakeoff.ui.components.MonoBadge
import com.tradietakeoff.ui.components.PillTone
import com.tradietakeoff.ui.components.SectionHeading
import com.tradietakeoff.ui.components.StatusPill
import com.tradietakeoff.ui.components.tradieTextFieldColors
import com.tradietakeoff.ui.theme.TradieColors
import kotlin.math.roundToInt

@Composable
fun ProjectFilesTab(
    detail: ProjectDetail,
    latestFindings: List<ProposedFindingEntity>,
    isBusy: Boolean,
    onImportFile: (Uri, String) -> Unit,
    onDeleteFile: (String) -> Unit,
    onOpenPlan: (fileId: String, openFindings: Boolean) -> Unit,
    onRunAnalysis: (fileId: String, customText: String?) -> Unit,
    onUpdateFindingStatus: (String, String) -> Unit,
    onApplyConfirmed: (String) -> Unit
) {
    var category by remember { mutableStateOf("Plans") }
    var textAnalyzeFileId by remember { mutableStateOf<String?>(null) }
    var customNotesText by remember { mutableStateOf("") }

    // Zero-permission Android Storage Access Framework document picker
    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onImportFile(uri, category)
        }
    }

    val latestRun = detail.analysisRuns.firstOrNull()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Upload card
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
                    Text("Upload Project File", style = MaterialTheme.typography.titleMedium, color = TradieColors.Foreground)
                    Text(
                        "Attach a PDF, JPEG, or PNG plan directly from your device. Stored securely inside local app storage.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TradieColors.MutedForeground
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DropdownField(
                            label = "Category",
                            selected = category,
                            options = listOf("Plans", "Specs", "Photos", "Other"),
                            optionLabel = { it },
                            onSelect = { category = it },
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                openDocumentLauncher.launch(
                                    arrayOf("application/pdf", "image/jpeg", "image/png")
                                )
                            },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TradieColors.Primary,
                                contentColor = TradieColors.PrimaryForeground
                            ),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("button_upload_plan")
                        ) {
                            Icon(Icons.Outlined.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Choose File")
                        }
                    }
                }
            }
        }

        item {
            SectionHeading(
                eyebrow = "SOURCE PLANS",
                title = "Attached files (${detail.files.size})"
            )
        }

        if (detail.files.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.Description,
                    title = "No plans attached",
                    message = "Upload a PDF or plan image to calibrate scale, trace pipe runs, and extract findings."
                )
            }
        } else {
            items(detail.files, key = { it.file.id }) { fileDetail ->
                ProjectFileCard(
                    fileDetail = fileDetail,
                    isBusy = isBusy,
                    onOpen = { onOpenPlan(fileDetail.file.id, false) },
                    onAnalyse = {
                        if (fileDetail.file.isBundledSample) {
                            onRunAnalysis(fileDetail.file.id, null)
                        } else {
                            customNotesText = ""
                            textAnalyzeFileId = fileDetail.file.id
                        }
                    },
                    onDelete = { onDeleteFile(fileDetail.file.id) }
                )
            }
        }

        // Latest Analysis Findings review preview
        item {
            Spacer(Modifier.height(4.dp))
            SectionHeading(
                eyebrow = "RULE ANALYSIS",
                title = "Extracted findings",
                actionLabel = if (latestRun != null && latestFindings.any { it.status == "confirmed" }) "Apply Confirmed" else null,
                onAction = if (latestRun != null) {
                    { onApplyConfirmed(latestRun.id) }
                } else null
            )
        }

        if (latestRun == null) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "No analysis run yet",
                    message = "Tap Analyse on a plan above to run deterministic plumbing callout & dimension extraction."
                )
            }
        } else {
            if (!latestRun.warning.isNullOrBlank()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = TradieColors.PrimaryWash,
                        border = BorderStroke(1.dp, TradieColors.Primary.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = TradieColors.Primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                latestRun.warning,
                                style = MaterialTheme.typography.bodySmall,
                                color = TradieColors.Foreground
                            )
                        }
                    }
                }
            }

            if (latestFindings.isEmpty()) {
                item {
                    Text(
                        "No candidate findings recorded for the latest run.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TradieColors.MutedForeground
                    )
                }
            } else {
                items(latestFindings, key = { it.id }) { finding ->
                    FindingPreviewCard(
                        finding = finding,
                        onUpdateStatus = { status -> onUpdateFindingStatus(finding.id, status) }
                    )
                }
                item {
                    Button(
                        onClick = { onOpenPlan(latestRun.projectFileId, true) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TradieColors.Secondary,
                            contentColor = TradieColors.Primary
                        ),
                        border = BorderStroke(1.dp, TradieColors.Primary.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.FactCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Inspect Overlays on Plan")
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (textAnalyzeFileId != null) {
        val targetId = textAnalyzeFileId!!
        AlertDialog(
            onDismissRequest = { textAnalyzeFileId = null },
            containerColor = TradieColors.Card,
            title = { Text("Run Local Plumbing Rules", color = TradieColors.Foreground) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Paste legend text, pipe labels, or dimensions from this plan (one per line) to extract DN sizes, scales, and measurements offline.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TradieColors.MutedForeground
                    )
                    OutlinedTextField(
                        value = customNotesText,
                        onValueChange = { customNotesText = it },
                        placeholder = { Text("e.g.\nSCALE 1:100\nDN100 SEWER 18.5 m\nDN50 WATER 12 m") },
                        minLines = 4,
                        colors = tradieTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRunAnalysis(targetId, customNotesText)
                        textAnalyzeFileId = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TradieColors.Primary,
                        contentColor = TradieColors.PrimaryForeground
                    )
                ) {
                    Text("Run Analysis")
                }
            },
            dismissButton = {
                TextButton(onClick = { textAnalyzeFileId = null }) {
                    Text("Cancel", color = TradieColors.MutedForeground)
                }
            }
        )
    }
}

@Composable
private fun ProjectFileCard(
    fileDetail: ProjectFileDetail,
    isBusy: Boolean,
    onOpen: () -> Unit,
    onAnalyse: () -> Unit,
    onDelete: () -> Unit
) {
    val file = fileDetail.file
    val isPdf = file.contentType == "application/pdf"
    val calCount = fileDetail.calibrations.size

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = TradieColors.Card,
        border = BorderStroke(1.dp, TradieColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(TradieColors.Muted),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPdf) Icons.Outlined.Description else Icons.Outlined.Image,
                        contentDescription = null,
                        tint = TradieColors.Primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = file.fileName,
                        style = MaterialTheme.typography.titleSmall,
                        color = TradieColors.Foreground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = buildString {
                            append(file.category)
                            file.pageCount?.let { append(" · $it pg") }
                            append(" · ${Formatters.bytes(file.sizeBytes)}")
                            if (calCount > 0) append(" · Scale set")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TradieColors.MutedForeground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!file.isBundledSample) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete file",
                            tint = TradieColors.Destructive,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onOpen,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TradieColors.Primary,
                        contentColor = TradieColors.PrimaryForeground
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("button_open_file_${file.id}")
                ) {
                    Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open Plan")
                }
                OutlinedButton(
                    onClick = onAnalyse,
                    enabled = !isBusy,
                    border = BorderStroke(1.dp, TradieColors.InputBorder),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("button_analyse_file_${file.id}")
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = TradieColors.Primary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Analyse", color = TradieColors.Foreground)
                }
            }
        }
    }
}

@Composable
private fun FindingPreviewCard(
    finding: ProposedFindingEntity,
    onUpdateStatus: (String) -> Unit
) {
    val isScale = PlumbingRuleAnalyzer.isOriginalScaleFinding(finding.category, finding.evidence)
    val tone = when (finding.status) {
        "confirmed" -> PillTone.TEAL
        "rejected" -> PillTone.RED
        else -> PillTone.AMBER
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TradieColors.Card,
        border = BorderStroke(1.dp, TradieColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(label = finding.status, tone = tone)
                    Text(
                        "${(finding.confidence * 100).roundToInt()}% conf",
                        style = MaterialTheme.typography.bodySmall,
                        color = TradieColors.MutedForeground
                    )
                }
                Text("PG ${finding.pageNumber}", style = MaterialTheme.typography.labelSmall, color = TradieColors.MutedForeground)
            }
            Text(
                finding.detectedItem,
                style = MaterialTheme.typography.titleSmall,
                color = TradieColors.Foreground
            )
            Text(
                "\"${finding.evidence}\"",
                style = MaterialTheme.typography.bodySmall,
                color = TradieColors.MutedForeground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!finding.pipeSize.isNullOrBlank()) {
                        MonoBadge(finding.pipeSize, tint = TradieColors.Primary)
                    }
                    if (finding.measurementValue != null && !finding.measurementUnit.isNullOrBlank()) {
                        MonoBadge(
                            Formatters.quantity(finding.measurementValue, finding.measurementUnit),
                            tint = TradieColors.Emerald
                        )
                    }
                    if (isScale) {
                        MonoBadge("Manual scale only", tint = TradieColors.Amber)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                if (finding.status != "rejected") {
                    OutlinedButton(
                        onClick = { onUpdateStatus("rejected") },
                        border = BorderStroke(1.dp, TradieColors.Destructive.copy(alpha = 0.6f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, tint = TradieColors.Destructive, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reject", color = TradieColors.Destructive)
                    }
                }
                if (finding.status != "confirmed") {
                    Button(
                        onClick = { onUpdateStatus("confirmed") },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TradieColors.Accent,
                            contentColor = TradieColors.AccentForeground
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Confirm")
                    }
                }
            }
        }
    }
}
