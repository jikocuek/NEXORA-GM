package com.nexora.booster

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object NX {
    val Bg = Color(0xFF07040F)
    val Card2 = Color(0xFF1B1333)
    val Border = Color(0x33D9C8FF)
    var Purple by mutableStateOf(Color(0xFFA78BFF))
    var PurpleLight by mutableStateOf(Color(0xFFD9CCFF))
    val ACCENTS = listOf(
        "Ungu" to (Color(0xFFA78BFF) to Color(0xFFD9CCFF)),
        "Pink" to (Color(0xFFFF8FC7) to Color(0xFFFFD0E8)),
        "Biru" to (Color(0xFF6FB7FF) to Color(0xFFC7E3FF)),
        "Hijau" to (Color(0xFF4DE08F) to Color(0xFFBDF5D6))
    )
    fun setAccent(i: Int) {
        val a = ACCENTS.getOrNull(i) ?: ACCENTS[0]
        Purple = a.second.first
        PurpleLight = a.second.second
    }
    val Pink = Color(0xFFFF8FC7)
    val Ink = Color(0xFFF7F3FF)
    val Muted = Color(0xFFC4BCDD)
    val Green = Color(0xFF4DE08F)
    val Orange = Color(0xFFFFB84D)
    val Red = Color(0xFFFF6B7D)
    val Scrim = Brush.verticalGradient(
        listOf(Color(0xCC080412), Color(0xB3080412), Color(0xF0080412))
    )
    val BgBrush = Scrim
}

@Composable
fun NexoraTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = NX.Purple,
            background = NX.Bg,
            surface = NX.Card2,
            onBackground = NX.Ink,
            onSurface = NX.Ink
        ),
        content = { CompositionLocalProvider(LocalContentColor provides NX.Ink) { content() } }
    )
}

private val CardBrush = Brush.linearGradient(listOf(Color(0xE8261B46), Color(0xEB130B26)))
private val EdgeBrush = Brush.linearGradient(listOf(Color(0x55FFFFFF), Color(0x14FFFFFF), Color(0x2EFFFFFF)))

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    radius: Dp = 24.dp,
    onClick: (() -> Unit)? = null,
    border: Color = NX.Border,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(radius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(CardBrush)
            .then(if (border == NX.Border) Modifier.border(1.dp, EdgeBrush, shape) else Modifier.border(1.4.dp, border, shape))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        content = content
    )
}

@Composable
fun NLogo(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val p = Path().apply {
            moveTo(w * 0.20f, h * 0.74f)
            lineTo(w * 0.20f, h * 0.28f)
            lineTo(w * 0.34f, h * 0.28f)
            lineTo(w * 0.66f, h * 0.58f)
            lineTo(w * 0.66f, h * 0.28f)
            lineTo(w * 0.80f, h * 0.28f)
            lineTo(w * 0.80f, h * 0.74f)
            lineTo(w * 0.66f, h * 0.74f)
            lineTo(w * 0.34f, h * 0.44f)
            lineTo(w * 0.34f, h * 0.74f)
            close()
        }
        drawPath(p, Brush.linearGradient(listOf(Color.White, NX.Purple)))
    }
}

@Composable
fun Sparkline(values: List<Float>, color: Color, minV: Float, maxV: Float, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        if (values.size < 2) return@Canvas
        val w = size.width
        val h = size.height
        val range = (maxV - minV).coerceAtLeast(1f)
        val step = w / (values.size - 1)
        val line = Path()
        val fill = Path()
        values.forEachIndexed { i, v ->
            val x = i * step
            val y = h - ((v - minV) / range).coerceIn(0f, 1f) * h * 0.85f - h * 0.05f
            if (i == 0) {
                line.moveTo(x, y)
                fill.moveTo(x, h)
                fill.lineTo(x, y)
            } else {
                line.lineTo(x, y)
                fill.lineTo(x, y)
            }
        }
        fill.lineTo(w, h)
        fill.close()
        drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = 0.45f), Color.Transparent)))
        drawPath(line, color, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun PerfGauge(target: Int, label: String, modifier: Modifier = Modifier) {
    val animated by androidx.compose.animation.core.animateFloatAsState(
        target.toFloat(), androidx.compose.animation.core.tween(700), label = "gauge"
    )
    val percent = animated.toInt()
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 14.dp.toPx()
            val dia = size.minDimension - stroke
            val topLeft = Offset((size.width - dia) / 2f, (size.height - dia) / 2f)
            val arcSize = Size(dia, dia)
            drawArc(
                color = Color(0x1FFFFFFF), startAngle = 140f, sweepAngle = 260f, useCenter = false,
                topLeft = topLeft, size = arcSize, style = Stroke(stroke, cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.sweepGradient(listOf(NX.Purple, NX.PurpleLight, NX.Purple)),
                startAngle = 140f, sweepAngle = 260f * animated / 100f, useCenter = false,
                topLeft = topLeft, size = arcSize, style = Stroke(stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.SportsEsports, null, tint = Color(0xFFB8B8CC), modifier = Modifier.size(34.dp))
            Text("$percent%", fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text(label, fontSize = 11.sp, color = NX.Muted)
        }
    }
}

@Composable
fun SectionHeader(title: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 4.dp, height = 22.dp).clip(RoundedCornerShape(2.dp)).background(NX.Purple))
        Spacer(Modifier.width(10.dp))
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (action != null) {
            Text(
                "$action  ›", color = NX.Muted, fontSize = 14.sp,
                modifier = Modifier.clickable(onClick = onAction)
            )
        }
    }
}


/** Lencana ikon bergaya rounded-square dengan latar warna aksen lembut. */
@Composable
fun IconBadge(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, size: Dp = 44.dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).clip(RoundedCornerShape(size * 0.32f))
            .background(Brush.linearGradient(listOf(tint.copy(alpha = 0.30f), tint.copy(alpha = 0.10f)))),
        contentAlignment = Alignment.Center
    ) { Icon(icon, null, tint = tint, modifier = Modifier.size(size * 0.55f)) }
}
