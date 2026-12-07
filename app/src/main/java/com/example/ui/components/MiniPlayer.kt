package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.player.AuraAudioPlayer
import com.example.ui.theme.LocalAuraPalette
import com.example.util.AudioArtworkLoader

@Composable
fun MiniPlayer(
    player: AuraAudioPlayer,
    reducedMotion: Boolean = false,
    modifier: Modifier = Modifier
) {
    val state by player.state.collectAsState()
    val track = state.currentTrack ?: return
    val context = LocalContext.current
    val palette = LocalAuraPalette.current

    var albumArt by remember(track.uri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(track.uri) {
        albumArt = AudioArtworkLoader.loadAlbumArt(context, track.uri, targetSizePx = 160)
    }

    val rotation = if (state.isPlaying && !reducedMotion) {
        val infiniteTransition = rememberInfiniteTransition(label = "mini_disc_spin")
        val value by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 9000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "rotation"
        )
        value
    } else {
        0f
    }

    val progressFraction = if (state.duration > 0f) {
        (state.currentTime / state.duration).coerceIn(0f, 1f)
    } else {
        0f
    }

    val shape = RoundedCornerShape(22.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .registerCursorTraceTarget(id = "mini_player_bar", cornerRadiusDp = 22.dp, priority = 1)
            .shadow(
                elevation = 12.dp,
                shape = shape,
                ambientColor = palette.primaryAccent.copy(alpha = 0.32f),
                spotColor = palette.secondaryAccent.copy(alpha = 0.32f)
            )
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    listOf(
                        palette.surfaceElevated.copy(alpha = 0.96f),
                        palette.surface.copy(alpha = 0.94f),
                        palette.primaryAccent.copy(alpha = 0.24f),
                        palette.secondaryAccent.copy(alpha = 0.22f)
                    )
                )
            )
            .border(1.dp, palette.primaryAccent.copy(alpha = 0.50f), shape)
            .clickable { player.setFullPlayerOpen(true) }
            .testTag("mini_player_bar")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    // Song Artwork / Neon Disc
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(palette.bgBottom)
                            .border(1.5.dp, palette.primaryAccent.copy(alpha = 0.78f), CircleShape)
                            .rotate(rotation),
                        contentAlignment = Alignment.Center
                    ) {
                        val bmp = albumArt
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Album artwork for ${track.name}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .background(palette.primaryAccent.copy(alpha = 0.35f), CircleShape)
                            )
                            Icon(
                                imageVector = Icons.Default.MusicNote,
                                contentDescription = null,
                                tint = palette.primaryAccent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.name,
                            color = palette.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track.artist?.takeIf { it.isNotBlank() } ?: "Unknown Artist",
                            color = palette.textSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Controls: Play/Pause + Next
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = { player.togglePlay() },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("mini_player_toggle_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(palette.primaryAccent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (state.isPlaying) "Pause" else "Play",
                                tint = palette.onAccent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = { player.nextTrack() },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("mini_player_next_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipNext,
                            contentDescription = "Next song",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            // Sleek theme-matched playback progress indicator
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(palette.borderSubtle.copy(alpha = 0.55f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressFraction)
                        .height(3.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(palette.primaryAccent, palette.secondaryAccent)
                            )
                        )
                )
            }
        }
    }
}
