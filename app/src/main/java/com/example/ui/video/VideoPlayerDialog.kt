package com.example.ui.video

import android.app.Activity
import android.content.Context
import android.media.AudioManager
import android.net.Uri
import android.view.WindowManager
import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Brightness5
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.MediaItem
import com.example.ui.theme.AmberNeon
import com.example.ui.theme.CyanNeon
import com.example.ui.theme.EmeraldNeon
import com.example.ui.theme.RoseNeon
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

@Composable
fun VideoPlayerDialog(
    video: MediaItem,
    onClose: () -> Unit,
    onSaveProgress: (String, Long) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val activity = context as? Activity

    var videoViewInstance by remember { mutableStateOf<VideoView?>(null) }
    var isPlaying by remember { mutableStateOf(true) }
    var currentPosition by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(video.duration.coerceAtLeast(30L)) }
    var isControlsVisible by remember { mutableStateOf(true) }
    var isScreenLocked by remember { mutableStateOf(false) }

    // Gestures Feedback Overlays
    var gestureOverlayType by remember { mutableStateOf<String?>(null) } // "brightness", "volume", "forward", "rewind"
    var gestureOverlayValue by remember { mutableStateOf("") }

    // Brightness state (0.1 to 1.0)
    var brightness by remember {
        mutableFloatStateOf(
            activity?.window?.attributes?.screenBrightness?.takeIf { it in 0.1f..1.0f } ?: 0.6f
        )
    }

    // Volume state (0.0 to 1.0)
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).toFloat() }
    var volume by remember {
        mutableFloatStateOf(
            audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) / maxVolume
        )
    }

    // Playback Speed (1.0x, 1.25x, 1.5x, 2.0x, 0.75x)
    val speedOptions = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
    var speedIndex by remember { mutableIntStateOf(1) }

    // Aspect ratio modes: "contain", "cover", "16:9"
    var aspectMode by remember { mutableStateOf("contain") }

    // Auto-hide controls timer
    LaunchedEffect(isControlsVisible, isPlaying) {
        if (isControlsVisible && isPlaying && !isScreenLocked) {
            delay(3500)
            isControlsVisible = false
        }
    }

    // Position tracking ticker
    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            videoViewInstance?.let { vv ->
                if (vv.isPlaying) {
                    currentPosition = (vv.currentPosition / 1000).toLong()
                    val dur = (vv.duration / 1000).toLong()
                    if (dur > 0) duration = dur
                } else {
                    currentPosition = (currentPosition + 1).coerceAtMost(duration)
                }
            } ?: run {
                currentPosition = (currentPosition + 1).coerceAtMost(duration)
            }
            delay(1000)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            videoViewInstance?.stopPlayback()
            onSaveProgress(video.id, currentPosition)
            // Restore window brightness
            activity?.window?.let { win ->
                val lp = win.attributes
                lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                win.attributes = lp
            }
        }
    }

    val formatTime = { sec: Long ->
        val m = sec / 60
        val s = sec % 60
        String.format(Locale.US, "%02d:%02d", m, s)
    }

    val skipSeconds = { seconds: Int ->
        val newPos = (currentPosition + seconds).coerceIn(0L, duration)
        currentPosition = newPos
        videoViewInstance?.seekTo((newPos * 1000).toInt())
        gestureOverlayType = if (seconds > 0) "forward" else "rewind"
        gestureOverlayValue = "${if (seconds > 0) "+" else ""}${seconds}s"
        scope.launch {
            delay(800)
            gestureOverlayType = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(isScreenLocked) {
                detectTapGestures(
                    onTap = {
                        if (!isScreenLocked) isControlsVisible = !isControlsVisible
                    },
                    onDoubleTap = { offset ->
                        if (!isScreenLocked) {
                            if (offset.x < size.width / 2) {
                                skipSeconds(-10)
                            } else {
                                skipSeconds(10)
                            }
                        }
                    }
                )
            }
            .pointerInput(isScreenLocked) {
                if (!isScreenLocked) {
                    detectVerticalDragGestures(
                        onDragStart = { _ -> },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            val isLeft = change.position.x < size.width / 2
                            val delta = -dragAmount / 350f
                            if (isLeft) {
                                // Brightness adjustment
                                brightness = (brightness + delta).coerceIn(0.1f, 1.0f)
                                activity?.window?.let { win ->
                                    val lp = win.attributes
                                    lp.screenBrightness = brightness
                                    win.attributes = lp
                                }
                                gestureOverlayType = "brightness"
                                gestureOverlayValue = "${(brightness * 100).toInt()}%"
                            } else {
                                // Volume adjustment
                                volume = (volume + delta).coerceIn(0.0f, 1.0f)
                                val index = (volume * maxVolume).toInt()
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, index, 0)
                                gestureOverlayType = "volume"
                                gestureOverlayValue = "${(volume * 100).toInt()}%"
                            }
                        },
                        onDragEnd = {
                            scope.launch {
                                delay(600)
                                gestureOverlayType = null
                            }
                        }
                    )
                }
            }
    ) {
        // Android VideoView Native Engine
        val videoModifier = when (aspectMode) {
            "cover" -> Modifier.fillMaxSize()
            "16:9" -> Modifier.fillMaxWidth().aspectRatio(16f / 9f)
            else -> Modifier.fillMaxSize()
        }

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        videoViewInstance = this
                        val file = File(video.uri)
                        if (file.exists()) {
                            setVideoPath(file.absolutePath)
                        } else if (video.uri.startsWith("content://") || video.uri.startsWith("android.resource://")) {
                            setVideoURI(Uri.parse(video.uri))
                        }
                        setOnPreparedListener { mp ->
                            mp.isLooping = true
                            duration = (mp.duration / 1000).toLong().coerceAtLeast(1L)
                            start()
                        }
                        setOnErrorListener { _, what, extra ->
                            android.util.Log.w("VideoPlayerDialog", "Video playback error: what=$what, extra=$extra")
                            true
                        }
                        setOnCompletionListener {
                            isPlaying = false
                        }
                    }
                },
                modifier = videoModifier
            )
        }

        // Gesture Feedback Badge (Center overlay)
        AnimatedVisibility(
            visible = gestureOverlayType != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Box(
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.8f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    when (gestureOverlayType) {
                        "brightness" -> Icon(Icons.Default.Brightness5, null, tint = AmberNeon, modifier = Modifier.size(32.dp))
                        "volume" -> Icon(Icons.Default.VolumeUp, null, tint = CyanNeon, modifier = Modifier.size(32.dp))
                        "forward" -> Icon(Icons.Default.Forward10, null, tint = EmeraldNeon, modifier = Modifier.size(32.dp))
                        "rewind" -> Icon(Icons.Default.Replay10, null, tint = EmeraldNeon, modifier = Modifier.size(32.dp))
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = gestureOverlayValue,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        // Screen Lock Toggle Button (Left Edge)
        IconButton(
            onClick = {
                isScreenLocked = !isScreenLocked
                if (!isScreenLocked) isControlsVisible = true
            },
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 16.dp)
                .size(46.dp)
                .background(
                    if (isScreenLocked) RoseNeon.copy(alpha = 0.8f) else Color.Black.copy(alpha = 0.6f),
                    CircleShape
                )
        ) {
            Icon(
                imageVector = if (isScreenLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                contentDescription = "Screen Lock",
                tint = Color.White
            )
        }

        // Overlaid Controls (Top Header and Bottom Scrubber)
        AnimatedVisibility(
            visible = isControlsVisible && !isScreenLocked,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top Header Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.85f), Color.Transparent)
                            )
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(onClick = onClose) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text(
                                text = video.name.substringBeforeLast('.'),
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            Text(
                                text = "Swipe Left: Brightness • Swipe Right: Volume",
                                color = Color.Gray,
                                fontSize = 10.sp
                            )
                        }
                    }

                    // Quick Control Buttons
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Aspect Ratio Cycle
                        IconButton(
                            onClick = {
                                aspectMode = when (aspectMode) {
                                    "contain" -> "cover"
                                    "cover" -> "16:9"
                                    else -> "contain"
                                }
                            }
                        ) {
                            Icon(Icons.Default.Fullscreen, contentDescription = "Aspect Ratio", tint = CyanNeon)
                        }

                        // Playback Speed Cycle
                        IconButton(
                            onClick = {
                                speedIndex = (speedIndex + 1) % speedOptions.size
                                val spd = speedOptions[speedIndex]
                                gestureOverlayType = "speed"
                                gestureOverlayValue = "${spd}x Speed"
                                scope.launch {
                                    delay(800)
                                    gestureOverlayType = null
                                }
                            }
                        ) {
                            Icon(Icons.Default.Speed, contentDescription = "Speed", tint = AmberNeon)
                        }
                    }
                }

                // Center Play/Pause Indicator Button
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .clickable {
                            isPlaying = !isPlaying
                            videoViewInstance?.let { vv ->
                                if (isPlaying) vv.start() else vv.pause()
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = Color.White,
                        modifier = Modifier.size(36.dp)
                    )
                }

                // Bottom Scrubber Bar & Controls
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.9f))
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    // Slider Scrubber
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatTime(currentPosition),
                            color = Color.LightGray,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        Slider(
                            value = currentPosition.toFloat(),
                            onValueChange = { newVal ->
                                currentPosition = newVal.toLong()
                                videoViewInstance?.seekTo((newVal * 1000).toInt())
                            },
                            valueRange = 0f..duration.toFloat().coerceAtLeast(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = CyanNeon,
                                activeTrackColor = CyanNeon,
                                inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp)
                        )
                        Text(
                            text = formatTime(duration),
                            color = Color.LightGray,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    // Rewind / Forward 10s buttons
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { skipSeconds(-10) }) {
                            Icon(Icons.Default.Replay10, contentDescription = "Rewind 10s", tint = Color.White)
                        }
                        Spacer(modifier = Modifier.width(32.dp))
                        IconButton(
                            onClick = {
                                isPlaying = !isPlaying
                                videoViewInstance?.let { vv ->
                                    if (isPlaying) vv.start() else vv.pause()
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "Play",
                                tint = CyanNeon,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(32.dp))
                        IconButton(onClick = { skipSeconds(10) }) {
                            Icon(Icons.Default.Forward10, contentDescription = "Forward 10s", tint = Color.White)
                        }
                    }
                }
            }
        }
    }
}
