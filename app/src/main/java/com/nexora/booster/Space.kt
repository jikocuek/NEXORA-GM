package com.nexora.booster

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
