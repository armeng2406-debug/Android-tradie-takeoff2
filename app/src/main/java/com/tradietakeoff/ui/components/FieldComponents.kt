package com.tradietakeoff.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Architecture
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tradietakeoff.core.PlumbingService
import com.tradietakeoff.ui.theme.SplineSansMono
import com.tradietakeoff.ui.theme.TradieColors

enum class PillTone {
    NEUTRAL, GOLD, TEAL, RED, AMBER
}

fun serviceColor(service: PlumbingService): Color = when (service) {
    PlumbingService.SEWER -> TradieColors.Sewer
    PlumbingService.STORMWATER -> TradieColors.Stormwater
    PlumbingService.WATER -> TradieColors.Water
    PlumbingService.GAS -> TradieColors.Gas
}

@Composable
fun BrandMonogram(
    size: androidx.compose.ui.unit.Dp = 30.dp,
    modifier: Modifier = Modifier
) {
    androidx.compose.foundation.Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = (size.toPx() * 0.09f).coerceAtLeast(1.8.dp.toPx())
        val gold = TradieColors.Primary
        // Architectural double-T monogram
        drawLine(gold, androidx.compose.ui.geometry.Offset(0f, stroke / 2f), androidx.compose.ui.geometry.Offset(w * 0.92f, stroke / 2f), stroke)
        drawLine(gold, androidx.compose.ui.geometry.Offset(w * 0.30f, stroke / 2f), androidx.compose.ui.geometry.Offset(w * 0.30f, h * 0.95f), stroke)
        drawLine(gold, androidx.compose.ui.geometry.Offset(w * 0.54f, h * 0.32f), androidx.compose.ui.geometry.Offset(w * 0.92f, h * 0.32f), stroke * 0.85f)
        drawLine(gold, androidx.compose.ui.geometry.Offset(w * 0.54f, h * 0.32f), androidx.compose.ui.geometry.Offset(w * 0.54f, h * 0.78f), stroke * 0.85f)
        drawLine(gold, androidx.compose.ui.geometry.Offset(w * 0.08f, h * 0.32f), androidx.compose.ui.geometry.Offset(w * 0.08f, h * 0.56f), stroke * 0.7f)
    }
}

@Composable
fun LogoMark(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        BrandMonogram(size = 30.dp)
        Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
            Text(
                text = "TRADIE",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 2.2.sp,
                    lineHeight = 13.sp
                ),
                color = TradieColors.Foreground
            )
            Text(
                text = "TAKEOFF",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 2.2.sp,
                    lineHeight = 13.sp
                ),
                color = TradieColors.Primary
            )
        }
    }
}

@Composable
fun StatusPill(
    label: String,
    tone: PillTone = PillTone.NEUTRAL,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (tone) {
        PillTone.NEUTRAL -> TradieColors.Muted to TradieColors.MutedForeground
        PillTone.GOLD -> TradieColors.Primary to TradieColors.PrimaryForeground
        PillTone.TEAL -> TradieColors.Accent to TradieColors.AccentForeground
        PillTone.RED -> TradieColors.Destructive to TradieColors.DestructiveForeground
        PillTone.AMBER -> TradieColors.PrimaryWash to TradieColors.PrimaryBright
    }
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(fg)
        )
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SectionHeading(
    eyebrow: String? = null,
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Column(modifier = Modifier.weight(1f)) {
            if (!eyebrow.isNullOrBlank()) {
                Text(
                    text = eyebrow.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = TradieColors.Primary
                )
                Spacer(Modifier.height(3.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        if (actionLabel != null && onAction != null) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = TradieColors.Primary
                )
            }
        }
    }
}

@Composable
fun KpiCard(
    label: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = TradieColors.Card,
        border = BorderStroke(1.dp, TradieColors.Border)
    ) {
        Column {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = TradieColors.MutedForeground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = SplineSansMono,
                        fontWeight = FontWeight.Bold
                    ),
                    color = TradieColors.Foreground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(accentColor)
            )
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    message: String,
    action: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = TradieColors.Card,
        border = BorderStroke(1.dp, TradieColors.Border)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(TradieColors.Muted),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = TradieColors.Primary,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TradieColors.Foreground,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = TradieColors.MutedForeground,
                textAlign = TextAlign.Center
            )
            if (action != null) {
                Spacer(Modifier.height(18.dp))
                action()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> DropdownField(
    label: String,
    selected: T,
    options: List<T>,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = optionLabel(selected),
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            colors = tradieTextFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = TradieColors.Secondary
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = optionLabel(option),
                            color = if (option == selected) TradieColors.Primary else TradieColors.Foreground
                        )
                    },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
fun tradieTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = TradieColors.Primary,
    unfocusedBorderColor = TradieColors.InputBorder,
    focusedLabelColor = TradieColors.Primary,
    unfocusedLabelColor = TradieColors.MutedForeground,
    focusedTextColor = TradieColors.Foreground,
    unfocusedTextColor = TradieColors.Foreground,
    cursorColor = TradieColors.Primary,
    focusedContainerColor = TradieColors.Secondary,
    unfocusedContainerColor = TradieColors.Card
)

@Composable
fun MonoBadge(text: String, modifier: Modifier = Modifier, tint: Color = TradieColors.MutedForeground) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(TradieColors.Muted)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = SplineSansMono,
                fontWeight = FontWeight.Bold
            ),
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SquareIconSpacer() = Spacer(Modifier.width(8.dp))
