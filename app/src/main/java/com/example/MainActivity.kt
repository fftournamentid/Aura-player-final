package com.example

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.AppTheme
import com.example.data.model.MediaItem
import com.example.data.model.NoteItem
import com.example.data.preferences.AuraPreferencesManager
import com.example.data.preferences.NoteDraft
import com.example.data.repository.AuraRepository
import com.example.hisab.HisabReminderReceiver
import com.example.hisab.HisabReminderScheduler
import com.example.player.AuraAudioPlayer
import com.example.player.MediaPlaybackService
import com.example.ui.components.AnimatedUiCursorOverlay
import com.example.ui.components.FloatingMusicBubbleOverlay
import com.example.ui.components.LocalUiTraceRegistry
import com.example.ui.components.MiniPlayer
import com.example.ui.components.SidebarDrawer
import com.example.ui.components.UiTraceRegistry
import com.example.ui.hisab.HisabCustomerDetailScreen
import com.example.ui.more.MoreScreen
import com.example.ui.music.FullMusicPlayerDialog
import com.example.ui.music.MusicScreen
import com.example.ui.notebook.NoteEditorScreen
import com.example.ui.notebook.NotebookHubScreen
import com.example.ui.theme.LocalAuraPalette
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.ThemeBackdrop
import com.example.ui.vault.VaultScreen
import com.example.ui.video.VideoPlayerDialog
import com.example.ui.video.VideoScreen
import com.example.util.DisplayRefreshRateHelper
import com.example.util.MediaPermissions
import com.example.util.RefreshRateStatus
import com.example.voice.VoiceCommandExecutor
import com.example.voice.VoiceControlManager
import com.example.voice.VoiceNavTarget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val pendingNavEvent = MutableStateFlow<VoiceNavTarget?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as AuraApplication
        handleIncomingIntent(intent, app.audioPlayer)

        val initialRefreshStatus = DisplayRefreshRateHelper.applyAdaptiveRefreshRate(
            activity = this,
            enableHighRefreshRate = app.preferences.settings.value.highRefreshRateEnabled
        )

        setContent {
            val uiSettings by app.preferences.settings.collectAsState()
            var previewTheme by remember { mutableStateOf<AppTheme?>(null) }
            var refreshRateStatus by remember { mutableStateOf(initialRefreshStatus) }
            val externalNav by pendingNavEvent.collectAsState()
            val effectiveTheme = previewTheme ?: uiSettings.selectedTheme

            MyApplicationTheme(
                appTheme = effectiveTheme,
                reducedMotion = uiSettings.reducedMotion
            ) {
                AuraMainApp(
                    repository = app.repository,
                    player = app.audioPlayer,
                    voiceControlManager = app.voiceControlManager,
                    preferences = app.preferences,
                    effectiveTheme = effectiveTheme,
                    refreshRateStatus = refreshRateStatus,
                    externalNavTarget = externalNav,
                    onConsumeExternalNav = { pendingNavEvent.value = null },
                    onHighRefreshRateChanged = { enabled ->
                        preferencesSetHighRefresh(app.preferences, enabled)
                        refreshRateStatus = DisplayRefreshRateHelper.applyAdaptiveRefreshRate(
                            activity = this@MainActivity,
                            enableHighRefreshRate = enabled
                        )
                    },
                    onPreviewThemeChanged = { previewTheme = it }
                )
            }
        }
    }

    private fun preferencesSetHighRefresh(preferences: AuraPreferencesManager, enabled: Boolean) {
        preferences.setHighRefreshRateEnabled(enabled)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val app = application as AuraApplication
        handleIncomingIntent(intent, app.audioPlayer)
    }

    private fun handleIncomingIntent(intent: Intent?, audioPlayer: AuraAudioPlayer) {
        if (intent == null) return
        if (intent.getBooleanExtra(MediaPlaybackService.EXTRA_OPEN_FULL_PLAYER, false)) {
            if (audioPlayer.state.value.currentTrack != null) {
                audioPlayer.setFullPlayerOpen(true)
            }
        }
        if (intent.getBooleanExtra(HisabReminderReceiver.EXTRA_OPEN_HISAB, false)) {
            pendingNavEvent.value = VoiceNavTarget.MY_HISAB
        }
        val voiceTarget = intent.getStringExtra(VoiceCommandExecutor.EXTRA_VOICE_NAV_TARGET)
        if (!voiceTarget.isNullOrBlank()) {
            when (voiceTarget) {
                VoiceNavTarget.NOTEBOOK.name -> pendingNavEvent.value = VoiceNavTarget.NOTEBOOK
                VoiceNavTarget.MY_HISAB.name -> pendingNavEvent.value = VoiceNavTarget.MY_HISAB
            }
        }
    }
}

@Composable
fun AuraMainApp(
    repository: AuraRepository,
    player: AuraAudioPlayer,
    voiceControlManager: VoiceControlManager,
    preferences: AuraPreferencesManager,
    effectiveTheme: AppTheme,
    refreshRateStatus: RefreshRateStatus,
    externalNavTarget: VoiceNavTarget?,
    onConsumeExternalNav: () -> Unit,
    onHighRefreshRateChanged: (Boolean) -> Unit,
    onPreviewThemeChanged: (AppTheme?) -> Unit
) {
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val sharedPrefs = remember { context.getSharedPreferences(AuraPreferencesManager.PREFS_NAME, Context.MODE_PRIVATE) }
    val uiSettings by preferences.settings.collectAsState()
    val palette = LocalAuraPalette.current
    val traceRegistry = remember { UiTraceRegistry() }

    // Pause ambient animations when app is backgrounded for optimal battery & performance
    var isAppResumed by remember { mutableStateOf(true) }

    // Media Permissions state
    var permissionState by remember { mutableStateOf(MediaPermissions.getState(context)) }
    // Microphone permission state (requested ONLY on demand when user enables/tests Voice Control)
    var hasMicPermission by remember { mutableStateOf(MediaPermissions.hasRecordAudioPermission(context)) }
    var pendingMicGrantAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingNotifResultCallback by remember { mutableStateOf<((Boolean) -> Unit)?>(null) }

    val mediaPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        val updated = MediaPermissions.getState(context)
        permissionState = updated
        if (updated.hasAnyMediaAccess) {
            scope.launch { repository.scanDeviceMedia() }
        }
    }

    val voicePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        val grantedMic = MediaPermissions.hasRecordAudioPermission(context)
        hasMicPermission = grantedMic
        voiceControlManager.refreshStatus()
        val pendingAction = pendingMicGrantAction
        pendingMicGrantAction = null
        if (grantedMic) {
            pendingAction?.invoke()
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val callback = pendingNotifResultCallback
        pendingNotifResultCallback = null
        callback?.invoke(granted)
    }

    val requestNotificationPermission: (onResult: (Boolean) -> Unit) -> Unit = { onResult ->
        if (HisabReminderScheduler.hasNotificationPermission(context)) {
            onResult(true)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pendingNotifResultCallback = onResult
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onResult(true)
        }
    }

    // Request required media permissions automatically on first app open, or scan if already granted
    LaunchedEffect(Unit) {
        val currentPerm = MediaPermissions.getState(context)
        permissionState = currentPerm
        hasMicPermission = MediaPermissions.hasRecordAudioPermission(context)
        voiceControlManager.refreshStatus()
        if (currentPerm.hasAnyMediaAccess && uiSettings.autoScanOnLaunch) {
            repository.scanDeviceMedia()
        }
        val alreadyPrompted = sharedPrefs.getBoolean("initial_media_perm_requested", false)
        if (!currentPerm.hasAllFullMediaAccess && !alreadyPrompted) {
            sharedPrefs.edit().putBoolean("initial_media_perm_requested", true).apply()
            mediaPermissionLauncher.launch(MediaPermissions.requiredMediaPermissions())
        }
    }

    // Re-check permissions & lifecycle resume state when returning to foreground
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isAppResumed = true
                    val refreshed = MediaPermissions.getState(context)
                    val gainedNewAccess =
                        (refreshed.hasAudioPermission && !permissionState.hasAudioPermission) ||
                            (refreshed.hasVideoAccess && !permissionState.hasVideoAccess) ||
                            (refreshed.hasFullVideoPermission && !permissionState.hasFullVideoPermission)
                    permissionState = refreshed
                    hasMicPermission = MediaPermissions.hasRecordAudioPermission(context)
                    voiceControlManager.refreshStatus()
                    if (gainedNewAccess) {
                        scope.launch { repository.scanDeviceMedia() }
                    }
                }
                Lifecycle.Event.ON_PAUSE -> {
                    isAppResumed = false
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Main Navigation Tab State: "music", "video", "notebook", "vault", "more"
    var currentTab by remember { mutableStateOf("music") }
    // Lifted Music Sub-Tab ("songs", "favorites", "playlists", "folders", "artists", "albums")
    var musicSubTab by remember { mutableStateOf("songs") }
    // Independent Notebook Hub section: "notebook" (left) | "hisab" (right)
    var notebookHubSection by remember { mutableStateOf("notebook") }
    var subSectionCursorKey by remember { mutableStateOf("music:songs") }

    // Fullscreen Modals & Flows
    var playingVideoItem by remember { mutableStateOf<MediaItem?>(null) }
    var isNoteEditorOpen by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<NoteItem?>(null) }
    var editingDraft by remember { mutableStateOf<NoteDraft?>(null) }
    var activeHisabCustomerId by remember { mutableStateOf<String?>(null) }

    // Floating bubble session hide toggle (hiding never stops playback!)
    var isBubbleHiddenByUser by remember { mutableStateOf(false) }

    val allNotes by repository.allNotes.collectAsState(initial = emptyList())
    val playerState by player.state.collectAsState()

    val isFullScreenOverlayOpen = isNoteEditorOpen || activeHisabCustomerId != null

    // Handle in-app Jarvis voice navigation ("Hey Jarvis, Open Notebook" / "Open My Hisab")
    LaunchedEffect(voiceControlManager) {
        voiceControlManager.navigationEvents.collect { target ->
            player.setFullPlayerOpen(false)
            playingVideoItem = null
            isNoteEditorOpen = false
            activeHisabCustomerId = null
            when (target) {
                VoiceNavTarget.NOTEBOOK -> {
                    currentTab = "notebook"
                    notebookHubSection = "notebook"
                    subSectionCursorKey = "notebook:notes"
                }
                VoiceNavTarget.MY_HISAB -> {
                    currentTab = "notebook"
                    notebookHubSection = "hisab"
                    subSectionCursorKey = "notebook:hisab"
                }
            }
        }
    }

    // Handle external notification / intent navigation (e.g. tapping My Hisab payment reminder)
    LaunchedEffect(externalNavTarget) {
        val target = externalNavTarget ?: return@LaunchedEffect
        player.setFullPlayerOpen(false)
        playingVideoItem = null
        isNoteEditorOpen = false
        activeHisabCustomerId = null
        when (target) {
            VoiceNavTarget.NOTEBOOK -> {
                currentTab = "notebook"
                notebookHubSection = "notebook"
                subSectionCursorKey = "notebook:notes"
            }
            VoiceNavTarget.MY_HISAB -> {
                currentTab = "notebook"
                notebookHubSection = "hisab"
                subSectionCursorKey = "notebook:hisab"
            }
        }
        onConsumeExternalNav()
    }

    // Request POST_NOTIFICATIONS once on Android 13+ when user starts playing music so MediaStyle controls show cleanly
    LaunchedEffect(playerState.currentTrack?.id, playerState.isPlaying) {
        if (playerState.currentTrack != null && playerState.isPlaying) {
            isBubbleHiddenByUser = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !MediaPermissions.hasPostNotificationsPermission(context)
            ) {
                val promptedNotif = sharedPrefs.getBoolean("playback_notif_perm_requested", false)
                if (!promptedNotif) {
                    sharedPrefs.edit().putBoolean("playback_notif_perm_requested", true).apply()
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
    }

    // Unified Section Key that triggers the Animated UI Cursor once per opened section
    val effectiveSectionKey = remember(currentTab, musicSubTab, notebookHubSection, subSectionCursorKey, isNoteEditorOpen, activeHisabCustomerId) {
        when {
            isNoteEditorOpen -> "notebook:editor"
            activeHisabCustomerId != null -> "hisab:customer_detail"
            currentTab == "music" -> "music:$musicSubTab"
            currentTab == "notebook" -> "notebook:$notebookHubSection"
            subSectionCursorKey.startsWith("$currentTab:") -> subSectionCursorKey
            else -> "$currentTab:root"
        }
    }

    // Smart Player Presentation Logic:
    // - Bottom Mini Player Bar inside main Music (Songs) view
    // - Circular Draggable Floating Music Bubble across Video, Folders, Artists, Albums, Favorites, Vault, Notebook, My Hisab, Settings
    val isInMainMusicView = currentTab == "music" && musicSubTab == "songs" && !isFullScreenOverlayOpen
    val showBottomMiniPlayer = playerState.currentTrack != null &&
        !playerState.isFullPlayerOpen &&
        isInMainMusicView &&
        uiSettings.miniPlayerEnabled
    val showFloatingBubble = playerState.currentTrack != null &&
        !playerState.isFullPlayerOpen &&
        !isInMainMusicView &&
        !isFullScreenOverlayOpen &&
        playingVideoItem == null &&
        uiSettings.floatingBubbleEnabled &&
        !isBubbleHiddenByUser

    // System Back Handling (NoteEditorScreen & HisabCustomerDetailScreen handle their own BackHandler)
    BackHandler(
        enabled = !isFullScreenOverlayOpen && (playingVideoItem != null || playerState.isFullPlayerOpen || drawerState.isOpen || currentTab != "music")
    ) {
        when {
            drawerState.isOpen -> scope.launch { drawerState.close() }
            playingVideoItem != null -> playingVideoItem = null
            playerState.isFullPlayerOpen -> player.setFullPlayerOpen(false)
            currentTab != "music" -> currentTab = "music"
        }
    }

    val navItemColors = NavigationBarItemDefaults.colors(
        selectedIconColor = palette.primaryAccent,
        selectedTextColor = palette.primaryAccent,
        unselectedIconColor = palette.textSecondary,
        unselectedTextColor = palette.textSecondary,
        indicatorColor = palette.primaryAccent.copy(alpha = 0.18f)
    )

    CompositionLocalProvider(LocalUiTraceRegistry provides traceRegistry) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = !isFullScreenOverlayOpen,
            drawerContent = {
                ModalDrawerSheet(drawerContainerColor = Color.Transparent) {
                    SidebarDrawer(
                        player = player,
                        onNavigate = { tab ->
                            currentTab = tab
                            scope.launch { drawerState.close() }
                        },
                        onClose = { scope.launch { drawerState.close() } }
                    )
                }
            }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.bgBottom)
            ) {
                // Fixed Animated Theme Backdrop (auto-pauses when backgrounded or Reduced Motion is ON)
                ThemeBackdrop(
                    theme = effectiveTheme,
                    animate = isAppResumed && !uiSettings.reducedMotion
                )

                Scaffold(
                    containerColor = Color.Transparent,
                    bottomBar = {
                        if (!isFullScreenOverlayOpen) {
                            Column(modifier = Modifier.navigationBarsPadding()) {
                                // Smart Bottom Mini Player Bar (shown smoothly inside Music section)
                                AnimatedVisibility(
                                    visible = showBottomMiniPlayer,
                                    enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
                                    exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut()
                                ) {
                                    MiniPlayer(
                                        player = player,
                                        reducedMotion = uiSettings.reducedMotion || !isAppResumed
                                    )
                                }

                                NavigationBar(
                                    containerColor = palette.surface.copy(alpha = 0.96f),
                                    contentColor = palette.textPrimary,
                                    tonalElevation = 8.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    NavigationBarItem(
                                        selected = currentTab == "music",
                                        onClick = { currentTab = "music" },
                                        icon = {
                                            Icon(
                                                imageVector = Icons.Default.MusicNote,
                                                contentDescription = "Music",
                                                modifier = Modifier.size(22.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = "Music",
                                                fontSize = 11.sp,
                                                fontWeight = if (currentTab == "music") FontWeight.Bold else FontWeight.Normal,
                                                maxLines = 1
                                            )
                                        },
                                        colors = navItemColors,
                                        modifier = Modifier.testTag("nav_music")
                                    )

                                    NavigationBarItem(
                                        selected = currentTab == "video",
                                        onClick = { currentTab = "video" },
                                        icon = {
                                            Icon(
                                                imageVector = Icons.Default.Videocam,
                                                contentDescription = "Video",
                                                modifier = Modifier.size(22.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = "Video",
                                                fontSize = 11.sp,
                                                fontWeight = if (currentTab == "video") FontWeight.Bold else FontWeight.Normal,
                                                maxLines = 1
                                            )
                                        },
                                        colors = navItemColors,
                                        modifier = Modifier.testTag("nav_video")
                                    )

                                    NavigationBarItem(
                                        selected = currentTab == "notebook",
                                        onClick = { currentTab = "notebook" },
                                        icon = {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Notes,
                                                contentDescription = "Notebook",
                                                modifier = Modifier.size(22.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = "Notes",
                                                fontSize = 11.sp,
                                                fontWeight = if (currentTab == "notebook") FontWeight.Bold else FontWeight.Normal,
                                                maxLines = 1
                                            )
                                        },
                                        colors = navItemColors,
                                        modifier = Modifier.testTag("nav_notebook")
                                    )

                                    NavigationBarItem(
                                        selected = currentTab == "vault",
                                        onClick = { currentTab = "vault" },
                                        icon = {
                                            Icon(
                                                imageVector = Icons.Default.FolderSpecial,
                                                contentDescription = "Vault",
                                                modifier = Modifier.size(22.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = "Vault",
                                                fontSize = 11.sp,
                                                fontWeight = if (currentTab == "vault") FontWeight.Bold else FontWeight.Normal,
                                                maxLines = 1
                                            )
                                        },
                                        colors = navItemColors,
                                        modifier = Modifier.testTag("nav_vault")
                                    )

                                    NavigationBarItem(
                                        selected = currentTab == "more",
                                        onClick = { currentTab = "more" },
                                        icon = {
                                            Icon(
                                                imageVector = Icons.Default.MoreHoriz,
                                                contentDescription = "More",
                                                modifier = Modifier.size(22.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = "More",
                                                fontSize = 11.sp,
                                                fontWeight = if (currentTab == "more") FontWeight.Bold else FontWeight.Normal,
                                                maxLines = 1
                                            )
                                        },
                                        colors = navItemColors,
                                        modifier = Modifier.testTag("nav_more")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        when (currentTab) {
                            "music" -> {
                                MusicScreen(
                                    repository = repository,
                                    player = player,
                                    permissionState = permissionState,
                                    activeSubTab = musicSubTab,
                                    onSubTabChange = { newSub ->
                                        musicSubTab = newSub
                                        subSectionCursorKey = "music:$newSub"
                                    },
                                    onRequestAudioPermission = {
                                        mediaPermissionLauncher.launch(MediaPermissions.audioRequestPermissions())
                                    },
                                    onOpenAppSettings = { MediaPermissions.openAppSettings(context) },
                                    onOpenSidebar = { scope.launch { drawerState.open() } },
                                    onShareTrack = { currentTab = "more" }
                                )
                            }
                            "video" -> {
                                VideoScreen(
                                    repository = repository,
                                    permissionState = permissionState,
                                    onRequestVideoPermission = {
                                        mediaPermissionLauncher.launch(MediaPermissions.videoRequestPermissions())
                                    },
                                    onOpenAppSettings = { MediaPermissions.openAppSettings(context) },
                                    onOpenSidebar = { scope.launch { drawerState.open() } },
                                    onPlayVideo = { video ->
                                        player.pause()
                                        playingVideoItem = video
                                    },
                                    onNavigateToVault = { currentTab = "vault" },
                                    onSectionKeyChanged = { key -> subSectionCursorKey = key }
                                )
                            }
                            "notebook" -> {
                                NotebookHubScreen(
                                    activeSection = notebookHubSection,
                                    onSectionChange = { section ->
                                        notebookHubSection = section
                                        subSectionCursorKey = "notebook:$section"
                                    },
                                    notes = allNotes,
                                    repository = repository,
                                    preferences = preferences,
                                    uiSettings = uiSettings,
                                    onOpenDrawer = { scope.launch { drawerState.open() } },
                                    onCreateNewNote = {
                                        editingNote = null
                                        editingDraft = null
                                        isNoteEditorOpen = true
                                    },
                                    onOpenNote = { note ->
                                        editingNote = note
                                        editingDraft = null
                                        isNoteEditorOpen = true
                                    },
                                    onRestoreDraft = {
                                        val draft = preferences.loadNoteDraft()
                                        if (draft != null) {
                                            editingNote = draft.noteId?.let { id ->
                                                allNotes.firstOrNull { it.id == id }
                                            }
                                            editingDraft = draft
                                            isNoteEditorOpen = true
                                        }
                                    },
                                    onOpenHisabCustomer = { customerId ->
                                        activeHisabCustomerId = customerId
                                    },
                                    onRequestNotificationPermission = requestNotificationPermission
                                )
                            }
                            "vault" -> {
                                VaultScreen(
                                    repository = repository,
                                    onOpenSidebar = { scope.launch { drawerState.open() } },
                                    onNavigateToVideo = { currentTab = "video" },
                                    onPlayRestoredVideo = { video ->
                                        player.pause()
                                        playingVideoItem = video
                                    },
                                    onSectionKeyChanged = { key -> subSectionCursorKey = key }
                                )
                            }
                            "more" -> {
                                MoreScreen(
                                    repository = repository,
                                    voiceControlManager = voiceControlManager,
                                    preferences = preferences,
                                    uiSettings = uiSettings,
                                    refreshRateStatus = refreshRateStatus,
                                    permissionState = permissionState,
                                    hasMicPermission = hasMicPermission,
                                    onHighRefreshRateChanged = onHighRefreshRateChanged,
                                    onPreviewThemeChanged = onPreviewThemeChanged,
                                    onSelectTheme = { newTheme -> preferences.setTheme(newTheme) },
                                    onRestoreHiddenBubble = { isBubbleHiddenByUser = false },
                                    onRequestMediaPermissions = {
                                        mediaPermissionLauncher.launch(MediaPermissions.requiredMediaPermissions())
                                    },
                                    onRequestMicPermission = { afterGrant ->
                                        if (MediaPermissions.hasRecordAudioPermission(context)) {
                                            hasMicPermission = true
                                            afterGrant()
                                        } else {
                                            pendingMicGrantAction = afterGrant
                                            voicePermissionLauncher.launch(MediaPermissions.voiceControlRequestPermissions())
                                        }
                                    },
                                    onRequestNotificationPermission = requestNotificationPermission,
                                    onOpenAppSettings = { MediaPermissions.openAppSettings(context) },
                                    onOpenSidebar = { scope.launch { drawerState.open() } },
                                    onNavigateToNotebook = {
                                        currentTab = "notebook"
                                        notebookHubSection = "notebook"
                                    },
                                    onNavigateToMyHisab = {
                                        currentTab = "notebook"
                                        notebookHubSection = "hisab"
                                    },
                                    onNavigateToVideo = { currentTab = "video" }
                                )
                            }
                        }
                    }
                }

                // Draggable Floating Music Bubble (shown smoothly across Video, Folders, Artists, Albums, Favorites, Vault, Notes, My Hisab, Settings)
                AnimatedVisibility(
                    visible = showFloatingBubble,
                    enter = scaleIn(initialScale = 0.65f) + fadeIn(),
                    exit = scaleOut(targetScale = 0.65f) + fadeOut()
                ) {
                    FloatingMusicBubbleOverlay(
                        player = player,
                        sizeOption = uiSettings.floatingBubbleSize,
                        animateBubble = uiSettings.floatingBubbleAnimationEnabled && isAppResumed,
                        reducedMotion = uiSettings.reducedMotion,
                        savedXFraction = uiSettings.bubbleXFraction,
                        savedYFraction = uiSettings.bubbleYFraction,
                        onPositionSaved = { xFrac, yFrac ->
                            preferences.saveBubblePosition(xFrac, yFrac)
                        },
                        onHideBubble = { isBubbleHiddenByUser = true }
                    )
                }

                // Full-Screen Note Editor Overlay (IME-safe, full height, auto-draft recovery)
                AnimatedVisibility(
                    visible = isNoteEditorOpen,
                    enter = slideInVertically(initialOffsetY = { it }),
                    exit = slideOutVertically(targetOffsetY = { it })
                ) {
                    NoteEditorScreen(
                        existingNote = editingNote,
                        initialDraft = editingDraft,
                        repository = repository,
                        preferences = preferences,
                        onClose = {
                            isNoteEditorOpen = false
                            editingNote = null
                            editingDraft = null
                        }
                    )
                }

                // Full-Screen My Hisab Customer Account Detail Overlay
                AnimatedVisibility(
                    visible = activeHisabCustomerId != null,
                    enter = slideInVertically(initialOffsetY = { it }),
                    exit = slideOutVertically(targetOffsetY = { it })
                ) {
                    activeHisabCustomerId?.let { customerId ->
                        HisabCustomerDetailScreen(
                            customerId = customerId,
                            repository = repository,
                            uiSettings = uiSettings,
                            onBack = { activeHisabCustomerId = null },
                            onRequestNotificationPermission = requestNotificationPermission
                        )
                    }
                }

                // Full Music Player Modal (6 Templates & Equalizer)
                AnimatedVisibility(
                    visible = playerState.isFullPlayerOpen,
                    enter = slideInVertically(initialOffsetY = { it }),
                    exit = slideOutVertically(targetOffsetY = { it })
                ) {
                    FullMusicPlayerDialog(
                        player = player,
                        onClose = { player.setFullPlayerOpen(false) }
                    )
                }

                // Gesture-Controlled Video Player Modal
                playingVideoItem?.let { video ->
                    VideoPlayerDialog(
                        video = video,
                        onClose = { playingVideoItem = null },
                        onSaveProgress = { _, sec ->
                            scope.launch {
                                repository.updateMedia(video.copy(lastPlayedPosition = sec))
                            }
                        }
                    )
                }

                // Futuristic Real-Position Animated UI-Drawing Cursor Overlay (Visual-Only, Never Blocks Touch)
                AnimatedUiCursorOverlay(
                    sectionTriggerKey = effectiveSectionKey,
                    enabled = uiSettings.cursorEffectEnabled && isAppResumed && !playerState.isFullPlayerOpen && playingVideoItem == null,
                    intensity = uiSettings.cursorIntensity,
                    reducedMotion = uiSettings.reducedMotion
                )
            }
        }
    }
}
