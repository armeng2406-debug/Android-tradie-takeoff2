package com.tradietakeoff.ui.showcase

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tradietakeoff.core.Formatters
import com.tradietakeoff.ui.components.BrandMonogram
import com.tradietakeoff.ui.components.tradieTextFieldColors
import com.tradietakeoff.ui.theme.CormorantGaramond
import com.tradietakeoff.ui.theme.SplineSansMono
import com.tradietakeoff.ui.theme.TradieColors

@Composable
fun HarbourHouseWizardDialog(
    state: HarbourHouseState,
    activeStep: WizardStep,
    onStepChange: (WizardStep) -> Unit,
    onSelectScale: (Int) -> Unit,
    onToggleFixture: (Int) -> Unit,
    onOffcutChange: (Int) -> Unit,
    onPipeRateChange: (String) -> Unit,
    onFixtureAllowanceChange: (String) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    var expandedPlan by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF13110E).copy(alpha = 0.94f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 18.dp)
                .animateContentSize()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Top sheet grab handle pill matching wizard_hi.jpg
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .height(3.5.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.24f))
                    )
                }

                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BrandMonogram(size = 20.dp)
                            Text(
                                text = "SAMPLE JOB",
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp),
                                color = TradieColors.Primary
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Harbour House",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontFamily = CormorantGaramond,
                                fontSize = 34.sp
                            ),
                            color = TradieColors.Foreground
                        )
                        Text(
                            text = "GROUND FLOOR  /  A.01",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = SplineSansMono,
                                letterSpacing = 0.8.sp
                            ),
                            color = TradieColors.MutedForeground
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.05f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("wizard_close")
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Close sample job",
                                tint = TradieColors.Foreground
                            )
                        }
                    }
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                // 4-step tab bar with champagne gold bottom underline
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    WizardStep.entries.forEach { step ->
                        val selected = step == activeStep
                        val icon = when (step) {
                            WizardStep.SCALE -> Icons.Rounded.Straighten
                            WizardStep.FIXTURES -> Icons.Rounded.WaterDrop
                            WizardStep.PIPEWORK -> Icons.Rounded.Route
                            WizardStep.ESTIMATE -> Icons.Outlined.Calculate
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onStepChange(step) }
                                .padding(top = 10.dp, bottom = 2.dp, start = 2.dp, end = 2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (selected) TradieColors.Primary else TradieColors.MutedForeground,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = step.label,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) TradieColors.PrimaryBright else TradieColors.MutedForeground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(if (selected) 2.5.dp else 1.dp)
                                    .background(if (selected) TradieColors.Primary else Color.White.copy(alpha = 0.08f))
                            )
                        }
                    }
                }

                // Live dark dot-grid CAD A.01 plan preview with working expand button
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0A0908))
                ) {
                    HarbourHousePlanCanvas(
                        state = state,
                        activeStep = activeStep,
                        dark = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(if (expandedPlan) 1.15f else 16f / 9.4f)
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF171410).copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                    ) {
                        IconButton(onClick = { expandedPlan = !expandedPlan }) {
                            Icon(
                                imageVector = if (expandedPlan) Icons.Rounded.CloseFullscreen else Icons.Rounded.CropFree,
                                contentDescription = if (expandedPlan) "Shrink plan preview" else "Expand plan preview",
                                tint = TradieColors.Foreground,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Step content
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (activeStep) {
                        WizardStep.SCALE -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Text(
                                    "Reference length",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TradieColors.Foreground
                                )
                                Text(
                                    "%,d mm".format(state.selectedScaleMm),
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = SplineSansMono,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 24.sp
                                    ),
                                    color = TradieColors.Primary
                                )
                            }
                            Text(
                                "Follow each printed length between its two end marks. Both lengths on this sample agree at 1:100.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TradieColors.MutedForeground
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                listOf(6000, 6200).forEach { mm ->
                                    val selected = state.selectedScaleMm == mm
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) Color(0xFF282012).copy(alpha = 0.85f) else Color.White.copy(alpha = 0.03f),
                                        border = BorderStroke(
                                            1.2.dp,
                                            if (selected) TradieColors.Primary.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.14f)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .clickable { onSelectScale(mm) }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                "%,d mm".format(mm),
                                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = SplineSansMono),
                                                color = if (selected) TradieColors.Primary else TradieColors.Foreground
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        WizardStep.FIXTURES -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Text(
                                    "Included fixtures",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TradieColors.Foreground
                                )
                                Text(
                                    "${state.selectedFixtureCount} of ${state.fixtures.size}",
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = CormorantGaramond,
                                        fontSize = 30.sp
                                    ),
                                    color = TradieColors.Primary
                                )
                            }
                            Text(
                                "Choose the fixtures to include in the estimate.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TradieColors.MutedForeground
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                state.fixtures.chunked(2).forEach { rowItems ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        rowItems.forEach { fx ->
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = if (fx.selected) Color(0xFF282012).copy(alpha = 0.80f) else Color.White.copy(alpha = 0.03f),
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (fx.selected) TradieColors.Primary.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.12f)
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .clickable { onToggleFixture(fx.id) }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        fx.name,
                                                        style = MaterialTheme.typography.bodyMedium.copy(
                                                            fontWeight = if (fx.selected) FontWeight.SemiBold else FontWeight.Normal
                                                        ),
                                                        color = if (fx.selected) TradieColors.Foreground else TradieColors.MutedForeground
                                                    )
                                                    Icon(
                                                        imageVector = if (fx.selected) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                                                        contentDescription = null,
                                                        tint = if (fx.selected) TradieColors.Primary else TradieColors.MutedForeground,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        WizardStep.PIPEWORK -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Text(
                                    "Measured run",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TradieColors.Foreground
                                )
                                Text(
                                    "${"%.2f".format(state.measuredRunM)} m",
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = SplineSansMono,
                                        fontSize = 24.sp
                                    ),
                                    color = TradieColors.Primary
                                )
                            }
                            Text(
                                "2.28 m  +  5.12 m  +  1.00 m",
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = SplineSansMono),
                                color = TradieColors.MutedForeground
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Offcut allowance", style = MaterialTheme.typography.bodyMedium, color = TradieColors.Foreground)
                                Text(
                                    "${state.offcutPercent}%",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = SplineSansMono),
                                    color = TradieColors.Primary
                                )
                            }
                            Slider(
                                value = state.offcutPercent.toFloat(),
                                onValueChange = { onOffcutChange(it.toInt()) },
                                valueRange = 0f..30f,
                                colors = SliderDefaults.colors(
                                    thumbColor = TradieColors.Primary,
                                    activeTrackColor = TradieColors.Primary,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                                )
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Pipe to allow for", style = MaterialTheme.typography.bodyMedium, color = TradieColors.MutedForeground)
                                Text(
                                    "${"%.2f".format(state.pipeToAllowM)} m",
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = SplineSansMono),
                                    color = TradieColors.Foreground
                                )
                            }
                        }

                        WizardStep.ESTIMATE -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Text(
                                    "Sample subtotal",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TradieColors.Foreground
                                )
                                Text(
                                    Formatters.currency(state.subtotalAud),
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = SplineSansMono,
                                        fontSize = 24.sp
                                    ),
                                    color = TradieColors.Primary
                                )
                            }
                            Text(
                                "Sample AUD rates. Excludes labour, risers, fittings and GST.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TradieColors.MutedForeground
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Pipe per metre", style = MaterialTheme.typography.bodyMedium, color = TradieColors.Foreground)
                                    Text(
                                        "${"%.2f".format(state.pipeToAllowM)} m incl. offcuts",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TradieColors.MutedForeground
                                    )
                                }
                                OutlinedTextField(
                                    value = state.pipeRatePerM,
                                    onValueChange = onPipeRateChange,
                                    prefix = { Text("$ ", color = TradieColors.MutedForeground) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = SplineSansMono),
                                    colors = tradieTextFieldColors(),
                                    modifier = Modifier.width(120.dp)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Allowance per fixture", style = MaterialTheme.typography.bodyMedium, color = TradieColors.Foreground)
                                    Text(
                                        "${state.selectedFixtureCount} fixtures",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TradieColors.MutedForeground
                                    )
                                }
                                OutlinedTextField(
                                    value = state.fixtureAllowance,
                                    onValueChange = onFixtureAllowanceChange,
                                    prefix = { Text("$ ", color = TradieColors.MutedForeground) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = SplineSansMono),
                                    colors = tradieTextFieldColors(),
                                    modifier = Modifier.width(120.dp)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                // Footer row (Reset + champagne gradient CTA button)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onReset) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = TradieColors.MutedForeground,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text("Reset", color = TradieColors.MutedForeground)
                    }

                    val (ctaLabel, nextAction) = when (activeStep) {
                        WizardStep.SCALE -> "Count fixtures" to { onStepChange(WizardStep.FIXTURES) }
                        WizardStep.FIXTURES -> "Check pipework" to { onStepChange(WizardStep.PIPEWORK) }
                        WizardStep.PIPEWORK -> "View estimate" to { onStepChange(WizardStep.ESTIMATE) }
                        WizardStep.ESTIMATE -> "Finish" to onDismiss
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(Color(0xFFE7D1A4), Color(0xFFDAB87B))
                                )
                            )
                            .clickable(onClick = nextAction)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                ctaLabel,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = Color(0xFF15120C)
                            )
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = Color(0xFF15120C),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
