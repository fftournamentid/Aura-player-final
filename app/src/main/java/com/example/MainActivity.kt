package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppTheme
import com.example.data.model.MediaItem
import com.example.data.repository.AuraRepository
import com.example.player.AuraAudioPlayer
import com.example.ui.camera.CameraStudioScreen
import com.example.ui.components.MiniPlayer
import com.example.ui.components.SidebarDrawer
import com.example.ui.more.MoreScreen
import com.example.ui.music.FullMusicPlayerDialog
import com.example.ui.music.MusicScreen
import com.example.ui.theme.CyanNeon
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.ThemeBackdrop
import com.example.ui.vault.VaultScreen
import com.example.ui.video.VideoPlayerDialog
import com.example.ui.video.VideoScreen
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var repository: AuraRepository
    private lateinit var audioPlayer: AuraAudioPlayer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        repository = AuraRepository(this)
        audioPlayer = AuraAudioPlayer(this)

        setContent {
            MyApplicationTheme {
                AuraMainApp(
                    repository = repository,
                    player = audioPlayer
                )
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        audioPlayer.release()
    }
}

@Composable
fun AuraMainApp(
    repository: AuraRepository,
    player: AuraAudioPlayer
) {
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val context = androidx.compose.ui.platform.LocalContext.current
    val sharedPrefs = remember { context.getSharedPreferences("aura_player_prefs", android.content.Context.MODE_PRIVATE) }
    val savedThemeName = remember { sharedPrefs.getString("selected_theme", AppTheme.NEON_ANIME.name) }

    // Main Navigation Tab State: "music", "video", "vault", "more"
    var currentTab by remember { mutableStateOf("music") }
    var currentTheme by remember {
        mutableStateOf(
            try {
                AppTheme.valueOf(savedThemeName ?: AppTheme.NEON_ANIME.name)
            } catch (e: Exception) {
                AppTheme.NEON_ANIME
            }
        )
    }

    // Fullscreen Modals
    var isCameraStudioOpen by remember { mutableStateOf(false) }
    var playingVideoItem by remember { mutableStateOf<MediaItem?>(null) }
    val playerState by player.state.collectAsState()

    // Handle System Back Button
    BackHandler(
        enabled = isCameraStudioOpen || playingVideoItem != null || playerState.isFullPlayerOpen || drawerState.isOpen || currentTab != "music"
    ) {
        when {
            drawerState.isOpen -> scope.launch { drawerState.close() }
            isCameraStudioOpen -> isCameraStudioOpen = false
            playingVideoItem != null -> playingVideoItem = null
            playerState.isFullPlayerOpen -> player.setFullPlayerOpen(false)
            currentTab != "music" -> currentTab = "music"
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = Color.Transparent
            ) {
                SidebarDrawer(
                    player = player,
                    onNavigate = { tab ->
                        currentTab = tab
                        scope.launch { drawerState.close() }
                    },
                    onOpenRecordCamera = {
                        isCameraStudioOpen = true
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
                .background(ObsidianBg)
        ) {
            // Fixed Animated Theme Backdrop (Doesn't jump or flicker on scroll)
            ThemeBackdrop(theme = currentTheme)

            // Main Scaffold Shell
            Scaffold(
                containerColor = Color.Transparent,
                bottomBar = {
                    Column(modifier = Modifier.navigationBarsPadding()) {
                        // Floating Mini Player (Pinned above bottom navigation)
                        if (playerState.currentTrack != null && !playerState.isFullPlayerOpen) {
                            MiniPlayer(
                                player = player
                            )
                        }

                        // M3 Bottom Navigation Bar
                        NavigationBar(
                            containerColor = SurfaceDark.copy(alpha = 0.95f),
                            contentColor = Color.White,
                            tonalElevation = 8.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            // Tab 1: Music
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
                                        fontWeight = if (currentTab == "music") FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = CyanNeon,
                                    selectedTextColor = CyanNeon,
                                    unselectedIconColor = Color.Gray,
                                    unselectedTextColor = Color.Gray,
                                    indicatorColor = CyanNeon.copy(alpha = 0.15f)
                                )
                            )

                            // Tab 2: Video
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
                                        fontWeight = if (currentTab == "video") FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = CyanNeon,
                                    selectedTextColor = CyanNeon,
                                    unselectedIconColor = Color.Gray,
                                    unselectedTextColor = Color.Gray,
                                    indicatorColor = CyanNeon.copy(alpha = 0.15f)
                                )
                            )

                            // Tab 3: Vault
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
                                        fontWeight = if (currentTab == "vault") FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = CyanNeon,
                                    selectedTextColor = CyanNeon,
                                    unselectedIconColor = Color.Gray,
                                    unselectedTextColor = Color.Gray,
                                    indicatorColor = CyanNeon.copy(alpha = 0.15f)
                                )
                            )

                            // Tab 4: More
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
                                        fontWeight = if (currentTab == "more") FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = CyanNeon,
                                    selectedTextColor = CyanNeon,
                                    unselectedIconColor = Color.Gray,
                                    unselectedTextColor = Color.Gray,
                                    indicatorColor = CyanNeon.copy(alpha = 0.15f)
                                )
                            )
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
                                onOpenSidebar = { scope.launch { drawerState.open() } },
                                onShareTrack = { currentTab = "more" }
                            )
                        }
                        "video" -> {
                            VideoScreen(
                                repository = repository,
                                onOpenRecordCamera = { isCameraStudioOpen = true },
                                onPlayVideo = { video ->
                                    player.pause() // Pause audio when playing video
                                    playingVideoItem = video
                                },
                                onNavigateToVault = { currentTab = "vault" }
                            )
                        }
                        "vault" -> {
                            VaultScreen(
                                repository = repository,
                                onPlayRestoredVideo = { video ->
                                    player.pause()
                                    playingVideoItem = video
                                }
                            )
                        }
                        "more" -> {
                            MoreScreen(
                                currentTheme = currentTheme,
                                onSelectTheme = { newTheme ->
                                    currentTheme = newTheme
                                    sharedPrefs.edit().putString("selected_theme", newTheme.name).apply()
                                },
                                onOpenSidebar = { scope.launch { drawerState.open() } },
                                onOpenRecordCamera = { isCameraStudioOpen = true },
                                onNavigateToVideo = { currentTab = "video" }
                            )
                        }
                    }
                }
            }

            // ==================================================================
            // FULLSCREEN MODAL 1: CAMERA STUDIO SCREEN (RECORD VIDEO / REAR & FRONT)
            // ==================================================================
            AnimatedVisibility(
                visible = isCameraStudioOpen,
                enter = slideInVertically(initialOffsetY = { it }),
                exit = slideOutVertically(targetOffsetY = { it })
            ) {
                CameraStudioScreen(
                    repository = repository,
                    onClose = { isCameraStudioOpen = false },
                    onPlayVideo = { video ->
                        isCameraStudioOpen = false
                        player.pause()
                        playingVideoItem = video
                    }
                )
            }

            // ==================================================================
            // FULLSCREEN MODAL 2: FULL MUSIC PLAYER WITH 6 TEMPLATES & EQUALIZER
            // ==================================================================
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

            // ==================================================================
            // FULLSCREEN MODAL 3: GESTURE-CONTROLLED VIDEO PLAYER
            // ==================================================================
            playingVideoItem?.let { video ->
                VideoPlayerDialog(
                    video = video,
                    onClose = { playingVideoItem = null },
                    onSaveProgress = { id, sec ->
                        scope.launch {
                            repository.updateMedia(video.copy(lastPlayedPosition = sec))
                        }
                    }
                )
            }
        }
    }
}
