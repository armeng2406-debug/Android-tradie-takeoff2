package com.tradietakeoff.ui.showcase

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tradietakeoff.ui.components.LogoMark
import com.tradietakeoff.ui.theme.CormorantGaramond
import com.tradietakeoff.ui.theme.SplineSansMono
import com.tradietakeoff.ui.theme.TradieColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PipeworkShowcaseSection(
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    progress: Float,
    zoomLabels: Boolean,
    detailView: Boolean,
    onToggleZoomLabels: () -> Unit,
    onToggleDetailView: () -> Unit,
    onReplay: () -> Unit,
    onOpenWizardStep: (WizardStep) -> Unit
) {
    val drawing = sampleDrawings[selectedIndex.coerceIn(0, sampleDrawings.lastIndex)]
    var swipeAccumulator by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF282012), TradieColors.Background),
                    center = Offset(180f, 80f),
                    radius = 760f
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "SAMPLE DRAWINGS",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp),
                color = TradieColors.Primary
            )
            Text(
                text = buildAnnotatedString {
                    append("Follow the ")
                    withStyle(SpanStyle(color = TradieColors.Primary, fontStyle = FontStyle.Italic)) {
                        append("pipework.")
                    }
                },
                style = MaterialTheme.typography.displayMedium.copy(fontFamily = CormorantGaramond),
                color = TradieColors.Foreground
            )

            // Horizontal category tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                sampleDrawings.forEachIndexed { idx, spec ->
                    val selected = idx == selectedIndex
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) TradieColors.Primary else Color(0xFF1A1712).copy(alpha = 0.78f),
                        border = BorderStroke(
                            1.dp,
                            if (selected) TradieColors.Primary else Color.White.copy(alpha = 0.12f)
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .clickable { onSelectIndex(idx) }
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = spec.tabLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) TradieColors.PrimaryForeground else TradieColors.Foreground,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Controls row matching exact video labels
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DrawingControlChip(
                    label = if (zoomLabels) "Exit zoom" else "Zoom labels",
                    selected = zoomLabels,
                    onClick = onToggleZoomLabels,
                    modifier = Modifier.weight(1f)
                )
                DrawingControlChip(
                    label = if (detailView) "Fit full sheet" else "Detail view",
                    selected = detailView,
                    onClick = onToggleDetailView,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF1A1712).copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                    modifier = Modifier
                        .height(48.dp)
                        .clickable(onClick = onReplay)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = "Replay pipe animation",
                            tint = TradieColors.Foreground,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            "Replay pipes",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = TradieColors.Foreground,
                            maxLines = 1
                        )
                    }
                }
            }

            // Frosted dark glass drawing card with swipe-to-switch support
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF15130F).copy(alpha = 0.88f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.11f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (!zoomLabels && !detailView) {
                            Modifier.pointerInput(selectedIndex) {
                                detectHorizontalDragGestures(
                                    onDragStart = { swipeAccumulator = 0f },
                                    onDragEnd = {
                                        if (swipeAccumulator < -75f) {
                                            onSelectIndex((selectedIndex + 1) % sampleDrawings.size)
                                        } else if (swipeAccumulator > 75f) {
                                            val prev = if (selectedIndex == 0) sampleDrawings.lastIndex else selectedIndex - 1
                                            onSelectIndex(prev)
                                        }
                                    },
                                    onHorizontalDrag = { _, dragAmount ->
                                        swipeAccumulator += dragAmount
                                    }
                                )
                            }
                        } else Modifier
                    )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = drawing.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = TradieColors.Foreground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = drawing.code,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = SplineSansMono),
                            color = TradieColors.MutedForeground
                        )
                    }

                    PipeworkDrawingCanvas(
                        drawingId = drawing.id,
                        progress = progress,
                        zoomLabels = zoomLabels,
                        detailView = detailView,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9.4f)
                    )

                    Text(
                        text = "Pipe key",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = TradieColors.MutedForeground
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        drawing.pipeKeys.forEach { key ->
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(14.dp)
                                            .height(2.5.dp)
                                            .background(key.color, RoundedCornerShape(2.dp))
                                    )
                                    Text(
                                        text = key.label,
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = TradieColors.Foreground
                                    )
                                }
                                if (key.spec != null) {
                                    Text(
                                        text = key.spec,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = SplineSansMono),
                                        color = TradieColors.MutedForeground,
                                        modifier = Modifier.padding(start = 20.dp)
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "Sample drawing",
                        style = MaterialTheme.typography.bodySmall,
                        color = TradieColors.MutedForeground.copy(alpha = 0.72f)
                    )

                    // Pager bar `<   1 / 5   Swipe or use arrows   >`
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF0E0D0A).copy(alpha = 0.90f),
                        border = BorderStroke(1.dp, TradieColors.Primary.copy(alpha = 0.20f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.Transparent,
                                border = BorderStroke(1.dp, TradieColors.Primary.copy(alpha = 0.24f))
                            ) {
                                IconButton(
                                    onClick = {
                                        val prev = if (selectedIndex == 0) sampleDrawings.lastIndex else selectedIndex - 1
                                        onSelectIndex(prev)
                                    }
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Previous drawing",
                                        tint = TradieColors.Primary
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "${selectedIndex + 1} / ${sampleDrawings.size}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = SplineSansMono),
                                    color = TradieColors.Foreground
                                )
                                Text(
                                    text = "Swipe or use arrows",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TradieColors.MutedForeground
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.Transparent,
                                border = BorderStroke(1.dp, TradieColors.Primary.copy(alpha = 0.24f))
                            ) {
                                IconButton(
                                    onClick = {
                                        onSelectIndex((selectedIndex + 1) % sampleDrawings.size)
                                    }
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = "Next drawing",
                                        tint = TradieColors.Primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Text(
                text = "Illustrative drawings for demonstration.",
                style = MaterialTheme.typography.bodySmall,
                color = TradieColors.MutedForeground.copy(alpha = 0.85f)
            )

            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

            Text(
                text = "Try these tools in the sample job",
                style = MaterialTheme.typography.bodyMedium,
                color = TradieColors.MutedForeground
            )

            // Clean borderless 2x2 gold text tool links matching faq_hi.jpg
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    CleanToolLink("Auto Measure", Modifier.weight(1f)) { onOpenWizardStep(WizardStep.SCALE) }
                    CleanToolLink("Count", Modifier.weight(1f)) { onOpenWizardStep(WizardStep.FIXTURES) }
                }
                Row(modifier = Modifier.fillMaxWidth()) {
                    CleanToolLink("AutoRoute", Modifier.weight(1f)) { onOpenWizardStep(WizardStep.PIPEWORK) }
                    CleanToolLink("Auto Calculate", Modifier.weight(1f)) { onOpenWizardStep(WizardStep.ESTIMATE) }
                }
            }
        }
    }
}

@Composable
private fun DrawingControlChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) Color(0xFF473A26).copy(alpha = 0.88f) else Color(0xFF1A1712).copy(alpha = 0.78f),
        border = BorderStroke(1.dp, if (selected) TradieColors.Primary else Color.White.copy(alpha = 0.12f)),
        modifier = modifier
            .height(48.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (selected) TradieColors.PrimaryBright else TradieColors.Foreground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CleanToolLink(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
            color = TradieColors.Primary
        )
    }
}

/**
 * FAQ Accordion floating **frosted translucent cream parchment cards** over a full-bleed
 * dark architectural CAD blueprint background matching sheet_3 frames 4–8!
 */
@Composable
fun FaqAccordionSection(
    expandedIds: Set<String>,
    onToggleFaq: (String) -> Unit,
    onToggleExpandAll: () -> Unit
) {
    val allExpanded = expandedIds.size == tradeFaqs.size

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(TradieColors.Background)
    ) {
        // Full-bleed dark architectural CAD floor-plan behind ALL FAQ cards
        BlueprintBackdropCanvas(
            tint = TradieColors.Primary,
            darkMode = true,
            angleDeg = -8f,
            pivotBiasX = 0.48f,
            pivotBiasY = 0.25f,
            zoom = 1.48f,
            showGoldTrace = true,
            lineAlpha = 0.34f,
            modifier = Modifier.matchParentSize()
        )

        // Very subtle vertical obsidian vignette so heading pops crisp
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0xFF0B0A08).copy(alpha = 0.14f),
                            0.55f to Color(0xFF0B0A08).copy(alpha = 0.08f),
                            1.0f to Color(0xFF0B0A08).copy(alpha = 0.38f)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 34.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Spacer(Modifier.height(48.dp))

            DiamondEyebrow(
                text = "TRADE FAQS",
                color = TradieColors.Primary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = buildAnnotatedString {
                        append("Good to ")
                        withStyle(SpanStyle(color = TradieColors.PrimaryBright, fontStyle = FontStyle.Italic)) {
                            append("know.")
                        }
                    },
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontFamily = CormorantGaramond,
                        fontSize = 44.sp
                    ),
                    color = TradieColors.Foreground
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onToggleExpandAll)
                        .padding(horizontal = 8.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = if (allExpanded) Icons.Rounded.UnfoldLess else Icons.Rounded.UnfoldMore,
                        contentDescription = null,
                        tint = TradieColors.Foreground,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (allExpanded) "Collapse all" else "Expand all",
                        style = MaterialTheme.typography.labelLarge,
                        color = TradieColors.Foreground
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            tradeFaqs.forEach { faq ->
                val expanded = faq.id in expandedIds
                // Frosted translucent cream parchment card allowing dark blueprint lines softly through
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFF3ECE0).copy(alpha = if (expanded) 0.86f else 0.78f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.40f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleFaq(faq.id) }
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = when (faq.id) {
                                    "scales" -> Icons.Rounded.Straighten
                                    "rates" -> Icons.Rounded.Tune
                                    "cover" -> Icons.Outlined.Calculate
                                    else -> Icons.Outlined.HelpOutline
                                },
                                contentDescription = null,
                                tint = TradieColors.CreamGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = faq.question,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = TradieColors.CreamInk,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (expanded) Color(0xFFE7D3A8) else Color(0xFFFAF6EE).copy(alpha = 0.82f)
                                    )
                                    .border(
                                        1.dp,
                                        if (expanded) TradieColors.CreamGold.copy(alpha = 0.55f) else TradieColors.CreamBorder,
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (expanded) Icons.Rounded.Remove else Icons.Rounded.Add,
                                    contentDescription = if (expanded) "Collapse" else "Expand",
                                    tint = TradieColors.CreamInk,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        AnimatedVisibility(
                            visible = expanded,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Text(
                                text = faq.answer,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF3E372D),
                                modifier = Modifier.padding(start = 28.dp, top = 10.dp, end = 8.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = "All estimating runs locally on your device.",
                style = MaterialTheme.typography.bodySmall,
                color = TradieColors.Foreground.copy(alpha = 0.72f),
                modifier = Modifier.align(Alignment.End)
            )
        }
    }
}

/**
 * Floating translucent dark frosted glass menu card over the dimmed hero (matching sheet_4 frame 6).
 */
@Composable
fun EditorialMenuOverlay(
    onDismiss: () -> Unit,
    onGoProjects: () -> Unit,
    onOpenSampleJob: () -> Unit,
    onScrollTo: (String) -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.42f))
                .clickable(onClick = onDismiss)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF14120E).copy(alpha = 0.84f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = false) {}
            ) {
                Column(modifier = Modifier.padding(horizontal = 22.dp, vertical = 20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LogoMark()
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.06f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                        ) {
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Rounded.Close, contentDescription = "Close menu", tint = TradieColors.Foreground)
                            }
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    val items = listOf(
                        "Overview" to { onScrollTo("top"); onDismiss() },
                        "Your projects" to { onDismiss(); onGoProjects() },
                        "How it works" to { onScrollTo("takeoff"); onDismiss() },
                        "Drawings" to { onScrollTo("drawings"); onDismiss() },
                        "FAQs" to { onScrollTo("faqs"); onDismiss() }
                    )

                    items.forEachIndexed { idx, (label, action) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = action)
                                .padding(vertical = 15.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontFamily = CormorantGaramond,
                                    fontSize = 32.sp
                                ),
                                color = if (idx == 0) TradieColors.Primary else TradieColors.Foreground
                            )
                        }
                        if (idx < items.lastIndex) {
                            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                        }
                    }

                    Spacer(Modifier.height(18.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White.copy(alpha = 0.06f),
                        border = BorderStroke(1.dp, TradieColors.Primary.copy(alpha = 0.42f)),
                        modifier = Modifier
                            .height(48.dp)
                            .clickable {
                                onDismiss()
                                onOpenSampleJob()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "Open sample job",
                                style = MaterialTheme.typography.labelLarge,
                                color = TradieColors.Foreground
                            )
                            Icon(
                                Icons.Rounded.NorthEast,
                                contentDescription = null,
                                tint = TradieColors.Primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
