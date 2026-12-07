package com.example.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.data.model.AppTheme
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ThemeBackdrop(
    theme: AppTheme,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "backdrop_anim")
    val time by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.283f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 10000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "time"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        when (theme) {
            AppTheme.NEON_ANIME -> {
                // Base Dark Indigo gradient
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF060B19), Color(0xFF0B0F2A), Color(0xFF050711))
                    )
                )
                // Concentric Holographic Rings
                val cx = w * 0.5f
                val cy = h * 0.35f
                for (r in 1..3) {
                    val radius = (60 + r * 45).dp.toPx() + sin(time + r) * 6.dp.toPx()
                    drawCircle(
                        color = CyanNeon.copy(alpha = 0.08f),
                        radius = radius,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }
                // Oscillating Sine Waves
                for (wave in 0 until 3) {
                    val path = Path()
                    val baseY = h * 0.65f + wave * 30.dp.toPx()
                    path.moveTo(0f, baseY)
                    var x = 0f
                    while (x <= w) {
                        val y = baseY + sin(x * 0.008f + time * 2f + wave) * 35.dp.toPx() * sin(time + x * 0.001f)
                        path.lineTo(x, y)
                        x += 15f
                    }
                    drawPath(
                        path = path,
                        color = if (wave == 0) CyanNeon.copy(alpha = 0.3f) else VioletNeon.copy(alpha = 0.2f),
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
            }

            AppTheme.CYBER_NINJA -> {
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF0A0204), Color(0xFF140508), Color(0xFF080204))
                    )
                )
                // Red laser pulse lines
                val barsY = h * 0.55f
                val numBars = 16
                val barGap = w / (numBars + 1)
                for (b in 0 until numBars) {
                    val bx = (b + 1) * barGap
                    val bHeight = 20.dp.toPx() + sin(time * 3f + b * 0.8f) * 30.dp.toPx()
                    drawLine(
                        color = RoseNeon.copy(alpha = 0.25f),
                        start = Offset(bx, barsY - bHeight / 2),
                        end = Offset(bx, barsY + bHeight / 2),
                        strokeWidth = 2.dp.toPx()
                    )
                }
            }

            AppTheme.SAKURA_DREAM -> {
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF160917), Color(0xFF250F22), Color(0xFF0D0611))
                    )
                )
                // Drifting cherry blossom circles
                for (p in 0 until 12) {
                    val px = ((p * 77 + time * 40.dp.toPx()) % w)
                    val py = ((p * 113 + time * 60.dp.toPx()) % h)
                    drawCircle(
                        color = Color(0xFFF472B6).copy(alpha = 0.22f),
                        radius = (6 + (p % 4) * 2).dp.toPx(),
                        center = Offset(px, py)
                    )
                }
            }

            AppTheme.DARK_SHADOW -> {
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF07050D), Color(0xFF130924), Color(0xFF050308))
                    )
                )
                // Floating violet orbs
                for (orb in 0 until 4) {
                    val ox = w * 0.25f * (orb + 1) + cos(time + orb) * 30.dp.toPx()
                    val oy = h * 0.2f * (orb + 1) + sin(time + orb) * 30.dp.toPx()
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(VioletNeon.copy(alpha = 0.12f), Color.Transparent),
                            center = Offset(ox, oy),
                            radius = 90.dp.toPx()
                        ),
                        radius = 90.dp.toPx(),
                        center = Offset(ox, oy)
                    )
                }
            }

            AppTheme.GALAXY_ANIME -> {
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF04040E), Color(0xFF0B071E), Color(0xFF020108))
                    )
                )
                // Cosmic ring
                drawCircle(
                    color = Color(0xFF38BDF8).copy(alpha = 0.08f),
                    radius = (w * 0.35f) + sin(time) * 10.dp.toPx(),
                    center = Offset(w * 0.5f, h * 0.4f),
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            AppTheme.ELECTRIC_AURA -> {
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF040914), Color(0xFF071329), Color(0xFF02050B))
                    )
                )
                // Dual electric blue ribbons
                for (r in 0 until 2) {
                    val path = Path()
                    val midY = h * 0.5f + r * 50.dp.toPx()
                    path.moveTo(0f, midY)
                    var x = 0f
                    while (x <= w) {
                        val y = midY + sin(x * 0.006f + time * 2f + r) * 40.dp.toPx() * cos(time + x * 0.001f)
                        path.lineTo(x, y)
                        x += 12f
                    }
                    drawPath(
                        path = path,
                        color = if (r == 0) CyanNeon.copy(alpha = 0.35f) else Color(0xFF38BDF8).copy(alpha = 0.25f),
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
            }

            AppTheme.CUSTOM -> {
                drawRect(Color(0xFF080C14))
            }
        }
    }
}
