package com.example.ui.vault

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PinDrop
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MediaItem
import com.example.data.model.VaultItem
import com.example.data.repository.AuraRepository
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
import java.util.Locale

@Composable
fun VaultScreen(
    repository: AuraRepository,
    onPlayRestoredVideo: (MediaItem) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val allVaultItems by repository.allVaultItems.collectAsState(initial = emptyList())

    // 3 Distinct Lock Tabs: "video", "photo", "text"
    var activeTab by remember { mutableStateOf("video") }
    var searchQuery by remember { mutableStateOf("") }

    // Dialog States
    var showAddTextModal by remember { mutableStateOf(false) }
    var newTextTitle by remember { mutableStateOf("") }
    var newTextContent by remember { mutableStateOf("") }
    var newTextPin by remember { mutableStateOf("") }
    var newTextIsPinned by remember { mutableStateOf(false) }

    // Unlock Password Dialog
    var unlockTargetItem by remember { mutableStateOf<VaultItem?>(null) }
    var unlockPinInput by remember { mutableStateOf("") }
    var unlockError by remember { mutableStateOf<String?>(null) }
    var onUnlockSuccess by remember { mutableStateOf<(() -> Unit)?>(null) }

    // Full View Item Modal (Read note or inspect)
    var viewingItem by remember { mutableStateOf<VaultItem?>(null) }
    var itemToDelete by remember { mutableStateOf<VaultItem?>(null) }
    var toastMessage by remember { mutableStateOf<String?>(null) }

    val formatItemNumber = { num: Int ->
        String.format(Locale.US, "#%03d", num)
    }

    // Filter by type and search query
    val currentItems = remember(allVaultItems, activeTab, searchQuery) {
        allVaultItems.filter { item ->
            val matchType = item.type == activeTab
            val matchSearch = searchQuery.isEmpty() ||
                    item.title.contains(searchQuery, ignoreCase = true) ||
                    item.content.contains(searchQuery, ignoreCase = true) ||
                    formatItemNumber(item.itemNumber).contains(searchQuery, ignoreCase = true)
            matchType && matchSearch
        }.sortedWith(
            compareByDescending<VaultItem> { it.isPinned }.thenByDescending { it.createdAt }
        )
    }

    val videoCount = allVaultItems.count { it.type == "video" }
    val photoCount = allVaultItems.count { it.type == "photo" }
    val textCount = allVaultItems.count { it.type == "text" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp)
    ) {
        // Sticky Header: Title, Subtitle, Add Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.FolderSpecial,
                    contentDescription = null,
                    tint = AmberNeon,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Private Vault",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "PIN Protected & Auto-Numbered",
                        color = Color.Gray,
                        fontSize = 11.sp
                    )
                }
            }

            // Add action button depending on active tab
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        when (activeTab) {
                            "video" -> AmberNeon
                            "photo" -> RoseNeon
                            else -> CyanNeon
                        }
                    )
                    .clickable {
                        if (activeTab == "text") {
                            newTextTitle = ""
                            newTextContent = ""
                            newTextPin = ""
                            newTextIsPinned = false
                            showAddTextModal = true
                        } else {
                            toastMessage = "Lock ${if (activeTab == "video") "videos" else "photos"} directly from Video section or Camera!"
                            scope.launch {
                                delay(3000)
                                toastMessage = null
                            }
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Add Item",
                    tint = ObsidianBg,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = when (activeTab) {
                        "video" -> "+ Lock Video"
                        "photo" -> "+ Lock Photo"
                        else -> "+ New Note"
                    },
                    color = ObsidianBg,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // 3 Distinct Lock Options as Requested: Lock Video | Lock Photo | Lock Text
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SurfaceDark)
                .padding(4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            listOf(
                Triple("video", "Lock Video ($videoCount)", AmberNeon),
                Triple("photo", "Lock Photo ($photoCount)", RoseNeon),
                Triple("text", "Lock Text ($textCount)", CyanNeon)
            ).forEach { (tabId, label, accentColor) ->
                val isSelected = activeTab == tabId
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) accentColor else Color.Transparent)
                        .clickable { activeTab = tabId }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (isSelected) ObsidianBg else Color.Gray,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Search Bar (searches titles, notes, and auto-numbers like #001)
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search by title or auto-number (e.g. #001)...", fontSize = 12.sp, color = Color.Gray) },
            leadingIcon = {
                Icon(Icons.Default.Search, null, tint = Color.Gray, modifier = Modifier.size(18.dp))
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Close, null, tint = Color.Gray, modifier = Modifier.size(16.dp))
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
                .fillMaxWidth()
                .padding(bottom = 10.dp)
                .height(48.dp)
        )

        // ======================================================================
        // ITEMS LIST (VIDEOS, PHOTOS, OR TEXT)
        // ======================================================================
        if (currentItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 80.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = when (activeTab) {
                            "video" -> Icons.Default.Videocam
                            "photo" -> Icons.Default.Image
                            else -> Icons.Default.Description
                        },
                        contentDescription = null,
                        tint = Color.DarkGray,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "No ${activeTab.replaceFirstChar { it.uppercase() }}s in Vault",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (activeTab == "video") "Lock videos from the Video Player to store them privately"
                        else if (activeTab == "photo") "Capture private photos in Camera Studio"
                        else "Tap \"+ New Note\" to create a password-protected text note",
                        color = Color.Gray,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 32.dp)
                    )
                }
            }
        } else {
            if (activeTab == "text") {
                // Text Notes List
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 100.dp)
                ) {
                    items(currentItems) { item ->
                        var isMenuOpen by remember { mutableStateOf(false) }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(SurfaceDark)
                                .border(1.dp, if (item.isPinned) AmberNeon.copy(alpha = 0.4f) else BorderSubtle, RoundedCornerShape(16.dp))
                                .clickable {
                                    if (item.isLocked && item.lockPin != null) {
                                        unlockTargetItem = item
                                        unlockPinInput = ""
                                        unlockError = null
                                        onUnlockSuccess = { viewingItem = item }
                                    } else {
                                        viewingItem = item
                                    }
                                }
                                .padding(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    // Auto-Number Badge
                                    Box(
                                        modifier = Modifier
                                            .background(CyanNeon.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = formatItemNumber(item.itemNumber),
                                            color = CyanNeon,
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (item.isPinned) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Icon(Icons.Default.PushPin, null, tint = AmberNeon, modifier = Modifier.size(14.dp))
                                    }
                                    if (item.isLocked) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Icon(Icons.Default.Lock, null, tint = AmberNeon, modifier = Modifier.size(14.dp))
                                    }
                                }

                                Box {
                                    IconButton(onClick = { isMenuOpen = true }, modifier = Modifier.size(24.dp)) {
                                        Icon(Icons.Default.MoreVert, null, tint = Color.Gray, modifier = Modifier.size(16.dp))
                                    }
                                    DropdownMenu(
                                        expanded = isMenuOpen,
                                        onDismissRequest = { isMenuOpen = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text(if (item.isPinned) "Unpin" else "Pin to Top") },
                                            leadingIcon = { Icon(Icons.Default.PushPin, null, tint = AmberNeon) },
                                            onClick = {
                                                isMenuOpen = false
                                                scope.launch {
                                                    repository.updateVaultItem(item.copy(isPinned = !item.isPinned))
                                                }
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Delete Note", color = RoseNeon) },
                                            leadingIcon = { Icon(Icons.Default.Delete, null, tint = RoseNeon) },
                                            onClick = {
                                                isMenuOpen = false
                                                itemToDelete = item
                                            }
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = item.title,
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (item.isLocked) "🔒 Locked Note. Tap and enter PIN to read." else item.content,
                                color = if (item.isLocked) AmberNeon.copy(alpha = 0.8f) else Color.LightGray,
                                fontSize = 12.sp,
                                maxLines = 2
                            )
                        }
                    }
                }
            } else {
                // Media Grid (Videos or Photos)
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 100.dp)
                ) {
                    items(currentItems) { item ->
                        var isMenuOpen by remember { mutableStateOf(false) }

                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(SurfaceDark)
                                .border(1.dp, if (item.isPinned) AmberNeon.copy(alpha = 0.4f) else BorderSubtle, RoundedCornerShape(16.dp))
                                .clickable {
                                    if (item.isLocked && item.lockPin != null) {
                                        unlockTargetItem = item
                                        unlockPinInput = ""
                                        unlockError = null
                                        onUnlockSuccess = {
                                            viewingItem = item
                                        }
                                    } else {
                                        viewingItem = item
                                    }
                                }
                        ) {
                            // Thumbnail Preview
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(if (activeTab == "video") 16f / 9f else 1f)
                                    .background(ObsidianBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (item.type == "video") Icons.Default.PlayArrow else Icons.Default.Image,
                                    contentDescription = null,
                                    tint = if (item.type == "video") AmberNeon else RoseNeon,
                                    modifier = Modifier.size(32.dp)
                                )

                                // Number badge
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(6.dp)
                                        .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = formatItemNumber(item.itemNumber),
                                        color = AmberNeon,
                                        fontSize = 9.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                if (item.isLocked) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .background(AmberNeon, RoundedCornerShape(4.dp))
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                    ) {
                                        Icon(Icons.Default.Lock, null, tint = ObsidianBg, modifier = Modifier.size(10.dp))
                                    }
                                }
                            }

                            // Meta Row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.title,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    modifier = Modifier.weight(1f)
                                )

                                Box {
                                    IconButton(onClick = { isMenuOpen = true }, modifier = Modifier.size(24.dp)) {
                                        Icon(Icons.Default.MoreVert, null, tint = Color.Gray, modifier = Modifier.size(16.dp))
                                    }
                                    DropdownMenu(
                                        expanded = isMenuOpen,
                                        onDismissRequest = { isMenuOpen = false }
                                    ) {
                                        if (item.type == "video") {
                                            // USER REQUEST: Restore video to public video player!
                                            DropdownMenuItem(
                                                text = { Text("Unlock & Move to Video Tab") },
                                                leadingIcon = { Icon(Icons.Default.LockOpen, null, tint = CyanNeon) },
                                                onClick = {
                                                    isMenuOpen = false
                                                    val executeRestore = {
                                                        scope.launch {
                                                            val restored = repository.unlockAndRestoreVideo(item)
                                                            toastMessage = "✓ \"${item.title}\" unlocked and returned to Video Player!"
                                                            delay(3000)
                                                            toastMessage = null
                                                        }
                                                    }
                                                    if (item.isLocked && item.lockPin != null) {
                                                        unlockTargetItem = item
                                                        unlockPinInput = ""
                                                        unlockError = null
                                                        onUnlockSuccess = { executeRestore() }
                                                    } else {
                                                        executeRestore()
                                                    }
                                                }
                                            )
                                        }
                                        DropdownMenuItem(
                                            text = { Text(if (item.isPinned) "Unpin" else "Pin to Top") },
                                            leadingIcon = { Icon(Icons.Default.PushPin, null, tint = AmberNeon) },
                                            onClick = {
                                                isMenuOpen = false
                                                scope.launch {
                                                    repository.updateVaultItem(item.copy(isPinned = !item.isPinned))
                                                }
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Delete", color = RoseNeon) },
                                            leadingIcon = { Icon(Icons.Default.Delete, null, tint = RoseNeon) },
                                            onClick = {
                                                isMenuOpen = false
                                                itemToDelete = item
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
        // DIALOG: ADD NEW PRIVATE TEXT NOTE
        // ======================================================================
        if (showAddTextModal) {
            AlertDialog(
                onDismissRequest = { showAddTextModal = false },
                title = { Text("Save Private Note") },
                text = {
                    Column {
                        OutlinedTextField(
                            value = newTextTitle,
                            onValueChange = { newTextTitle = it },
                            label = { Text("Title") },
                            placeholder = { Text("e.g. Secret Memo, Bank Passwords...") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = newTextContent,
                            onValueChange = { newTextContent = it },
                            label = { Text("Note Content") },
                            minLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = newTextPin,
                            onValueChange = { newTextPin = it },
                            label = { Text("PIN / Password (Optional)") },
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = newTextIsPinned,
                                onCheckedChange = { newTextIsPinned = it }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pin this note to the top", fontSize = 12.sp, color = Color.LightGray)
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            if (newTextTitle.isNotBlank() || newTextContent.isNotBlank()) {
                                scope.launch {
                                    val count = allVaultItems.count { it.type == "text" }
                                    val item = VaultItem(
                                        id = "vault-txt-${System.currentTimeMillis()}",
                                        itemNumber = count + 1,
                                        title = newTextTitle.ifEmpty { "Note ${count + 1}" },
                                        type = "text",
                                        content = newTextContent,
                                        isPinned = newTextIsPinned,
                                        isLocked = newTextPin.isNotEmpty(),
                                        lockPin = newTextPin.ifEmpty { null }
                                    )
                                    repository.insertVaultItem(item)
                                    showAddTextModal = false
                                }
                            }
                        }
                    ) {
                        Text("Save Note", color = CyanNeon, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAddTextModal = false }) { Text("Cancel") }
                }
            )
        }

        // ======================================================================
        // DIALOG: PIN UNLOCK PROMPT
        // ======================================================================
        unlockTargetItem?.let { target ->
            AlertDialog(
                onDismissRequest = { unlockTargetItem = null },
                title = { Text("Enter Vault PIN") },
                text = {
                    Column {
                        Text(
                            text = "\"${target.title}\" is password protected. Enter the PIN to open.",
                            fontSize = 12.sp,
                            color = Color.LightGray
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = unlockPinInput,
                            onValueChange = {
                                unlockPinInput = it
                                unlockError = null
                            },
                            label = { Text("PIN") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (unlockError != null) {
                            Text(
                                text = unlockError ?: "",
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
                            if (repository.verifyPin(unlockPinInput, target.lockPin)) {
                                val callback = onUnlockSuccess
                                unlockTargetItem = null
                                unlockPinInput = ""
                                callback?.invoke()
                            } else {
                                unlockError = "Incorrect PIN"
                            }
                        }
                    ) {
                        Text("Unlock", color = AmberNeon, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { unlockTargetItem = null }) { Text("Cancel") }
                }
            )
        }

        // ======================================================================
        // DIALOG: VIEW NOTE CONTENT
        // ======================================================================
        viewingItem?.let { item ->
            AlertDialog(
                onDismissRequest = { viewingItem = null },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .background(CyanNeon.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(formatItemNumber(item.itemNumber), color = CyanNeon, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(item.title, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                },
                text = {
                    Column {
                        if (item.type == "text") {
                            Text(
                                text = item.content,
                                color = Color.White,
                                fontSize = 13.sp,
                                lineHeight = 20.sp
                            )
                        } else {
                            Text(
                                text = "Private ${item.type}: ${item.title}\nPath: ${item.uri}",
                                color = Color.LightGray,
                                fontSize = 12.sp
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { viewingItem = null }) { Text("Close") }
                }
            )
        }

        // ======================================================================
        // DIALOG: DELETE CONFIRMATION
        // ======================================================================
        itemToDelete?.let { item ->
            AlertDialog(
                onDismissRequest = { itemToDelete = null },
                title = { Text("Delete Vault Item?") },
                text = { Text("Permanently remove \"${item.title}\" (${formatItemNumber(item.itemNumber)}) from your private Vault?") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            scope.launch {
                                repository.deleteVaultItem(item.id)
                                itemToDelete = null
                                toastMessage = "✓ Item deleted from Vault"
                                delay(2500)
                                toastMessage = null
                            }
                        }
                    ) {
                        Text("Delete", color = RoseNeon, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { itemToDelete = null }) { Text("Cancel") }
                }
            )
        }

        // In-App Toast
        AnimatedVisibility(
            visible = toastMessage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            toastMessage?.let { msg ->
                Box(
                    modifier = Modifier
                        .padding(bottom = 70.dp)
                        .background(SurfaceElevated, RoundedCornerShape(12.dp))
                        .border(1.dp, AmberNeon.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(text = msg, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}
