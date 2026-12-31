package com.wakr.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
internal fun AlarmNamePill(name: String, accent: Boolean = false, enabled: Boolean = true) {
    val colors = MaterialTheme.colorScheme
    val strong = accent && enabled
    val color = when {
        strong -> colors.onPrimary
        enabled -> colors.onSurface
        else -> colors.onSurfaceVariant
    }
    val base = if (strong) colors.primary else colors.surfaceContainerHighest
    Row(Modifier.liquid(com.wakr.app.data.GlassPart.LABEL, CircleShape, base, classic = base, bright = strong)
        .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Icon(Icons.Outlined.NotificationsNone, null, Modifier.size(16.dp),
            tint = if (!strong && enabled) colors.primary else color)
        Text(name, modifier = Modifier.weight(1f, fill = false), maxLines = 1,
            overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge, color = color)
    }
}

@Composable
internal fun Horizon(modifier: Modifier, complete: Boolean = false) {
    val sun = MaterialTheme.colorScheme.primary
    val horizon = if (complete) MaterialTheme.colorScheme.onSurface else sun
    Canvas(modifier) {
        val w = size.width
        val y = size.height * .69f
        val r = minOf(y * .90f, w * .28f)
        val line = if (complete) 3.dp.toPx() else 2.dp.toPx()
        val top = Offset(w * .5f - r, y - r - if (complete) 5.dp.toPx() else 0f)
        val bounds = Size(r * 2, r * 2)
        if (complete) drawArc(sun, 180f, 180f, true, top, bounds)
        else drawArc(sun, 180f, 180f, false, top, bounds, style = Stroke(line))
        val path = Path().apply {
            moveTo(0f, y)
            if (complete) {
                lineTo(w * .36f, y)
                lineTo(w * .43f, size.height * .94f)
                lineTo(w * .5f, y)
                lineTo(w * .57f, size.height * .94f)
                lineTo(w * .64f, y)
            }
            lineTo(w, y)
        }
        drawPath(path, horizon, style = Stroke(line, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
