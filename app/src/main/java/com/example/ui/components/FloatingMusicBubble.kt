package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.preferences.BubbleSizeOption
import com.example.player.AuraAudioPlayer
import com.example.ui.theme.LocalAuraPalette
import com.example.util.AudioArtworkLoader
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Pure screen-clamping math for the draggable Floating Music Bubble.
 * Guarantees the bubble always remains inside usable insets regardless of device resolution.
 */
object FloatingBubbleBoundsHelper {
    data class ClampedBubblePos(
        val xPx: Float,
        val yPx: Float,
        val xFraction: Float,
        val yFraction: Float
    )

    fun clampPosition(
        rawX: Float,
        rawY: Float,
        containerWidth: Float,
        containerHeight: Float,
        bubbleWidth: Float,
        bubbleHeight: Float,
        minLeft: Float,
        minTop: Float,
        marginRight: Float,
        marginBottom: Float
    ): ClampedBubblePos {
        val maxX = (containerWidth - bubbleWidth - marginRight).coerceAtLeast(minLeft)
        val maxY = (containerHeight - bubbleHeight - marginBottom).coerceAtLeast(minTop)
        val clampedX = rawX.coerceIn(minLeft, maxX)
        val clampedY = rawY.coerceIn(minTop, maxY)
        val spanX = (maxX - minLeft).coerceAtLeast(1f)
        val spanY = (maxY - minTop).coerceAtLeast(1f)
        return ClampedBubblePos(
            xPx = clampedX,
            yPx = clampedY,
            xFraction = ((clampedX - minLeft) / spanX).coerceIn(0f, 1f),
            yFraction = ((clampedY - minTop) / spanY).coerceIn(0f, 1f)
        )
    }

    fun fromFractions(
        xFraction: Float,
        yFraction: Float,
        containerWidth: Float,
        containerHeight: Float,
        bubbleWidth: Float,
        bubbleHeight: Float,
        minLeft: Float,
        minTop: Float,
        marginRight: Float,
        marginBottom: Float
    ): ClampedBubblePos {
        val maxX = (containerWidth - bubbleWidth - marginRight).coerceAtLeast(minLeft)
        val maxY = (containerHeight - bubbleHeight - marginBottom).coerceAtLeast(minTop)
        val rawX = minLeft + xFraction.coerceIn(0f, 1f) * (maxX - minLeft)
        val rawY = minTop + yFraction.coerceIn(0f, 1f) * (maxY - minTop)
        return clampPosition(
            rawX, rawY, containerWidth, containerHeight,
            bubbleWidth, bubbleHeight, minLeft, minTop, marginRight, marginBottom
        )
    }
}

/**
 * Circular, freely draggable neon Floating Music Bubble synced with the single AuraAudioPlayer.
 * Displays live animated music waveform + breathing neon halo when playing, a calm distinct
 * paused state when paused, embedded album artwork when available, tap-to-open Now Playing,
 * drag-anywhere with persistent screen-clamped coordinates, and a close/hide badge that never
 * stops playback.
 */
@Composable
fun FloatingMusicBubbleOverlay(
    player: AuraAudioPlayer,
    sizeOption: BubbleSizeOption,
    animateBubble: Boolean,
    reducedMotion: Boolean,
    savedXFraction: Float,
    savedYFraction: Float,
    onPositionSaved: (Float, Float) -> Unit,
    onHideBubble: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by player.state.collectAsState()
    val track = state.currentTrack ?: return
    val context = LocalContext.current
    val palette = LocalAuraPalette.current
    val density = LocalDensity.current

    var albumArt by remember(track.uri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(track.uri) {
        albumArt = AudioArtworkLoader.loadAlbumArt(context, track.uri, targetSizePx = 180)
    }

    val bubbleDiameter = sizeOption.diameterDp.dp
    // Extra wrapper room for outer neon glow & crisp top-right dismiss badge
    val wrapperSize = bubbleDiameter + 18.dp
    val statusTopPx = WindowInsets.statusBars.getTop(density).toFloat()
    val navBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()
    val sideMarginPx = with(density) { 8.dp.toPx() }
    val bottomSafePaddingPx = navBottomPx + with(density) { 84.dp.toPx() }
    val topSafePaddingPx = statusTopPx + with(density) { 10.dp.toPx() }

    val shouldAnimate = state.isPlaying && animateBubble && !reducedMotion
    val wavePhase: Float
    val pulseScale: Float
    if (shouldAnimate) {
        val transition = rememberInfiniteTransition(label = "floating_bubble_anim")
        val wPhase by transition.animateFloat(
            initialValue = 0f,
            targetValue = 6.2831855f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1250, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wave_phase"
        )
        val pScale by transition.animateFloat(
            initialValue = 1.0f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1050, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse_scale"
        )
        wavePhase = wPhase
        pulseScale = pScale
    } else {
        wavePhase = 0f
        pulseScale = 1f
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val containerW = constraints.maxWidth.toFloat()
        val containerH = constraints.maxHeight.toFloat()
        val wrapperPx = with(density) { wrapperSize.toPx() }

        val initialPos = remember(
            savedXFraction,
            savedYFraction,
            containerW,
            containerH,
            wrapperPx,
            topSafePaddingPx,
            bottomSafePaddingPx
        ) {
            FloatingBubbleBoundsHelper.fromFractions(
                xFraction = savedXFraction,
                yFraction = savedYFraction,
                containerWidth = containerW,
                containerHeight = containerH,
                bubbleWidth = wrapperPx,
                bubbleHeight = wrapperPx,
                minLeft = sideMarginPx,
                minTop = topSafePaddingPx,
                marginRight = sideMarginPx,
                marginBottom = bottomSafePaddingPx
            )
        }

        var offsetX by remember(containerW, containerH, wrapperPx) { mutableFloatStateOf(initialPos.xPx) }
        var offsetY by remember(containerW, containerH, wrapperPx) { mutableFloatStateOf(initialPos.yPx) }
        var isDragging by remember { mutableStateOf(false) }

        LaunchedEffect(savedXFraction, savedYFraction) {
            if (!isDragging) {
                val synced = FloatingBubbleBoundsHelper.fromFractions(
                    xFraction = savedXFraction,
                    yFraction = savedYFraction,
                    containerWidth = containerW,
                    containerHeight = containerH,
                    bubbleWidth = wrapperPx,
                    bubbleHeight = wrapperPx,
                    minLeft = sideMarginPx,
                    minTop = topSafePaddingPx,
                    marginRight = sideMarginPx,
                    marginBottom = bottomSafePaddingPx
                )
                offsetX = synced.xPx
                offsetY = synced.yPx
            }
        }

        Box(
            modifier = Modifier
                .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                .size(wrapperSize)
                .pointerInput(containerW, containerH, wrapperPx, topSafePaddingPx, bottomSafePaddingPx) {
                    detectDragGestures(
                        onDragStart = { isDragging = true },
                        onDragEnd = {
                            isDragging = false
                            val finalClamped = FloatingBubbleBoundsHelper.clampPosition(
                                rawX = offsetX,
                                rawY = offsetY,
                                containerWidth = containerW,
                                containerHeight = containerH,
                                bubbleWidth = wrapperPx,
                                bubbleHeight = wrapperPx,
                                minLeft = sideMarginPx,
                                minTop = topSafePaddingPx,
                                marginRight = sideMarginPx,
                                marginBottom = bottomSafePaddingPx
                            )
                            offsetX = finalClamped.xPx
                            offsetY = finalClamped.yPx
                            onPositionSaved(finalClamped.xFraction, finalClamped.yFraction)
                        },
                        onDragCancel = { isDragging = false },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val next = FloatingBubbleBoundsHelper.clampPosition(
                                rawX = offsetX + dragAmount.x,
                                rawY = offsetY + dragAmount.y,
                                containerWidth = containerW,
                                containerHeight = containerH,
                                bubbleWidth = wrapperPx,
                                bubbleHeight = wrapperPx,
                                minLeft = sideMarginPx,
                                minTop = topSafePaddingPx,
                                marginRight = sideMarginPx,
                                marginBottom = bottomSafePaddingPx
                            )
                            offsetX = next.xPx
                            offsetY = next.yPx
                        }
                    )
                }
                .testTag("floating_music_bubble_container")
        ) {
            val ringColor = if (state.isPlaying) palette.primaryAccent else palette.textSecondary
            val secondaryRingColor = if (state.isPlaying) palette.secondaryAccent else palette.borderSubtle

            // Outer neon halo behind circle
            if (state.isPlaying) {
                Canvas(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(bubbleDiameter + 14.dp)
                        .scale(pulseScale)
                ) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                palette.primaryAccent.copy(alpha = 0.42f),
                                palette.secondaryAccent.copy(alpha = 0.16f),
                                Color.Transparent
                            )
                        )
                    )
                }
            }

            // Main Circular Bubble
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(bubbleDiameter)
                    .scale(if (isDragging) 1.07f else pulseScale)
                    .shadow(
                        elevation = if (state.isPlaying) 14.dp else 6.dp,
                        shape = CircleShape,
                        ambientColor = ringColor.copy(alpha = 0.55f),
                        spotColor = secondaryRingColor.copy(alpha = 0.55f)
                    )
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                palette.surfaceElevated,
                                palette.bgMid,
                                ringColor.copy(alpha = if (state.isPlaying) 0.35f else 0.14f)
                            )
                        )
                    )
                    .border(
                        width = if (state.isPlaying) 2.2.dp else 1.5.dp,
                        brush = Brush.sweepGradient(
                            listOf(ringColor, secondaryRingColor, palette.tertiaryAccent, ringColor)
                        ),
                        shape = CircleShape
                    )
                    .clickable { player.setFullPlayerOpen(true) }
                    .testTag("floating_music_bubble"),
                contentAlignment = Alignment.Center
            ) {
                // Embedded album artwork backdrop if available
                val bmp = albumArt
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Now playing: ${track.name}",
                        contentScale = ContentScale.Crop,
                        alpha = if (state.isPlaying) 0.48f else 0.32f,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Scrim for crisp contrast of waveform / paused state
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Color.Black.copy(alpha = if (state.isPlaying) 0.28f else 0.52f)
                        )
                )

                if (state.isPlaying) {
                    // Animated 5-bar neon music waveform inside circular bubble
                    Canvas(
                        modifier = Modifier.size(bubbleDiameter * 0.54f)
                    ) {
                        val barCount = 5
                        val gap = size.width * 0.10f
                        val barW = (size.width - gap * (barCount - 1)) / barCount
                        val maxH = size.height * 0.92f
                        val minH = size.height * 0.22f
                        val staticPattern = floatArrayOf(0.45f, 0.85f, 0.65f, 0.95f, 0.52f)

                        for (i in 0 until barCount) {
                            val norm = if (shouldAnimate) {
                                val wave = (sin(wavePhase + i * 1.15f) + 1f) * 0.5f
                                val harmonics = (sin(wavePhase * 1.8f + i * 2.1f) + 1f) * 0.5f
                                (wave * 0.68f + harmonics * 0.32f).coerceIn(0.15f, 1f)
                            } else {
                                staticPattern[i]
                            }
                            val h = minH + (maxH - minH) * norm
                            val left = i * (barW + gap)
                            val top = (size.height - h) * 0.5f
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    listOf(palette.primaryAccent, palette.secondaryAccent)
                                ),
                                topLeft = Offset(left, top),
                                size = Size(barW, h),
                                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                            )
                        }
                    }
                } else {
                    // Calm distinct paused state
                    Icon(
                        imageVector = Icons.Default.Pause,
                        contentDescription = "Music paused — tap to open Now Playing",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(bubbleDiameter * 0.38f)
                    )
                }
            }

            // Compact Close/Hide button (hides bubble without stopping playback)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(24.dp)
                    .shadow(4.dp, CircleShape)
                    .clip(CircleShape)
                    .background(palette.surfaceElevated)
                    .border(1.dp, palette.borderSubtle, CircleShape)
                    .clickable(onClick = onHideBubble)
                    .testTag("floating_bubble_close_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Hide floating music bubble without stopping music",
                    tint = palette.textPrimary,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}
