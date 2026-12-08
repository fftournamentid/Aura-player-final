package com.example.ui.music

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.CustomLabelEntity
import com.example.data.model.MediaItem
import com.example.data.model.PlaylistEntity
import com.example.data.repository.AuraRepository
import com.example.player.AuraAudioPlayer
import com.example.ui.theme.LocalAuraPalette
import com.example.ui.components.AddToPlaylistDialog
import com.example.ui.components.AuraAccentStrip
import com.example.ui.components.AuraEmptyStateCard
import com.example.ui.components.AuraPremiumCard
import com.example.ui.components.AuraStatBadge
import com.example.ui.components.CreateOrEditPlaylistDialog
import com.example.ui.components.EditCustomLabelDialog
import com.example.ui.components.GroupDetailsDialog
import com.example.ui.components.MediaDeleteChoiceDialog
import com.example.ui.components.MediaPermissionBannerCard
import com.example.ui.components.auraAccentForIndex
import com.example.ui.theme.BlueNeon
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CyanBright
import com.example.ui.theme.CyanNeon
import com.example.ui.theme.EmeraldNeon
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RoseNeon
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.VioletNeon
import com.example.util.MediaDeleteManager
import com.example.util.MediaPermissionState
import com.example.util.PermanentDeleteOutcome
import com.example.util.formatMediaDuration
import com.example.util.formatMediaSize
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class MusicGroupFilter(
    val kind: String, // "folder", "artist", "album"
    val value: String
)

@Composable
fun MusicScreen(
    repository: AuraRepository,
    player: AuraAudioPlayer,
    permissionState: MediaPermissionState,
    activeSubTab: String = "songs",
    onSubTabChange: (String) -> Unit = {},
    onRequestAudioPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenSidebar: () -> Unit,
    onShareTrack: (MediaItem) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val allAudio by repository.audioTracks.collectAsState(initial = emptyList())
    val favoriteAudio by repository.favoriteAudioTracks.collectAsState(initial = emptyList())
    val playlists by repository.allPlaylists.collectAsState(initial = emptyList())
    val playlistTrackRefs by repository.allPlaylistTracks.collectAsState(initial = emptyList())
    val customLabelsList by repository.allCustomLabels.collectAsState(initial = emptyList())
    val customLabels = remember(customLabelsList) { customLabelsList.associateBy { it.targetKey } }
    val scanStatus by repository.scanStatus.collectAsState()
    val playerState by player.state.collectAsState()

    var groupFilter by remember { mutableStateOf<MusicGroupFilter?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var isSearchExpanded by remember { mutableStateOf(false) }
    var sortOrder by remember { mutableStateOf("name") } // "name", "date", "folder"

    // Dialogs & Toast
    var infoTargetTrack by remember { mutableStateOf<MediaItem?>(null) }
    var deleteTargetTrack by remember { mutableStateOf<MediaItem?>(null) }
    var pendingConsentDelete by remember { mutableStateOf<Pair<MediaItem, String>?>(null) }
    var editLabelTarget by remember { mutableStateOf<Triple<String, String, String>?>(null) } // targetKey, entityType, originalTitle
    var groupDetailsTarget by remember { mutableStateOf<Pair<String, List<Pair<String, String>>>?>(null) }
    var addToPlaylistTrack by remember { mutableStateOf<MediaItem?>(null) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var editTargetPlaylist by remember { mutableStateOf<PlaylistEntity?>(null) }
    var deleteTargetPlaylist by remember { mutableStateOf<PlaylistEntity?>(null) }
    var musicToast by remember { mutableStateOf<String?>(null) }

    fun displayTitle(targetKey: String, original: String): String =
        customLabels[targetKey]?.customTitle?.takeIf { it.isNotBlank() } ?: original

    fun showToast(message: String) {
        musicToast = message
        scope.launch {
            delay(2800)
            if (musicToast == message) musicToast = null
        }
    }

    val deleteConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val pending = pendingConsentDelete
        pendingConsentDelete = null
        if (pending == null) return@rememberLauncherForActivityResult
        val (item, exactName) = pending
        if (result.resultCode == Activity.RESULT_OK) {
            scope.launch {
                player.removeTrackFromQueue(item.id)
                repository.deleteMedia(item.id)
                repository.scanDeviceMedia()
                showToast("Permanently deleted \"$exactName\" from device")
            }
        } else {
            showToast("Deletion cancelled — \"$exactName\" was kept on device")
        }
    }

    val foldersMap = remember(allAudio) {
        allAudio.groupBy { it.folder.ifBlank { "Music" } }
            .entries.sortedBy { it.key.lowercase() }
    }
    val artistsMap = remember(allAudio) {
        allAudio.groupBy { it.artist?.takeIf { a -> a.isNotBlank() } ?: "Unknown Artist" }
            .entries.sortedBy { it.key.lowercase() }
    }
    val albumsMap = remember(allAudio) {
        allAudio.groupBy { it.album?.takeIf { a -> a.isNotBlank() } ?: "Unknown Album" }
            .entries.sortedBy { it.key.lowercase() }
    }

    val baseTrackSource = remember(activeSubTab, groupFilter, allAudio, favoriteAudio, playlistTrackRefs) {
        when {
            groupFilter != null -> {
                val filter = groupFilter!!
                when (filter.kind) {
                    "playlist" -> {
                        val ids = playlistTrackRefs.filter { it.playlistId == filter.value }.map { it.mediaId }.toSet()
                        allAudio.filter { it.id in ids }
                    }
                    else -> allAudio.filter { item ->
                        when (filter.kind) {
                            "folder" -> item.folder.ifBlank { "Music" } == filter.value
                            "artist" -> (item.artist?.takeIf { a -> a.isNotBlank() } ?: "Unknown Artist") == filter.value
                            "album" -> (item.album?.takeIf { a -> a.isNotBlank() } ?: "Unknown Album") == filter.value
                            else -> true
                        }
                    }
                }
            }
            activeSubTab == "favorites" -> favoriteAudio
            else -> allAudio
        }
    }

    val displayedTracks = remember(baseTrackSource, searchQuery, sortOrder) {
        val q = searchQuery.trim()
        baseTrackSource.filter { t ->
            q.isEmpty() ||
                t.name.contains(q, ignoreCase = true) ||
                (t.artist?.contains(q, ignoreCase = true) == true) ||
                (t.album?.contains(q, ignoreCase = true) == true) ||
                t.folder.contains(q, ignoreCase = true)
        }.let { list ->
            when (sortOrder) {
                "name" -> list.sortedBy { it.name.lowercase() }
                "date" -> list.sortedByDescending { it.addedAt }
                else -> list.sortedBy { it.folder.lowercase() }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp)
        ) {
            val palette = LocalAuraPalette.current
            // Top Header (reserves end space for permanent top-right QR shortcut)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 10.dp, end = 52.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.aura_app_logo),
                        contentDescription = "Aura Player Logo — Open Menu",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .border(
                                1.2.dp,
                                palette.primaryAccent.copy(alpha = 0.6f),
                                RoundedCornerShape(11.dp)
                            )
                            .clickable(onClick = onOpenSidebar)
                            .testTag("music_menu_button")
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Aura Player",
                            color = palette.textPrimary,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (scanStatus.isScanning) {
                                "Scanning device audio..."
                            } else {
                                "${allAudio.size} songs • ${favoriteAudio.size} favorites"
                            },
                            color = CyanBright,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            if (!permissionState.hasAudioPermission) {
                                onRequestAudioPermission()
                            } else {
                                scope.launch {
                                    showToast("Rescanning device music...")
                                    repository.scanDeviceMedia()
                                    val count = repository.scanStatus.value.lastScannedAudioCount
                                    showToast("Music library updated ($count songs found)")
                                }
                            }
                        },
                        modifier = Modifier.testTag("music_refresh_button")
                    ) {
                        if (scanStatus.isScanning) {
                            CircularProgressIndicator(
                                color = CyanNeon,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Rescan Music",
                                tint = CyanNeon
                            )
                        }
                    }

                    IconButton(
                        onClick = { isSearchExpanded = !isSearchExpanded },
                        modifier = Modifier.testTag("music_search_toggle")
                    ) {
                        Icon(
                            imageVector = if (isSearchExpanded) Icons.Default.Close else Icons.Default.Search,
                            contentDescription = "Search Music",
                            tint = if (isSearchExpanded) CyanNeon else TextPrimary
                        )
                    }
                }
            }

            // Collapsible Search Input
            AnimatedVisibility(visible = isSearchExpanded) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            "Search songs, artists, albums, folders...",
                            fontSize = 13.sp,
                            color = TextTertiary
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null, tint = CyanNeon)
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear", tint = TextSecondary)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanNeon,
                        unfocusedBorderColor = BorderSubtle,
                        focusedContainerColor = SurfaceElevated.copy(alpha = 0.9f),
                        unfocusedContainerColor = SurfaceDark.copy(alpha = 0.9f),
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        cursorColor = CyanNeon
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .testTag("music_search_input")
                )
            }

            // Scrollable Sub-Tabs: Songs | Favorites | Folders | Artists | Albums
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val tabs = listOf(
                    Triple("songs", "Songs (${allAudio.size})", CyanNeon),
                    Triple("favorites", "Favorites (${favoriteAudio.size})", RoseNeon),
                    Triple("playlists", "Playlists (${playlists.size})", EmeraldNeon),
                    Triple("folders", "Folders (${foldersMap.size})", BlueNeon),
                    Triple("artists", "Artists (${artistsMap.size})", VioletNeon),
                    Triple("albums", "Albums (${albumsMap.size})", CyanBright)
                )
                tabs.forEach { (tabId, label, accent) ->
                    val isSelected = activeSubTab == tabId && groupFilter == null
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) accent.copy(alpha = 0.2f) else SurfaceDark.copy(alpha = 0.85f),
                        border = BorderStroke(
                            width = if (isSelected) 1.2.dp else 1.dp,
                            color = if (isSelected) accent else BorderSubtle
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                onSubTabChange(tabId)
                                groupFilter = null
                            }
                            .testTag("music_tab_$tabId")
                    ) {
                        Text(
                            text = label,
                            color = if (isSelected) accent else TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                        )
                    }
                }
            }

            // Permission Banner if Audio Permission Missing
            if (!permissionState.hasAudioPermission) {
                MediaPermissionBannerCard(
                    title = "Allow Music Library Access",
                    description = "Grant audio permission so Aura Player can automatically scan your phone's songs, artists, albums, and folders.",
                    primaryLabel = "Grant Music Access",
                    accentColor = CyanNeon,
                    onRequestPermission = onRequestAudioPermission,
                    onOpenSettings = onOpenAppSettings,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }

            // Group Drill-Down Breadcrumb (Folder / Artist / Album)
            groupFilter?.let { filter ->
                AuraPremiumCard(
                    accentColor = BlueNeon,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            IconButton(onClick = { groupFilter = null }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = TextPrimary
                                )
                            }
                            Column {
                                val resolvedHeader = when (filter.kind) {
                                    "playlist" -> playlists.firstOrNull { it.id == filter.value }?.name ?: "Playlist"
                                    "folder" -> displayTitle("folder:${filter.value}", filter.value)
                                    "artist" -> displayTitle("artist:${filter.value}", filter.value)
                                    "album" -> displayTitle("album:${filter.value}", filter.value)
                                    else -> filter.value
                                }
                                Text(
                                    text = resolvedHeader,
                                    color = TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${filter.kind.replaceFirstChar { it.uppercase() }} • ${displayedTracks.size} songs",
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        if (displayedTracks.isNotEmpty()) {
                            Surface(
                                shape = CircleShape,
                                color = CyanNeon.copy(alpha = 0.2f),
                                border = BorderStroke(1.dp, CyanNeon.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { player.playTrack(displayedTracks[0], displayedTracks) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.PlayArrow, null, tint = CyanNeon, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Play All", color = CyanNeon, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // Action Strip for Songs / Favorites
            val showingTrackList = activeSubTab == "songs" || activeSubTab == "favorites" || groupFilter != null
            if (showingTrackList && groupFilter == null && displayedTracks.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CyanNeon.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, CyanNeon.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { player.playTrack(displayedTracks[0], displayedTracks) }
                                .testTag("music_play_all_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.PlayArrow, null, tint = CyanNeon, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Play (${displayedTracks.size})",
                                    color = CyanNeon,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SurfaceElevated.copy(alpha = 0.9f),
                            border = BorderStroke(1.dp, VioletNeon.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    player.toggleShuffle()
                                    player.playTrack(displayedTracks.random(), displayedTracks)
                                }
                                .testTag("music_shuffle_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Shuffle, null, tint = VioletNeon, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Shuffle", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SurfaceElevated.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                sortOrder = when (sortOrder) {
                                    "name" -> "date"
                                    "date" -> "folder"
                                    else -> "name"
                                }
                                showToast(
                                    "Sorted by " + when (sortOrder) {
                                        "name" -> "Title (A–Z)"
                                        "date" -> "Recently Added"
                                        else -> "Folder"
                                    }
                                )
                            }
                            .testTag("music_sort_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Sort, contentDescription = "Sort songs", tint = CyanBright, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = when (sortOrder) {
                                    "name" -> "A-Z"
                                    "date" -> "New"
                                    else -> "Folder"
                                },
                                color = TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // ==================================================================
            // VIEW 1: SONGS / FAVORITES / GROUP DRILL-DOWN LIST
            // ==================================================================
            if (showingTrackList) {
                if (displayedTracks.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            activeSubTab == "favorites" -> AuraEmptyStateCard(
                                icon = Icons.Default.Favorite,
                                title = "No Favorite Songs Yet",
                                subtitle = "Tap the heart button on any song card—or long-press a song—to keep your favorites here permanently.",
                                accentColor = RoseNeon,
                                actionLabel = "Browse Songs",
                                onAction = { onSubTabChange("songs") }
                            )
                            searchQuery.isNotBlank() -> AuraEmptyStateCard(
                                icon = Icons.Default.Search,
                                title = "No Matching Songs",
                                subtitle = "No tracks matched \"$searchQuery\".",
                                accentColor = CyanNeon,
                                actionLabel = "Clear Search",
                                onAction = { searchQuery = "" }
                            )
                            !permissionState.hasAudioPermission -> AuraEmptyStateCard(
                                icon = Icons.Default.MusicNote,
                                title = "Music Permission Needed",
                                subtitle = "Once allowed, Aura Player automatically discovers all music stored on your phone.",
                                accentColor = CyanNeon,
                                actionLabel = "Grant Permission",
                                onAction = onRequestAudioPermission
                            )
                            else -> AuraEmptyStateCard(
                                icon = Icons.Default.MusicNote,
                                title = if (scanStatus.isScanning) "Scanning Your Device..." else "No Audio Files Found",
                                subtitle = "Add MP3, M4A, FLAC, or WAV files to your device and tap Refresh to scan automatically.",
                                accentColor = BlueNeon,
                                actionLabel = "Rescan Music",
                                onAction = {
                                    scope.launch { repository.scanDeviceMedia() }
                                }
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 120.dp)
                    ) {
                        itemsIndexed(displayedTracks, key = { _, t -> t.id }) { index, track ->
                            val isCurrent = playerState.currentTrack?.id == track.id
                            val cardAccent = if (isCurrent) CyanNeon else if (track.isFavorite) RoseNeon else auraAccentForIndex(index)
                            var isMenuOpen by remember { mutableStateOf(false) }

                            Box(modifier = Modifier.fillMaxWidth()) {
                                AuraPremiumCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("song_card_${track.id}"),
                                    accentColor = cardAccent,
                                    isHighlighted = isCurrent,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    onClick = { player.playTrack(track, displayedTracks) },
                                    onLongClick = { isMenuOpen = true }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AuraAccentStrip(
                                            color = cardAccent,
                                            height = 38.dp
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))

                                        // Track Artwork Icon
                                        Box(
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(
                                                            cardAccent.copy(alpha = 0.28f),
                                                            ObsidianBg
                                                        )
                                                    )
                                                )
                                                .border(
                                                    1.dp,
                                                    cardAccent.copy(alpha = if (isCurrent) 0.7f else 0.3f),
                                                    RoundedCornerShape(12.dp)
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (isCurrent && playerState.isPlaying) {
                                                    Icons.Default.Equalizer
                                                } else {
                                                    Icons.Default.MusicNote
                                                },
                                                contentDescription = null,
                                                tint = if (isCurrent) CyanBright else cardAccent,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }

                                        Spacer(modifier = Modifier.width(12.dp))

                                        // Clean Song Metadata
                                        val shownTitle = displayTitle("media:${track.id}", track.name)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = shownTitle,
                                                color = if (isCurrent) CyanBright else TextPrimary,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = "${track.artist ?: "Unknown Artist"} • ${track.album ?: track.folder}",
                                                color = TextSecondary,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = formatMediaDuration(track.duration),
                                                    color = CyanBright,
                                                    fontSize = 10.sp,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = "• ${track.format} • ${track.folder}",
                                                    color = TextTertiary,
                                                    fontSize = 10.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        // Heart Favorite Toggle Button
                                        IconButton(
                                            onClick = {
                                                val nextFav = !track.isFavorite
                                                scope.launch {
                                                    repository.toggleFavorite(track.id, nextFav)
                                                    player.updateTrackMetadata(track.copy(isFavorite = nextFav))
                                                }
                                                showToast(
                                                    if (nextFav) "Added to Favorites" else "Removed from Favorites"
                                                )
                                            },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("favorite_button_${track.id}")
                                        ) {
                                            Icon(
                                                imageVector = if (track.isFavorite) {
                                                    Icons.Filled.Favorite
                                                } else {
                                                    Icons.Outlined.FavoriteBorder
                                                },
                                                contentDescription = if (track.isFavorite) {
                                                    "Remove from Favorites"
                                                } else {
                                                    "Add to Favorites"
                                                },
                                                tint = if (track.isFavorite) RoseNeon else TextSecondary,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }

                                        // Overflow Menu Button (also opened via long-press on the card)
                                        Box {
                                            IconButton(
                                                onClick = { isMenuOpen = true },
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .testTag("song_options_${track.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.MoreVert,
                                                    contentDescription = "Song options",
                                                    tint = TextSecondary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }

                                            DropdownMenu(
                                                expanded = isMenuOpen,
                                                onDismissRequest = { isMenuOpen = false },
                                                modifier = Modifier.background(SurfaceElevated)
                                            ) {
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            if (track.isFavorite) "Remove from Favorites" else "Add to Favorites",
                                                            color = TextPrimary
                                                        )
                                                    },
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = if (track.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                                            contentDescription = null,
                                                            tint = RoseNeon
                                                        )
                                                    },
                                                    onClick = {
                                                        isMenuOpen = false
                                                        val nextFav = !track.isFavorite
                                                        scope.launch {
                                                            repository.toggleFavorite(track.id, nextFav)
                                                            player.updateTrackMetadata(track.copy(isFavorite = nextFav))
                                                        }
                                                        showToast(
                                                            if (nextFav) "Added to Favorites" else "Removed from Favorites"
                                                        )
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("Play Next", color = TextPrimary) },
                                                    leadingIcon = {
                                                        Icon(
                                                            Icons.AutoMirrored.Filled.QueueMusic,
                                                            contentDescription = null,
                                                            tint = CyanNeon
                                                        )
                                                    },
                                                    onClick = {
                                                        isMenuOpen = false
                                                        player.playNext(track)
                                                        showToast("Queued \"${track.name}\" to play next")
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("Song Information", color = TextPrimary) },
                                                    leadingIcon = {
                                                        Icon(Icons.Default.Info, contentDescription = null, tint = BlueNeon)
                                                    },
                                                    onClick = {
                                                        isMenuOpen = false
                                                        infoTargetTrack = track
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("Play Now", color = TextPrimary) },
                                                    leadingIcon = {
                                                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = EmeraldNeon)
                                                    },
                                                    onClick = {
                                                        isMenuOpen = false
                                                        player.playTrack(track, displayedTracks)
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("Equalizer & Effects", color = TextPrimary) },
                                                    leadingIcon = {
                                                        Icon(Icons.Default.Equalizer, contentDescription = null, tint = VioletNeon)
                                                    },
                                                    onClick = {
                                                        isMenuOpen = false
                                                        player.setFullPlayerOpen(true)
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("Edit Display Title", color = TextPrimary) },
                                                    leadingIcon = {
                                                        Icon(Icons.Default.Edit, contentDescription = null, tint = CyanNeon)
                                                    },
                                                    onClick = {
                                                        isMenuOpen = false
                                                        editLabelTarget = Triple("media:${track.id}", "Song", track.name)
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("Add to Playlist", color = TextPrimary) },
                                                    leadingIcon = {
                                                        Icon(Icons.Default.PlaylistAdd, contentDescription = null, tint = EmeraldNeon)
                                                    },
                                                    onClick = {
                                                        isMenuOpen = false
                                                        addToPlaylistTrack = track
                                                    }
                                                )
                                                if (groupFilter?.kind == "playlist") {
                                                    DropdownMenuItem(
                                                        text = { Text("Remove from Playlist", color = RoseNeon) },
                                                        leadingIcon = {
                                                            Icon(Icons.Default.Close, contentDescription = null, tint = RoseNeon)
                                                        },
                                                        onClick = {
                                                            isMenuOpen = false
                                                            val plId = groupFilter?.value ?: return@DropdownMenuItem
                                                            scope.launch { repository.removeTrackFromPlaylist(plId, track.id) }
                                                            showToast("Removed from playlist")
                                                        }
                                                    )
                                                }
                                                DropdownMenuItem(
                                                    text = { Text("Edit Display Title", color = TextPrimary) },
                                                    leadingIcon = {
                                                        Icon(Icons.Default.Edit, contentDescription = null, tint = CyanNeon)
                                                    },
                                                    onClick = {
                                                        isMenuOpen = false
                                                        editLabelTarget = Triple("media:${track.id}", "Song", track.name)
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("Add to Playlist", color = TextPrimary) },
                                                    leadingIcon = {
                                                        Icon(Icons.Default.PlaylistAdd, contentDescription = null, tint = EmeraldNeon)
                                                    },
                                                    onClick = {
                                                        isMenuOpen = false
                                                        addToPlaylistTrack = track
                                                    }
                                                )
                                                if (groupFilter?.kind == "playlist") {
                                                    DropdownMenuItem(
                                                        text = { Text("Remove from Playlist", color = RoseNeon) },
                                                        leadingIcon = {
                                                            Icon(Icons.Default.Close, contentDescription = null, tint = RoseNeon)
                                                        },
                                                        onClick = {
                                                            isMenuOpen = false
                                                            val plId = groupFilter?.value ?: return@DropdownMenuItem
                                                            scope.launch { repository.removeTrackFromPlaylist(plId, track.id) }
                                                            showToast("Removed from playlist")
                                                        }
                                                    )
                                                }
                                                DropdownMenuItem(
                                                    text = { Text("Share / P2P Transfer", color = TextPrimary) },
                                                    leadingIcon = {
                                                        Icon(Icons.Default.Share, contentDescription = null, tint = EmeraldNeon)
                                                    },
                                                    onClick = {
                                                        isMenuOpen = false
                                                        onShareTrack(track)
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("Delete Song", color = RoseNeon) },
                                                    leadingIcon = {
                                                        Icon(Icons.Default.Delete, contentDescription = null, tint = RoseNeon)
                                                    },
                                                    onClick = {
                                                        isMenuOpen = false
                                                        deleteTargetTrack = track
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

            // ==================================================================
            // VIEW 1B: PLAYLISTS (CREATE, EDIT, RENAME, DELETE)
            // ==================================================================
            if (activeSubTab == "playlists" && groupFilter == null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = { showCreatePlaylistDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldNeon, contentColor = ObsidianBg),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("music_create_playlist_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New Playlist", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (playlists.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        AuraEmptyStateCard(
                            icon = Icons.AutoMirrored.Filled.QueueMusic,
                            title = "No Playlists Yet",
                            subtitle = "Create custom playlists and add songs from any track's three-dot menu.",
                            accentColor = EmeraldNeon,
                            actionLabel = "Create Playlist",
                            onAction = { showCreatePlaylistDialog = true }
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 120.dp)
                    ) {
                        itemsIndexed(playlists, key = { _, pl -> pl.id }) { index, playlist ->
                            val accent = auraAccentForIndex(index)
                            val count = playlistTrackRefs.count { it.playlistId == playlist.id }
                            var plMenuOpen by remember { mutableStateOf(false) }

                            AuraPremiumCard(
                                accentColor = accent,
                                showBottomAccentStrip = true,
                                contentPadding = PaddingValues(12.dp),
                                onClick = { groupFilter = MusicGroupFilter("playlist", playlist.id) },
                                modifier = Modifier.testTag("playlist_card_${playlist.id}")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        AuraAccentStrip(color = accent, height = 38.dp)
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = playlist.name,
                                                color = TextPrimary,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = if (playlist.description.isNotBlank()) {
                                                    "$count songs • ${playlist.description}"
                                                } else {
                                                    if (count == 1) "1 song" else "$count songs"
                                                },
                                                color = TextSecondary,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Box {
                                        IconButton(onClick = { plMenuOpen = true }, modifier = Modifier.size(40.dp)) {
                                            Icon(Icons.Default.MoreVert, contentDescription = "Playlist options", tint = TextSecondary)
                                        }
                                        DropdownMenu(
                                            expanded = plMenuOpen,
                                            onDismissRequest = { plMenuOpen = false },
                                            modifier = Modifier.background(SurfaceElevated)
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("Edit / Rename Playlist", color = TextPrimary) },
                                                leadingIcon = { Icon(Icons.Default.Edit, null, tint = CyanNeon) },
                                                onClick = {
                                                    plMenuOpen = false
                                                    editTargetPlaylist = playlist
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Playlist Details", color = TextPrimary) },
                                                leadingIcon = { Icon(Icons.Default.Info, null, tint = BlueNeon) },
                                                onClick = {
                                                    plMenuOpen = false
                                                    groupDetailsTarget = "Playlist Details" to listOf(
                                                        "Name" to playlist.name,
                                                        "Songs" to "$count",
                                                        "Description" to playlist.description.ifBlank { "None" }
                                                    )
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Delete Playlist", color = RoseNeon) },
                                                leadingIcon = { Icon(Icons.Default.Delete, null, tint = RoseNeon) },
                                                onClick = {
                                                    plMenuOpen = false
                                                    deleteTargetPlaylist = playlist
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

            // ==================================================================
            // VIEW 2: FOLDERS
            // ==================================================================
            if (activeSubTab == "folders" && groupFilter == null) {
                if (foldersMap.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        AuraEmptyStateCard(
                            icon = Icons.Default.Folder,
                            title = "No Music Folders Yet",
                            subtitle = "Audio folders on your phone appear here automatically after scanning.",
                            accentColor = BlueNeon
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 120.dp)
                    ) {
                        itemsIndexed(foldersMap, key = { _, e -> e.key }) { index, entry ->
                            val accent = auraAccentForIndex(index)
                            val totalBytes = entry.value.sumOf { it.size }
                            val labelKey = "folder:${entry.key}"
                            val shownName = displayTitle(labelKey, entry.key)
                            var folderMenuOpen by remember { mutableStateOf(false) }

                            AuraPremiumCard(
                                accentColor = accent,
                                showBottomAccentStrip = true,
                                contentPadding = PaddingValues(12.dp),
                                onClick = { groupFilter = MusicGroupFilter("folder", entry.key) }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        AuraAccentStrip(color = accent, height = 38.dp)
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(accent.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Default.Folder, null, tint = accent, modifier = Modifier.size(24.dp))
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = shownName,
                                                color = TextPrimary,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = "${entry.value.size} songs • ${formatMediaSize(totalBytes)}",
                                                color = TextSecondary,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                    Box {
                                        IconButton(onClick = { folderMenuOpen = true }, modifier = Modifier.size(40.dp)) {
                                            Icon(Icons.Default.MoreVert, contentDescription = "Folder options", tint = TextSecondary)
                                        }
                                        DropdownMenu(
                                            expanded = folderMenuOpen,
                                            onDismissRequest = { folderMenuOpen = false },
                                            modifier = Modifier.background(SurfaceElevated)
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("Play All", color = TextPrimary) },
                                                leadingIcon = { Icon(Icons.Default.PlayArrow, null, tint = EmeraldNeon) },
                                                onClick = {
                                                    folderMenuOpen = false
                                                    if (entry.value.isNotEmpty()) player.playTrack(entry.value[0], entry.value)
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Edit Folder Label", color = TextPrimary) },
                                                leadingIcon = { Icon(Icons.Default.Edit, null, tint = CyanNeon) },
                                                onClick = {
                                                    folderMenuOpen = false
                                                    editLabelTarget = Triple(labelKey, "Folder", entry.key)
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Folder Details", color = TextPrimary) },
                                                leadingIcon = { Icon(Icons.Default.Info, null, tint = BlueNeon) },
                                                onClick = {
                                                    folderMenuOpen = false
                                                    groupDetailsTarget = "Folder Details" to listOf(
                                                        "Original Folder" to entry.key,
                                                        "Display Label" to shownName,
                                                        "Total Songs" to "${entry.value.size}",
                                                        "Total Size" to formatMediaSize(totalBytes)
                                                    )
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

            // ==================================================================
            // VIEW 3: ARTISTS
            // ==================================================================
            if (activeSubTab == "artists" && groupFilter == null) {
                if (artistsMap.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        AuraEmptyStateCard(
                            icon = Icons.Default.Person,
                            title = "No Artists Found",
                            subtitle = "Artist groups are created automatically from your songs' audio metadata.",
                            accentColor = VioletNeon
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 120.dp)
                    ) {
                        itemsIndexed(artistsMap, key = { _, e -> e.key }) { index, entry ->
                            val accent = auraAccentForIndex(index + 2)
                            val labelKey = "artist:${entry.key}"
                            val shownName = displayTitle(labelKey, entry.key)
                            var artistMenuOpen by remember { mutableStateOf(false) }

                            AuraPremiumCard(
                                accentColor = accent,
                                contentPadding = PaddingValues(12.dp),
                                onClick = { groupFilter = MusicGroupFilter("artist", entry.key) }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(CircleShape)
                                                .background(accent.copy(alpha = 0.2f))
                                                .border(1.dp, accent.copy(alpha = 0.45f), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Default.Person, null, tint = accent, modifier = Modifier.size(24.dp))
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = shownName,
                                                color = TextPrimary,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = if (entry.value.size == 1) "1 song" else "${entry.value.size} songs",
                                                color = TextSecondary,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                    Box {
                                        IconButton(onClick = { artistMenuOpen = true }, modifier = Modifier.size(40.dp)) {
                                            Icon(Icons.Default.MoreVert, contentDescription = "Artist options", tint = TextSecondary)
                                        }
                                        DropdownMenu(
                                            expanded = artistMenuOpen,
                                            onDismissRequest = { artistMenuOpen = false },
                                            modifier = Modifier.background(SurfaceElevated)
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("Play All", color = TextPrimary) },
                                                leadingIcon = { Icon(Icons.Default.PlayArrow, null, tint = EmeraldNeon) },
                                                onClick = {
                                                    artistMenuOpen = false
                                                    if (entry.value.isNotEmpty()) player.playTrack(entry.value[0], entry.value)
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Edit Artist Label", color = TextPrimary) },
                                                leadingIcon = { Icon(Icons.Default.Edit, null, tint = CyanNeon) },
                                                onClick = {
                                                    artistMenuOpen = false
                                                    editLabelTarget = Triple(labelKey, "Artist", entry.key)
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Artist Details", color = TextPrimary) },
                                                leadingIcon = { Icon(Icons.Default.Info, null, tint = BlueNeon) },
                                                onClick = {
                                                    artistMenuOpen = false
                                                    groupDetailsTarget = "Artist Details" to listOf(
                                                        "Metadata Artist" to entry.key,
                                                        "Display Name" to shownName,
                                                        "Total Tracks" to "${entry.value.size}"
                                                    )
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

            // ==================================================================
            // VIEW 4: ALBUMS
            // ==================================================================
            if (activeSubTab == "albums" && groupFilter == null) {
                if (albumsMap.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        AuraEmptyStateCard(
                            icon = Icons.Default.Album,
                            title = "No Albums Found",
                            subtitle = "Albums appear automatically from your scanned audio files.",
                            accentColor = CyanNeon
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 120.dp)
                    ) {
                        itemsIndexed(albumsMap, key = { _, e -> e.key }) { index, entry ->
                            val accent = auraAccentForIndex(index)
                            val labelKey = "album:${entry.key}"
                            val shownName = displayTitle(labelKey, entry.key)
                            var albumMenuOpen by remember { mutableStateOf(false) }

                            AuraPremiumCard(
                                accentColor = accent,
                                showBottomAccentStrip = true,
                                contentPadding = PaddingValues(12.dp),
                                onClick = { groupFilter = MusicGroupFilter("album", entry.key) }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(92.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            Brush.linearGradient(
                                                listOf(
                                                    accent.copy(alpha = 0.25f),
                                                    ObsidianBg
                                                )
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Album, null, tint = accent, modifier = Modifier.size(36.dp))
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = shownName,
                                            color = TextPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (entry.value.size == 1) "1 track" else "${entry.value.size} tracks",
                                            color = TextSecondary,
                                            fontSize = 11.sp
                                        )
                                    }
                                    Box {
                                        IconButton(onClick = { albumMenuOpen = true }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Default.MoreVert, contentDescription = "Album options", tint = TextSecondary, modifier = Modifier.size(16.dp))
                                        }
                                        DropdownMenu(
                                            expanded = albumMenuOpen,
                                            onDismissRequest = { albumMenuOpen = false },
                                            modifier = Modifier.background(SurfaceElevated)
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("Play Album", color = TextPrimary) },
                                                leadingIcon = { Icon(Icons.Default.PlayArrow, null, tint = EmeraldNeon) },
                                                onClick = {
                                                    albumMenuOpen = false
                                                    if (entry.value.isNotEmpty()) player.playTrack(entry.value[0], entry.value)
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Edit Album Label", color = TextPrimary) },
                                                leadingIcon = { Icon(Icons.Default.Edit, null, tint = CyanNeon) },
                                                onClick = {
                                                    albumMenuOpen = false
                                                    editLabelTarget = Triple(labelKey, "Album", entry.key)
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Album Details", color = TextPrimary) },
                                                leadingIcon = { Icon(Icons.Default.Info, null, tint = BlueNeon) },
                                                onClick = {
                                                    albumMenuOpen = false
                                                    groupDetailsTarget = "Album Details" to listOf(
                                                        "Metadata Album" to entry.key,
                                                        "Display Name" to shownName,
                                                        "Tracks" to "${entry.value.size}"
                                                    )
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

        // Song Info Dialog
        infoTargetTrack?.let { track ->
            AlertDialog(
                onDismissRequest = { infoTargetTrack = null },
                containerColor = SurfaceElevated,
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AuraAccentStrip(color = CyanNeon, height = 20.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Song Information", color = TextPrimary, fontWeight = FontWeight.Bold)
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SongInfoRow("Title", track.name)
                        SongInfoRow("Artist", track.artist ?: "Unknown Artist")
                        SongInfoRow("Album", track.album ?: "Unknown Album")
                        SongInfoRow("Folder", track.folder)
                        SongInfoRow("Duration", formatMediaDuration(track.duration))
                        SongInfoRow("File Size", formatMediaSize(track.size))
                        SongInfoRow("Format", track.format)
                        SongInfoRow("Favorite", if (track.isFavorite) "Yes ♥" else "No")
                    }
                },
                confirmButton = {
                    TextButton(onClick = { infoTargetTrack = null }) {
                        Text("Close", color = CyanNeon, fontWeight = FontWeight.Bold)
                    }
                }
            )
        }

        // Two-Step Delete Choice & Permanent Device Deletion Dialog
        deleteTargetTrack?.let { track ->
            MediaDeleteChoiceDialog(
                item = track,
                mediaLabel = "Song",
                onRemoveFromAppOnly = { target ->
                    scope.launch {
                        player.removeTrackFromQueue(target.id)
                        repository.deleteMedia(target.id)
                        deleteTargetTrack = null
                        showToast("Removed \"${target.name}\" from Aura Player (file kept on device)")
                    }
                },
                onConfirmPermanentDelete = { target, exactFileName ->
                    deleteTargetTrack = null
                    scope.launch {
                        when (val outcome = MediaDeleteManager.requestPermanentDeviceDelete(context, target, exactFileName)) {
                            is PermanentDeleteOutcome.DeletedFromStorage -> {
                                player.removeTrackFromQueue(target.id)
                                repository.deleteMedia(target.id)
                                repository.scanDeviceMedia()
                                showToast("Permanently deleted \"${outcome.exactFileName}\" from device")
                            }
                            is PermanentDeleteOutcome.RequiresUserConsent -> {
                                pendingConsentDelete = outcome.item to outcome.exactFileName
                                try {
                                    deleteConsentLauncher.launch(
                                        IntentSenderRequest.Builder(outcome.intentSender).build()
                                    )
                                } catch (e: Exception) {
                                    pendingConsentDelete = null
                                    showToast("Could not open Android delete confirmation: ${e.message ?: "error"}")
                                }
                            }
                            is PermanentDeleteOutcome.Failed -> {
                                showToast(outcome.reason)
                            }
                        }
                    }
                },
                onDismiss = { deleteTargetTrack = null }
            )
        }

        // Safe Custom Label Editor Dialog
        editLabelTarget?.let { (key, entityType, original) ->
            val current = customLabels[key]
            EditCustomLabelDialog(
                entityTypeLabel = entityType,
                originalTitle = original,
                currentCustomTitle = current?.customTitle,
                currentNote = current?.note ?: "",
                onSave = { newTitle, newNote ->
                    scope.launch { repository.saveCustomLabel(key, newTitle, newNote) }
                    editLabelTarget = null
                    showToast("$entityType label updated")
                },
                onResetToDefault = {
                    scope.launch { repository.clearCustomLabel(key) }
                    editLabelTarget = null
                    showToast("Restored original $entityType title")
                },
                onDismiss = { editLabelTarget = null }
            )
        }

        // Group Details Dialog
        groupDetailsTarget?.let { (title, rows) ->
            GroupDetailsDialog(
                title = title,
                accent = CyanNeon,
                rows = rows,
                onDismiss = { groupDetailsTarget = null }
            )
        }

        // Add to Playlist Dialog
        addToPlaylistTrack?.let { track ->
            AddToPlaylistDialog(
                trackName = displayTitle("media:${track.id}", track.name),
                playlists = playlists,
                onSelectPlaylist = { pl ->
                    scope.launch { repository.addTrackToPlaylist(pl.id, track.id) }
                    addToPlaylistTrack = null
                    showToast("Added to \"${pl.name}\"")
                },
                onCreateNewAndAdd = { newName ->
                    scope.launch {
                        val pl = repository.createPlaylist(newName)
                        repository.addTrackToPlaylist(pl.id, track.id)
                    }
                    addToPlaylistTrack = null
                    showToast("Created \"$newName\" & added song")
                },
                onDismiss = { addToPlaylistTrack = null }
            )
        }

        // Create or Edit Playlist Dialog
        if (showCreatePlaylistDialog || editTargetPlaylist != null) {
            CreateOrEditPlaylistDialog(
                existingPlaylist = editTargetPlaylist,
                onSave = { name, desc ->
                    scope.launch {
                        val existing = editTargetPlaylist
                        if (existing == null) {
                            repository.createPlaylist(name, desc)
                            showToast("Created playlist \"$name\"")
                        } else {
                            repository.updatePlaylist(existing, name, desc)
                            showToast("Updated playlist \"$name\"")
                        }
                    }
                    showCreatePlaylistDialog = false
                    editTargetPlaylist = null
                },
                onDismiss = {
                    showCreatePlaylistDialog = false
                    editTargetPlaylist = null
                }
            )
        }

        // Delete Playlist Confirmation Dialog
        deleteTargetPlaylist?.let { pl ->
            AlertDialog(
                onDismissRequest = { deleteTargetPlaylist = null },
                containerColor = SurfaceElevated,
                title = { Text("Delete Playlist?", color = TextPrimary, fontWeight = FontWeight.Bold) },
                text = {
                    Text(
                        "Delete playlist \"${pl.name}\"? Your audio files on the device will NOT be deleted.",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            scope.launch { repository.deletePlaylist(pl.id) }
                            deleteTargetPlaylist = null
                            showToast("Playlist deleted")
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = RoseNeon, contentColor = Color.White)
                    ) {
                        Text("Delete", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { deleteTargetPlaylist = null }) {
                        Text("Cancel", color = TextSecondary)
                    }
                }
            )
        }

        // Safe Custom Label Editor Dialog
        editLabelTarget?.let { (key, entityType, original) ->
            val current = customLabels[key]
            EditCustomLabelDialog(
                entityTypeLabel = entityType,
                originalTitle = original,
                currentCustomTitle = current?.customTitle,
                currentNote = current?.note ?: "",
                onSave = { newTitle, newNote ->
                    scope.launch { repository.saveCustomLabel(key, newTitle, newNote) }
                    editLabelTarget = null
                    showToast("$entityType label updated")
                },
                onResetToDefault = {
                    scope.launch { repository.clearCustomLabel(key) }
                    editLabelTarget = null
                    showToast("Restored original $entityType title")
                },
                onDismiss = { editLabelTarget = null }
            )
        }

        // Group Details Dialog
        groupDetailsTarget?.let { (title, rows) ->
            GroupDetailsDialog(
                title = title,
                accent = CyanNeon,
                rows = rows,
                onDismiss = { groupDetailsTarget = null }
            )
        }

        // Add to Playlist Dialog
        addToPlaylistTrack?.let { track ->
            AddToPlaylistDialog(
                trackName = displayTitle("media:${track.id}", track.name),
                playlists = playlists,
                onSelectPlaylist = { pl ->
                    scope.launch { repository.addTrackToPlaylist(pl.id, track.id) }
                    addToPlaylistTrack = null
                    showToast("Added to \"${pl.name}\"")
                },
                onCreateNewAndAdd = { newName ->
                    scope.launch {
                        val pl = repository.createPlaylist(newName)
                        repository.addTrackToPlaylist(pl.id, track.id)
                    }
                    addToPlaylistTrack = null
                    showToast("Created \"$newName\" & added song")
                },
                onDismiss = { addToPlaylistTrack = null }
            )
        }

        // Create or Edit Playlist Dialog
        if (showCreatePlaylistDialog || editTargetPlaylist != null) {
            CreateOrEditPlaylistDialog(
                existingPlaylist = editTargetPlaylist,
                onSave = { name, desc ->
                    scope.launch {
                        val existing = editTargetPlaylist
                        if (existing == null) {
                            repository.createPlaylist(name, desc)
                            showToast("Created playlist \"$name\"")
                        } else {
                            repository.updatePlaylist(existing, name, desc)
                            showToast("Updated playlist \"$name\"")
                        }
                    }
                    showCreatePlaylistDialog = false
                    editTargetPlaylist = null
                },
                onDismiss = {
                    showCreatePlaylistDialog = false
                    editTargetPlaylist = null
                }
            )
        }

        // Delete Playlist Confirmation Dialog
        deleteTargetPlaylist?.let { pl ->
            AlertDialog(
                onDismissRequest = { deleteTargetPlaylist = null },
                containerColor = SurfaceElevated,
                title = { Text("Delete Playlist?", color = TextPrimary, fontWeight = FontWeight.Bold) },
                text = {
                    Text(
                        "Delete playlist \"${pl.name}\"? Your audio files on the device will NOT be deleted.",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            scope.launch { repository.deletePlaylist(pl.id) }
                            deleteTargetPlaylist = null
                            showToast("Playlist deleted")
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = RoseNeon, contentColor = Color.White)
                    ) {
                        Text("Delete", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { deleteTargetPlaylist = null }) {
                        Text("Cancel", color = TextSecondary)
                    }
                }
            )
        }

        // Floating In-App Toast
        AnimatedVisibility(
            visible = musicToast != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 84.dp)
        ) {
            musicToast?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SurfaceElevated,
                    border = BorderStroke(1.dp, CyanNeon.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = msg,
                        color = TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SongInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, color = TextSecondary, fontSize = 12.sp)
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            color = TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
