package com.example.ui.notebook

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.NoteItem
import com.example.data.preferences.AuraPreferencesManager
import com.example.data.preferences.AuraUiSettings
import com.example.data.repository.AuraRepository
import com.example.ui.hisab.HisabDashboardScreen
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CyanBright
import com.example.ui.theme.CyanNeon
import com.example.ui.theme.EmeraldNeon
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Clean dual-section hub inside the Notebook tab:
 *   LEFT  : Notebook (personal full-screen notes, draft recovery, bottom-right FAB)
 *   RIGHT : My Hisab (independent digital credit ledger, PDF statements, WhatsApp/SMS reminders)
 *
 * The two UIs and their action FABs remain completely separate and never mix.
 */
@Composable
fun NotebookHubScreen(
    activeSection: String, // "notebook" or "hisab"
    onSectionChange: (String) -> Unit,
    notes: List<NoteItem>,
    repository: AuraRepository,
    preferences: AuraPreferencesManager,
    uiSettings: AuraUiSettings,
    onOpenDrawer: () -> Unit,
    onCreateNewNote: () -> Unit,
    onOpenNote: (NoteItem) -> Unit,
    onRestoreDraft: () -> Unit,
    onOpenHisabCustomer: (String) -> Unit,
    onRequestNotificationPermission: (onResult: (Boolean) -> Unit) -> Unit
) {
    val isHisab = activeSection == "hisab"

    Column(modifier = Modifier.fillMaxSize()) {
        // Unified Top Header + Independent Left/Right Section Switcher
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenDrawer,
                        modifier = Modifier.testTag("notebook_hub_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Menu,
                            contentDescription = "Open Menu",
                            tint = TextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Column {
                        Text(
                            text = if (isHisab) "My Hisab" else "Notebook",
                            color = TextPrimary,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (isHisab) {
                                "Digital Credit Ledger & Offline Statements"
                            } else {
                                if (notes.size == 1) "1 saved note" else "${notes.size} saved notes"
                            },
                            color = if (isHisab) EmeraldNeon else CyanBright,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Clean Top Segmented Toggle: LEFT: Notebook | RIGHT: My Hisab
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SurfaceDark.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HubSegmentButton(
                        label = "Notebook",
                        icon = Icons.AutoMirrored.Filled.Notes,
                        selected = !isHisab,
                        accent = CyanNeon,
                        testTag = "hub_tab_notebook",
                        onClick = { onSectionChange("notebook") },
                        modifier = Modifier.weight(1f)
                    )
                    HubSegmentButton(
                        label = "My Hisab",
                        icon = Icons.Default.AccountBalanceWallet,
                        selected = isHisab,
                        accent = EmeraldNeon,
                        testTag = "hub_tab_my_hisab",
                        onClick = { onSectionChange("hisab") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Completely independent content area
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            if (!isHisab) {
                NotebookScreen(
                    notes = notes,
                    repository = repository,
                    preferences = preferences,
                    uiSettings = uiSettings,
                    onCreateNewNote = onCreateNewNote,
                    onOpenNote = onOpenNote,
                    onRestoreDraft = onRestoreDraft
                )
            } else {
                HisabDashboardScreen(
                    repository = repository,
                    uiSettings = uiSettings,
                    onOpenCustomerDetail = onOpenHisabCustomer,
                    onRequestNotificationPermission = onRequestNotificationPermission
                )
            }
        }
    }
}

@Composable
private fun HubSegmentButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    accent: androidx.compose.ui.graphics.Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accent.copy(alpha = 0.2f) else SurfaceElevated.copy(alpha = 0.25f),
        border = if (selected) BorderStroke(1.2.dp, accent) else null,
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) accent else TextSecondary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                color = if (selected) accent else TextSecondary,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}
