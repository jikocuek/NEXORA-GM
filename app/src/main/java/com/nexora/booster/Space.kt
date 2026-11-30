package com.nexora.booster

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private class Star(val x: Float, val y: Float, val r: Float, val phase: Float, val twinkle: Int, val drift: Int)

/** Latar luar angkasa: gradient, nebula, bintang berkedip, planet bercincin, bintang jatuh. Tanpa gambar/foto. */
@Composable
fun SpaceBackground(modifier: Modifier = Modifier) {
    val stars = remember {
        val rnd = Random(7)
        List(110) {
            Star(rnd.nextFloat(), rnd.nextFloat(), 0.6f + rnd.nextFloat() * 1.6f, rnd.nextFloat(), 20 + rnd.nextInt(40), 1 + rnd.nextInt(3))
        }
    }
    val tr = rememberInfiniteTransition(label = "space")
    val t = tr.animateFloat(0f, 1f, infiniteRepeatable(tween(60_000, easing = LinearEasing)), label = "t")

    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val tt = t.value
        drawRect(Brush.verticalGradient(listOf(Color(0xFF0C0622), Color(0xFF160B33), Color(0xFF07040F))))

        // nebula melayang pelan
        val a = (2 * PI * tt).toFloat()
        drawCircle(
            Brush.radialGradient(
                listOf(NX.Purple.copy(alpha = 0.30f), Color.Transparent),
                center = Offset(w * (0.25f + 0.04f * sin(a)), h * (0.30f + 0.05f * cos(a))), radius = w * 0.45f
            ),
            radius = w * 0.45f, center = Offset(w * (0.25f + 0.04f * sin(a)), h * (0.30f + 0.05f * cos(a)))
        )
        drawCircle(
            Brush.radialGradient(
                listOf(NX.Pink.copy(alpha = 0.18f), Color.Transparent),
                center = Offset(w * (0.78f + 0.03f * cos(a)), h * (0.70f + 0.04f * sin(a))), radius = w * 0.40f
            ),
            radius = w * 0.40f, center = Offset(w * (0.78f + 0.03f * cos(a)), h * (0.70f + 0.04f * sin(a)))
        )

        // bintang
        for (s in stars) {
            val x = ((s.x + tt * s.drift * 0.15f) % 1f) * w
            val y = s.y * h
            val al = 0.35f + 0.65f * (0.5f + 0.5f * sin((2 * PI * (tt * s.twinkle + s.phase)).toFloat()))
            drawCircle(Color.White.copy(alpha = al), s.r.dp.toPx() * 0.6f, Offset(x, y))
        }

        // planet bercincin di pojok kanan bawah
        val pc = Offset(w * 0.86f, h * 1.02f)
        val pr = h * 0.55f
        drawCircle(
            Brush.radialGradient(
                listOf(NX.PurpleLight.copy(alpha = 0.55f), NX.Purple.copy(alpha = 0.25f), Color(0xFF120A28)),
                center = Offset(pc.x - pr * 0.35f, pc.y - pr * 0.4f), radius = pr * 1.3f
            ),
            radius = pr, center = pc
        )
        rotate(-18f, pc) {
            drawOval(
                NX.PurpleLight.copy(alpha = 0.35f),
                topLeft = Offset(pc.x - pr * 1.45f, pc.y - pr * 0.22f),
                size = androidx.compose.ui.geometry.Size(pr * 2.9f, pr * 0.44f),
                style = Stroke(2.dp.toPx())
            )
        }

        // bintang jatuh (muncul sebentar di tiap siklus 12 dtk)
        val k = (tt * 5f) % 1f
        if (k < 0.22f) {
            val p = k / 0.22f
            val sx = w * (0.15f + 0.6f * p)
            val sy = h * (0.05f + 0.35f * p)
            val al = (1f - p) * 0.9f
            drawLine(
                Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = al)), Offset(sx - 70.dp.toPx(), sy - 28.dp.toPx()), Offset(sx, sy)),
                Offset(sx - 70.dp.toPx(), sy - 28.dp.toPx()), Offset(sx, sy), 2.dp.toPx(), StrokeCap.Round
            )
        }
    }
}

/** Efek "warp": bintang memancar dari tengah, dipakai di layar loading pertama. */
@Composable
fun WarpCanvas(modifier: Modifier = Modifier) {
    val stars = remember {
        val rnd = Random(21)
        List(90) { Triple(rnd.nextFloat() * 2f * PI.toFloat(), rnd.nextFloat(), 1 + rnd.nextInt(2)) }
    }
    val tr = rememberInfiniteTransition(label = "warp")
    val t = tr.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart), label = "wt")

    Canvas(modifier) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val maxR = kotlin.math.hypot(size.width, size.height) / 2f
        drawRect(Brush.radialGradient(listOf(Color(0xFF1B0E3D), Color(0xFF08040F)), center = c, radius = maxR))
        for ((ang, ph, sp) in stars) {
            val f = (t.value * sp + ph) % 1f
            val r0 = f * f * maxR
            val r1 = (f * f + 0.05f * f) * maxR
            val dx = cos(ang)
            val dy = sin(ang)
            drawLine(
                Color.White.copy(alpha = (f * 1.2f).coerceAtMost(1f)),
                Offset(c.x + dx * r0, c.y + dy * r0), Offset(c.x + dx * r1, c.y + dy * r1),
                strokeWidth = (0.6f + f * 2.2f).dp.toPx(), cap = StrokeCap.Round
            )
        }
    }
}

/** Cincin orbit berputar dengan planet kecil, mengelilingi logo di layar loading. */
@Composable
fun OrbitRings(modifier: Modifier = Modifier) {
    val tr = rememberInfiniteTransition(label = "orbit")
    val r1 = tr.animateFloat(0f, 360f, infiniteRepeatable(tween(3200, easing = LinearEasing)), label = "o1")
    val r2 = tr.animateFloat(360f, 0f, infiniteRepeatable(tween(5200, easing = LinearEasing)), label = "o2")
    Canvas(modifier) { orbit(r1.value, r2.value) }
}

private fun DrawScope.orbit(a1: Float, a2: Float) {
    val c = Offset(size.width / 2f, size.height / 2f)
    val outer = size.minDimension / 2f - 4.dp.toPx()
    val inner = outer * 0.76f
    drawCircle(NX.Purple.copy(alpha = 0.25f), outer, c, style = Stroke(1.5.dp.toPx()))
    drawCircle(NX.Pink.copy(alpha = 0.22f), inner, c, style = Stroke(1.5.dp.toPx()))
    fun dot(angle: Float, r: Float, col: Color, rad: Float) {
        val rr = (angle * PI / 180.0).toFloat()
        drawCircle(col, rad.dp.toPx(), Offset(c.x + cos(rr) * r, c.y + sin(rr) * r))
    }
    dot(a1, outer, NX.Purple, 5f)
    dot(a1 + 180f, outer, NX.PurpleLight, 3f)
    dot(a2, inner, NX.Pink, 4f)
}


private val Neon = listOf(Color(0xFF2BD9FF), Color(0xFF4D6BFF), Color(0xFFFF3DB8), Color(0xFFFFFFFF), Color(0xFFB36BFF))

/** Terowongan hyperspace neon (sinar biru/magenta + lantai grid) seperti intro Game Space di video referensi. */
@Composable
fun TunnelCanvas(modifier: Modifier = Modifier) {
    val rays = remember {
        val rnd = Random(5)
        List(80) { Triple(rnd.nextFloat() * 2f * PI.toFloat(), rnd.nextFloat(), Neon[rnd.nextInt(Neon.size)]) }
    }
    val tr = rememberInfiniteTransition(label = "tunnel")
    val t = tr.animateFloat(0f, 1f, infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "tt")
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val c = Offset(w / 2f, h * 0.46f)
        val maxR = kotlin.math.hypot(w, h)
        drawRect(Color(0xFF03020A))
        val grid = Color(0xFFFF3DB8).copy(alpha = 0.28f)
        for (i in -6..6) drawLine(grid, c, Offset(c.x + i * w * 0.22f, h), 1.dp.toPx())
        for (i in 0 until 8) {
            val f = (i + t.value) / 8f
            val y = c.y + (h - c.y) * f * f
            drawLine(grid, Offset(0f, y), Offset(w, y), 1.dp.toPx())
        }
        for ((ang, ph, col) in rays) {
            val f = (t.value + ph) % 1f
            val r0 = f * f * maxR * 0.55f
            val r1 = r0 + (0.03f + 0.22f * f) * maxR * 0.5f
            val dx = cos(ang)
            val dy = sin(ang) * 0.7f
            drawLine(
                col.copy(alpha = (f * 1.4f).coerceAtMost(0.95f)),
                Offset(c.x + dx * r0, c.y + dy * r0), Offset(c.x + dx * r1, c.y + dy * r1),
                strokeWidth = (0.8f + f * 3f).dp.toPx(), cap = StrokeCap.Round
            )
        }
        drawCircle(
            Brush.radialGradient(listOf(Color.White.copy(alpha = 0.85f), Color(0xFF7A5CFF).copy(alpha = 0.35f), Color.Transparent), center = c, radius = h * 0.35f),
            radius = h * 0.35f, center = c
        )
    }
}

/** Intro ala video: terowongan neon -> kilat putih -> logo + wordmark "GAME SPACE" dengan kilau bergerak. */
@Composable
fun TunnelLoading(modifier: Modifier = Modifier) {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) { p.animateTo(1f, tween(2600, easing = LinearEasing)) }
    val v = p.value
    val tunnel = if (v < 0.36f) 1f else (1f - (v - 0.36f) / 0.1f).coerceIn(0f, 1f)
    val flash = when {
        v < 0.30f -> 0f
        v < 0.38f -> (v - 0.30f) / 0.08f
        v < 0.52f -> 1f - (v - 0.38f) / 0.14f
        else -> 0f
    }.coerceIn(0f, 1f)
    val txt = ((v - 0.46f) / 0.18f).coerceIn(0f, 1f)
    val sweep = -0.3f + 1.6f * ((v - 0.52f) / 0.4f).coerceIn(0f, 1f)
    val dim = Color(0xFF6F6A8C)
    Box(
        modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center
    ) {
        if (tunnel > 0f) TunnelCanvas(Modifier.fillMaxSize().alpha(tunnel))
        Column(Modifier.alpha(txt), horizontalAlignment = Alignment.CenterHorizontally) {
            NLogo(Modifier.size(38.dp))
            Spacer(Modifier.height(10.dp))
            Text(
                "GAME SPACE",
                style = TextStyle(
                    brush = Brush.horizontalGradient(
                        0f to dim,
                        (sweep - 0.18f).coerceIn(0f, 1f) to dim,
                        sweep.coerceIn(0f, 1f) to Color.White,
                        (sweep + 0.18f).coerceIn(0f, 1f) to dim,
                        1f to dim
                    ),
                    fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (16f - 6f * txt).sp
                )
            )
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier.width((220f * txt).dp).height(2.dp)
                    .background(Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFF2BD9FF), Color(0xFFFF3DB8), Color.Transparent)))
            )
        }
        if (flash > 0f) Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = flash)))
    }
}
