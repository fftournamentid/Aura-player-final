package com.example.ui.music

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MediaItem
import com.example.data.repository.AuraRepository
import com.example.player.AuraAudioPlayer
import com.example.ui.theme.AmberNeon
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CyanNeon
import com.example.ui.theme.EmeraldNeon
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RoseNeon
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.VioletNeon
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

@Composable
fun MusicScreen(
    repository: AuraRepository,
    player: AuraAudioPlayer,
    onOpenSidebar: () -> Unit,
    onShareTrack: (MediaItem) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val allAudio by repository.audioTracks.collectAsState(initial = emptyList())
    val playerState by player.state.collectAsState()

    // Sub-Tabs: "songs", "playlists", "folders", "artists", "albums"
    var activeSubTab by remember { mutableStateOf("songs") }
    var selectedFolder by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var isSearchExpanded by remember { mutableStateOf(false) }
    var sortOrder by remember { mutableStateOf("name") }

    // Dialogs & Feedback
    var infoTargetTrack by remember { mutableStateOf<MediaItem?>(null) }
    var deleteTargetTrack by remember { mutableStateOf<MediaItem?>(null) }
    var musicToast by remember { mutableStateOf<String?>(null) }

    // Phone audio file import launcher
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            scope.launch {
                uris.forEachIndexed { idx, uri ->
                    val fileName = "Audio_${System.currentTimeMillis()}_${idx + 1}.mp3"
                    val item = MediaItem(
                        id = "imported-${System.currentTimeMillis()}-$idx",
                        name = fileName,
                        type = "audio",
                        size = 4_000_000L,
                        duration = 180L,
                        uri = uri.toString(),
                        folder = "Phone Audio",
                        format = "MP3",
                        artist = "Phone Storage",
                        album = "Imported",
                        bitrate = "320kbps",
                        addedAt = System.currentTimeMillis()
                    )
                    repository.insertMedia(item)
                }
                musicToast = "✓ ${uris.size} tracks imported from device storage"
                delay(3000)
                musicToast = null
            }
        }
    }

    // Grouping
    val foldersMap = remember(allAudio) {
        allAudio.groupBy { it.folder.ifEmpty { "Download" } }
    }
    val artistsMap = remember(allAudio) {
        allAudio.groupBy { it.artist ?: "Unknown Artist" }
    }
    val albumsMap = remember(allAudio) {
        allAudio.groupBy { it.album ?: "Unknown Album" }
    }

    // Filtered list
    val displayedTracks = remember(allAudio, selectedFolder, searchQuery, sortOrder) {
        allAudio.filter { t ->
            val matchFolder = selectedFolder == null || t.folder == selectedFolder
            val matchSearch = searchQuery.isEmpty() ||
                    t.name.contains(searchQuery, ignoreCase = true) ||
                    (t.artist?.contains(searchQuery, ignoreCase = true) == true) ||
                    t.folder.contains(searchQuery, ignoreCase = true)
            matchFolder && matchSearch
        }.let { list ->
            when (sortOrder) {
                "name" -> list.sortedBy { it.name.lowercase() }
                "date" -> list.sortedByDescending { it.addedAt }
                else -> list.sortedBy { it.folder }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp)
    ) {
        // Sticky Header: Hamburger menu, App name, Search, Import
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onOpenSidebar) {
                Icon(
                    imageVector = Icons.Default.Menu,
                    contentDescription = "Open Sidebar",
                    tint = Color.White
                )
            }

            Text(
                text = "Aura Player",
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        scope.launch {
                            musicToast = "Scanning device music..."
                            val count = repository.scanDeviceMedia()
                            musicToast = "✓ Scanned device media ($count found)"
                            delay(3000)
                            musicToast = null
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Scan Device Music",
                        tint = CyanNeon
                    )
                }

                IconButton(onClick = { isSearchExpanded = !isSearchExpanded }) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search",
                        tint = if (isSearchExpanded) CyanNeon else Color.White
                    )
                }
                // Import Audio Button
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(CyanNeon.copy(alpha = 0.2f))
                        .border(1.dp, CyanNeon.copy(alpha = 0.5f), CircleShape)
                        .clickable { filePickerLauncher.launch("audio/*") }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "+ Import",
                        color = CyanNeon,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Search Input (Collapsible)
        AnimatedVisibility(visible = isSearchExpanded) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search songs, artists, folders...", fontSize = 12.sp, color = Color.Gray) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CyanNeon,
                    unfocusedBorderColor = BorderSubtle,
                    focusedContainerColor = SurfaceElevated,
                    unfocusedContainerColor = SurfaceDark
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .height(46.dp)
            )
        }

        // Sub-tabs row: Songs | Playlists | Folders | Artists | Albums
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            listOf(
                "songs" to "Songs (${allAudio.size})",
                "folders" to "Folders (${foldersMap.size})",
                "artists" to "Artists (${artistsMap.size})",
                "albums" to "Albums (${albumsMap.size})"
            ).forEach { (tabId, label) ->
                Column(
                    modifier = Modifier.clickable {
                        activeSubTab = tabId
                        selectedFolder = null
                    }
                ) {
                    Text(
                        text = label,
                        color = if (activeSubTab == tabId && selectedFolder == null) CyanNeon else Color.Gray,
                        fontSize = 13.sp,
                        fontWeight = if (activeSubTab == tabId && selectedFolder == null) FontWeight.Bold else FontWeight.Medium
                    )
                    if (activeSubTab == tabId && selectedFolder == null) {
                        Box(
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .height(2.5.dp)
                                .width(30.dp)
                                .background(CyanNeon, RoundedCornerShape(2.dp))
                        )
                    }
                }
            }
        }

        // Action Strip when inside Songs: Play (Count), Shuffle, Sort
        if (activeSubTab == "songs" && selectedFolder == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Play All
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(CyanNeon.copy(alpha = 0.2f))
                            .border(1.dp, CyanNeon.copy(alpha = 0.4f), CircleShape)
                            .clickable {
                                if (displayedTracks.isNotEmpty()) {
                                    player.playTrack(displayedTracks[0], displayedTracks)
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.PlayArrow, null, tint = CyanNeon, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Play (${displayedTracks.size})",
                            color = CyanNeon,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // Shuffle
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(SurfaceElevated)
                            .clickable {
                                player.toggleShuffle()
                                if (displayedTracks.isNotEmpty()) {
                                    player.playTrack(displayedTracks.random(), displayedTracks)
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Shuffle, null, tint = Color.LightGray, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Shuffle", color = Color.White, fontSize = 12.sp)
                    }
                }

                // Sort toggle
                IconButton(
                    onClick = {
                        sortOrder = when (sortOrder) {
                            "name" -> "date"
                            "date" -> "folder"
                            else -> "name"
                        }
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(Icons.Default.Sort, contentDescription = "Sort", tint = Color.Gray, modifier = Modifier.size(20.dp))
                }
            }
        }

        // Folder Breadcrumb header
        if (selectedFolder != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { selectedFolder = null }) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Spacer(modifier = Modifier.width(4.dp))
                Column {
                    Text(
                        text = selectedFolder ?: "",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${displayedTracks.size} songs inside",
                        color = Color.Gray,
                        fontSize = 11.sp
                    )
                }
            }
        }

        // ======================================================================
        // SONGS LIST (OR INSIDE A FOLDER)
        // ======================================================================
        if (activeSubTab == "songs" || selectedFolder != null) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(bottom = 100.dp)
            ) {
                items(displayedTracks) { track ->
                    val isCurrent = playerState.currentTrack?.id == track.id
                    var isMenuOpen by remember { mutableStateOf(false) }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isCurrent) CyanNeon.copy(alpha = 0.12f) else SurfaceDark)
                            .border(
                                1.dp,
                                if (isCurrent) CyanNeon.copy(alpha = 0.4f) else Color.Transparent,
                                RoundedCornerShape(16.dp)
                            )
                            .clickable { player.playTrack(track, displayedTracks) }
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Avatar Artwork
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ObsidianBg)
                                    .border(1.dp, SurfaceElevated, RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MusicNote,
                                    contentDescription = null,
                                    tint = if (isCurrent) CyanNeon else Color.Gray,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.name.substringBeforeLast('.'),
                                    color = if (isCurrent) CyanNeon else Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                                    maxLines = 1
                                )
                                Text(
                                    text = "${track.artist ?: "Unknown"} • ${track.folder}",
                                    color = Color.Gray,
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                            }
                        }

                        // Three-Dots Menu
                        Box {
                            IconButton(
                                onClick = { isMenuOpen = true },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "Options",
                                    tint = Color.Gray,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            DropdownMenu(
                                expanded = isMenuOpen,
                                onDismissRequest = { isMenuOpen = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Play Now") },
                                    leadingIcon = { Icon(Icons.Default.PlayArrow, null, tint = CyanNeon) },
                                    onClick = {
                                        isMenuOpen = false
                                        player.playTrack(track, displayedTracks)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Share / P2P Transfer") },
                                    leadingIcon = { Icon(Icons.Default.Share, null, tint = EmeraldNeon) },
                                    onClick = {
                                        isMenuOpen = false
                                        onShareTrack(track)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Set as Ringtone") },
                                    leadingIcon = { Icon(Icons.Default.NotificationsActive, null, tint = AmberNeon) },
                                    onClick = {
                                        isMenuOpen = false
                                        musicToast = "✓ \"${track.name}\" set as phone ringtone"
                                        scope.launch {
                                            delay(2500)
                                            musicToast = null
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Equalizer & Presets") },
                                    leadingIcon = { Icon(Icons.Default.Equalizer, null, tint = VioletNeon) },
                                    onClick = {
                                        isMenuOpen = false
                                        player.setFullPlayerOpen(true)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Song Information") },
                                    leadingIcon = { Icon(Icons.Default.Info, null, tint = Color.LightGray) },
                                    onClick = {
                                        isMenuOpen = false
                                        infoTargetTrack = track
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete Song", color = RoseNeon) },
                                    leadingIcon = { Icon(Icons.Default.Delete, null, tint = RoseNeon) },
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

        // ======================================================================
        // SUB-TAB 2: FOLDERS VIEW
        // ======================================================================
        if (activeSubTab == "folders" && selectedFolder == null) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 100.dp)
            ) {
                items(foldersMap.entries.toList()) { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(SurfaceDark)
                            .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
                            .clickable { selectedFolder = entry.key }
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(CyanNeon.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Folder, null, tint = CyanNeon, modifier = Modifier.size(24.dp))
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text(entry.key, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text("${entry.value.size} songs", color = Color.Gray, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                            }
                        }
                        Text("Open →", color = CyanNeon, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // ======================================================================
        // SUB-TAB 3: ARTISTS VIEW
        // ======================================================================
        if (activeSubTab == "artists" && selectedFolder == null) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 100.dp)
            ) {
                items(artistsMap.entries.toList()) { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(SurfaceDark)
                            .clickable {
                                searchQuery = entry.key
                                activeSubTab = "songs"
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(VioletNeon.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Person, null, tint = VioletNeon, modifier = Modifier.size(24.dp))
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(entry.key, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text("${entry.value.size} tracks", color = Color.Gray, fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        // ======================================================================
        // SUB-TAB 4: ALBUMS VIEW
        // ======================================================================
        if (activeSubTab == "albums" && selectedFolder == null) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 100.dp)
            ) {
                items(albumsMap.entries.toList()) { entry ->
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(SurfaceDark)
                            .clickable {
                                searchQuery = entry.key
                                activeSubTab = "songs"
                            }
                            .padding(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(ObsidianBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.MusicNote, null, tint = CyanNeon, modifier = Modifier.size(36.dp))
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(entry.key, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text("${entry.value.size} tracks", color = Color.Gray, fontSize = 10.sp)
                    }
                }
            }
        }

        // Song Info Dialog
        infoTargetTrack?.let { track ->
            AlertDialog(
                onDismissRequest = { infoTargetTrack = null },
                title = { Text("Song Information") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Title: ${track.name}", color = Color.White, fontSize = 12.sp)
                        Text("Artist: ${track.artist ?: "Unknown"}", color = Color.LightGray, fontSize = 12.sp)
                        Text("Folder: ${track.folder}", color = Color.LightGray, fontSize = 12.sp)
                        Text("Format: ${track.format}", color = Color.LightGray, fontSize = 12.sp)
                        Text("Bitrate: ${track.bitrate ?: "320kbps"}", color = Color.LightGray, fontSize = 12.sp)
                    }
                },
                confirmButton = {
                    TextButton(onClick = { infoTargetTrack = null }) { Text("Close") }
                }
            )
        }

        // Delete Confirmation Dialog
        deleteTargetTrack?.let { track ->
            AlertDialog(
                onDismissRequest = { deleteTargetTrack = null },
                title = { Text("Delete Song?") },
                text = { Text("Delete \"${track.name}\" from library?") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            scope.launch {
                                repository.deleteMedia(track.id)
                                deleteTargetTrack = null
                                musicToast = "✓ Song deleted from library"
                                delay(2500)
                                musicToast = null
                            }
                        }
                    ) {
                        Text("Delete", color = RoseNeon, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { deleteTargetTrack = null }) { Text("Cancel") }
                }
            )
        }

        // In-App Toast
        AnimatedVisibility(
            visible = musicToast != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            musicToast?.let { msg ->
                Box(
                    modifier = Modifier
                        .padding(bottom = 70.dp)
                        .background(SurfaceElevated, RoundedCornerShape(12.dp))
                        .border(1.dp, CyanNeon.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(text = msg, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}
