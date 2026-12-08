package com.example.ui.more

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AppTheme
import com.example.ui.theme.AuraThemePalettes
import com.example.ui.theme.LocalAuraPalette
import com.example.ui.theme.ThemeBackdrop

/**
 * Full 15-theme Advanced Theme Changer dialog with a real-time interactive Live Preview card
 * before applying, gradient theme preview tiles, readable contrast checks, and instant Apply/Cancel.
 */
@Composable
fun ThemeChangerDialog(
    currentTheme: AppTheme,
    reducedMotion: Boolean,
    onPreviewThemeChanged: (AppTheme?) -> Unit,
    onApplyTheme: (AppTheme) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedCandidate by remember(currentTheme) { mutableStateOf(currentTheme) }
    val activePalette = LocalAuraPalette.current
    val previewPalette = AuraThemePalettes.paletteFor(selectedCandidate)

    Dialog(
        onDismissRequest = {
            onPreviewThemeChanged(null)
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = activePalette.surfaceElevated,
            border = BorderStroke(1.dp, activePalette.primaryAccent.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .padding(vertical = 24.dp)
                .testTag("theme_changer_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(previewPalette.primaryAccent.copy(alpha = 0.2f))
                                .border(1.dp, previewPalette.primaryAccent.copy(alpha = 0.55f), RoundedCornerShape(11.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Palette,
                                contentDescription = null,
                                tint = previewPalette.primaryAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Aura Theme Studio",
                                color = activePalette.textPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "${AppTheme.entries.size} Premium Themes • Live Preview",
                                color = previewPalette.primaryAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            onPreviewThemeChanged(null)
                            onDismiss()
                        },
                        modifier = Modifier.testTag("theme_changer_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Theme Changer",
                            tint = activePalette.textSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // LIVE PREVIEW CARD (Shows candidate theme before user taps Apply)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .border(1.3.dp, previewPalette.primaryAccent.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                        .testTag("theme_live_preview_card")
                ) {
                    ThemeBackdrop(
                        theme = selectedCandidate,
                        animate = !reducedMotion,
                        modifier = Modifier.fillMaxSize()
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = selectedCandidate.displayName,
                                    color = previewPalette.textPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = selectedCandidate.subtitle,
                                    color = previewPalette.textSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = previewPalette.primaryAccent.copy(alpha = 0.2f),
                                border = BorderStroke(1.dp, previewPalette.primaryAccent.copy(alpha = 0.55f))
                            ) {
                                Text(
                                    text = if (selectedCandidate == currentTheme) "ACTIVE" else "LIVE PREVIEW",
                                    color = previewPalette.primaryAccent,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        // Mini simulated music bar inside Live Preview
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            previewPalette.surfaceElevated.copy(alpha = 0.92f),
                                            previewPalette.primaryAccent.copy(alpha = 0.28f),
                                            previewPalette.secondaryAccent.copy(alpha = 0.22f)
                                        )
                                    )
                                )
                                .border(1.dp, previewPalette.primaryAccent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(previewPalette.primaryAccent.copy(alpha = 0.22f))
                                        .border(1.dp, previewPalette.primaryAccent, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.MusicNote, null, tint = previewPalette.primaryAccent, modifier = Modifier.size(16.dp))
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text("Aura Now Playing", color = previewPalette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Text("Contrast & Accent Preview", color = previewPalette.textSecondary, fontSize = 10.sp)
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(previewPalette.primaryAccent),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.PlayArrow, null, tint = previewPalette.onAccent, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                var themeFilter by remember { mutableStateOf("all") }
                val displayedThemes = remember(themeFilter) {
                    when (themeFilter) {
                        "simple" -> AppTheme.simplePresets
                        "signature" -> AppTheme.signatureThemes
                        else -> AppTheme.entries
                    }
                }

                // Filter bar: All | Simple (7) | Signature (15)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "all" to "All (${AppTheme.entries.size})",
                        "simple" to "Simple (${AppTheme.simplePresets.size})",
                        "signature" to "Signature (${AppTheme.signatureThemes.size})"
                    ).forEach { (id, label) ->
                        val active = themeFilter == id
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) previewPalette.primaryAccent.copy(alpha = 0.18f) else activePalette.surface,
                            border = BorderStroke(1.dp, if (active) previewPalette.primaryAccent else activePalette.borderSubtle),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { themeFilter = id }
                                .testTag("theme_filter_$id")
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    color = if (active) previewPalette.primaryAccent else activePalette.textSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // THEME PREVIEW GRID (Simple Professional Presets appear first)
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 8.dp)
                ) {
                    items(displayedThemes, key = { it.name }) { theme ->
                        val p = AuraThemePalettes.paletteFor(theme)
                        val isSelected = selectedCandidate == theme
                        val isApplied = currentTheme == theme

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(88.dp)
                                .clip(RoundedCornerShape(15.dp))
                                .background(
                                    Brush.linearGradient(listOf(p.bgTop, p.bgMid, p.surfaceElevated))
                                )
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) p.primaryAccent else p.borderSubtle,
                                    shape = RoundedCornerShape(15.dp)
                                )
                                .clickable {
                                    selectedCandidate = theme
                                    onPreviewThemeChanged(theme)
                                }
                                .padding(10.dp)
                                .testTag("theme_card_${theme.name}")
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Accent color dots
                                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(p.primaryAccent)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(p.secondaryAccent)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(p.tertiaryAccent)
                                        )
                                    }

                                    if (isSelected) {
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(p.primaryAccent),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "Selected",
                                                tint = p.onAccent,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    } else if (isApplied) {
                                        Text(
                                            text = "Active",
                                            color = p.primaryAccent,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                Column {
                                    Text(
                                        text = theme.displayName,
                                        color = p.textPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = theme.subtitle,
                                        color = p.textSecondary,
                                        fontSize = 9.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Apply / Cancel Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onPreviewThemeChanged(null)
                            onDismiss()
                        },
                        border = BorderStroke(1.dp, activePalette.borderSubtle),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("theme_changer_cancel_button")
                    ) {
                        Text("Cancel", color = activePalette.textPrimary, fontWeight = FontWeight.SemiBold)
                    }

                    Button(
                        onClick = {
                            onApplyTheme(selectedCandidate)
                            onPreviewThemeChanged(null)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = previewPalette.primaryAccent,
                            contentColor = previewPalette.onAccent
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp)
                            .testTag("theme_changer_apply_button")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Apply Theme", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
