package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.PlaylistRemove
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MediaItem
import com.example.ui.theme.AmberNeon
import com.example.ui.theme.LocalAuraPalette
import com.example.ui.theme.RoseNeon
import com.example.util.MediaDeleteManager
import com.example.util.formatMediaSize

/**
 * Two-step deletion dialog offering a crystal-clear choice between:
 *  1) Removing from Aura Player library / Favorites (keeps actual storage file untouched)
 *  2) Permanently Deleting the actual media file from device storage (shows exact filename + OS consent)
 */
@Composable
fun MediaDeleteChoiceDialog(
    item: MediaItem,
    mediaLabel: String, // "Song" or "Video"
    onRemoveFromAppOnly: (MediaItem) -> Unit,
    onConfirmPermanentDelete: (item: MediaItem, exactFileName: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalAuraPalette.current
    var confirmingPermanent by remember(item.id) { mutableStateOf(false) }
    var exactFileName by remember(item.id) { mutableStateOf(item.name) }

    LaunchedEffect(item.id, item.uri) {
        exactFileName = MediaDeleteManager.resolveExactFileName(context, item)
    }

    if (!confirmingPermanent) {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = palette.surfaceElevated,
            title = {
                Text(
                    text = "Delete $mediaLabel",
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Choose how you want to remove \"${item.name}\":",
                        color = palette.textSecondary,
                        fontSize = 13.sp
                    )

                    // Option 1: Remove from Aura Player only
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.surface)
                            .border(1.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                            .clickable { onRemoveFromAppOnly(item) }
                            .padding(12.dp)
                            .testTag("delete_option_remove_from_app"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(AmberNeon.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.PlaylistRemove, contentDescription = null, tint = AmberNeon, modifier = Modifier.size(22.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Remove from Aura Player",
                                color = palette.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Removes from app list & Favorites only. Keeps the file safe on your phone.",
                                color = palette.textSecondary,
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                        }
                    }

                    // Option 2: Permanently Delete from Device
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(RoseNeon.copy(alpha = 0.10f))
                            .border(1.dp, RoseNeon.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .clickable { confirmingPermanent = true }
                            .padding(12.dp)
                            .testTag("delete_option_permanent_device"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(RoseNeon.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.DeleteForever, contentDescription = null, tint = RoseNeon, modifier = Modifier.size(22.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Permanently Delete from Device",
                                color = RoseNeon,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Deletes the actual media file from phone storage. Cannot be undone.",
                                color = palette.textSecondary,
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = palette.textSecondary, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    } else {
        // Step 2: Explicit Permanent Device Deletion Confirmation with Exact Filename
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = palette.surfaceElevated,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = RoseNeon, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Permanently Delete File?",
                        color = RoseNeon,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "The actual media file below will be permanently deleted from your device storage and removed from your library and Favorites:",
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.surface,
                        border = BorderStroke(1.dp, RoseNeon.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "EXACT FILENAME",
                                color = RoseNeon,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = exactFileName,
                                color = palette.textPrimary,
                                fontSize = 13.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag("permanent_delete_exact_filename")
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${item.folder} • ${formatMediaSize(item.size)}",
                                color = palette.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Text(
                        text = "On Android 10+, Android will show a system confirmation prompt before deleting the file.",
                        color = palette.textSecondary,
                        fontSize = 11.sp,
                        lineHeight = 15.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { onConfirmPermanentDelete(item, exactFileName) },
                    colors = ButtonDefaults.buttonColors(containerColor = RoseNeon, contentColor = Color.White),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("confirm_permanent_delete_button")
                ) {
                    Text("Delete Permanently", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { confirmingPermanent = false }) {
                        Text("Back", color = palette.textSecondary)
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = palette.textSecondary)
                    }
                }
            }
        )
    }
}
