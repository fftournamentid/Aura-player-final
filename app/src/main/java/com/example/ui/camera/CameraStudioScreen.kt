package com.example.ui.camera

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Environment
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.data.model.CameraAspect
import com.example.data.model.CameraFacingMode
import com.example.data.model.MediaItem
import com.example.data.repository.AuraRepository
import com.example.ui.theme.AmberNeon
import com.example.ui.theme.CyanNeon
import com.example.ui.theme.EmeraldNeon
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RoseNeon
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CameraStudioScreen(
    repository: AuraRepository,
    onClose: () -> Unit = {},
    onPlayVideo: (MediaItem) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    // Permissions State
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        hasCameraPermission = perms[Manifest.permission.CAMERA] ?: hasCameraPermission
        hasAudioPermission = perms[Manifest.permission.RECORD_AUDIO] ?: hasAudioPermission
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission || !hasAudioPermission) {
            permissionLauncher.launch(
                arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
            )
        }
    }

    // Camera Configuration States
    var facingMode by remember { mutableStateOf(CameraFacingMode.BACK) }
    var aspectMode by remember { mutableStateOf(CameraAspect.ASPECT_9_16) }
    var isPhotoMode by remember { mutableStateOf(false) }

    // Recording States
    var isRecording by remember { mutableStateOf(false) }
    var isPaused by remember { mutableStateOf(false) }
    var recordingDuration by remember { mutableLongStateOf(0L) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }

    // Torch & Effects
    var isTorchEnabled by remember { mutableStateOf(false) }
    var isScreenFlashActive by remember { mutableStateOf(false) }
    var gestureToastMessage by remember { mutableStateOf<String?>(null) }
    var autoSaveBanner by remember { mutableStateOf<String?>(null) }

    // Hardware camera refs
    var cameraControlInstance by remember { mutableStateOf<Camera?>(null) }
    var imageCaptureInstance by remember { mutableStateOf<ImageCapture?>(null) }
    var videoCaptureInstance by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var previewViewInstance by remember { mutableStateOf<PreviewView?>(null) }
    var cameraProviderInstance by remember { mutableStateOf<ProcessCameraProvider?>(null) }

    // Drawer & Dialog States
    var isClipsDrawerOpen by remember { mutableStateOf(false) }
    var clipToDelete by remember { mutableStateOf<MediaItem?>(null) }
    var clipToLock by remember { mutableStateOf<MediaItem?>(null) }
    var lockPinInput by remember { mutableStateOf("") }
    var lockPinConfirm by remember { mutableStateOf("") }
    var lockPinError by remember { mutableStateOf<String?>(null) }
    var showPinText by remember { mutableStateOf(false) }

    // Recorded videos from repository
    val allVideos by repository.videos.collectAsState(initial = emptyList())
    val cameraRecordings = allVideos.filter {
        it.folder == "Camera Recordings" || it.id.startsWith("recorded-")
    }

    // Vibration helper
    val triggerVibration = {
        try {
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(120, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(120)
            }
        } catch (e: Exception) {}
    }

    // Flashlight & feedback blink trigger
    val triggerFlashlightBlink = {
        triggerVibration()
        if (facingMode == CameraFacingMode.BACK && cameraControlInstance != null) {
            try {
                cameraControlInstance?.cameraControl?.enableTorch(true)
                scope.launch {
                    delay(300)
                    cameraControlInstance?.cameraControl?.enableTorch(false)
                }
            } catch (e: Exception) {}
        }
        isScreenFlashActive = true
        scope.launch {
            delay(350)
            isScreenFlashActive = false
        }
    }

    // Hardware Proximity Sensor for genuine touchless air gesture control
    val sensorManager = remember { context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager }
    val proximitySensor = remember { sensorManager?.getDefaultSensor(Sensor.TYPE_PROXIMITY) }
    var lastGestureTriggerTime by remember { mutableLongStateOf(0L) }
    var isBackCameraAvailable by remember { mutableStateOf(true) }
    var isFrontCameraAvailable by remember { mutableStateOf(true) }

    // 5-Fingers / Palm Air Gesture trigger
    val triggerHandGesture = {
        triggerFlashlightBlink()
        if (isRecording) {
            if (isPaused) {
                try { activeRecording?.resume() } catch (e: Exception) {}
                isPaused = false
                gestureToastMessage = "✋ Palm Gesture: Video Resumed!"
            } else {
                try { activeRecording?.pause() } catch (e: Exception) {}
                isPaused = true
                gestureToastMessage = "✋ Palm Gesture: Video Paused!"
            }
        } else {
            gestureToastMessage = "✋ Palm Wave: Air Gesture Ready"
        }
        scope.launch {
            delay(2500)
            gestureToastMessage = null
        }
    }

    // Timer ticker
    LaunchedEffect(isRecording, isPaused) {
        if (isRecording && !isPaused) {
            while (isRecording && !isPaused) {
                delay(1000)
                recordingDuration++
            }
        }
    }

    // Robust 3-tier Camera binding function
    val bindCamera: (CameraFacingMode, Boolean) -> Unit = { targetFacing, targetPhotoMode ->
        val provider = cameraProviderInstance
        val pv = previewViewInstance
        if (provider != null && pv != null) {
            try {
                provider.unbindAll()

                val hasBack = try { provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) } catch (e: Exception) { false }
                val hasFront = try { provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) } catch (e: Exception) { false }
                isBackCameraAvailable = hasBack
                isFrontCameraAvailable = hasFront

                val selector = when (targetFacing) {
                    CameraFacingMode.BACK -> {
                        if (hasBack) CameraSelector.DEFAULT_BACK_CAMERA
                        else if (hasFront) CameraSelector.DEFAULT_FRONT_CAMERA
                        else CameraSelector.DEFAULT_BACK_CAMERA
                    }
                    CameraFacingMode.FRONT -> {
                        if (hasFront) CameraSelector.DEFAULT_FRONT_CAMERA
                        else if (hasBack) CameraSelector.DEFAULT_BACK_CAMERA
                        else CameraSelector.DEFAULT_FRONT_CAMERA
                    }
                }

                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(pv.surfaceProvider)
                }

                val qualitySelector = QualitySelector.fromOrderedList(
                    listOf(Quality.HD, Quality.SD, Quality.FHD, Quality.LOWEST),
                    FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)
                )
                val recorder = Recorder.Builder()
                    .setQualitySelector(qualitySelector)
                    .build()
                val videoCapture = VideoCapture.withOutput(recorder)
                videoCaptureInstance = videoCapture

                val imageCapture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build()
                imageCaptureInstance = imageCapture

                var boundCamera: Camera? = null
                try {
                    // Attempt 1: Bind all use cases if device supports 3 concurrent streams
                    boundCamera = provider.bindToLifecycle(
                        lifecycleOwner,
                        selector,
                        preview,
                        videoCapture,
                        imageCapture
                    )
                } catch (e1: Exception) {
                    Log.w("CameraStudio", "Attempt 1 failed: ${e1.message}, trying active mode...")
                    try {
                        // Attempt 2: Bind Preview + active mode use case
                        boundCamera = if (targetPhotoMode) {
                            provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
                        } else {
                            provider.bindToLifecycle(lifecycleOwner, selector, preview, videoCapture)
                        }
                    } catch (e2: Exception) {
                        Log.w("CameraStudio", "Attempt 2 failed: ${e2.message}, binding preview only...")
                        try {
                            // Attempt 3: Bind Preview alone so preview is guaranteed never to glitch or freeze
                            boundCamera = provider.bindToLifecycle(lifecycleOwner, selector, preview)
                        } catch (e3: Exception) {
                            Log.e("CameraStudio", "All camera binding attempts failed: ${e3.message}", e3)
                        }
                    }
                }
                cameraControlInstance = boundCamera
            } catch (e: Exception) {
                Log.e("CameraStudio", "Failed to bind camera use cases: ${e.message}", e)
            }
        }
    }

    val switchFacing: (CameraFacingMode) -> Unit = { targetFacing ->
        if (!isRecording) {
            facingMode = targetFacing
            if (targetFacing == CameraFacingMode.FRONT && isTorchEnabled) {
                isTorchEnabled = false
                try { cameraControlInstance?.cameraControl?.enableTorch(false) } catch (e: Exception) {}
            }
            bindCamera(targetFacing, isPhotoMode)
        }
    }

    val switchMode: (Boolean) -> Unit = { targetPhotoMode ->
        if (!isRecording) {
            isPhotoMode = targetPhotoMode
            bindCamera(facingMode, targetPhotoMode)
        }
    }

    val stopRecording = {
        try {
            activeRecording?.stop()
        } catch (e: Exception) {
            Log.e("CameraStudio", "Error stopping recording: ${e.message}")
        }
        activeRecording = null
        isRecording = false
        isPaused = false
    }

    val startRecording = {
        val vc = videoCaptureInstance
        if (vc != null) {
            try {
                val moviesDir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir
                val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val facingLabel = if (facingMode == CameraFacingMode.BACK) "Rear" else "Front"
                val videoFile = File(moviesDir, "Aura_${facingLabel}_$timeStamp.mp4")

                val outputOptions = FileOutputOptions.Builder(videoFile).build()
                val pendingRecording = vc.output.prepareRecording(context, outputOptions)

                if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                    try {
                        pendingRecording.withAudioEnabled()
                    } catch (e: Exception) {
                        Log.w("CameraStudio", "Audio record init exception", e)
                    }
                }

                recordingDuration = 0L
                activeRecording = pendingRecording.start(ContextCompat.getMainExecutor(context)) { event ->
                    when (event) {
                        is VideoRecordEvent.Start -> {
                            isRecording = true
                            isPaused = false
                            autoSaveBanner = "● Recording Started (${facingLabel} Camera)"
                            scope.launch {
                                delay(2000)
                                if (autoSaveBanner?.startsWith("●") == true) autoSaveBanner = null
                            }
                        }
                        is VideoRecordEvent.Pause -> {
                            isPaused = true
                        }
                        is VideoRecordEvent.Resume -> {
                            isPaused = false
                        }
                        is VideoRecordEvent.Finalize -> {
                            isRecording = false
                            isPaused = false
                            activeRecording = null
                            if (!event.hasError()) {
                                scope.launch {
                                    val savedItem = repository.saveRecordedVideo(
                                        videoFile,
                                        recordingDuration.coerceAtLeast(1L),
                                        facingLabel
                                    )
                                    autoSaveBanner = "✓ ${savedItem.name} Auto-Saved to Phone & Recordings!"
                                    delay(4000)
                                    autoSaveBanner = null
                                }
                            } else {
                                Log.e("CameraStudio", "Recording finalize error: ${event.error}")
                                autoSaveBanner = "Recording failed (Code: ${event.error})"
                                scope.launch {
                                    delay(3000)
                                    autoSaveBanner = null
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("CameraStudio", "Failed to start recording: ${e.message}", e)
                autoSaveBanner = "Could not start recording: ${e.message ?: "Camera busy"}"
                scope.launch {
                    delay(3000)
                    autoSaveBanner = null
                }
            }
        } else {
            autoSaveBanner = "Camera video recorder is not initialized"
            scope.launch {
                delay(2500)
                autoSaveBanner = null
            }
        }
    }

    val capturePhoto = {
        val ic = imageCaptureInstance
        if (ic != null) {
            triggerFlashlightBlink()
            val picsDir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: context.filesDir
            val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val photoFile = File(picsDir, "Aura_Photo_$timeStamp.jpg")

            val outputOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()
            ic.takePicture(
                outputOptions,
                ContextCompat.getMainExecutor(context),
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                        autoSaveBanner = "✓ Photo Auto-Saved to Phone Gallery!"
                        scope.launch {
                            delay(3500)
                            autoSaveBanner = null
                        }
                    }

                    override fun onError(exception: ImageCaptureException) {
                        Log.e("CameraStudio", "Photo capture failed: ${exception.message}", exception)
                        autoSaveBanner = "Photo capture error: ${exception.message}"
                        scope.launch {
                            delay(3000)
                            autoSaveBanner = null
                        }
                    }
                }
            )
        }
    }

    val formatTimer = { sec: Long ->
        val m = sec / 60
        val s = sec % 60
        String.format(Locale.US, "%02d:%02d", m, s)
    }

    DisposableEffect(proximitySensor) {
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                if (event != null && proximitySensor != null) {
                    val distance = event.values.firstOrNull() ?: Float.MAX_VALUE
                    val maxRange = proximitySensor.maximumRange
                    if (distance < maxRange.coerceAtMost(5.0f)) {
                        val now = System.currentTimeMillis()
                        if (now - lastGestureTriggerTime > 2000L) {
                            lastGestureTriggerTime = now
                            triggerHandGesture()
                        }
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        if (proximitySensor != null && sensorManager != null) {
            try {
                sensorManager.registerListener(listener, proximitySensor, SensorManager.SENSOR_DELAY_UI)
            } catch (e: Exception) {}
        }

        onDispose {
            try { sensorManager?.unregisterListener(listener) } catch (e: Exception) {}
            if (isRecording) {
                try { activeRecording?.stop() } catch (e: Exception) {}
            }
            try { cameraProviderInstance?.unbindAll() } catch (e: Exception) {}
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (isScreenFlashActive) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White)
            )
        }

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            val aspectModifier = when (aspectMode) {
                CameraAspect.ASPECT_9_16 -> Modifier.fillMaxHeight().aspectRatio(9f / 16f)
                CameraAspect.ASPECT_16_9 -> Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                CameraAspect.ASPECT_4_3 -> Modifier.fillMaxWidth().aspectRatio(4f / 3f)
                CameraAspect.ASPECT_1_1 -> Modifier.fillMaxWidth().aspectRatio(1f)
            }

            Box(
                modifier = aspectModifier.background(Color.Black)
            ) {
                if (hasCameraPermission) {
                    AndroidView(
                        factory = { ctx ->
                            PreviewView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                                scaleType = PreviewView.ScaleType.FILL_CENTER
                                previewViewInstance = this

                                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                                cameraProviderFuture.addListener({
                                    val provider = cameraProviderFuture.get()
                                    cameraProviderInstance = provider
                                    val hasBack = try { provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) } catch (e: Exception) { false }
                                    val hasFront = try { provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) } catch (e: Exception) { false }
                                    isBackCameraAvailable = hasBack
                                    isFrontCameraAvailable = hasFront
                                    val initialFacing = if (hasBack) CameraFacingMode.BACK else if (hasFront) CameraFacingMode.FRONT else CameraFacingMode.BACK
                                    facingMode = initialFacing
                                    bindCamera(initialFacing, isPhotoMode)
                                }, ContextCompat.getMainExecutor(ctx))
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Camera Permission Required",
                            color = Color.White,
                            fontSize = 14.sp
                        )
                    }
                }

                if (facingMode == CameraFacingMode.BACK) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(76.dp)
                            .border(1.5.dp, EmeraldNeon.copy(alpha = 0.6f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(EmeraldNeon, CircleShape)
                        )
                        Text(
                            text = "REAR AF",
                            color = EmeraldNeon,
                            fontSize = 8.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 4.dp)
                        )
                    }
                }
            }
        }

        // Top Control Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.85f), Color.Transparent)
                    )
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    if (isRecording) stopRecording()
                    onClose()
                },
                modifier = Modifier
                    .size(42.dp)
                    .background(Color.Black.copy(alpha = 0.6f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Close Camera",
                    tint = Color.White
                )
            }

            // Dedicated Rear (Back) vs Front (Selfie) Switch Buttons
            Row(
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.75f), CircleShape)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (facingMode == CameraFacingMode.BACK) RoseNeon else Color.Transparent
                        )
                        .clickable(enabled = !isRecording) {
                            if (facingMode != CameraFacingMode.BACK) {
                                switchFacing(CameraFacingMode.BACK)
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Rear (Back)",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = if (facingMode == CameraFacingMode.BACK) FontWeight.Bold else FontWeight.Normal
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (facingMode == CameraFacingMode.FRONT) RoseNeon else Color.Transparent
                        )
                        .clickable(enabled = !isRecording) {
                            if (facingMode != CameraFacingMode.FRONT) {
                                switchFacing(CameraFacingMode.FRONT)
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Front (Selfie)",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = if (facingMode == CameraFacingMode.FRONT) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }

            // Aspect Ratio Selector
            Row(
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.75f), CircleShape)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                CameraAspect.entries.forEach { aspect ->
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (aspectMode == aspect) Color.White.copy(alpha = 0.25f) else Color.Transparent
                            )
                            .clickable(enabled = !isRecording) {
                                aspectMode = aspect
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = aspect.label,
                            color = if (aspectMode == aspect) Color.White else Color.LightGray,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }

        // Active Camera Sensor Badge
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(top = 56.dp, start = 14.dp)
                .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(
                            if (facingMode == CameraFacingMode.BACK) EmeraldNeon else CyanNeon,
                            CircleShape
                        )
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (facingMode == CameraFacingMode.BACK) "REAR 4K SENSOR" else "FRONT SELFIE LENS",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Active Recording Timer Badge
        if (isRecording) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 56.dp, end = 14.dp)
                    .background(RoseNeon.copy(alpha = 0.9f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(Color.White, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${formatTimer(recordingDuration)} ${if (isPaused) "(PAUSED)" else "REC"}",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Auto-Save Notification Banner
        AnimatedVisibility(
            visible = autoSaveBanner != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 120.dp)
        ) {
            autoSaveBanner?.let { msg ->
                Box(
                    modifier = Modifier
                        .background(EmeraldNeon, RoundedCornerShape(16.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = msg,
                        color = ObsidianBg,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Gesture Feedback Toast
        AnimatedVisibility(
            visible = gestureToastMessage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 96.dp)
        ) {
            gestureToastMessage?.let { msg ->
                Box(
                    modifier = Modifier
                        .background(Color(0xFF6366F1), RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = msg,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Bottom Controls Bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.95f))
                    )
                )
                .padding(bottom = 12.dp)
        ) {
            // Mode Selector and Hand Gesture Tester
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 5-Fingers Hand Gesture Test Trigger Button
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.15f))
                        .clickable { triggerHandGesture() }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.PanTool,
                        contentDescription = "Hand Gesture",
                        tint = AmberNeon,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isRecording) (if (isPaused) "Resume" else "Pause") else "5-Fingers",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Video vs Photo Mode
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    Text(
                        text = "VIDEO",
                        color = if (!isPhotoMode) RoseNeon else Color.Gray,
                        fontSize = 12.sp,
                        fontWeight = if (!isPhotoMode) FontWeight.ExtraBold else FontWeight.Normal,
                        modifier = Modifier
                            .clickable(enabled = !isRecording) { switchMode(false) }
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                    Text(
                        text = "PHOTO",
                        color = if (isPhotoMode) CyanNeon else Color.Gray,
                        fontSize = 12.sp,
                        fontWeight = if (isPhotoMode) FontWeight.ExtraBold else FontWeight.Normal,
                        modifier = Modifier
                            .clickable(enabled = !isRecording) { switchMode(true) }
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }

                // Flashlight / Torch Button
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (isTorchEnabled) AmberNeon else Color.White.copy(alpha = 0.15f)
                        )
                        .clickable {
                            isTorchEnabled = !isTorchEnabled
                            try {
                                cameraControlInstance?.cameraControl?.enableTorch(isTorchEnabled)
                            } catch (e: Exception) {}
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.FlashOn,
                        contentDescription = "Torch",
                        tint = if (isTorchEnabled) ObsidianBg else Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isTorchEnabled) "ON" else "Flash",
                        color = if (isTorchEnabled) ObsidianBg else Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Primary Shutter Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left: Latest Recording Gallery Drawer Button or Pause/Resume
                Box(
                    modifier = Modifier.size(54.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isRecording) {
                        IconButton(
                            onClick = {
                                if (isPaused) {
                                    activeRecording?.resume()
                                    isPaused = false
                                } else {
                                    activeRecording?.pause()
                                    isPaused = true
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .background(Color.White.copy(alpha = 0.2f), CircleShape)
                        ) {
                            Icon(
                                imageVector = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                contentDescription = if (isPaused) "Resume" else "Pause",
                                tint = Color.White
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(SurfaceElevated)
                                .border(1.5.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                                .clickable { isClipsDrawerOpen = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Videocam,
                                contentDescription = "Recorded Videos",
                                tint = RoseNeon,
                                modifier = Modifier.size(26.dp)
                            )
                            if (cameraRecordings.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(18.dp)
                                        .background(RoseNeon, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${cameraRecordings.size}",
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // Center: Big Shutter Button
                Box(
                    modifier = Modifier.size(80.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (!isPhotoMode) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .border(
                                    width = 4.dp,
                                    color = if (isRecording) RoseNeon else Color.White,
                                    shape = CircleShape
                                )
                                .padding(6.dp)
                                .clip(CircleShape)
                                .background(if (isRecording) Color.Transparent else RoseNeon)
                                .clickable {
                                    if (isRecording) {
                                        stopRecording()
                                    } else {
                                        startRecording()
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isRecording) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .background(RoseNeon, RoundedCornerShape(4.dp))
                                )
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .border(width = 4.dp, color = Color.White, shape = CircleShape)
                                .padding(6.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .clickable { capturePhoto() }
                        )
                    }
                }

                // Right: Quick Camera Flip Button (Front / Back)
                IconButton(
                    onClick = {
                        if (!isRecording) {
                            val nextFacing = if (facingMode == CameraFacingMode.BACK) CameraFacingMode.FRONT else CameraFacingMode.BACK
                            switchFacing(nextFacing)
                        }
                    },
                    enabled = !isRecording,
                    modifier = Modifier
                        .size(50.dp)
                        .background(Color.White.copy(alpha = 0.15f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.FlipCameraAndroid,
                        contentDescription = "Flip Camera",
                        tint = Color.White
                    )
                }
            }

            Text(
                text = if (!isPhotoMode) {
                    if (isRecording) "Tap red square to stop & auto-save video" else "Tap red button to record • Rear & Front camera ready"
                } else {
                    "Tap white button to capture photo"
                },
                color = Color.LightGray,
                fontSize = 11.sp,
                fontFamily = FontFamily.SansSerif,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 4.dp)
            )
        }

        // Recorded Clips Drawer
        if (isClipsDrawerOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.95f))
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Videocam,
                                contentDescription = null,
                                tint = RoseNeon,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Camera Recordings",
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${cameraRecordings.size} Videos Saved",
                                    color = Color.Gray,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                        IconButton(onClick = { isClipsDrawerOpen = false }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close Drawer",
                                tint = Color.White
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    if (cameraRecordings.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Default.Videocam,
                                    contentDescription = null,
                                    tint = Color.DarkGray,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "No Videos Recorded Yet",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Switch between Rear & Front camera and start shooting!",
                                    color = Color.Gray,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            itemsIndexed(cameraRecordings) { _, clip ->
                                var isMenuOpen by remember { mutableStateOf(false) }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(SurfaceDark)
                                        .border(1.dp, SurfaceElevated, RoundedCornerShape(16.dp))
                                        .clickable {
                                            isClipsDrawerOpen = false
                                            onPlayVideo(clip)
                                        }
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(ObsidianBg),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.PlayArrow,
                                                contentDescription = "Play",
                                                tint = RoseNeon,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }

                                        Spacer(modifier = Modifier.width(12.dp))

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = clip.name,
                                                color = Color.White,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = "${formatTimer(clip.duration)} • ${clip.artist ?: "Camera"} • MP4",
                                                color = Color.LightGray,
                                                fontSize = 11.sp,
                                                fontFamily = FontFamily.Monospace
                                            )
                                        }
                                    }

                                    Box {
                                        IconButton(onClick = { isMenuOpen = true }) {
                                            Icon(
                                                imageVector = Icons.Default.MoreVert,
                                                contentDescription = "Options",
                                                tint = Color.LightGray
                                            )
                                        }

                                        DropdownMenu(
                                            expanded = isMenuOpen,
                                            onDismissRequest = { isMenuOpen = false }
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("Play Video") },
                                                leadingIcon = {
                                                    Icon(Icons.Default.PlayArrow, null, tint = RoseNeon)
                                                },
                                                onClick = {
                                                    isMenuOpen = false
                                                    isClipsDrawerOpen = false
                                                    onPlayVideo(clip)
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Share Video") },
                                                leadingIcon = {
                                                    Icon(Icons.Default.Share, null, tint = EmeraldNeon)
                                                },
                                                onClick = {
                                                    isMenuOpen = false
                                                    try {
                                                        val file = File(clip.uri)
                                                        if (file.exists()) {
                                                            val contentUri = FileProvider.getUriForFile(
                                                                context,
                                                                "${context.packageName}.fileprovider",
                                                                file
                                                            )
                                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                                type = "video/mp4"
                                                                putExtra(Intent.EXTRA_STREAM, contentUri)
                                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                            }
                                                            context.startActivity(Intent.createChooser(shareIntent, "Share Video"))
                                                        }
                                                    } catch (e: Exception) {
                                                        Log.w("CameraStudio", "Share error: ${e.message}")
                                                    }
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Lock into Vault") },
                                                leadingIcon = {
                                                    Icon(Icons.Default.Lock, null, tint = AmberNeon)
                                                },
                                                onClick = {
                                                    isMenuOpen = false
                                                    clipToLock = clip
                                                    lockPinInput = ""
                                                    lockPinConfirm = ""
                                                    lockPinError = null
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Delete", color = RoseNeon) },
                                                leadingIcon = {
                                                    Icon(Icons.Default.Delete, null, tint = RoseNeon)
                                                },
                                                onClick = {
                                                    isMenuOpen = false
                                                    clipToDelete = clip
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Delete Dialog
        clipToDelete?.let { clip ->
            AlertDialog(
                onDismissRequest = { clipToDelete = null },
                title = { Text("Delete Recording?") },
                text = { Text("Are you sure you want to delete \"${clip.name}\" from device storage?") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            scope.launch {
                                repository.deleteMedia(clip.id)
                                File(clip.uri).delete()
                                clipToDelete = null
                            }
                        }
                    ) {
                        Text("Delete", color = RoseNeon, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { clipToDelete = null }) {
                        Text("Cancel")
                    }
                }
            )
        }

        // Lock Dialog
        clipToLock?.let { clip ->
            AlertDialog(
                onDismissRequest = { clipToLock = null },
                title = { Text("Lock Video into Vault") },
                text = {
                    Column {
                        Text(
                            text = "Set a 4-digit PIN to secure this video in your private Vault.",
                            fontSize = 12.sp,
                            color = Color.LightGray
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = lockPinInput,
                            onValueChange = {
                                lockPinInput = it
                                lockPinError = null
                            },
                            label = { Text("Set PIN / Password") },
                            visualTransformation = if (showPinText) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showPinText = !showPinText }) {
                                    Icon(
                                        imageVector = if (showPinText) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = null
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = lockPinConfirm,
                            onValueChange = {
                                lockPinConfirm = it
                                lockPinError = null
                            },
                            label = { Text("Confirm PIN") },
                            visualTransformation = if (showPinText) VisualTransformation.None else PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (lockPinError != null) {
                            Text(
                                text = lockPinError ?: "",
                                color = RoseNeon,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            if (lockPinInput.length < 4) {
                                lockPinError = "PIN must be at least 4 digits"
                                return@TextButton
                            }
                            if (lockPinInput != lockPinConfirm) {
                                lockPinError = "PINs do not match"
                                return@TextButton
                            }
                            scope.launch {
                                repository.lockVideoToVault(clip, lockPinInput)
                                clipToLock = null
                                autoSaveBanner = "✓ Video locked and moved to Vault!"
                                delay(3500)
                                autoSaveBanner = null
                            }
                        }
                    ) {
                        Text("Lock & Move", color = AmberNeon, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { clipToLock = null }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}
