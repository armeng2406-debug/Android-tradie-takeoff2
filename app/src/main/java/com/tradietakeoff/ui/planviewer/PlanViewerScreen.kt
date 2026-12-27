package com.tradietakeoff.ui.planviewer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tradietakeoff.core.Formatters
import com.tradietakeoff.core.NormalizedPoint
import com.tradietakeoff.core.PlumbingService
import com.tradietakeoff.data.PolylineTraceDetail
import com.tradietakeoff.ui.components.DropdownField
import com.tradietakeoff.ui.components.MonoBadge
import com.tradietakeoff.ui.components.PillTone
import com.tradietakeoff.ui.components.StatusPill
import com.tradietakeoff.ui.components.serviceColor
import com.tradietakeoff.ui.components.tradieTextFieldColors
import com.tradietakeoff.ui.theme.SplineSansMono
import com.tradietakeoff.ui.theme.TradieColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanViewerScreen(
    viewModel: PlanViewerViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var loadedPage by remember { mutableStateOf<LoadedPlanPage?>(null) }
    var surfaceSize by remember { mutableStateOf(IntSize.Zero) }
    var distanceText by remember { mutableStateOf("") }
    var distanceIsMetres by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    val fileEntity = state.fileDetail?.file
    LaunchedEffect(fileEntity?.id, state.pageNumber) {
        if (fileEntity != null) {
            val result = PlanBitmapLoader.loadPage(context, fileEntity, state.pageNumber)
            loadedPage = result
            if (result != null) {
                viewModel.setLoadedTotalPages(result.totalPages)
            }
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
                    IconButton(onClick = onBack, modifier = Modifier.testTag("button_back_project")) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to project",
                            tint = TradieColors.Foreground
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = fileEntity?.fileName ?: "Plan Viewer",
                            style = MaterialTheme.typography.titleSmall,
                            color = TradieColors.Foreground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val cal = state.activeCalibration
                        Text(
                            text = if (cal != null) {
                                "Scale: ${Formatters.number(cal.knownDistanceMm)} mm ref"
                            } else {
                                "No scale set for page ${state.pageNumber}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (cal != null) TradieColors.Primary else TradieColors.MutedForeground,
                            maxLines = 1
                        )
                    }
                },
                actions = {
                    if (state.latestRun != null && state.findings.isNotEmpty()) {
                        TextButton(
                            onClick = { viewModel.setFindingsSheetVisible(true) },
                            modifier = Modifier.testTag("button_open_findings")
                        ) {
                            Icon(
                                Icons.Rounded.FactCheck,
                                contentDescription = null,
                                tint = TradieColors.Primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "${state.findings.size}",
                                color = TradieColors.Primary,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
        ) {
            // Secondary controls strip (page nav + zoom)
            Surface(
                color = TradieColors.Secondary,
                border = BorderStroke(1.dp, TradieColors.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (state.totalPages > 1) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { viewModel.setPage(state.pageNumber - 1) },
                                enabled = state.pageNumber > 1
                            ) {
                                Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous page")
                            }
                            MonoBadge("${state.pageNumber} / ${state.totalPages}", tint = TradieColors.Foreground)
                            IconButton(
                                onClick = { viewModel.setPage(state.pageNumber + 1) },
                                enabled = state.pageNumber < state.totalPages
                            ) {
                                Icon(Icons.Rounded.ChevronRight, contentDescription = "Next page")
                            }
                        }
                    } else {
                        MonoBadge("PAGE 1 / 1", tint = TradieColors.MutedForeground, modifier = Modifier.padding(start = 6.dp))
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { viewModel.adjustZoom(-0.25f) }) {
                            Icon(Icons.Rounded.ZoomOut, contentDescription = "Zoom out")
                        }
                        Text(
                            "${(state.zoom * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = SplineSansMono),
                            color = TradieColors.Foreground
                        )
                        IconButton(onClick = { viewModel.adjustZoom(0.25f) }) {
                            Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoom in")
                        }
                    }
                }
            }

            // Drawing Surface
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color(0xFF0E1012))
                    .horizontalScroll(rememberScrollState())
                    .verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.Center
            ) {
                val pageBmp = loadedPage?.bitmap
                if (pageBmp == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = TradieColors.Primary)
                    }
                } else {
                    val aspect = pageBmp.width.toFloat() / pageBmp.height.coerceAtLeast(1)
                    val baseWidthDp = 380.dp * state.zoom
                    Box(
                        modifier = Modifier
                            .padding(16.dp)
                            .width(baseWidthDp)
                            .aspectRatio(aspect)
                            .onSizeChanged { surfaceSize = it }
                            .pointerInput(state.mode, surfaceSize) {
                                detectTapGestures { offset ->
                                    if (surfaceSize.width > 0 && surfaceSize.height > 0) {
                                        val norm = NormalizedPoint(
                                            x = (offset.x / surfaceSize.width).coerceIn(0f, 1f),
                                            y = (offset.y / surfaceSize.height).coerceIn(0f, 1f)
                                        )
                                        viewModel.onCanvasTap(
                                            norm,
                                            surfaceSize.width.toFloat(),
                                            surfaceSize.height.toFloat()
                                        )
                                    }
                                }
                            }
                            .testTag("plan_drawing_surface")
                    ) {
                        Image(
                            bitmap = pageBmp.asImageBitmap(),
                            contentDescription = fileEntity?.fileName ?: "Plan drawing",
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Interactive Markup Overlay Canvas
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height

                            // 1) Finding bounding boxes
                            if (state.showFindingsSheet || state.findings.isNotEmpty()) {
                                state.findings
                                    .filter { it.pageNumber == state.pageNumber && it.status != "rejected" }
                                    .forEach { f ->
                                        val bx = f.boundsX
                                        val by = f.boundsY
                                        val bw = f.boundsWidth
                                        val bh = f.boundsHeight
                                        if (bx != null && by != null && bw != null && bh != null) {
                                            val boxColor = if (f.status == "confirmed") TradieColors.Stormwater else TradieColors.Water
                                            drawRect(
                                                color = boxColor.copy(alpha = 0.14f),
                                                topLeft = Offset(bx * w, by * h),
                                                size = Size(bw * w, bh * h)
                                            )
                                            drawRect(
                                                color = boxColor,
                                                topLeft = Offset(bx * w, by * h),
                                                size = Size(bw * w, bh * h),
                                                style = Stroke(width = 2.dp.toPx())
                                            )
                                        }
                                    }
                            }

                            // 2) Calibration reference line & endpoints
                            val calPts = if (state.mode == MarkupMode.CALIBRATE) {
                                state.calibrationPoints
                            } else {
                                state.activeCalibration?.let { cal ->
                                    listOf(
                                        NormalizedPoint(
                                            (cal.sourcePoint1X / cal.coordinateSpaceWidth).toFloat(),
                                            (cal.sourcePoint1Y / cal.coordinateSpaceHeight).toFloat()
                                        ),
                                        NormalizedPoint(
                                            (cal.sourcePoint2X / cal.coordinateSpaceWidth).toFloat(),
                                            (cal.sourcePoint2Y / cal.coordinateSpaceHeight).toFloat()
                                        )
                                    )
                                } ?: emptyList()
                            }
                            if (calPts.size == 2) {
                                drawLine(
                                    color = Color(0xFFF97316),
                                    start = Offset(calPts[0].x * w, calPts[0].y * h),
                                    end = Offset(calPts[1].x * w, calPts[1].y * h),
                                    strokeWidth = 3.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                            }
                            calPts.forEach { pt ->
                                val c = Offset(pt.x * w, pt.y * h)
                                drawCircle(color = Color.White, radius = 9.dp.toPx(), center = c)
                                drawCircle(color = Color(0xFFF97316), radius = 6.dp.toPx(), center = c)
                            }

                            // 3) Saved polyline traces
                            state.traces.forEach { trace ->
                                val selected = state.selectedTraceId == trace.entity.id
                                val col = if (selected) TradieColors.Primary else serviceColor(trace.service)
                                val strokePx = if (selected) 5.dp.toPx() else 3.dp.toPx()
                                for (i in 1 until trace.points.size) {
                                    val p1 = trace.points[i - 1]
                                    val p2 = trace.points[i]
                                    drawLine(
                                        color = col,
                                        start = Offset(p1.x * w, p1.y * h),
                                        end = Offset(p2.x * w, p2.y * h),
                                        strokeWidth = strokePx,
                                        cap = StrokeCap.Round
                                    )
                                }
                                trace.points.forEach { pt ->
                                    val c = Offset(pt.x * w, pt.y * h)
                                    drawCircle(color = Color.White, radius = 5.dp.toPx(), center = c)
                                    drawCircle(color = col, radius = 3.5.dp.toPx(), center = c)
                                }
                            }

                            // 4) Active in-progress trace
                            if (state.mode == MarkupMode.TRACE && state.tracePoints.isNotEmpty()) {
                                val dash = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                                for (i in 1 until state.tracePoints.size) {
                                    val p1 = state.tracePoints[i - 1]
                                    val p2 = state.tracePoints[i]
                                    drawLine(
                                        color = TradieColors.Primary,
                                        start = Offset(p1.x * w, p1.y * h),
                                        end = Offset(p2.x * w, p2.y * h),
                                        strokeWidth = 3.5.dp.toPx(),
                                        pathEffect = dash,
                                        cap = StrokeCap.Round
                                    )
                                }
                                state.tracePoints.forEach { pt ->
                                    val c = Offset(pt.x * w, pt.y * h)
                                    drawCircle(color = TradieColors.Primary, radius = 6.dp.toPx(), center = c)
                                    drawCircle(color = Color.White, radius = 3.5.dp.toPx(), center = c)
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Markup Toolbar Dock
            Surface(
                color = TradieColors.Card,
                border = BorderStroke(1.dp, TradieColors.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (state.mode) {
                        MarkupMode.IDLE -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("PLAN MARKUP", style = MaterialTheme.typography.labelSmall, color = TradieColors.Primary)
                                    if (state.activeCalibration != null) {
                                        StatusPill("SCALE SET", PillTone.TEAL)
                                    } else {
                                        StatusPill("NO SCALE", PillTone.NEUTRAL)
                                    }
                                }
                                if (state.activeCalibration != null) {
                                    TextButton(onClick = { viewModel.resetCalibration() }) {
                                        Text("Reset Scale", color = TradieColors.Destructive)
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { viewModel.startCalibration() },
                                    border = BorderStroke(1.dp, TradieColors.InputBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("button_calibrate_scale")
                                ) {
                                    Icon(Icons.Rounded.Straighten, contentDescription = null, tint = TradieColors.Primary, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Calibrate", color = TradieColors.Foreground)
                                }
                                Button(
                                    onClick = { viewModel.startTrace() },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = TradieColors.Primary,
                                        contentColor = TradieColors.PrimaryForeground
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("button_trace_run")
                                ) {
                                    Icon(Icons.Rounded.Route, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Trace Run")
                                }
                            }

                            if (state.traces.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("SAVED RUNS (${state.traces.size})", style = MaterialTheme.typography.labelSmall, color = TradieColors.MutedForeground)
                                    state.traces.take(3).forEach { trace ->
                                        SavedTraceRow(
                                            trace = trace,
                                            selected = state.selectedTraceId == trace.entity.id,
                                            onSelect = { viewModel.selectTrace(trace.entity.id) },
                                            onDelete = { viewModel.deleteTrace(trace.entity.id) }
                                        )
                                    }
                                }
                            }
                        }

                        MarkupMode.CALIBRATE -> {
                            Text(
                                "Manual Calibration · ${state.calibrationPoints.size}/2 points tapped on plan",
                                style = MaterialTheme.typography.labelLarge,
                                color = TradieColors.Primary
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = distanceText,
                                    onValueChange = { distanceText = it },
                                    label = { Text("Known distance") },
                                    placeholder = { Text("e.g. 12") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = SplineSansMono),
                                    colors = tradieTextFieldColors(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("input_calibration_distance")
                                )
                                OutlinedButton(
                                    onClick = { distanceIsMetres = !distanceIsMetres },
                                    border = BorderStroke(1.dp, TradieColors.InputBorder),
                                    modifier = Modifier.height(52.dp)
                                ) {
                                    Text(if (distanceIsMetres) "m" else "mm", color = TradieColors.Primary, fontWeight = FontWeight.Bold)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { viewModel.undoLastPoint() },
                                    enabled = state.calibrationPoints.isNotEmpty()
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo point", modifier = Modifier.size(16.dp))
                                }
                                OutlinedButton(
                                    onClick = { viewModel.resetInteractionState() },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Cancel", color = TradieColors.MutedForeground)
                                }
                                Button(
                                    onClick = {
                                        viewModel.saveCalibration(
                                            distanceText = distanceText,
                                            isMetres = distanceIsMetres,
                                            spaceWidth = surfaceSize.width.toDouble(),
                                            spaceHeight = surfaceSize.height.toDouble()
                                        )
                                    },
                                    enabled = state.calibrationPoints.size == 2 && !state.isBusy,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = TradieColors.Primary,
                                        contentColor = TradieColors.PrimaryForeground
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("button_save_calibration")
                                ) {
                                    Text("Save Scale")
                                }
                            }
                        }

                        MarkupMode.TRACE -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Tap points along pipe (${state.tracePoints.size} pts)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TradieColors.Foreground
                                )
                                MonoBadge(
                                    Formatters.lengthMm(state.liveTraceLengthMm),
                                    tint = TradieColors.Primary
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { viewModel.undoLastPoint() },
                                    enabled = state.tracePoints.isNotEmpty()
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo point", modifier = Modifier.size(16.dp))
                                }
                                OutlinedButton(
                                    onClick = { viewModel.resetInteractionState() },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Cancel", color = TradieColors.MutedForeground)
                                }
                                Button(
                                    onClick = { viewModel.openTraceSaveDialog() },
                                    enabled = state.tracePoints.size >= 2,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = TradieColors.Primary,
                                        contentColor = TradieColors.PrimaryForeground
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("button_finish_trace")
                                ) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Finish")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.showTraceSaveDialog) {
        SaveTraceDialog(
            lengthMm = state.liveTraceLengthMm,
            onDismiss = { viewModel.dismissTraceSaveDialog() },
            onSave = { service, pipeSize, label, notes ->
                viewModel.saveTrace(service, pipeSize, label, notes)
            }
        )
    }

    if (state.showFindingsSheet) {
        FindingsReviewSheet(
            findings = state.findings,
            activePage = state.pageNumber,
            isBusy = state.isBusy,
            onDismiss = { viewModel.setFindingsSheetVisible(false) },
            onJumpToPage = { viewModel.setPage(it) },
            onUpdateStatus = viewModel::updateFindingStatus,
            onEditFinding = viewModel::updateFindingDetails,
            onApplyConfirmed = viewModel::applyConfirmedFindings
        )
    }
}

@Composable
private fun SavedTraceRow(
    trace: PolylineTraceDetail,
    selected: Boolean,
    onSelect: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) TradieColors.PrimaryWash else TradieColors.Secondary,
        border = BorderStroke(1.dp, if (selected) TradieColors.Primary else TradieColors.Border),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(serviceColor(trace.service))
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = trace.entity.label.ifBlank {
                        buildString {
                            append(trace.service.displayName)
                            if (trace.entity.pipeSize.isNotBlank()) append(" ${trace.entity.pipeSize}")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                    color = TradieColors.Foreground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = Formatters.lengthMm(trace.entity.lengthMm),
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = SplineSansMono),
                color = TradieColors.Primary
            )
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete trace",
                    tint = TradieColors.Destructive,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun SaveTraceDialog(
    lengthMm: Double,
    onDismiss: () -> Unit,
    onSave: (PlumbingService, String, String, String) -> Unit
) {
    var service by remember { mutableStateOf(PlumbingService.SEWER) }
    var pipeSize by remember { mutableStateOf("") }
    var label by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TradieColors.Card,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Save Trace Run", color = TradieColors.Foreground)
                MonoBadge(Formatters.lengthMm(lengthMm), tint = TradieColors.Primary)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DropdownField(
                    label = "Service *",
                    selected = service,
                    options = PlumbingService.entries,
                    optionLabel = { it.displayName },
                    onSelect = { service = it }
                )
                OutlinedTextField(
                    value = pipeSize,
                    onValueChange = { pipeSize = it },
                    label = { Text("Pipe Size (DN)") },
                    placeholder = { Text("e.g. DN100") },
                    singleLine = true,
                    colors = tradieTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Run Label") },
                    placeholder = { Text("e.g. Main sewer line") },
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
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(service, pipeSize, label, notes) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = TradieColors.Primary,
                    contentColor = TradieColors.PrimaryForeground
                ),
                modifier = Modifier.testTag("button_confirm_save_trace")
            ) {
                Text("Save Trace")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Keep Editing", color = TradieColors.MutedForeground)
            }
        }
    )
}
