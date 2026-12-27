package com.tradietakeoff.ui.showcase

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.tradietakeoff.R
import com.tradietakeoff.core.Formatters
import com.tradietakeoff.data.ProjectEntity
import com.tradietakeoff.ui.components.LogoMark
import com.tradietakeoff.ui.components.PillTone
import com.tradietakeoff.ui.components.StatusPill
import com.tradietakeoff.ui.dashboard.DashboardViewModel
import com.tradietakeoff.ui.theme.CormorantGaramond
import com.tradietakeoff.ui.theme.SplineSansMono
import com.tradietakeoff.ui.theme.TradieColors
import kotlinx.coroutines.launch

@Composable
fun EditorialHomeScreen(
    dashboardViewModel: DashboardViewModel,
    onOpenAllProjects: () -> Unit,
    onOpenProject: (String) -> Unit
) {
    val dashState by dashboardViewModel.uiState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    var sampleState by remember { mutableStateOf(HarbourHouseState()) }
    var showOverlay by remember { mutableStateOf(true) }
    var activeHeroCallout by remember { mutableStateOf<WizardStep?>(null) }
    var wizardStep by remember { mutableStateOf<WizardStep?>(null) }
    var showMenu by remember { mutableStateOf(false) }

    var selectedDrawingIdx by remember { mutableIntStateOf(0) }
    var zoomLabels by remember { mutableStateOf(false) }
    var detailView by remember { mutableStateOf(false) }
    val pipeAnim = remember { Animatable(0f) }
    var replayKey by remember { mutableIntStateOf(0) }

    var expandedFaqIds by remember { mutableStateOf(setOf("plans")) }

    LaunchedEffect(selectedDrawingIdx, replayKey) {
        pipeAnim.snapTo(0f)
        pipeAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1900, easing = FastOutSlowInEasing)
        )
    }

    val scrollTo: (String) -> Unit = { target ->
        val index = when (target) {
            "takeoff" -> 1
            "projects" -> 2
            "drawings" -> 3
            "faqs" -> 4
            else -> 0
        }
        scope.launch { listState.animateScrollToItem(index) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TradieColors.Background)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            // 1) HERO SECTION ("From plans to price.")
            item(key = "hero") {
                HeroSection(
                    sampleState = sampleState,
                    showOverlay = showOverlay,
                    activeCallout = activeHeroCallout,
                    onToggleOverlay = { showOverlay = it },
                    onTapCallout = { step ->
                        activeHeroCallout = if (activeHeroCallout == step) null else step
                    },
                    onOpenWizard = { step -> wizardStep = step },
                    onOpenProjects = onOpenAllProjects,
                    onOpenMenu = { showMenu = true }
                )
            }

            // 2) CREAM PARCHMENT SECTION ("Inside the takeoff.")
            item(key = "takeoff") {
                InsideTakeoffSection(
                    sampleState = sampleState,
                    onTryRates = { wizardStep = WizardStep.ESTIMATE },
                    onOpenJob = { wizardStep = WizardStep.SCALE }
                )
            }

            // 3) DARK PIPEWORK AUTOMATION SECTION ("Follow the pipework.")
            item(key = "drawings") {
                PipeworkShowcaseSection(
                    selectedIndex = selectedDrawingIdx,
                    onSelectIndex = {
                        selectedDrawingIdx = it
                        zoomLabels = false
                        detailView = false
                    },
                    progress = pipeAnim.value,
                    zoomLabels = zoomLabels,
                    detailView = detailView,
                    onToggleZoomLabels = {
                        zoomLabels = !zoomLabels
                        if (zoomLabels) detailView = false
                    },
                    onToggleDetailView = {
                        detailView = !detailView
                        if (detailView) zoomLabels = false
                    },
                    onReplay = { replayKey++ },
                    onOpenWizardStep = { step -> wizardStep = step }
                )
            }

            // 4) DARK BLUEPRINT + FROSTED CREAM FAQ CARDS ("Good to know.")
            item(key = "faqs") {
                FaqAccordionSection(
                    expandedIds = expandedFaqIds,
                    onToggleFaq = { id ->
                        expandedFaqIds = if (id in expandedFaqIds) expandedFaqIds - id else expandedFaqIds + id
                    },
                    onToggleExpandAll = {
                        expandedFaqIds = if (expandedFaqIds.size == tradeFaqs.size) {
                            emptySet()
                        } else {
                            tradeFaqs.map { it.id }.toSet()
                        }
                    }
                )
            }

            // 5) REAL SAVED JOBS STRIP (Bondi, Maroubra, Sample)
            item(key = "projects") {
                YourProjectsPreviewBand(
                    projects = dashState.summary.projects,
                    onOpenProject = onOpenProject,
                    onOpenAllProjects = onOpenAllProjects
                )
            }
        }
    }

    if (showMenu) {
        EditorialMenuOverlay(
            onDismiss = { showMenu = false },
            onGoProjects = onOpenAllProjects,
            onOpenSampleJob = { wizardStep = WizardStep.SCALE },
            onScrollTo = { target ->
                val idx = when (target) {
                    "takeoff" -> 1
                    "drawings" -> 2
                    "faqs" -> 3
                    "projects" -> 4
                    else -> 0
                }
                scope.launch { listState.animateScrollToItem(idx) }
            }
        )
    }

    val openStep = wizardStep
    if (openStep != null) {
        HarbourHouseWizardDialog(
            state = sampleState,
            activeStep = openStep,
            onStepChange = { wizardStep = it },
            onSelectScale = { mm -> sampleState = sampleState.copy(selectedScaleMm = mm) },
            onToggleFixture = { id ->
                sampleState = sampleState.copy(
                    fixtures = sampleState.fixtures.map {
                        if (it.id == id) it.copy(selected = !it.selected) else it
                    }
                )
            },
            onOffcutChange = { pct -> sampleState = sampleState.copy(offcutPercent = pct) },
            onPipeRateChange = { sampleState = sampleState.copy(pipeRatePerM = it) },
            onFixtureAllowanceChange = { sampleState = sampleState.copy(fixtureAllowance = it) },
            onReset = { sampleState = HarbourHouseState() },
            onDismiss = { wizardStep = null }
        )
    }
}

@Composable
internal fun DiamondEyebrow(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(24.dp)
                    .height(1.dp)
                    .background(color.copy(alpha = 0.72f))
            )
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .rotate(45f)
                    .background(color)
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.7.sp),
            color = color
        )
    }
}

@Composable
private fun HeroSection(
    sampleState: HarbourHouseState,
    showOverlay: Boolean,
    activeCallout: WizardStep?,
    onToggleOverlay: (Boolean) -> Unit,
    onTapCallout: (WizardStep) -> Unit,
    onOpenWizard: (WizardStep) -> Unit,
    onOpenProjects: () -> Unit,
    onOpenMenu: () -> Unit
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_luxury_hero)
    } else null

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(TradieColors.Background)
    ) {
        // Dusk luxury architectural house photo bleeding seamlessly into obsidian
        AsyncImage(
            model = R.drawable.img_luxury_hero,
            contentDescription = "Contemporary architectural house at dusk",
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(690.dp)
        )

        // Moody dusk-to-obsidian gradient scrim matching hero_hi.jpg
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(690.dp)
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0xFF0E0D0A).copy(alpha = 0.56f),
                            0.28f to Color(0xFF0E0D0A).copy(alpha = 0.16f),
                            0.48f to Color(0xFF0E0D0A).copy(alpha = 0.54f),
                            0.72f to Color(0xFF0B0A08).copy(alpha = 0.88f),
                            1.0f to TradieColors.Background
                        )
                    )
                )
        )

        // Intricate tilted CAD blueprint overlay toggled by "Plan overlay"
        AnimatedVisibility(
            visible = showOverlay,
            enter = fadeIn(tween(380)),
            exit = fadeOut(tween(260)),
            modifier = Modifier
                .fillMaxWidth()
                .height(690.dp)
        ) {
            BlueprintBackdropCanvas(
                tint = TradieColors.Primary,
                darkMode = true,
                angleDeg = -14f,
                pivotBiasX = 0.68f,
                pivotBiasY = 0.66f,
                zoom = 1.32f,
                showGoldTrace = false,
                lineAlpha = 0.28f,
                modifier = Modifier.fillMaxSize()
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(top = 12.dp, bottom = 22.dp)
        ) {
            // Sleek header with translucent glass circular menu button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LogoMark()
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF14120E).copy(alpha = 0.52f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                ) {
                    IconButton(
                        onClick = onOpenMenu,
                        modifier = Modifier.testTag("button_open_menu")
                    ) {
                        Icon(
                            Icons.Rounded.Menu,
                            contentDescription = "Open navigation menu",
                            tint = TradieColors.Foreground
                        )
                    }
                }
            }

            Spacer(Modifier.height(112.dp))

            // Frosted translucent "Plan overlay" pill toggle
            Surface(
                shape = CircleShape,
                color = Color(0xFF28221A).copy(alpha = 0.68f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                modifier = Modifier.align(Alignment.End)
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Rounded.Layers,
                        contentDescription = null,
                        tint = TradieColors.Foreground.copy(alpha = 0.85f),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        "Plan overlay",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = TradieColors.Foreground
                    )
                    Switch(
                        checked = showOverlay,
                        onCheckedChange = onToggleOverlay,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF201A10),
                            checkedTrackColor = TradieColors.Primary,
                            uncheckedThumbColor = TradieColors.MutedForeground,
                            uncheckedTrackColor = Color(0xFF1C1812)
                        )
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            DiamondEyebrow(
                text = "PLUMBING TAKEOFFS & ESTIMATING",
                color = TradieColors.Primary
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = buildAnnotatedString {
                    append("From plans\n")
                    withStyle(SpanStyle(color = TradieColors.Primary, fontStyle = FontStyle.Italic)) {
                        append("to price.")
                    }
                },
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFamily = CormorantGaramond,
                    fontSize = 58.sp,
                    lineHeight = 56.sp
                ),
                color = TradieColors.Foreground
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Count fixtures, measure pipe runs and price materials from your PDF plans.",
                style = MaterialTheme.typography.bodyLarge,
                color = TradieColors.Foreground.copy(alpha = 0.86f)
            )
            Spacer(Modifier.height(22.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // Signature horizontal champagne gold gradient CTA
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .height(50.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(Color(0xFFE7D1A4), Color(0xFFDAB87B))
                            )
                        )
                        .clickable { onOpenWizard(WizardStep.SCALE) }
                        .testTag("button_open_sample_job")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            "Open sample job",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = Color(0xFF15120C)
                        )
                        Icon(
                            Icons.Rounded.NorthEast,
                            contentDescription = null,
                            tint = Color(0xFF15120C),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                // Translucent glass button for user's real saved jobs
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF14120E).copy(alpha = 0.56f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier
                        .height(50.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenProjects)
                        .testTag("button_hero_projects")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Outlined.FolderOpen,
                            contentDescription = null,
                            tint = TradieColors.Primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            "My jobs",
                            color = TradieColors.Foreground,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            Spacer(Modifier.height(26.dp))

            // Frosted translucent contextual callout card (allows faint CAD lines through!)
            AnimatedVisibility(visible = activeCallout != null) {
                activeCallout?.let { step ->
                    val (msg, cta) = when (step) {
                        WizardStep.SCALE -> "Check the 6,000 mm and 6,200 mm spans against the sample scale." to "Check the scale"
                        WizardStep.FIXTURES -> "Two basins, two toilets, one bath and a sink. Choose which ones to price." to "Count the fixtures"
                        WizardStep.PIPEWORK -> "Check each leg of the run, then adjust the allowance for offcuts." to "View pipe run"
                        WizardStep.ESTIMATE -> "Adjust the rate per metre and the allowance per fixture. The subtotal updates live." to "Edit sample rates"
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF12100C).copy(alpha = 0.68f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .clickable { onOpenWizard(step) }
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(msg, style = MaterialTheme.typography.bodyMedium, color = TradieColors.Foreground.copy(alpha = 0.92f))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(cta, style = MaterialTheme.typography.labelLarge, color = TradieColors.Primary)
                                Icon(
                                    Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = TradieColors.Primary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Frosted translucent 4-column telemetry glass bar with crisp vertical hairlines
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF14120E).copy(alpha = 0.68f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .padding(vertical = 12.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TelemetryTile(
                        icon = Icons.Rounded.Straighten,
                        label = "Scale",
                        value = "1:100",
                        selected = activeCallout == WizardStep.SCALE,
                        onClick = { onTapCallout(WizardStep.SCALE) },
                        modifier = Modifier.weight(1f)
                    )
                    GlassDivider()
                    TelemetryTile(
                        icon = Icons.Rounded.WaterDrop,
                        label = "Fixtures",
                        value = "${sampleState.selectedFixtureCount} items",
                        selected = activeCallout == WizardStep.FIXTURES,
                        onClick = { onTapCallout(WizardStep.FIXTURES) },
                        modifier = Modifier.weight(1f)
                    )
                    GlassDivider()
                    TelemetryTile(
                        icon = Icons.Rounded.Route,
                        label = "Pipework",
                        value = "${"%.2f".format(sampleState.measuredRunM)} m",
                        selected = activeCallout == WizardStep.PIPEWORK,
                        onClick = { onTapCallout(WizardStep.PIPEWORK) },
                        modifier = Modifier.weight(1f)
                    )
                    GlassDivider()
                    TelemetryTile(
                        icon = Icons.Outlined.Description,
                        label = "Estimate",
                        value = Formatters.currency(sampleState.subtotalAud),
                        selected = activeCallout == WizardStep.ESTIMATE,
                        onClick = { onTapCallout(WizardStep.ESTIMATE) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun GlassDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .fillMaxHeight(0.66f)
            .background(Color.White.copy(alpha = 0.12f))
    )
}

@Composable
private fun TelemetryTile(
    icon: ImageVector,
    label: String,
    value: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) TradieColors.Primary.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = TradieColors.Primary,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.height(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = TradieColors.Foreground.copy(alpha = 0.85f),
            maxLines = 1
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = SplineSansMono,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.sp
            ),
            color = TradieColors.PrimaryBright,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun InsideTakeoffSection(
    sampleState: HarbourHouseState,
    onTryRates: () -> Unit,
    onOpenJob: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(TradieColors.Cream)
    ) {
        // Delicate tilted CAD blueprint rising across the top-right corner
        BlueprintBackdropCanvas(
            tint = TradieColors.CreamGold,
            darkMode = false,
            angleDeg = -9f,
            pivotBiasX = 0.72f,
            pivotBiasY = 0.18f,
            zoom = 1.15f,
            showGoldTrace = false,
            lineAlpha = 0.30f,
            modifier = Modifier
                .fillMaxWidth()
                .height(270.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 34.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DiamondEyebrow(
                    text = "HARBOUR HOUSE  /  SAMPLE JOB",
                    color = TradieColors.CreamGold
                )
                Text(
                    text = buildAnnotatedString {
                        append("Inside the ")
                        withStyle(SpanStyle(color = TradieColors.CreamGold, fontStyle = FontStyle.Italic)) {
                            append("takeoff.")
                        }
                    },
                    style = MaterialTheme.typography.displayMedium.copy(fontFamily = CormorantGaramond),
                    color = TradieColors.CreamInk
                )
                Text(
                    text = "Slide across the plan to see the selected fixtures and an ${"%.2f".format(sampleState.measuredRunM)} m pipe run. Open the job to change the offcut allowance and price it at your own rates.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TradieColors.CreamMuted
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onTryRates)
                        .padding(vertical = 6.dp)
                ) {
                    Text(
                        "Try your rates",
                        style = MaterialTheme.typography.labelLarge,
                        color = TradieColors.CreamInk
                    )
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        Icons.Rounded.NorthEast,
                        contentDescription = null,
                        tint = TradieColors.CreamGold,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "A.01  /  GROUND FLOOR",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = SplineSansMono),
                        color = TradieColors.CreamMuted
                    )
                    Text(
                        "${"%.2f".format(sampleState.measuredRunM)} M   ·   ${sampleState.selectedFixtureCount} FIXTURES",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = SplineSansMono),
                        color = TradieColors.CreamInk
                    )
                }
            }

            // Full-bleed edge-to-edge architectural plan wipe slider
            InteractiveBeforeAfterPlan(
                state = sampleState,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .aspectRatio(16f / 10.2f)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("TAKEOFF", style = MaterialTheme.typography.labelSmall, color = TradieColors.CreamMuted)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenJob)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(
                        Icons.Rounded.CropFree,
                        contentDescription = null,
                        tint = TradieColors.CreamInk,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        "Open job",
                        style = MaterialTheme.typography.labelLarge,
                        color = TradieColors.CreamInk
                    )
                }
                Text("PLAN", style = MaterialTheme.typography.labelSmall, color = TradieColors.CreamMuted)
            }
        }
    }
}

@Composable
private fun YourProjectsPreviewBand(
    projects: List<ProjectEntity>,
    onOpenProject: (String) -> Unit,
    onOpenAllProjects: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(TradieColors.Background)
            .padding(horizontal = 18.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column(modifier = Modifier.weight(1f)) {
                DiamondEyebrow(text = "YOUR FIELD DESK", color = TradieColors.Primary)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = buildAnnotatedString {
                        append("Saved ")
                        withStyle(SpanStyle(color = TradieColors.Primary, fontStyle = FontStyle.Italic)) {
                            append("jobs.")
                        }
                    },
                    style = MaterialTheme.typography.displaySmall.copy(fontFamily = CormorantGaramond),
                    color = TradieColors.Foreground
                )
            }
            Text(
                text = "View all",
                style = MaterialTheme.typography.labelLarge,
                color = TradieColors.Primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenAllProjects)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            )
        }

        projects.take(3).forEach { project ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF14120E).copy(alpha = 0.85f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenProject(project.id) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            project.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = TradieColors.Foreground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            project.siteAddress.ifBlank { project.clientName.ifBlank { "Local project" } },
                            style = MaterialTheme.typography.bodySmall,
                            color = TradieColors.MutedForeground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    StatusPill(
                        label = project.status,
                        tone = if (project.status == "active") PillTone.GOLD else PillTone.AMBER
                    )
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "Open project",
                        tint = TradieColors.Primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
        HorizontalDivider(color = TradieColors.Border, modifier = Modifier.padding(top = 6.dp))
    }
}
