package com.tradietakeoff.ui.showcase

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.tradietakeoff.ui.theme.TradieColors
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Interactive Before/After wipe comparison over the detailed Harbour House A.01 floor plan.
 * Left of the handle reveals active gold pipework + numbered fixture badges; right shows the clean base plan.
 */
@Composable
fun InteractiveBeforeAfterPlan(
    state: HarbourHouseState,
    modifier: Modifier = Modifier
) {
    var split by remember { mutableFloatStateOf(0.70f) }
    var boxWidthPx by remember { mutableFloatStateOf(1f) }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFFF1EADF))
            .clipToBounds()
            .onSizeChanged { boxWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    split = (change.position.x / boxWidthPx).coerceIn(0.06f, 0.94f)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Base clean architectural CAD drawing on full canvas
            drawHarbourPlanCAD(
                dark = false,
                highlightOverlay = false,
                state = state,
                activeStep = null,
                drawDotGrid = false
            )

            // Clipped left side showing highlighted takeoff overlay
            clipRect(right = size.width * split) {
                drawHarbourPlanCAD(
                    dark = false,
                    highlightOverlay = true,
                    state = state,
                    activeStep = WizardStep.PIPEWORK,
                    drawDotGrid = false
                )
            }

            // Crisp thin vertical split line with gentle highlight halo
            val splitX = size.width * split
            drawLine(
                color = Color(0xFFFFFFFF).copy(alpha = 0.65f),
                start = Offset(splitX, 0f),
                end = Offset(splitX, size.height),
                strokeWidth = 3.dp.toPx()
            )
            drawLine(
                color = TradieColors.CreamGold.copy(alpha = 0.85f),
                start = Offset(splitX, 0f),
                end = Offset(splitX, size.height),
                strokeWidth = 1.2.dp.toPx()
            )
        }

        // White/cream circular `< >` drag handle
        val handleSize = 36.dp
        Surface(
            shape = CircleShape,
            color = Color(0xFFFAF5EC).copy(alpha = 0.95f),
            shadowElevation = 5.dp,
            border = BorderStroke(1.dp, TradieColors.CreamGold.copy(alpha = 0.65f)),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset {
                    val halfPx = handleSize.toPx() / 2f
                    IntOffset(x = ((boxWidthPx * split) - halfPx).roundToInt(), y = 0)
                }
                .size(handleSize)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Code,
                    contentDescription = "Drag to compare floor plan and takeoff overlay",
                    tint = TradieColors.CreamInk,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/**
 * Reusable Harbour House A.01 architectural CAD plan renderer used inside the Wizard modal.
 */
@Composable
fun HarbourHousePlanCanvas(
    state: HarbourHouseState,
    activeStep: WizardStep?,
    dark: Boolean = true,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (dark) Color(0xFF0A0908) else Color(0xFFF1EADF))
            .clipToBounds()
    ) {
        drawHarbourPlanCAD(
            dark = dark,
            highlightOverlay = true,
            state = state,
            activeStep = activeStep,
            drawDotGrid = dark
        )
    }
}

/**
 * Intricate tilted architectural CAD floor-plan backdrop used behind the Hero,
 * cream Takeoff header, and translucent cream FAQ cards.
 */
@Composable
fun BlueprintBackdropCanvas(
    tint: Color,
    darkMode: Boolean = true,
    angleDeg: Float = -8f,
    pivotBiasX: Float = 0.56f,
    pivotBiasY: Float = 0.52f,
    zoom: Float = 1.18f,
    showGoldTrace: Boolean = true,
    lineAlpha: Float = 0.28f,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.clipToBounds()) {
        val w = size.width
        val h = size.height
        val lineColor = if (darkMode) Color(0xFFD6CEC0).copy(alpha = lineAlpha) else Color(0xFF5D5346).copy(alpha = lineAlpha * 0.72f)
        val gridColor = if (darkMode) Color(0xFFFFFFFF).copy(alpha = 0.045f) else Color(0xFF5D5346).copy(alpha = 0.06f)

        // Orthogonal fine graph grid
        val step = 18.dp.toPx()
        var gx = 0f
        while (gx < w) {
            drawLine(gridColor, Offset(gx, 0f), Offset(gx, h), 0.7f)
            gx += step
        }
        var gy = 0f
        while (gy < h) {
            drawLine(gridColor, Offset(0f, gy), Offset(w, gy), 0.7f)
            gy += step
        }

        withTransform({
            translate(left = w * (pivotBiasX - 0.5f), top = h * (pivotBiasY - 0.5f))
            rotate(degrees = angleDeg, pivot = Offset(w * 0.5f, h * 0.5f))
            scale(scaleX = zoom, scaleY = zoom, pivot = Offset(w * 0.5f, h * 0.5f))
        }) {
            drawHarbourArchitectureCore(
                bounds = Size(w, h),
                wallColor = lineColor,
                detailColor = lineColor.copy(alpha = lineColor.alpha * 0.65f),
                dimColor = lineColor.copy(alpha = lineColor.alpha * 0.85f),
                textArgb = if (darkMode) {
                    android.graphics.Color.argb((lineAlpha * 255 * 0.9f).roundToInt().coerceIn(20, 175), 220, 212, 196)
                } else {
                    android.graphics.Color.argb((lineAlpha * 255 * 0.75f).roundToInt().coerceIn(18, 120), 90, 80, 68)
                },
                drawGridBubbles = false,
                showGoldTrace = showGoldTrace,
                goldColor = tint
            )
        }
    }
}

private fun DrawScope.drawHarbourPlanCAD(
    dark: Boolean,
    highlightOverlay: Boolean,
    state: HarbourHouseState,
    activeStep: WizardStep?,
    drawDotGrid: Boolean
) {
    val w = size.width
    val h = size.height
    val bg = if (dark) Color(0xFF0A0908) else Color(0xFFF1EADF)
    val wallColor = if (dark) Color(0xFFEBE4D7) else Color(0xFF2E2922)
    val detailColor = if (dark) Color(0xFF8B8376) else Color(0xFF9C907E)
    val dimColor = if (dark) Color(0xFF6B6458) else Color(0xFFA79A85)
    val pipeGold = if (dark) Color(0xFFE8C882) else Color(0xFFB87924)
    val textArgb = if (dark) android.graphics.Color.rgb(214, 206, 192) else android.graphics.Color.rgb(66, 58, 46)

    drawRect(bg)

    if (drawDotGrid) {
        val spacing = 12.dp.toPx()
        var x = spacing / 2f
        while (x < w) {
            var y = spacing / 2f
            while (y < h) {
                drawCircle(Color(0xFFFFFFFF).copy(alpha = 0.08f), radius = 0.7.dp.toPx(), center = Offset(x, y))
                y += spacing
            }
            x += spacing
        }
    }

    drawHarbourArchitectureCore(
        bounds = Size(w, h),
        wallColor = wallColor,
        detailColor = detailColor,
        dimColor = dimColor,
        textArgb = textArgb,
        drawGridBubbles = true,
        showGoldTrace = false,
        goldColor = pipeGold
    )

    if (!highlightOverlay) return

    val dLeft = w * 0.145f
    val dTop = h * 0.19f
    val bW = w * 0.71f
    val bH = h * 0.65f
    val gridBX = dLeft + bW * 0.36f
    val gridCX = dLeft + bW * 0.66f

    // Highlighted scale dimension span when Scale step is active
    if (activeStep == WizardStep.SCALE) {
        val spanStart = Offset(dLeft, h * 0.132f)
        val spanEnd = Offset(if (state.selectedScaleMm == 6000) gridBX else gridCX, h * 0.132f)
        drawLine(pipeGold, spanStart, spanEnd, 2.4.dp.toPx())
        drawCircle(pipeGold, 3.2.dp.toPx(), spanStart)
        drawCircle(pipeGold, 3.2.dp.toPx(), spanEnd)

        val pillText = if (state.selectedScaleMm == 6000) "6,000 mm" else "6,200 mm"
        drawLabelPill(
            text = pillText,
            center = Offset((spanStart.x + spanEnd.x) / 2f, h * 0.082f),
            bgColor = Color(0xFFF3DFAF),
            borderColor = Color(0xFFCFA75E),
            textColor = android.graphics.Color.rgb(20, 16, 10)
        )
    }

    // Highlighted gold pipework trace across wet core -> kitchen
    val runPath = Path().apply {
        moveTo(dLeft + bW * 0.44f, dTop + bH * 0.18f)
        lineTo(dLeft + bW * 0.44f, dTop + bH * 0.47f)
        lineTo(dLeft + bW * 0.59f, dTop + bH * 0.47f)
        lineTo(dLeft + bW * 0.59f, dTop + bH * 0.25f)
        lineTo(dLeft + bW * 0.80f, dTop + bH * 0.25f)
    }
    val glowAlpha = if (activeStep == WizardStep.PIPEWORK || activeStep == null) 0.30f else 0.16f
    drawPath(runPath, pipeGold.copy(alpha = glowAlpha), style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(runPath, pipeGold, style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))

    // Length badge pill
    drawLabelPill(
        text = "${"%.2f".format(state.measuredRunM)} m",
        center = Offset(dLeft + bW * 0.61f, dTop + bH * 0.56f),
        bgColor = if (dark) Color(0xFF2B2213) else Color(0xFFFAF2E3),
        borderColor = pipeGold,
        textColor = if (dark) android.graphics.Color.rgb(245, 228, 190) else android.graphics.Color.rgb(34, 26, 14)
    )

    // Numbered fixture pins (1–6)
    state.fixtures.forEach { fx ->
        val pt = Offset(dLeft + bW * ((fx.normX - 0.12f) / 0.76f), dTop + bH * ((fx.normY - 0.10f) / 0.68f))
        val active = fx.selected
        val r = if (activeStep == WizardStep.FIXTURES && active) 9.8.dp.toPx() else 8.2.dp.toPx()
        if (active && activeStep == WizardStep.FIXTURES) {
            drawCircle(pipeGold.copy(alpha = 0.28f), radius = r * 1.45f, center = pt)
        }
        drawCircle(
            color = if (active) pipeGold else if (dark) Color(0xFF2A261E) else Color(0xFFC5B9A4),
            radius = r,
            center = pt
        )
        drawCircle(
            color = if (dark) Color(0xFF0F0E0B) else Color(0xFFF6EFE2),
            radius = r,
            center = pt,
            style = Stroke(width = 1.2.dp.toPx())
        )
        val numPaint = android.graphics.Paint().apply {
            color = if (active) android.graphics.Color.rgb(20, 16, 10) else android.graphics.Color.rgb(128, 118, 102)
            textSize = r * 1.15f
            textAlign = android.graphics.Paint.Align.CENTER
            isAntiAlias = true
            isFakeBoldText = true
        }
        val dy = -(numPaint.descent() + numPaint.ascent()) / 2f
        drawContext.canvas.nativeCanvas.drawText(fx.id.toString(), pt.x, pt.y + dy, numPaint)
    }
}

private fun DrawScope.drawHarbourArchitectureCore(
    bounds: Size,
    wallColor: Color,
    detailColor: Color,
    dimColor: Color,
    textArgb: Int,
    drawGridBubbles: Boolean,
    showGoldTrace: Boolean,
    goldColor: Color
) {
    val w = bounds.width
    val h = bounds.height
    val dLeft = w * 0.145f
    val dTop = h * 0.19f
    val bW = w * 0.71f
    val bH = h * 0.65f
    val wallStroke = 2.1.dp.toPx()
    val thin = 0.85.dp.toPx()

    val gridAX = dLeft
    val gridBX = dLeft + bW * 0.36f
    val gridCX = dLeft + bW * 0.66f
    val gridDX = dLeft + bW
    val row1Y = dTop
    val row2Y = dTop + bH * 0.56f
    val row3Y = dTop + bH

    // Outer dimension lines with architectural diagonal slash ticks
    val dimTopY = h * 0.132f
    val dimBotY = h * 0.90f
    val dimRightX = w * 0.905f
    val tick = 3.2.dp.toPx()

    val topXs = listOf(gridAX, dLeft + bW * 0.24f, gridBX, dLeft + bW * 0.54f, gridCX, dLeft + bW * 0.85f, gridDX)
    val topLabels = listOf("2,800", "1,200", "2,200", "1,800", "2,400", "1,400")
    val botXs = listOf(gridAX, gridBX, dLeft + bW * 0.54f, gridCX, gridDX)
    val botLabels = listOf("4,400", "2,600", "1,200", "3,600")
    val rightYs = listOf(row1Y, row2Y, row3Y)
    val rightLabels = listOf("3,500", "2,940")

    val dimPaint = android.graphics.Paint().apply {
        color = textArgb
        textSize = (w * 0.017f).coerceIn(9f, 15f)
        textAlign = android.graphics.Paint.Align.CENTER
        isAntiAlias = true
        typeface = android.graphics.Typeface.MONOSPACE
    }
    val roomPaint = android.graphics.Paint().apply {
        color = textArgb
        textSize = (w * 0.020f).coerceIn(10f, 18f)
        isAntiAlias = true
        typeface = android.graphics.Typeface.MONOSPACE
    }

    drawLine(dimColor, Offset(gridAX, dimTopY), Offset(gridDX, dimTopY), thin * 0.9f)
    topXs.forEach { tx ->
        drawLine(dimColor, Offset(tx - tick, dimTopY + tick), Offset(tx + tick, dimTopY - tick), thin)
        drawLine(dimColor.copy(alpha = dimColor.alpha * 0.35f), Offset(tx, dimTopY), Offset(tx, row1Y), thin * 0.6f)
    }
    topLabels.forEachIndexed { idx, txt ->
        val mx = (topXs[idx] + topXs[idx + 1]) / 2f
        drawContext.canvas.nativeCanvas.drawText(txt, mx, dimTopY - 3.dp.toPx(), dimPaint)
    }

    drawLine(dimColor, Offset(gridAX, dimBotY), Offset(gridDX, dimBotY), thin * 0.9f)
    botXs.forEach { bx ->
        drawLine(dimColor, Offset(bx - tick, dimBotY + tick), Offset(bx + tick, dimBotY - tick), thin)
    }
    botLabels.forEachIndexed { idx, txt ->
        val mx = (botXs[idx] + botXs[idx + 1]) / 2f
        drawContext.canvas.nativeCanvas.drawText(txt, mx, dimBotY + dimPaint.textSize + 2.dp.toPx(), dimPaint)
    }

    drawLine(dimColor, Offset(dimRightX, row1Y), Offset(dimRightX, row3Y), thin * 0.9f)
    rightYs.forEach { ry ->
        drawLine(dimColor, Offset(dimRightX - tick, ry + tick), Offset(dimRightX + tick, ry - tick), thin)
    }
    rightLabels.forEachIndexed { idx, txt ->
        val my = (rightYs[idx] + rightYs[idx + 1]) / 2f
        drawContext.canvas.nativeCanvas.save()
        drawContext.canvas.nativeCanvas.rotate(90f, dimRightX + 4.dp.toPx(), my)
        drawContext.canvas.nativeCanvas.drawText(txt, dimRightX + 4.dp.toPx(), my, dimPaint)
        drawContext.canvas.nativeCanvas.restore()
    }

    if (drawGridBubbles) {
        val br = 6.2.dp.toPx()
        val bubblePaint = android.graphics.Paint().apply {
            color = textArgb
            textSize = br * 1.15f
            textAlign = android.graphics.Paint.Align.CENTER
            isAntiAlias = true
            typeface = android.graphics.Typeface.MONOSPACE
        }
        val bdy = -(bubblePaint.descent() + bubblePaint.ascent()) / 2f
        listOf("A" to gridAX, "B" to gridBX, "C" to gridCX, "D" to gridDX).forEach { (lbl, bx) ->
            drawCircle(dimColor, br, Offset(bx, h * 0.055f), style = Stroke(thin))
            drawContext.canvas.nativeCanvas.drawText(lbl, bx, h * 0.055f + bdy, bubblePaint)
        }
        listOf("1" to row1Y, "2" to row2Y, "3" to row3Y).forEach { (lbl, by) ->
            drawCircle(dimColor, br, Offset(w * 0.068f, by), style = Stroke(thin))
            drawContext.canvas.nativeCanvas.drawText(lbl, w * 0.068f, by + bdy, bubblePaint)
        }
    }

    // Thick architectural exterior perimeter
    drawRect(wallColor, Offset(dLeft, dTop), Size(bW, bH), style = Stroke(wallStroke))

    // Interior partition walls
    val bathMidY = dTop + bH * 0.44f
    val stairSplitX = dLeft + bW * 0.54f
    drawLine(wallColor, Offset(gridBX, dTop), Offset(gridBX, dTop + bH), wallStroke * 0.85f)
    drawLine(wallColor, Offset(gridCX, dTop), Offset(gridCX, dTop + bH * 0.62f), wallStroke * 0.85f)
    drawLine(wallColor, Offset(dLeft, row2Y), Offset(gridBX, row2Y), wallStroke * 0.7f)
    drawLine(wallColor, Offset(gridBX, bathMidY), Offset(gridCX, bathMidY), wallStroke * 0.7f)
    drawLine(wallColor, Offset(stairSplitX, dTop), Offset(stairSplitX, bathMidY), wallStroke * 0.7f)

    // Door swing arcs
    drawArc(
        detailColor,
        startAngle = 0f,
        sweepAngle = 90f,
        useCenter = true,
        topLeft = Offset(gridBX - bW * 0.06f, dTop + bH * 0.44f),
        size = Size(bW * 0.12f, bH * 0.18f),
        style = Stroke(thin * 0.85f)
    )
    drawArc(
        detailColor,
        startAngle = 180f,
        sweepAngle = 90f,
        useCenter = true,
        topLeft = Offset(gridCX - bW * 0.05f, dTop + bH * 0.58f),
        size = Size(bW * 0.11f, bH * 0.17f),
        style = Stroke(thin * 0.85f)
    )

    // Bedroom 01: King bed + 2 pillows + side tables + wardrobe
    val bedX = dLeft + bW * 0.03f
    val bedY = dTop + bH * 0.09f
    drawRoundRect(detailColor, Offset(bedX, bedY), Size(bW * 0.21f, bH * 0.30f), CornerRadius(3.dp.toPx()), style = Stroke(thin))
    drawRoundRect(detailColor, Offset(bedX + bW * 0.01f, bedY + bH * 0.03f), Size(bW * 0.045f, bH * 0.10f), CornerRadius(2.dp.toPx()), style = Stroke(thin))
    drawRoundRect(detailColor, Offset(bedX + bW * 0.01f, bedY + bH * 0.17f), Size(bW * 0.045f, bH * 0.10f), CornerRadius(2.dp.toPx()), style = Stroke(thin))
    drawLine(detailColor, Offset(bedX + bW * 0.075f, bedY), Offset(bedX + bW * 0.075f, bedY + bH * 0.30f), thin * 0.7f)
    // Wardrobe hatching
    drawRect(detailColor, Offset(gridBX - bW * 0.07f, dTop + bH * 0.06f), Size(bW * 0.06f, bH * 0.36f), style = Stroke(thin))

    // Deck slats + patio plants
    val deckLeft = dLeft + 2f
    val deckTop = row2Y + 2f
    val deckW = (gridBX - dLeft) - 4f
    val deckH = (row3Y - row2Y) - 4f
    for (i in 1..14) {
        val sx = deckLeft + deckW * (i / 15f)
        drawLine(detailColor.copy(alpha = detailColor.alpha * 0.45f), Offset(sx, deckTop), Offset(sx, deckTop + deckH), thin * 0.65f)
    }
    drawPlantSymbol(Offset(dLeft + bW * 0.07f, row2Y + bH * 0.18f), bW * 0.04f, detailColor, thin)
    drawPlantSymbol(Offset(dLeft + bW * 0.25f, row2Y + bH * 0.31f), bW * 0.035f, detailColor, thin)

    // Bath floor tile grid + tub + toilet + vanity
    for (i in 1..4) {
        val tx = gridBX + (stairSplitX - gridBX) * (i / 5f)
        drawLine(detailColor.copy(alpha = detailColor.alpha * 0.28f), Offset(tx, dTop), Offset(tx, bathMidY), thin * 0.5f)
    }
    for (j in 1..4) {
        val ty = dTop + (bathMidY - dTop) * (j / 5f)
        drawLine(detailColor.copy(alpha = detailColor.alpha * 0.28f), Offset(gridBX, ty), Offset(stairSplitX, ty), thin * 0.5f)
    }
    drawRoundRect(detailColor, Offset(gridBX + bW * 0.018f, dTop + bH * 0.035f), Size(bW * 0.065f, bH * 0.30f), CornerRadius(5.dp.toPx()), style = Stroke(thin))
    drawRoundRect(detailColor, Offset(gridBX + bW * 0.095f, dTop + bH * 0.04f), Size(bW * 0.06f, bH * 0.10f), CornerRadius(2.dp.toPx()), style = Stroke(thin))
    drawCircle(detailColor, bW * 0.018f, Offset(gridBX + bW * 0.13f, dTop + bH * 0.22f), style = Stroke(thin))

    // Ensuite + diagonal X shower void
    drawRect(detailColor, Offset(stairSplitX + bW * 0.015f, dTop + bH * 0.22f), Size(bW * 0.09f, bH * 0.19f), style = Stroke(thin))
    drawLine(detailColor, Offset(stairSplitX + bW * 0.015f, dTop + bH * 0.22f), Offset(stairSplitX + bW * 0.105f, dTop + bH * 0.41f), thin * 0.7f)
    drawLine(detailColor, Offset(stairSplitX + bW * 0.105f, dTop + bH * 0.22f), Offset(stairSplitX + bW * 0.015f, dTop + bH * 0.41f), thin * 0.7f)
    drawCircle(detailColor, bW * 0.016f, Offset(stairSplitX + bW * 0.055f, dTop + bH * 0.10f), style = Stroke(thin))

    // Hall stairs
    val stLeft = gridBX + bW * 0.04f
    val stTop = bathMidY + bH * 0.10f
    val stW = (gridCX - gridBX) - bW * 0.08f
    val stH = bH * 0.20f
    drawRect(detailColor, Offset(stLeft, stTop), Size(stW, stH), style = Stroke(thin))
    for (k in 1..9) {
        val sx = stLeft + stW * (k / 10f)
        drawLine(detailColor, Offset(sx, stTop), Offset(sx, stTop + stH), thin * 0.8f)
    }
    drawLine(detailColor, Offset(stLeft + 4f, stTop + stH / 2f), Offset(stLeft + stW - 4f, stTop + stH / 2f), thin)

    // Kitchen counters + island + 4 bar stools
    drawRect(detailColor, Offset(gridCX + bW * 0.025f, dTop + bH * 0.03f), Size(bW * 0.28f, bH * 0.09f), style = Stroke(thin))
    drawRect(detailColor, Offset(gridCX + bW * 0.06f, dTop + bH * 0.26f), Size(bW * 0.23f, bH * 0.14f), style = Stroke(thin))
    for (s in 0..3) {
        drawCircle(detailColor, bW * 0.014f, Offset(gridCX + bW * (0.09f + s * 0.055f), dTop + bH * 0.44f), style = Stroke(thin))
    }

    // Living L-sofa + coffee table + plant
    drawRect(detailColor, Offset(gridCX + bW * 0.09f, row2Y + bH * 0.09f), Size(bW * 0.22f, bH * 0.24f), style = Stroke(thin))
    drawRect(detailColor, Offset(gridCX + bW * 0.13f, row2Y + bH * 0.13f), Size(bW * 0.10f, bH * 0.11f), style = Stroke(thin * 0.8f))
    drawPlantSymbol(Offset(gridDX - bW * 0.04f, dTop + bH * 0.46f), bW * 0.036f, detailColor, thin)

    // Room labels
    drawContext.canvas.nativeCanvas.drawText("BED 01", dLeft + bW * 0.10f, dTop + bH * 0.48f, roomPaint)
    drawContext.canvas.nativeCanvas.drawText("DECK", dLeft + bW * 0.12f, row2Y + bH * 0.20f, roomPaint)
    drawContext.canvas.nativeCanvas.drawText("BATH", gridBX + bW * 0.06f, dTop + bH * 0.22f, roomPaint)
    drawContext.canvas.nativeCanvas.drawText("ENS", stairSplitX + bW * 0.035f, dTop + bH * 0.18f, roomPaint)
    drawContext.canvas.nativeCanvas.drawText("HALL", gridBX + bW * 0.13f, bathMidY + bH * 0.05f, roomPaint)
    drawContext.canvas.nativeCanvas.drawText("KITCHEN", gridCX + bW * 0.10f, dTop + bH * 0.21f, roomPaint)
    drawContext.canvas.nativeCanvas.drawText("LIVING", gridCX + bW * 0.12f, row2Y + bH * 0.30f, roomPaint)

    if (showGoldTrace) {
        val trace = Path().apply {
            moveTo(gridBX + bW * 0.08f, dTop + bH * 0.16f)
            lineTo(gridBX + bW * 0.08f, bathMidY + bH * 0.04f)
            lineTo(gridCX + bW * 0.20f, bathMidY + bH * 0.04f)
            lineTo(gridCX + bW * 0.20f, dTop + bH * 0.20f)
        }
        drawPath(trace, goldColor.copy(alpha = 0.25f), style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(trace, goldColor.copy(alpha = 0.72f), style = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(goldColor.copy(alpha = 0.85f), 3.4.dp.toPx(), Offset(gridBX + bW * 0.08f, dTop + bH * 0.16f))
        drawCircle(goldColor.copy(alpha = 0.85f), 3.4.dp.toPx(), Offset(gridBX + bW * 0.08f, bathMidY + bH * 0.04f))
        drawCircle(goldColor.copy(alpha = 0.85f), 3.4.dp.toPx(), Offset(gridCX + bW * 0.20f, dTop + bH * 0.20f))
    }
}

private fun DrawScope.drawPlantSymbol(center: Offset, radius: Float, color: Color, stroke: Float) {
    drawCircle(color.copy(alpha = color.alpha * 0.7f), radius, center, style = Stroke(stroke))
    for (i in 0 until 8) {
        val ang = i * (Math.PI / 4.0)
        val end = Offset(center.x + (radius * cos(ang)).toFloat(), center.y + (radius * sin(ang)).toFloat())
        drawLine(color.copy(alpha = color.alpha * 0.65f), center, end, stroke * 0.7f)
    }
}

private fun DrawScope.drawLabelPill(
    text: String,
    center: Offset,
    bgColor: Color,
    borderColor: Color,
    textColor: Int
) {
    val paint = android.graphics.Paint().apply {
        color = textColor
        textSize = (size.width * 0.029f).coerceIn(16f, 26f)
        textAlign = android.graphics.Paint.Align.CENTER
        isAntiAlias = true
        isFakeBoldText = true
        typeface = android.graphics.Typeface.MONOSPACE
    }
    val textW = paint.measureText(text)
    val padH = 9.dp.toPx()
    val padV = 4.5.dp.toPx()
    val pillW = textW + padH * 2
    val pillH = paint.textSize + padV * 1.9f
    val topLeft = Offset(center.x - pillW / 2f, center.y - pillH / 2f)

    drawRoundRect(bgColor, topLeft, Size(pillW, pillH), CornerRadius(5.dp.toPx()))
    drawRoundRect(borderColor, topLeft, Size(pillW, pillH), CornerRadius(5.dp.toPx()), style = Stroke(1.1.dp.toPx()))
    val dy = -(paint.descent() + paint.ascent()) / 2f
    drawContext.canvas.nativeCanvas.drawText(text, center.x, center.y + dy, paint)
}

/**
 * Automated two-stage multi-service pipework CAD renderer matching "Follow the pipework."
 * Stage 1 builds architectural walls/grid; Stage 2 traces service pipes with glowing tip heads.
 * Supports smooth animated Zoom labels, Detail view, and touch panning while zoomed in.
 */
@Composable
fun PipeworkDrawingCanvas(
    drawingId: String,
    progress: Float,
    zoomLabels: Boolean,
    detailView: Boolean,
    modifier: Modifier = Modifier
) {
    val targetZoom = when {
        detailView -> 2.15f
        zoomLabels -> 1.65f
        else -> 1f
    }
    val zoomScale by animateFloatAsState(targetValue = targetZoom, animationSpec = tween(420), label = "pipe_zoom")
    var panX by remember(drawingId, zoomLabels, detailView) { mutableFloatStateOf(0f) }
    var panY by remember(drawingId, zoomLabels, detailView) { mutableFloatStateOf(0f) }

    LaunchedEffect(drawingId, zoomLabels, detailView) {
        if (!zoomLabels && !detailView) {
            panX = 0f
            panY = 0f
        }
    }

    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF0A0A09))
            .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)), RoundedCornerShape(10.dp))
            .clipToBounds()
            .then(
                if (zoomLabels || detailView) {
                    Modifier.pointerInput(drawingId, zoomLabels, detailView) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val maxPan = 180f
                            panX = (panX + dragAmount.x).coerceIn(-maxPan, maxPan)
                            panY = (panY + dragAmount.y).coerceIn(-maxPan, maxPan)
                        }
                    }
                } else Modifier
            )
    ) {
        val w = size.width
        val h = size.height
        val pivot = when {
            detailView && drawingId == "below_ground" -> Offset(w * 0.56f, h * 0.52f)
            detailView && drawingId == "water_gas" -> Offset(w * 0.45f, h * 0.62f)
            zoomLabels -> Offset(w * 0.30f, h * 0.34f)
            else -> Offset(w * 0.5f, h * 0.5f)
        }
        withTransform({
            translate(left = panX, top = panY)
            scale(scaleX = zoomScale, scaleY = zoomScale, pivot = pivot)
        }) {
            when (drawingId) {
                "commercial" -> drawCommercialHydraulics(progress)
                "residential" -> drawResidentialServices(progress)
                "water_gas" -> drawUnitsWaterGas(progress)
                "townhouses" -> drawTownhousesIsometric(progress)
                else -> drawBelowGroundDrainage(progress)
            }
        }
    }
}

private fun DrawScope.drawProgressLine(
    color: Color,
    start: Offset,
    end: Offset,
    progress: Float,
    strokePx: Float,
    glowTip: Boolean = true
) {
    val p = progress.coerceIn(0f, 1f)
    if (p <= 0f) return
    val cur = Offset(start.x + (end.x - start.x) * p, start.y + (end.y - start.y) * p)
    drawLine(color, start, cur, strokeWidth = strokePx, cap = StrokeCap.Round)
    if (glowTip && p in 0.04f..0.97f) {
        drawCircle(color.copy(alpha = 0.32f), radius = strokePx * 2.5f, center = cur)
        drawCircle(Color.White.copy(alpha = 0.90f), radius = strokePx * 0.9f, center = cur)
    }
}

private fun DrawScope.drawCommercialHydraulics(progress: Float) {
    val w = size.width
    val h = size.height
    val baseAlpha = (progress * 3.2f).coerceIn(0.2f, 1f)
    val outline = Color(0xFF565146).copy(alpha = baseAlpha)
    val pipeProg = ((progress - 0.14f) / 0.86f).coerceIn(0f, 1f)
    val labelPaint = android.graphics.Paint().apply {
        color = android.graphics.Color.argb((210 * baseAlpha).roundToInt(), 196, 188, 174)
        textSize = (w * 0.022f).coerceIn(11f, 20f)
        isAntiAlias = true
        typeface = android.graphics.Typeface.MONOSPACE
    }

    drawRect(outline, Offset(w * 0.04f, h * 0.08f), Size(w * 0.92f, h * 0.84f), style = Stroke(1.dp.toPx()))
    drawContext.canvas.nativeCanvas.drawText("SHOPPING CENTRE  HYDRAULICS", w * 0.07f, h * 0.155f, labelPaint)
    drawContext.canvas.nativeCanvas.drawText("H-101", w * 0.86f, h * 0.155f, labelPaint)

    val bays = 8
    val startX = w * 0.075f
    val bayW = (w * 0.85f) / bays
    for (i in 0 until bays) {
        val bx = startX + i * bayW
        drawRect(outline, Offset(bx, h * 0.24f), Size(bayW - 3f, h * 0.56f), style = Stroke(0.85.dp.toPx()))
        drawRect(outline.copy(alpha = outline.alpha * 0.5f), Offset(bx + bayW * 0.14f, h * 0.44f), Size(bayW * 0.68f, h * 0.14f), style = Stroke(0.6.dp.toPx()))
        drawContext.canvas.nativeCanvas.drawText("T0${i + 1}", bx + 5f, h * 0.32f, labelPaint)

        val bProg = ((pipeProg * 1.45f) - i * 0.07f).coerceIn(0f, 1f)
        val cx = bx + bayW * 0.28f
        drawProgressLine(TradieColors.ColdWater, Offset(cx, h * 0.56f), Offset(cx, h * 0.37f), bProg, 1.7.dp.toPx())
        drawProgressLine(TradieColors.HotWater, Offset(cx + 7f, h * 0.60f), Offset(cx + 7f, h * 0.40f), bProg, 1.7.dp.toPx())
        drawProgressLine(TradieColors.Gas, Offset(cx + 14f, h * 0.64f), Offset(cx + 14f, h * 0.43f), bProg, 1.5.dp.toPx())
        drawProgressLine(TradieColors.Sewer, Offset(cx + 21f, h * 0.70f), Offset(cx + 21f, h * 0.47f), bProg, 2.1.dp.toPx())
        drawProgressLine(TradieColors.Vent, Offset(cx + 27f, h * 0.70f), Offset(cx + 27f, h * 0.28f), bProg, 1.3.dp.toPx())
    }
    drawProgressLine(TradieColors.ColdWater, Offset(w * 0.055f, h * 0.56f), Offset(w * 0.945f, h * 0.56f), pipeProg, 2.3.dp.toPx())
    drawProgressLine(TradieColors.HotWater, Offset(w * 0.055f, h * 0.60f), Offset(w * 0.945f, h * 0.60f), pipeProg, 2.3.dp.toPx())
    drawProgressLine(TradieColors.Gas, Offset(w * 0.055f, h * 0.64f), Offset(w * 0.945f, h * 0.64f), pipeProg, 1.9.dp.toPx())
    drawProgressLine(TradieColors.Sewer, Offset(w * 0.055f, h * 0.70f), Offset(w * 0.945f, h * 0.70f), pipeProg, 2.7.dp.toPx())
}

private fun DrawScope.drawResidentialServices(progress: Float) {
    val w = size.width
    val h = size.height
    val baseAlpha = (progress * 3.0f).coerceIn(0.25f, 1f)
    val outline = Color(0xFF9C9486).copy(alpha = 0.72f * baseAlpha)
    val soft = Color(0xFF565045).copy(alpha = baseAlpha)
    val p1 = ((progress - 0.12f) * 1.4f).coerceIn(0f, 1f)
    val p2 = ((progress - 0.35f) * 1.55f).coerceIn(0f, 1f)

    drawRect(outline, Offset(w * 0.07f, h * 0.13f), Size(w * 0.86f, h * 0.74f), style = Stroke(1.6.dp.toPx()))
    drawLine(outline, Offset(w * 0.34f, h * 0.13f), Offset(w * 0.34f, h * 0.87f), 1.2.dp.toPx())
    drawLine(outline, Offset(w * 0.65f, h * 0.13f), Offset(w * 0.65f, h * 0.87f), 1.2.dp.toPx())
    drawLine(outline, Offset(w * 0.34f, h * 0.52f), Offset(w * 0.65f, h * 0.52f), 1.dp.toPx())
    // Fixture outlines
    drawRoundRect(soft, Offset(w * 0.37f, h * 0.18f), Size(w * 0.09f, h * 0.24f), CornerRadius(4.dp.toPx()), style = Stroke(0.9.dp.toPx()))
    drawRect(soft, Offset(w * 0.10f, h * 0.17f), Size(w * 0.19f, h * 0.10f), style = Stroke(0.9.dp.toPx()))
    drawCircle(soft, w * 0.018f, Offset(w * 0.54f, h * 0.28f), style = Stroke(0.9.dp.toPx()))
    drawArc(soft, 0f, 90f, true, Offset(w * 0.30f, h * 0.54f), Size(w * 0.09f, h * 0.14f), style = Stroke(0.8.dp.toPx()))

    val labelPaint = android.graphics.Paint().apply {
        color = android.graphics.Color.argb((215 * baseAlpha).roundToInt(), 202, 194, 180)
        textSize = (w * 0.024f).coerceIn(12f, 20f)
        isAntiAlias = true
        typeface = android.graphics.Typeface.MONOSPACE
    }
    drawContext.canvas.nativeCanvas.drawText("KITCHEN", w * 0.12f, h * 0.49f, labelPaint)
    drawContext.canvas.nativeCanvas.drawText("BATH", w * 0.47f, h * 0.35f, labelPaint)
    drawContext.canvas.nativeCanvas.drawText("LDRY", w * 0.44f, h * 0.70f, labelPaint)
    drawContext.canvas.nativeCanvas.drawText("BED 1", w * 0.73f, h * 0.50f, labelPaint)

    drawProgressLine(TradieColors.ColdWater, Offset(w * 0.09f, h * 0.75f), Offset(w * 0.56f, h * 0.75f), p1, 2.2.dp.toPx())
    drawProgressLine(TradieColors.ColdWater, Offset(w * 0.48f, h * 0.75f), Offset(w * 0.48f, h * 0.23f), p2, 2.2.dp.toPx())
    drawProgressLine(TradieColors.HotWater, Offset(w * 0.09f, h * 0.79f), Offset(w * 0.53f, h * 0.79f), p1, 2.2.dp.toPx())
    drawProgressLine(TradieColors.HotWater, Offset(w * 0.51f, h * 0.79f), Offset(w * 0.51f, h * 0.25f), p2, 2.2.dp.toPx())
    drawProgressLine(TradieColors.Gas, Offset(w * 0.09f, h * 0.26f), Offset(w * 0.32f, h * 0.26f), p1, 2.dp.toPx())
    drawProgressLine(TradieColors.Sewer, Offset(w * 0.44f, h * 0.28f), Offset(w * 0.44f, h * 0.89f), p2, 2.6.dp.toPx())
    drawProgressLine(TradieColors.Sewer, Offset(w * 0.20f, h * 0.89f), Offset(w * 0.63f, h * 0.89f), p2, 2.6.dp.toPx())
}

private fun DrawScope.drawUnitsWaterGas(progress: Float) {
    val w = size.width
    val h = size.height
    val baseAlpha = (progress * 3.0f).coerceIn(0.25f, 1f)
    val outline = Color(0xFF565146).copy(alpha = baseAlpha)
    val pipeProg = ((progress - 0.12f) / 0.88f).coerceIn(0f, 1f)
    val labelPaint = android.graphics.Paint().apply {
        color = android.graphics.Color.argb((215 * baseAlpha).roundToInt(), 198, 190, 176)
        textSize = (w * 0.021f).coerceIn(11f, 18f)
        isAntiAlias = true
        typeface = android.graphics.Typeface.MONOSPACE
    }

    drawRect(outline, Offset(w * 0.04f, h * 0.08f), Size(w * 0.92f, h * 0.84f), style = Stroke(1.dp.toPx()))
    drawContext.canvas.nativeCanvas.drawText("Multi-unit plumbing and gas", w * 0.07f, h * 0.13f, labelPaint)
    drawContext.canvas.nativeCanvas.drawText("H-103", w * 0.86f, h * 0.13f, labelPaint)

    for (row in 0..1) {
        for (col in 0..2) {
            val ux = w * (0.07f + col * 0.295f)
            val uy = h * (0.17f + row * 0.46f)
            drawRect(outline, Offset(ux, uy), Size(w * 0.265f, h * 0.25f), style = Stroke(0.9.dp.toPx()))
            val num = 101 + row * 3 + col
            drawContext.canvas.nativeCanvas.drawText("UNIT $num", ux + 7f, uy + h * 0.065f, labelPaint)

            val bp = ((pipeProg * 1.45f) - (row * 0.16f + col * 0.09f)).coerceIn(0f, 1f)
            val targetYBase = if (row == 0) uy + h * 0.25f else uy
            drawProgressLine(TradieColors.ColdWater, Offset(ux + w * 0.045f, targetYBase), Offset(ux + w * 0.045f, h * 0.47f), bp, 1.8.dp.toPx())
            drawProgressLine(TradieColors.HotWater, Offset(ux + w * 0.088f, targetYBase), Offset(ux + w * 0.088f, h * 0.50f), bp, 1.8.dp.toPx())
            drawProgressLine(TradieColors.Gas, Offset(ux + w * 0.132f, targetYBase), Offset(ux + w * 0.132f, h * 0.53f), bp, 1.6.dp.toPx())
            drawProgressLine(TradieColors.Sewer, Offset(ux + w * 0.180f, targetYBase), Offset(ux + w * 0.180f, h * 0.56f), bp, 2.2.dp.toPx())
            drawProgressLine(TradieColors.Rainwater, Offset(ux + w * 0.228f, targetYBase), Offset(ux + w * 0.228f, h * 0.59f), bp, 1.6.dp.toPx())
        }
    }
    drawProgressLine(TradieColors.ColdWater, Offset(w * 0.05f, h * 0.47f), Offset(w * 0.95f, h * 0.47f), pipeProg, 2.2.dp.toPx())
    drawProgressLine(TradieColors.HotWater, Offset(w * 0.05f, h * 0.50f), Offset(w * 0.95f, h * 0.50f), pipeProg, 2.2.dp.toPx())
    drawProgressLine(TradieColors.Gas, Offset(w * 0.05f, h * 0.53f), Offset(w * 0.95f, h * 0.53f), pipeProg, 1.9.dp.toPx())
    drawProgressLine(TradieColors.Sewer, Offset(w * 0.05f, h * 0.56f), Offset(w * 0.95f, h * 0.56f), pipeProg, 2.6.dp.toPx())
    drawProgressLine(TradieColors.Rainwater, Offset(w * 0.05f, h * 0.59f), Offset(w * 0.95f, h * 0.59f), pipeProg, 2.0.dp.toPx())
}

private fun DrawScope.drawTownhousesIsometric(progress: Float) {
    val w = size.width
    val h = size.height
    val wire = Color(0xFFB3A997).copy(alpha = 0.72f)
    val wireSoft = Color(0xFF756D5E).copy(alpha = 0.48f)
    val ox = w * 0.20f
    val oy = h * 0.62f
    val dx = w * 0.175f
    val dy = -h * 0.145f

    for (i in 0..2) {
        val wp = ((progress * 1.9f) - i * 0.18f).coerceIn(0f, 1f)
        val sp = ((progress - 0.34f) * 1.55f - i * 0.10f).coerceIn(0f, 1f)

        val bx = ox + i * dx * 0.76f
        val by = oy + i * h * 0.058f
        val bw = dx * 0.80f
        val bh = h * 0.32f
        val depthX = w * 0.20f
        val depthY = dy * 0.96f

        val a = Offset(bx, by)
        val b = Offset(bx + bw, by + h * 0.04f)
        val c = Offset(bx, by - bh)
        val d = Offset(b.x, b.y - bh)
        val e = Offset(a.x + depthX, a.y + depthY)
        val f = Offset(c.x + depthX, c.y + depthY)
        val g = Offset(d.x + depthX, d.y + depthY)
        // Mid floor slab line
        val m1 = Offset(a.x, a.y - bh * 0.50f)
        val m2 = Offset(b.x, b.y - bh * 0.50f)
        val m3 = Offset(e.x, e.y - bh * 0.50f)

        listOf(a to b, a to c, b to d, c to d, c to f, d to g, f to g, a to e, e to f).forEach { (s, t) ->
            drawProgressLine(wire, s, t, wp, 1.15.dp.toPx(), glowTip = wp < 0.95f)
        }
        listOf(m1 to m2, m1 to m3).forEach { (s, t) ->
            drawProgressLine(wireSoft, s, t, wp, 0.85.dp.toPx(), glowTip = false)
        }

        // Service risers inside each townhouse tracing sequentially after wireframe
        drawProgressLine(TradieColors.ColdWater, Offset(bx + bw * 0.28f, by + h * 0.02f), Offset(bx + bw * 0.28f, by - bh * 0.88f), sp, 1.9.dp.toPx())
        drawProgressLine(TradieColors.HotWater, Offset(bx + bw * 0.42f, by + h * 0.02f), Offset(bx + bw * 0.42f, by - bh * 0.88f), sp, 1.9.dp.toPx())
        drawProgressLine(TradieColors.Sewer, Offset(bx + bw * 0.58f, by + h * 0.11f), Offset(bx + bw * 0.58f, by - bh * 0.68f), sp, 2.3.dp.toPx())
        drawProgressLine(TradieColors.Gas, Offset(bx + bw * 0.16f, by + h * 0.08f), Offset(bx + bw * 0.78f, by + h * 0.11f), sp, 1.7.dp.toPx())
        drawProgressLine(TradieColors.Stormwater, Offset(bx + bw * 0.86f, by - bh * 0.90f), Offset(bx + bw * 0.86f, by + h * 0.16f), sp, 1.9.dp.toPx())
    }
}

private fun DrawScope.drawBelowGroundDrainage(progress: Float) {
    val w = size.width
    val h = size.height
    val baseAlpha = (progress * 3.0f).coerceIn(0.25f, 1f)
    val outline = Color(0xFF8B8376).copy(alpha = 0.68f * baseAlpha)
    val dash = PathEffect.dashPathEffect(floatArrayOf(9f, 7f), 0f)
    val labelPaint = android.graphics.Paint().apply {
        color = android.graphics.Color.argb((215 * baseAlpha).roundToInt(), 196, 188, 174)
        textSize = (w * 0.021f).coerceIn(11f, 18f)
        isAntiAlias = true
        typeface = android.graphics.Typeface.MONOSPACE
    }

    // Lot boundary
    drawRect(outline, Offset(w * 0.05f, h * 0.15f), Size(w * 0.90f, h * 0.70f), style = Stroke(1.dp.toPx(), pathEffect = dash))
    // House footprint + garage
    drawRect(outline, Offset(w * 0.14f, h * 0.28f), Size(w * 0.50f, h * 0.42f), style = Stroke(1.4.dp.toPx()))
    drawLine(outline, Offset(w * 0.44f, h * 0.50f), Offset(w * 0.64f, h * 0.50f), 1.dp.toPx())
    drawContext.canvas.nativeCanvas.drawText("SITE DRAINAGE PLAN", w * 0.07f, h * 0.23f, labelPaint)
    drawContext.canvas.nativeCanvas.drawText("BATH", w * 0.24f, h * 0.43f, labelPaint)
    drawContext.canvas.nativeCanvas.drawText("KITCHEN", w * 0.16f, h * 0.62f, labelPaint)
    drawContext.canvas.nativeCanvas.drawText("LAUNDRY", w * 0.46f, h * 0.44f, labelPaint)
    drawContext.canvas.nativeCanvas.drawText("GARAGE", w * 0.48f, h * 0.64f, labelPaint)
    drawContext.canvas.nativeCanvas.drawText("KERB", w * 0.87f, h * 0.34f, labelPaint)
    drawContext.canvas.nativeCanvas.drawText("DRIVEWAY", w * 0.75f, h * 0.58f, labelPaint)

    val p1 = ((progress - 0.12f) * 1.4f).coerceIn(0f, 1f)
    val p2 = ((progress - 0.36f) * 1.55f).coerceIn(0f, 1f)

    // Sanitary drainage (emerald green)
    drawProgressLine(TradieColors.Sewer, Offset(w * 0.29f, h * 0.44f), Offset(w * 0.29f, h * 0.62f), p1, 2.5.dp.toPx())
    drawProgressLine(TradieColors.Sewer, Offset(w * 0.51f, h * 0.44f), Offset(w * 0.51f, h * 0.62f), p1, 2.5.dp.toPx())
    drawProgressLine(TradieColors.Sewer, Offset(w * 0.20f, h * 0.62f), Offset(w * 0.82f, h * 0.62f), p2, 3.0.dp.toPx())
    if (p2 > 0.5f) {
        drawCircle(TradieColors.Sewer, 4.dp.toPx(), Offset(w * 0.51f, h * 0.62f))
        drawCircle(Color(0xFF0A0A09), 2.dp.toPx(), Offset(w * 0.51f, h * 0.62f))
    }

    // Stormwater (warm amber/orange to kerb matching D-201 video frame)
    val stormColor = Color(0xFFE09F4B)
    drawProgressLine(stormColor, Offset(w * 0.14f, h * 0.28f), Offset(w * 0.72f, h * 0.28f), p1, 2.2.dp.toPx())
    drawProgressLine(stormColor, Offset(w * 0.72f, h * 0.28f), Offset(w * 0.82f, h * 0.38f), p2, 2.2.dp.toPx())
    drawProgressLine(stormColor, Offset(w * 0.82f, h * 0.38f), Offset(w * 0.94f, h * 0.38f), p2, 2.6.dp.toPx())
}
