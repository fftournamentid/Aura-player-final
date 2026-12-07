package com.example.ui.video

import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.data.model.MediaItem
import com.example.data.repository.AuraRepository
import com.example.ui.theme.AmberNeon
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CyanNeon
import com.example.ui.theme.EmeraldNeon
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RoseNeon
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

@Composable
fun VideoScreen(
    repository: AuraRepository,
    onOpenRecordCamera: () -> Unit,
    onPlayVideo: (MediaItem) -> Unit,
    onNavigateToVault: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val allVideos by repository.videos.collectAsState(initial = emptyList())

    // Sub-Tabs: "folders" (DEFAULT), "all", "recordings"
    var activeSubTab by remember { mutableStateOf("folders") }
    var selectedFolder by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var sortOrder by remember { mutableStateOf("date") } // "date", "name", "size"

    // Dialog states
    var lockTargetVideo by remember { mutableStateOf<MediaItem?>(null) }
    var lockPinInput by remember { mutableStateOf("") }
    var lockPinConfirm by remember { mutableStateOf("") }
    var lockPinError by remember { mutableStateOf<String?>(null) }
    var showPinText by remember { mutableStateOf(false) }

    var deleteTargetVideo by remember { mutableStateOf<MediaItem?>(null) }
    var renameTargetVideo by remember { mutableStateOf<MediaItem?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var infoTargetVideo by remember { mutableStateOf<MediaItem?>(null) }
    var videoToast by remember { mutableStateOf<String?>(null) }

    val formatFileSize = { bytes: Long ->
        if (bytes <= 0) "0 B"
        else if (bytes < 1024 * 1024) String.format(Locale.US, "%.1f KB", bytes / 1024f)
        else String.format(Locale.US, "%.1f MB", bytes / (1024f * 1024f))
    }

    val formatDuration = { sec: Long ->
        val m = sec / 60
        val s = sec % 60
        String.format(Locale.US, "%02d:%02d", m, s)
    }

    // Folders grouping
    val foldersMap = remember(allVideos) {
        allVideos.groupBy { it.folder.ifEmpty { "Movies" } }
    }

    // Camera recorded videos strictly
    val recordedVideos = remember(allVideos) {
        allVideos.filter {
            it.folder == "Camera Recordings" || it.id.startsWith("recorded-")
        }
    }

    // Filtered videos based on active search & folder
    val displayedVideos = remember(allVideos, selectedFolder, searchQuery, sortOrder) {
        allVideos.filter { v ->
            val matchFolder = selectedFolder == null || v.folder == selectedFolder
            val matchSearch = searchQuery.isEmpty() ||
                    v.name.contains(searchQuery, ignoreCase = true) ||
                    v.folder.contains(searchQuery, ignoreCase = true)
            matchFolder && matchSearch
        }.let { list ->
            when (sortOrder) {
                "name" -> list.sortedBy { it.name.lowercase() }
                "size" -> list.sortedByDescending { it.size }
                else -> list.sortedByDescending { it.addedAt }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp)
    ) {
        // Sticky Header: Title, Camera Shoot Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Videocam,
                    contentDescription = null,
                    tint = CyanNeon,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Video Player",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        scope.launch {
                            videoToast = "Scanning device videos..."
                            val count = repository.scanDeviceMedia()
                            videoToast = "✓ Scanned device media ($count found)"
                            delay(3000)
                            videoToast = null
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Scan Media",
                        tint = CyanNeon
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                // Launch Camera Studio Recording Button
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(RoseNeon)
                        .clickable { onOpenRecordCamera() }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = "Record Video",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Record",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Sub-tabs: Video Folders (DEFAULT) | All Videos | Camera Recordings
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Tab 1: Video Folders (Default)
            Column(
                modifier = Modifier.clickable {
                    activeSubTab = "folders"
                    selectedFolder = null
                }
            ) {
                Text(
                    text = "Folders (${foldersMap.size})",
                    color = if (activeSubTab == "folders" && selectedFolder == null) CyanNeon else Color.Gray,
                    fontSize = 13.sp,
                    fontWeight = if (activeSubTab == "folders" && selectedFolder == null) FontWeight.Bold else FontWeight.Medium
                )
                if (activeSubTab == "folders" && selectedFolder == null) {
                    Box(
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .height(2.5.dp)
                            .width(36.dp)
                            .background(CyanNeon, RoundedCornerShape(2.dp))
                    )
                }
            }

            // Tab 2: All Videos
            Column(
                modifier = Modifier.clickable {
                    activeSubTab = "all"
                    selectedFolder = null
                }
            ) {
                Text(
                    text = "All Videos (${allVideos.size})",
                    color = if (activeSubTab == "all" && selectedFolder == null) CyanNeon else Color.Gray,
                    fontSize = 13.sp,
                    fontWeight = if (activeSubTab == "all" && selectedFolder == null) FontWeight.Bold else FontWeight.Medium
                )
                if (activeSubTab == "all" && selectedFolder == null) {
                    Box(
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .height(2.5.dp)
                            .width(36.dp)
                            .background(CyanNeon, RoundedCornerShape(2.dp))
                    )
                }
            }

            // Tab 3: Camera Recordings
            Column(
                modifier = Modifier.clickable {
                    activeSubTab = "recordings"
                    selectedFolder = null
                }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Camera Recordings (${recordedVideos.size})",
                        color = if (activeSubTab == "recordings" && selectedFolder == null) RoseNeon else Color.Gray,
                        fontSize = 13.sp,
                        fontWeight = if (activeSubTab == "recordings" && selectedFolder == null) FontWeight.Bold else FontWeight.Medium
                    )
                }
                if (activeSubTab == "recordings" && selectedFolder == null) {
                    Box(
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .height(2.5.dp)
                            .width(50.dp)
                            .background(RoseNeon, RoundedCornerShape(2.dp))
                    )
                }
            }
        }

        // Search & Sort Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        text = if (selectedFolder != null) "Search in $selectedFolder..." else "Search videos...",
                        fontSize = 12.sp,
                        color = Color.Gray
                    )
                },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(18.dp))
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(16.dp))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CyanNeon,
                    unfocusedBorderColor = BorderSubtle,
                    focusedContainerColor = SurfaceElevated,
                    unfocusedContainerColor = SurfaceDark
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            )

            Spacer(modifier = Modifier.width(8.dp))

            // Sort Toggle Button
            IconButton(
                onClick = {
                    sortOrder = when (sortOrder) {
                        "date" -> "name"
                        "name" -> "size"
                        else -> "date"
                    }
                },
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceElevated)
            ) {
                Icon(Icons.Default.Sort, contentDescription = "Sort", tint = CyanNeon, modifier = Modifier.size(20.dp))
            }
        }

        // Folder Breadcrumb header when inside a folder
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
                        text = "${displayedVideos.size} videos inside this folder",
                        color = Color.Gray,
                        fontSize = 11.sp
                    )
                }
            }
        }

        // ======================================================================
        // SUB-TAB 1: FOLDERS VIEW (DEFAULT VIEW)
        // ======================================================================
        if (activeSubTab == "folders" && selectedFolder == null) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 80.dp)
            ) {
                items(foldersMap.entries.toList()) { entry ->
                    val folderName = entry.key
                    val items = entry.value
                    val totalBytes = items.sumOf { it.size }
                    val isRecordings = folderName == "Camera Recordings"

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isRecordings) RoseNeon.copy(alpha = 0.08f) else SurfaceDark)
                            .border(
                                1.dp,
                                if (isRecordings) RoseNeon.copy(alpha = 0.3f) else BorderSubtle,
                                RoundedCornerShape(16.dp)
                            )
                            .clickable { selectedFolder = folderName }
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isRecordings) RoseNeon.copy(alpha = 0.2f) else CyanNeon.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isRecordings) Icons.Default.CameraAlt else Icons.Default.Folder,
                                    contentDescription = null,
                                    tint = if (isRecordings) RoseNeon else CyanNeon,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = folderName,
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (isRecordings) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .background(RoseNeon.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "CAMERA",
                                                color = RoseNeon,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "${items.size} videos • ${formatFileSize(totalBytes)}",
                                    color = Color.Gray,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }

                        Text(
                            text = "Open →",
                            color = if (isRecordings) RoseNeon else CyanNeon,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // ======================================================================
        // SUB-TAB 2 & FOLDER CONTENTS: ALL VIDEOS LIST
        // ======================================================================
        if (activeSubTab == "all" || selectedFolder != null) {
            if (displayedVideos.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 80.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = null,
                            tint = Color.DarkGray,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No Videos Found",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (searchQuery.isNotEmpty()) "No match for \"$searchQuery\"" else "This folder is empty",
                            color = Color.Gray,
                            fontSize = 12.sp
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 80.dp)
                ) {
                    items(displayedVideos) { video ->
                        var isMenuOpen by remember { mutableStateOf(false) }

                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(SurfaceDark)
                                .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
                                .clickable { onPlayVideo(video) }
                        ) {
                            // Video Thumbnail Box
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .background(ObsidianBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Play",
                                    tint = CyanNeon,
                                    modifier = Modifier.size(32.dp)
                                )

                                // Duration Badge
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(4.dp)
                                        .background(Color.Black.copy(alpha = 0.8f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = formatDuration(video.duration),
                                        color = Color.White,
                                        fontSize = 9.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }

                            // Meta Row & Three Dots Menu
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = video.name.substringBeforeLast('.'),
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "${formatFileSize(video.size)} • ${video.folder}",
                                        color = Color.Gray,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }

                                Box {
                                    IconButton(
                                        onClick = { isMenuOpen = true },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.MoreVert,
                                            contentDescription = "Options",
                                            tint = Color.Gray,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }

                                    DropdownMenu(
                                        expanded = isMenuOpen,
                                        onDismissRequest = { isMenuOpen = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Play Video") },
                                            leadingIcon = { Icon(Icons.Default.PlayArrow, null, tint = CyanNeon) },
                                            onClick = {
                                                isMenuOpen = false
                                                onPlayVideo(video)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Share Video") },
                                            leadingIcon = { Icon(Icons.Default.Share, null, tint = EmeraldNeon) },
                                            onClick = {
                                                isMenuOpen = false
                                                try {
                                                    val file = File(video.uri)
                                                    if (file.exists()) {
                                                        val contentUri = FileProvider.getUriForFile(
                                                            context,
                                                            "${context.packageName}.fileprovider",
                                                            file
                                                        )
                                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                                            type = "video/mp4"
                                                            putExtra(Intent.EXTRA_STREAM, contentUri)
                                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                        }
                                                        context.startActivity(Intent.createChooser(intent, "Share Video"))
                                                    }
                                                } catch (e: Exception) {}
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Lock Video to Vault") },
                                            leadingIcon = { Icon(Icons.Default.Lock, null, tint = AmberNeon) },
                                            onClick = {
                                                isMenuOpen = false
                                                lockTargetVideo = video
                                                lockPinInput = ""
                                                lockPinConfirm = ""
                                                lockPinError = null
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Delete Video", color = RoseNeon) },
                                            leadingIcon = { Icon(Icons.Default.Delete, null, tint = RoseNeon) },
                                            onClick = {
                                                isMenuOpen = false
                                                deleteTargetVideo = video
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

        // ======================================================================
        // SUB-TAB 3: CAMERA RECORDINGS TAB (USER REQUESTED DEDICATED SECTION)
        // ======================================================================
        if (activeSubTab == "recordings" && selectedFolder == null) {
            if (recordedVideos.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 80.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(RoseNeon.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = null,
                                tint = RoseNeon,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No Camera Recordings Yet",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Record videos using Rear or Front camera. They automatically appear here!",
                            color = Color.Gray,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 24.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(RoseNeon)
                                .clickable { onOpenRecordCamera() }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.CameraAlt, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Open Camera & Record", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 80.dp)
                ) {
                    itemsIndexed(recordedVideos) { index, video ->
                        var isMenuOpen by remember { mutableStateOf(false) }
                        val recNumber = "#REC-${101 + recordedVideos.size - 1 - index}"

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(SurfaceDark)
                                .border(1.dp, RoseNeon.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                                .clickable { onPlayVideo(video) }
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Thumbnail Play Box
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(ObsidianBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = "Play",
                                        tint = RoseNeon,
                                        modifier = Modifier.size(26.dp)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(bottom = 2.dp)
                                            .background(Color.Black.copy(alpha = 0.8f), RoundedCornerShape(3.dp))
                                            .padding(horizontal = 3.dp)
                                    ) {
                                        Text(
                                            text = formatDuration(video.duration),
                                            color = Color.White,
                                            fontSize = 8.sp,
                                            fontFamily = FontFamily.Monospace
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .background(RoseNeon.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                                                .padding(horizontal = 5.dp, vertical = 1.dp)
                                        ) {
                                            Text(
                                                text = recNumber,
                                                color = RoseNeon,
                                                fontSize = 9.sp,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = video.name.substringBeforeLast('.'),
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "${formatFileSize(video.size)} • ${video.artist ?: "Camera"} • MP4",
                                        color = Color.LightGray,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }

                            // Three Dots Options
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
                                        text = { Text("Play Fullscreen") },
                                        leadingIcon = { Icon(Icons.Default.PlayArrow, null, tint = RoseNeon) },
                                        onClick = {
                                            isMenuOpen = false
                                            onPlayVideo(video)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Share Video") },
                                        leadingIcon = { Icon(Icons.Default.Share, null, tint = EmeraldNeon) },
                                        onClick = {
                                            isMenuOpen = false
                                            try {
                                                val file = File(video.uri)
                                                if (file.exists()) {
                                                    val contentUri = FileProvider.getUriForFile(
                                                        context,
                                                        "${context.packageName}.fileprovider",
                                                        file
                                                    )
                                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                                        type = "video/mp4"
                                                        putExtra(Intent.EXTRA_STREAM, contentUri)
                                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                    }
                                                    context.startActivity(Intent.createChooser(intent, "Share Recording"))
                                                }
                                            } catch (e: Exception) {}
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Lock into Vault") },
                                        leadingIcon = { Icon(Icons.Default.Lock, null, tint = AmberNeon) },
                                        onClick = {
                                            isMenuOpen = false
                                            lockTargetVideo = video
                                            lockPinInput = ""
                                            lockPinConfirm = ""
                                            lockPinError = null
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Delete", color = RoseNeon) },
                                        leadingIcon = { Icon(Icons.Default.Delete, null, tint = RoseNeon) },
                                        onClick = {
                                            isMenuOpen = false
                                            deleteTargetVideo = video
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // ======================================================================
        // LOCK VIDEO TO VAULT DIALOG (USER REQUEST)
        // ======================================================================
        lockTargetVideo?.let { vid ->
            AlertDialog(
                onDismissRequest = { lockTargetVideo = null },
                title = { Text("Lock Video into Vault") },
                text = {
                    Column {
                        Text(
                            text = "Set a 4-digit PIN to lock \"${vid.name.substringBeforeLast('.')}\". It will be moved to your private Vault.",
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
                            label = { Text("Set Password / PIN") },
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
                                repository.lockVideoToVault(vid, lockPinInput)
                                lockTargetVideo = null
                                videoToast = "✓ Video locked and moved to Vault!"
                                delay(3500)
                                videoToast = null
                            }
                        }
                    ) {
                        Text("Lock & Move", color = AmberNeon, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { lockTargetVideo = null }) {
                        Text("Cancel")
                    }
                }
            )
        }

        // ======================================================================
        // DELETE CONFIRMATION DIALOG (NO POPUP BUG)
        // ======================================================================
        deleteTargetVideo?.let { vid ->
            AlertDialog(
                onDismissRequest = { deleteTargetVideo = null },
                title = { Text("Delete Video?") },
                text = { Text("Are you sure you want to permanently delete \"${vid.name}\" from device storage?") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            scope.launch {
                                repository.deleteMedia(vid.id)
                                File(vid.uri).delete()
                                deleteTargetVideo = null
                                videoToast = "✓ Video deleted from device storage"
                                delay(3000)
                                videoToast = null
                            }
                        }
                    ) {
                        Text("Delete", color = RoseNeon, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { deleteTargetVideo = null }) {
                        Text("Cancel")
                    }
                }
            )
        }

        // In-App Toast
        AnimatedVisibility(
            visible = videoToast != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            videoToast?.let { msg ->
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
