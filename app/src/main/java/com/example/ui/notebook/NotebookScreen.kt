package com.example.ui.notebook

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.NoteItem
import com.example.data.repository.AuraRepository
import com.example.ui.components.AuraAccentStrip
import com.example.ui.components.AuraEmptyStateCard
import com.example.ui.components.AuraPremiumCard
import com.example.ui.components.AuraStatBadge
import com.example.ui.components.auraAccentForIndex
import com.example.ui.components.registerCursorTraceTarget
import com.example.ui.theme.AmberNeon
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
import com.example.util.formatShortDate
import kotlinx.coroutines.launch

@Composable
fun NotebookScreen(
    notes: List<NoteItem>,
    repository: AuraRepository,
    onOpenDrawer: () -> Unit,
    onCreateNewNote: () -> Unit,
    onOpenNote: (NoteItem) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf("") }
    var noteToDelete by remember { mutableStateOf<NoteItem?>(null) }

    val filteredNotes = remember(notes, searchQuery) {
        if (searchQuery.isBlank()) {
            notes
        } else {
            val q = searchQuery.trim()
            notes.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.content.contains(q, ignoreCase = true)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        // Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onOpenDrawer,
                    modifier = Modifier.testTag("notebook_menu_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Menu,
                        contentDescription = "Open Menu",
                        tint = TextPrimary
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column {
                    Text(
                        text = "Notebook",
                        color = TextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = if (notes.size == 1) "1 saved note" else "${notes.size} saved notes",
                        color = CyanBright,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Button(
                onClick = onCreateNewNote,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CyanNeon,
                    contentColor = ObsidianBg
                ),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("new_note_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "New Note",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("New Note", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }

        // Search Box
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = {
                Text("Search notes by title or text...", color = TextTertiary, fontSize = 13.sp)
            },
            leadingIcon = {
                Icon(Icons.Default.Search, contentDescription = "Search notes", tint = CyanNeon)
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear search", tint = TextSecondary)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = SurfaceElevated.copy(alpha = 0.85f),
                unfocusedContainerColor = SurfaceDark.copy(alpha = 0.85f),
                focusedBorderColor = CyanNeon,
                unfocusedBorderColor = BorderSubtle,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
                cursorColor = CyanNeon
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
                .testTag("notebook_search_input")
        )

        if (filteredNotes.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                AuraEmptyStateCard(
                    icon = Icons.AutoMirrored.Filled.Notes,
                    title = if (searchQuery.isBlank()) "Your Notebook is Empty" else "No Matching Notes",
                    subtitle = if (searchQuery.isBlank()) {
                        "Create full-screen notes, ideas, checklists, and lyrics saved securely on your device."
                    } else {
                        "No notes matched \"$searchQuery\". Try a different keyword."
                    },
                    accentColor = VioletNeon,
                    actionLabel = if (searchQuery.isBlank()) "Create First Note" else "Clear Search",
                    onAction = {
                        if (searchQuery.isBlank()) onCreateNewNote() else searchQuery = ""
                    }
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 110.dp)
            ) {
                itemsIndexed(filteredNotes, key = { _, item -> item.id }) { index, note ->
                    var showMenu by remember { mutableStateOf(false) }
                    val accent = if (note.isPinned) AmberNeon else auraAccentForIndex(index)
                    val previewText = note.content
                        .trim()
                        .replace(Regex("\\s+"), " ")
                        .ifEmpty { "No additional text yet. Tap to start writing..." }

                    AuraPremiumCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("note_card_${note.id}"),
                        accentColor = accent,
                        isHighlighted = note.isPinned,
                        showBottomAccentStrip = true,
                        contentPadding = PaddingValues(14.dp),
                        onClick = { onOpenNote(note) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top
                        ) {
                            AuraAccentStrip(color = accent, height = 38.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (note.isPinned) {
                                        Icon(
                                            imageVector = Icons.Default.PushPin,
                                            contentDescription = "Pinned",
                                            tint = AmberNeon,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    Text(
                                        text = note.title.ifBlank { "Untitled Note" },
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = previewText,
                                    color = TextSecondary,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Edited ${formatShortDate(note.updatedAt)}",
                                        color = TextTertiary,
                                        fontSize = 11.sp
                                    )
                                    val wordCount = note.content.trim()
                                        .split(Regex("\\s+"))
                                        .count { it.isNotBlank() }
                                    AuraStatBadge(
                                        text = if (wordCount == 1) "1 word" else "$wordCount words",
                                        accentColor = accent
                                    )
                                }
                            }

                            Box {
                                IconButton(
                                    onClick = { showMenu = true },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MoreVert,
                                        contentDescription = "Note options",
                                        tint = TextSecondary
                                    )
                                }
                                DropdownMenu(
                                    expanded = showMenu,
                                    onDismissRequest = { showMenu = false },
                                    modifier = Modifier.background(SurfaceElevated)
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Open & Edit", color = TextPrimary) },
                                        leadingIcon = { Icon(Icons.Default.Edit, null, tint = CyanNeon) },
                                        onClick = {
                                            showMenu = false
                                            onOpenNote(note)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (note.isPinned) "Unpin Note" else "Pin to Top",
                                                color = TextPrimary
                                            )
                                        },
                                        leadingIcon = { Icon(Icons.Default.PushPin, null, tint = AmberNeon) },
                                        onClick = {
                                            showMenu = false
                                            scope.launch { repository.toggleNotePin(note) }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Delete Note", color = RoseNeon) },
                                        leadingIcon = { Icon(Icons.Default.Delete, null, tint = RoseNeon) },
                                        onClick = {
                                            showMenu = false
                                            noteToDelete = note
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

    noteToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { noteToDelete = null },
            containerColor = SurfaceElevated,
            title = { Text("Delete Note?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "\"${target.title.ifBlank { "Untitled Note" }}\" will be permanently removed from your Notebook.",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch { repository.deleteNote(target.id) }
                        Toast.makeText(context, "Note deleted", Toast.LENGTH_SHORT).show()
                        noteToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoseNeon, contentColor = Color.White)
                ) {
                    Text("Delete", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { noteToDelete = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

/**
 * Dedicated full-screen Note Editor with Title field, full-height scrollable multiline body,
 * IME/keyboard safe insets, Save & Back controls, and unsaved-changes confirmation dialog.
 */
@Composable
fun NoteEditorScreen(
    existingNote: NoteItem?,
    repository: AuraRepository,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val initialTitle = remember(existingNote?.id) { existingNote?.title ?: "" }
    val initialContent = remember(existingNote?.id) { existingNote?.content ?: "" }
    val initialPinned = remember(existingNote?.id) { existingNote?.isPinned ?: false }

    var title by remember(existingNote?.id) { mutableStateOf(initialTitle) }
    var content by remember(existingNote?.id) { mutableStateOf(initialContent) }
    var isPinned by remember(existingNote?.id) { mutableStateOf(initialPinned) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    val hasUnsavedChanges = title != initialTitle || content != initialContent || isPinned != initialPinned

    fun saveAndExit() {
        if (title.isBlank() && content.isBlank()) {
            Toast.makeText(context, "Empty note discarded", Toast.LENGTH_SHORT).show()
            onClose()
            return
        }
        scope.launch {
            repository.saveNote(
                existingId = existingNote?.id,
                title = title,
                content = content,
                isPinned = isPinned
            )
            Toast.makeText(context, "Note saved", Toast.LENGTH_SHORT).show()
            onClose()
        }
    }

    fun requestBack() {
        if (hasUnsavedChanges) {
            showDiscardDialog = true
        } else {
            onClose()
        }
    }

    BackHandler {
        requestBack()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(ObsidianBg, Color(0xFF0A1120), ObsidianBg)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            // Editor Top Bar
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SurfaceElevated.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, CyanNeon.copy(alpha = 0.28f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .registerCursorTraceTarget(id = "note_editor_header", cornerRadiusDp = 16.dp, priority = 0)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { requestBack() },
                            modifier = Modifier.testTag("note_editor_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to Notebook",
                                tint = TextPrimary
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Column {
                            Text(
                                text = if (existingNote == null) "New Note" else "Edit Note",
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = when {
                                    hasUnsavedChanges -> "Unsaved changes"
                                    existingNote != null -> "Edited ${formatShortDate(existingNote.updatedAt)}"
                                    else -> "Full-screen Notebook Editor"
                                },
                                color = if (hasUnsavedChanges) AmberNeon else TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { isPinned = !isPinned },
                            modifier = Modifier.testTag("note_editor_pin_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PushPin,
                                contentDescription = if (isPinned) "Unpin note" else "Pin note",
                                tint = if (isPinned) AmberNeon else TextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Button(
                            onClick = { saveAndExit() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldNeon,
                                contentColor = ObsidianBg
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .height(44.dp)
                                .testTag("note_editor_save_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Save note",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Save", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Clearly visible Title field
            Text(
                text = "TITLE",
                color = CyanBright,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = {
                    Text(
                        "Enter note title (defaults to Untitled Note)...",
                        color = TextTertiary,
                        fontSize = 16.sp
                    )
                },
                singleLine = true,
                textStyle = TextStyle(
                    color = TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                ),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = SurfaceElevated.copy(alpha = 0.92f),
                    unfocusedContainerColor = SurfaceDark.copy(alpha = 0.92f),
                    focusedBorderColor = CyanNeon,
                    unfocusedBorderColor = CyanNeon.copy(alpha = 0.35f),
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    cursorColor = CyanNeon
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .registerCursorTraceTarget(id = "note_editor_title", cornerRadiusDp = 14.dp, priority = 1)
                    .testTag("note_editor_title_input")
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Full-screen multiline note writing area
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "NOTE CONTENT",
                    color = VioletNeon,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )
                val charCount = content.length
                val wordCount = content.trim().split(Regex("\\s+")).count { it.isNotBlank() }
                Text(
                    text = "$wordCount words • $charCount chars",
                    color = TextTertiary,
                    fontSize = 11.sp
                )
            }

            OutlinedTextField(
                value = content,
                onValueChange = { content = it },
                placeholder = {
                    Text(
                        "Start writing your note here...",
                        color = TextTertiary,
                        fontSize = 15.sp
                    )
                },
                textStyle = TextStyle(
                    color = TextPrimary,
                    fontSize = 15.sp,
                    lineHeight = 23.sp
                ),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = SurfaceDark.copy(alpha = 0.96f),
                    unfocusedContainerColor = SurfaceDark.copy(alpha = 0.90f),
                    focusedBorderColor = VioletNeon,
                    unfocusedBorderColor = BorderSubtle,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    cursorColor = CyanNeon
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(bottom = 6.dp)
                    .registerCursorTraceTarget(id = "note_editor_body", cornerRadiusDp = 16.dp, priority = 2)
                    .testTag("note_editor_body_input")
            )
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            containerColor = SurfaceElevated,
            title = {
                Text("Discard Unsaved Changes?", color = TextPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "You have unsaved edits in this note. Would you like to save before leaving?",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDiscardDialog = false
                        saveAndExit()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldNeon, contentColor = ObsidianBg)
                ) {
                    Text("Save & Exit", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { showDiscardDialog = false }) {
                        Text("Keep Editing", color = TextSecondary)
                    }
                    TextButton(
                        onClick = {
                            showDiscardDialog = false
                            onClose()
                        }
                    ) {
                        Text("Discard", color = RoseNeon, fontWeight = FontWeight.Bold)
                    }
                }
            }
        )
    }
}
