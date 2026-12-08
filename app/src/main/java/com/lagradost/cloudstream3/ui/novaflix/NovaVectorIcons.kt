package com.lagradost.cloudstream3.ui.novaflix

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun NovaBackIcon(tint: Color, modifier: Modifier = Modifier.size(22.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.09f
        drawLine(tint, Offset(w * 0.82f, h * 0.5f), Offset(w * 0.20f, h * 0.5f), sw, StrokeCap.Round)
        val chevron = Path().apply {
            moveTo(w * 0.48f, h * 0.22f)
            lineTo(w * 0.20f, h * 0.50f)
            lineTo(w * 0.48f, h * 0.78f)
        }
        drawPath(chevron, tint, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun NovaCloseIcon(tint: Color, modifier: Modifier = Modifier.size(20.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.11f
        drawLine(tint, Offset(w * 0.22f, h * 0.22f), Offset(w * 0.78f, h * 0.78f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.78f, h * 0.22f), Offset(w * 0.22f, h * 0.78f), sw, StrokeCap.Round)
    }
}

@Composable
fun NovaDeleteIcon(tint: Color, modifier: Modifier = Modifier.size(18.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.09f
        drawLine(tint, Offset(w * 0.18f, h * 0.28f), Offset(w * 0.82f, h * 0.28f), sw, StrokeCap.Round)
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.36f, h * 0.14f),
            size = Size(w * 0.28f, h * 0.14f),
            cornerRadius = CornerRadius(w * 0.05f),
            style = Stroke(width = sw)
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.25f, h * 0.32f),
            size = Size(w * 0.50f, h * 0.54f),
            cornerRadius = CornerRadius(w * 0.08f),
            style = Stroke(width = sw)
        )
    }
}

@Composable
fun NovaPlayIcon(tint: Color, modifier: Modifier = Modifier.size(22.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val tri = Path().apply {
            moveTo(w * 0.24f, h * 0.16f)
            lineTo(w * 0.84f, h * 0.50f)
            lineTo(w * 0.24f, h * 0.84f)
            close()
        }
        drawPath(tri, tint)
    }
}

@Composable
fun NovaLockIcon(tint: Color, modifier: Modifier = Modifier.size(20.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.09f
        drawArc(
            color = tint,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.30f, h * 0.14f),
            size = Size(w * 0.40f, h * 0.40f),
            style = Stroke(width = sw, cap = StrokeCap.Round)
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.20f, h * 0.44f),
            size = Size(w * 0.60f, h * 0.42f),
            cornerRadius = CornerRadius(w * 0.10f),
            style = Stroke(width = sw)
        )
        drawCircle(tint, radius = w * 0.06f, center = Offset(w * 0.50f, h * 0.65f))
    }
}

@Composable
fun NovaSettingsIcon(tint: Color, modifier: Modifier = Modifier.size(20.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val sw = w * 0.09f
        drawCircle(tint, radius = w * 0.24f, center = Offset(cx, cy), style = Stroke(width = sw))
        for (i in 0 until 8) {
            val rad = (i * 45.0) * PI / 180.0
            val sx = cx + (w * 0.28f) * cos(rad).toFloat()
            val sy = cy + (h * 0.28f) * sin(rad).toFloat()
            val ex = cx + (w * 0.41f) * cos(rad).toFloat()
            val ey = cy + (h * 0.41f) * sin(rad).toFloat()
            drawLine(tint, Offset(sx, sy), Offset(ex, ey), sw, StrokeCap.Round)
        }
    }
}

@Composable
fun NovaEpisodesIcon(tint: Color, modifier: Modifier = Modifier.size(18.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.09f
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.14f, h * 0.26f),
            size = Size(w * 0.62f, h * 0.54f),
            cornerRadius = CornerRadius(w * 0.10f),
            style = Stroke(width = sw)
        )
        val backStack = Path().apply {
            moveTo(w * 0.28f, h * 0.16f)
            lineTo(w * 0.84f, h * 0.16f)
            lineTo(w * 0.84f, h * 0.68f)
        }
        drawPath(backStack, tint, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun NovaHeartIcon(filled: Boolean, tint: Color, modifier: Modifier = Modifier.size(18.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val heart = Path().apply {
            moveTo(w * 0.50f, h * 0.82f)
            cubicTo(w * 0.14f, h * 0.58f, w * 0.12f, h * 0.24f, w * 0.34f, h * 0.20f)
            cubicTo(w * 0.44f, h * 0.18f, w * 0.50f, h * 0.28f, w * 0.50f, h * 0.32f)
            cubicTo(w * 0.50f, h * 0.28f, w * 0.56f, h * 0.18f, w * 0.66f, h * 0.20f)
            cubicTo(w * 0.88f, h * 0.24f, w * 0.86f, h * 0.58f, w * 0.50f, h * 0.82f)
            close()
        }
        if (filled) drawPath(heart, tint)
        else drawPath(heart, tint, style = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
