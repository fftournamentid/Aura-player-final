package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.preferences.CursorIntensity
import com.example.ui.theme.LocalAuraPalette
import kotlinx.coroutines.delay
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

data class UiTraceTarget(
    val id: String,
    val bounds: Rect,
    val cornerRadiusPx: Float,
    val priority: Int = 0
)

/**
 * Thread-safe live registry of actually rendered UI element screen bounds.
 * Updated by real Compose layout coordinates (boundsInRoot) and cleaned up automatically on disposal.
 */
class UiTraceRegistry {
    private val targets = ConcurrentHashMap<String, UiTraceTarget>()

    fun register(id: String, bounds: Rect, cornerRadiusPx: Float, priority: Int = 0) {
        if (bounds.width >= 24f && bounds.height >= 24f) {
            targets[id] = UiTraceTarget(id, bounds, cornerRadiusPx, priority)
        }
    }

    fun unregister(id: String) {
        targets.remove(id)
    }

    fun snapshot(): List<UiTraceTarget> = targets.values.toList()
}

val LocalUiTraceRegistry = staticCompositionLocalOf { UiTraceRegistry() }

/**
 * Pure selection and ordering logic for choosing visible, non-overlapping UI targets to trace.
 */
object UiTraceTargetSelector {
    fun selectVisibleTargets(
        allTargets: List<UiTraceTarget>,
        viewportWidth: Float,
        viewportHeight: Float,
        maxTargets: Int
    ): List<UiTraceTarget> {
        if (viewportWidth <= 0f || viewportHeight <= 0f || maxTargets <= 0) return emptyList()
        val visible = allTargets.filter { t ->
            val r = t.bounds
            r.width >= 36f &&
                r.height >= 28f &&
                r.right > 8f &&
                r.left < viewportWidth - 8f &&
                r.bottom > 48f &&
                r.top < viewportHeight - 48f
        }.sortedWith(
            compareBy<UiTraceTarget> { it.priority }
                .thenBy { (it.bounds.top / 48f).toInt() }
                .thenBy { it.bounds.left }
        )

        val picked = mutableListOf<UiTraceTarget>()
        for (candidate in visible) {
            if (picked.size >= maxTargets) break
            val isDuplicate = picked.any { existing ->
                abs(existing.bounds.left - candidate.bounds.left) < 16f &&
                    abs(existing.bounds.top - candidate.bounds.top) < 16f &&
                    abs(existing.bounds.width - candidate.bounds.width) < 24f &&
                    abs(existing.bounds.height - candidate.bounds.height) < 24f
            }
            if (!isDuplicate) {
                picked.add(candidate)
            }
        }
        return picked
    }
}

/**
 * Registers any real UI card, header, or control as a trace target for the animated futuristic cursor.
 */
fun Modifier.registerCursorTraceTarget(
    id: String? = null,
    cornerRadiusDp: Dp = 18.dp,
    priority: Int = 0
): Modifier = composed {
    val registry = LocalUiTraceRegistry.current
    val density = LocalDensity.current
    val cornerRadiusPx = with(density) { cornerRadiusDp.toPx() }
    val targetId = remember(id) { id ?: "trace-${UUID.randomUUID()}" }

    DisposableEffect(registry, targetId) {
        onDispose { registry.unregister(targetId) }
    }

    this.onGloballyPositioned { coords ->
        if (coords.isAttached) {
            val rect = coords.boundsInRoot()
            if (rect.width >= 24f && rect.height >= 24f) {
                registry.register(targetId, rect, cornerRadiusPx, priority)
            }
        }
    }
}

/**
 * Hardware-accelerated, non-blocking futuristic UI-drawing cursor overlay.
 * Triggers once per section change, smoothly glides between REAL rendered UI cards/controls,
 * traces their exact rounded-rectangle borders with luminous trails, and fades out completely
 * so zero CPU/GPU is spent at idle. Never intercepts touches or accessibility focus.
 */
@Composable
fun AnimatedUiCursorOverlay(
    sectionTriggerKey: String,
    enabled: Boolean,
    intensity: CursorIntensity,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val registry = LocalUiTraceRegistry.current
    val palette = LocalAuraPalette.current
    var viewportWidth by remember { mutableStateOf(0f) }
    var viewportHeight by remember { mutableStateOf(0f) }
    var activeTargets by remember { mutableStateOf<List<UiTraceTarget>>(emptyList()) }
    var isRunning by remember { mutableStateOf(false) }

    val progress = remember { Animatable(0f) }

    LaunchedEffect(sectionTriggerKey, enabled, intensity, reducedMotion) {
        if (!enabled || reducedMotion) {
            isRunning = false
            activeTargets = emptyList()
            progress.snapTo(0f)
            return@LaunchedEffect
        }

        // Wait briefly for the newly opened section's Compose layout to report actual boundsInRoot
        delay(130L)
        val snapshot = UiTraceTargetSelector.selectVisibleTargets(
            allTargets = registry.snapshot(),
            viewportWidth = viewportWidth,
            viewportHeight = viewportHeight,
            maxTargets = intensity.maxTargets
        )
        if (snapshot.isEmpty()) {
            // One gentle retry if LazyColumn/LazyVerticalGrid finished a frame later
            delay(140L)
            val retry = UiTraceTargetSelector.selectVisibleTargets(
                allTargets = registry.snapshot(),
                viewportWidth = viewportWidth,
                viewportHeight = viewportHeight,
                maxTargets = intensity.maxTargets
            )
            if (retry.isEmpty()) {
                isRunning = false
                activeTargets = emptyList()
                return@LaunchedEffect
            }
            activeTargets = retry
        } else {
            activeTargets = snapshot
        }

        isRunning = true
        progress.snapTo(0f)
        val totalDurationMs = (850 + activeTargets.size * 310).coerceIn(1150, 2700)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = totalDurationMs, easing = FastOutSlowInEasing)
        )
        isRunning = false
        activeTargets = emptyList()
    }

    // Track real root overlay viewport without blocking input or accessibility
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                viewportWidth = coords.size.width.toFloat()
                viewportHeight = coords.size.height.toFloat()
            }
            .clearAndSetSemantics {}
    ) {
        if (!isRunning || activeTargets.isEmpty()) return@Canvas

        val p = progress.value
        if (p <= 0.001f || p >= 0.999f) return@Canvas

        val globalFade = when {
            p < 0.08f -> p / 0.08f
            p > 0.84f -> ((1f - p) / 0.16f).coerceIn(0f, 1f)
            else -> 1f
        }
        if (globalFade <= 0.01f) return@Canvas

        val targetCount = activeTargets.size
        val segmentSpan = 0.86f / targetCount.toFloat() // Reserve final 14% for clean dissolve
        val strokeWidthPx = intensity.strokeWidthDp.dp.toPx()
        val glowAlpha = intensity.glowAlpha * globalFade

        var cursorPos = Offset(
            x = (activeTargets.first().bounds.left + 24f).coerceIn(16f, size.width - 16f),
            y = (activeTargets.first().bounds.top - 24f).coerceIn(16f, size.height - 16f)
        )
        val trailPoints = mutableListOf<Offset>()
        val pathMeasure = PathMeasure()
        val drawnSegment = Path()

        for (index in activeTargets.indices) {
            val target = activeTargets[index]
            val segStart = index * segmentSpan
            val segEnd = (index + 1) * segmentSpan
            val localT = ((p - segStart) / segmentSpan).coerceIn(0f, 1f)

            if (p < segStart) break

            val rect = target.bounds
            val r = target.cornerRadiusPx.coerceAtMost(minOf(rect.width, rect.height) / 2f)
            val cardPath = Path().apply {
                addRoundRect(RoundRect(rect, CornerRadius(r, r)))
            }
            pathMeasure.setPath(cardPath, forceClosed = true)
            val totalLen = pathMeasure.length
            if (totalLen <= 0f) continue

            val glideFraction = 0.22f
            val cardStartPos = pathMeasure.getPosition(0f)

            if (localT < glideFraction) {
                // Smoothly glide cursor from previous card to this card's corner
                val glideT = (localT / glideFraction).coerceIn(0f, 1f)
                val fromPos = if (index == 0) {
                    Offset(rect.left, (rect.top - 42.dp.toPx()).coerceAtLeast(16f))
                } else {
                    val prev = activeTargets[index - 1].bounds
                    Offset(prev.left + prev.width * 0.2f, prev.bottom)
                }
                val ctrl = Offset(
                    x = (fromPos.x + cardStartPos.x) * 0.5f + 24.dp.toPx(),
                    y = (fromPos.y + cardStartPos.y) * 0.5f
                )
                // Quadratic Bezier interpolation
                val inv = 1f - glideT
                cursorPos = Offset(
                    x = inv * inv * fromPos.x + 2f * inv * glideT * ctrl.x + glideT * glideT * cardStartPos.x,
                    y = inv * inv * fromPos.y + 2f * inv * glideT * ctrl.y + glideT * glideT * cardStartPos.y
                )

                // Draw subtle glide light trail
                for (step in 0..8) {
                    val s = (glideT - step * 0.035f).coerceAtLeast(0f)
                    val sInv = 1f - s
                    trailPoints.add(
                        Offset(
                            x = sInv * sInv * fromPos.x + 2f * sInv * s * ctrl.x + s * s * cardStartPos.x,
                            y = sInv * sInv * fromPos.y + 2f * sInv * s * ctrl.y + s * s * cardStartPos.y
                        )
                    )
                }
            } else {
                // Trace actual rounded-rect border of this UI element!
                val traceT = ((localT - glideFraction) / (1f - glideFraction)).coerceIn(0f, 1f)
                val endDist = totalLen * traceT
                drawnSegment.reset()
                pathMeasure.getSegment(0f, endDist, drawnSegment, startWithMoveTo = true)

                val ageFade = if (p > segEnd) {
                    (1f - ((p - segEnd) / (segmentSpan * 2.2f))).coerceIn(0.22f, 1f)
                } else {
                    1f
                }

                val accentBrush = Brush.linearGradient(
                    colors = listOf(
                        palette.primaryAccent.copy(alpha = glowAlpha * ageFade),
                        palette.secondaryAccent.copy(alpha = glowAlpha * ageFade),
                        palette.tertiaryAccent.copy(alpha = glowAlpha * ageFade)
                    ),
                    start = Offset(rect.left, rect.top),
                    end = Offset(rect.right, rect.bottom)
                )

                // Outer soft neon bloom stroke
                drawPath(
                    path = drawnSegment,
                    color = palette.primaryAccent.copy(alpha = 0.24f * glowAlpha * ageFade),
                    style = Stroke(
                        width = strokeWidthPx * 3.0f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
                // Crisp precision traced border
                drawPath(
                    path = drawnSegment,
                    brush = accentBrush,
                    style = Stroke(
                        width = strokeWidthPx,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )

                if (p <= segEnd) {
                    cursorPos = pathMeasure.getPosition(endDist)
                    // Build comet light trail along recent traced edge
                    trailPoints.clear()
                    val trailSpan = (totalLen * 0.14f).coerceAtMost(140.dp.toPx())
                    for (step in 0..10) {
                        val d = (endDist - (trailSpan * step / 10f)).coerceAtLeast(0f)
                        trailPoints.add(pathMeasure.getPosition(d))
                    }
                } else if (index == activeTargets.lastIndex) {
                    cursorPos = pathMeasure.getPosition(totalLen)
                }
            }
        }

        // Draw tapering glowing light trail behind cursor tip
        for (i in 0 until trailPoints.size - 1) {
            val frac = 1f - (i.toFloat() / trailPoints.size.toFloat())
            drawLine(
                color = palette.secondaryAccent.copy(alpha = 0.55f * frac * glowAlpha),
                start = trailPoints[i],
                end = trailPoints[i + 1],
                strokeWidth = (strokeWidthPx * 1.4f * frac).coerceAtLeast(1f),
                cap = StrokeCap.Round
            )
        }

        // Draw futuristic glowing cursor tip + stylus reticle
        val haloRadius = 18.dp.toPx()
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    palette.primaryAccent.copy(alpha = 0.65f * glowAlpha),
                    palette.secondaryAccent.copy(alpha = 0.22f * glowAlpha),
                    Color.Transparent
                ),
                center = cursorPos,
                radius = haloRadius
            ),
            radius = haloRadius,
            center = cursorPos
        )

        // Precision futuristic cursor pointer triangle/stylus pointing at the exact trace tip
        val tipPath = Path().apply {
            moveTo(cursorPos.x, cursorPos.y)
            lineTo(cursorPos.x + 11.dp.toPx(), cursorPos.y + 6.dp.toPx())
            lineTo(cursorPos.x + 5.5.dp.toPx(), cursorPos.y + 7.5.dp.toPx())
            lineTo(cursorPos.x + 3.5.dp.toPx(), cursorPos.y + 13.dp.toPx())
            close()
        }
        drawPath(
            path = tipPath,
            color = palette.primaryAccent.copy(alpha = 0.95f * globalFade)
        )
        drawPath(
            path = tipPath,
            color = Color.White.copy(alpha = 0.9f * globalFade),
            style = Stroke(width = 1.dp.toPx(), join = StrokeJoin.Round)
        )

        // Glowing hot core spark right at the drawing tip
        drawCircle(
            color = Color.White.copy(alpha = 0.95f * globalFade),
            radius = 2.6.dp.toPx(),
            center = cursorPos
        )
    }
}
