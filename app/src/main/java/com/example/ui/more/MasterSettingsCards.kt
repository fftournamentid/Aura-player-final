package com.example.ui.more

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.preferences.AuraPreferencesManager
import com.example.data.preferences.AuraUiSettings
import com.example.data.repository.AuraRepository
import com.example.data.repository.LocalStorageSummary
import com.example.hisab.HisabReminderScheduler
import com.example.hisab.HisabShareHelper
import com.example.ui.components.AuraPremiumCard
import com.example.ui.components.AuraSectionHeader
import com.example.ui.components.AuraStatBadge
import com.example.ui.theme.AmberNeon
import com.example.ui.theme.BlueNeon
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CyanBright
import com.example.ui.theme.CyanNeon
import com.example.ui.theme.EmeraldNeon
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.VioletNeon
import com.example.util.RefreshRateStatus
import com.example.util.formatMediaSize
import kotlinx.coroutines.launch

@Composable
fun MasterOrganizedSettingsCards(
    repository: AuraRepository,
    preferences: AuraPreferencesManager,
    uiSettings: AuraUiSettings,
    refreshRateStatus: RefreshRateStatus,
    onHighRefreshRateChanged: (Boolean) -> Unit,
    onRequestNotificationPermission: (onResult: (Boolean) -> Unit) -> Unit,
    onOpenAppSettings: () -> Unit,
    onNavigateToMyHisab: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var storageSummary by remember { mutableStateOf<LocalStorageSummary?>(null) }
    var notifGranted by remember { mutableStateOf(HisabReminderScheduler.hasNotificationPermission(context)) }

    LaunchedEffect(Unit) {
        storageSummary = repository.getLocalStorageSummary()
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 1. PERFORMANCE & PLAYBACK SETTINGS
        AuraSectionHeader(
            title = "Performance & Playback",
            subtitle = "Adaptive up to 90 FPS & default playback speed",
            accentColor = CyanNeon
        )
        AuraPremiumCard(
            accentColor = CyanNeon,
            showBottomAccentStrip = true,
            contentPadding = PaddingValues(16.dp),
            modifier = Modifier.testTag("settings_performance_card")
        ) {
            SettingsToggleRow(
                title = "Adaptive 90 FPS Display Mode",
                subtitle = refreshRateStatus.summaryLabel,
                checked = uiSettings.highRefreshRateEnabled,
                accent = CyanNeon,
                testTag = "settings_90fps_switch",
                onCheckedChange = { enabled ->
                    preferences.setHighRefreshRateEnabled(enabled)
                    onHighRefreshRateChanged(enabled)
                }
            )
            HorizontalDivider(color = BorderSubtle.copy(alpha = 0.6f), modifier = Modifier.padding(vertical = 10.dp))
            SettingsToggleRow(
                title = "Auto-Scan Media on App Launch",
                subtitle = "Automatically refresh songs and videos when Aura Player opens",
                checked = uiSettings.autoScanOnLaunch,
                accent = BlueNeon,
                testTag = "settings_autoscan_switch",
                onCheckedChange = { preferences.setAutoScanOnLaunch(it) }
            )
            HorizontalDivider(color = BorderSubtle.copy(alpha = 0.6f), modifier = Modifier.padding(vertical = 10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Speed, null, tint = VioletNeon, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Default Playback Speed", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(0.75f to "0.75x", 1.0f to "1.0x", 1.25f to "1.25x", 1.5f to "1.5x").forEach { (spd, label) ->
                    val selected = kotlin.math.abs(uiSettings.playbackDefaultSpeed - spd) < 0.05f
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) VioletNeon.copy(alpha = 0.22f) else SurfaceDark,
                        border = BorderStroke(1.dp, if (selected) VioletNeon else BorderSubtle),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { preferences.setPlaybackDefaultSpeed(spd) }
                    ) {
                        Text(
                            text = label,
                            color = if (selected) VioletNeon else TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp)
                        )
                    }
                }
            }
        }

        // 2. NOTEBOOK & MY HISAB SETTINGS + LOCAL BACKUP
        AuraSectionHeader(
            title = "Notebook & My Hisab Settings",
            subtitle = "Auto-draft recovery, reminders & offline backup",
            accentColor = EmeraldNeon
        )
        AuraPremiumCard(
            accentColor = EmeraldNeon,
            showBottomAccentStrip = true,
            contentPadding = PaddingValues(16.dp),
            modifier = Modifier.testTag("settings_notebook_hisab_card")
        ) {
            SettingsToggleRow(
                title = "Automatic Note Draft Recovery",
                subtitle = "Safely recover unsaved notes if the editor closes unexpectedly",
                checked = uiSettings.notebookAutoDraftEnabled,
                accent = CyanNeon,
                testTag = "settings_autodraft_switch",
                onCheckedChange = { preferences.setNotebookAutoDraftEnabled(it) }
            )
            HorizontalDivider(color = BorderSubtle.copy(alpha = 0.6f), modifier = Modifier.padding(vertical = 10.dp))

            Text("My Hisab Default Reminder Language", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("hi" to "Hindi (हिन्दी)", "en" to "English").forEach { (code, label) ->
                    val selected = uiSettings.hisabReminderLang == code
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) EmeraldNeon.copy(alpha = 0.2f) else SurfaceDark,
                        border = BorderStroke(1.dp, if (selected) EmeraldNeon else BorderSubtle),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { preferences.setHisabReminderLang(code) }
                    ) {
                        Text(
                            text = label,
                            color = if (selected) EmeraldNeon else TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(vertical = 9.dp, horizontal = 10.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onNavigateToMyHisab,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldNeon, contentColor = ObsidianBg),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(46.dp)
                ) {
                    Icon(Icons.Default.AccountBalanceWallet, null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Open My Hisab", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = {
                        scope.launch {
                            try {
                                val jsonFile = repository.exportNotebookAndHisabBackupJson()
                                HisabShareHelper.shareFile(
                                    context,
                                    jsonFile,
                                    "application/json",
                                    "Export Aura Player Backup (JSON)"
                                )
                            } catch (_: Exception) {
                                Toast.makeText(context, "Could not export backup", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    border = BorderStroke(1.dp, CyanNeon.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .testTag("settings_export_backup_button")
                ) {
                    Icon(Icons.Default.Backup, null, tint = CyanNeon, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export Backup", color = CyanNeon, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // 3. NOTIFICATION SETTINGS
        AuraSectionHeader(
            title = "Notifications & Reminders",
            subtitle = "Playback controls, Jarvis indicator & My Hisab alerts",
            accentColor = AmberNeon
        )
        AuraPremiumCard(
            accentColor = AmberNeon,
            contentPadding = PaddingValues(16.dp),
            modifier = Modifier.testTag("settings_notifications_card")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Notifications, null, tint = AmberNeon, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("Notification Permission", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (notifGranted) "Granted — Reminders & media controls active" else "Not granted — tap to allow alerts",
                            color = if (notifGranted) EmeraldNeon else AmberNeon,
                            fontSize = 11.sp
                        )
                    }
                }
                if (!notifGranted) {
                    Button(
                        onClick = {
                            onRequestNotificationPermission { granted ->
                                notifGranted = granted
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AmberNeon, contentColor = ObsidianBg),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Allow", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                } else {
                    AuraStatBadge(text = "Active", accentColor = EmeraldNeon)
                }
            }
        }

        // 4. STORAGE INFORMATION & APP INFORMATION
        AuraSectionHeader(
            title = "Storage, Privacy & App Info",
            subtitle = "100% local on-device Room database — zero cloud tracking",
            accentColor = BlueNeon
        )
        AuraPremiumCard(
            accentColor = BlueNeon,
            showBottomAccentStrip = true,
            contentPadding = PaddingValues(16.dp),
            modifier = Modifier.testTag("settings_storage_info_card")
        ) {
            val summary = storageSummary
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Storage, null, tint = CyanBright, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Local Database Storage", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(8.dp))
            if (summary != null) {
                StorageInfoLine("Local DB Size", formatMediaSize(summary.databaseBytes.coerceAtLeast(1024L)))
                StorageInfoLine("Music & Videos Indexed", "${summary.audioCount} songs • ${summary.videoCount} videos")
                StorageInfoLine("Notebook & Vault", "${summary.noteCount} notes • ${summary.vaultCount} vault items")
                StorageInfoLine("My Hisab Ledger", "${summary.customerCount} parties • ${summary.transactionCount} entries")
            } else {
                Text("Calculating local storage...", color = TextTertiary, fontSize = 12.sp)
            }

            HorizontalDivider(color = BorderSubtle.copy(alpha = 0.6f), modifier = Modifier.padding(vertical = 10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Info, null, tint = BlueNeon, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Aura Player — Master Edition", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Offline Media Player • Notebook • My Hisab • Offline Jarvis KWS. All personal notes, vault items, and ledger records remain strictly on your device.",
                        color = TextSecondary,
                        fontSize = 11.sp,
                        lineHeight = 15.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onOpenAppSettings,
                border = BorderStroke(1.dp, BorderSubtle),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Manage Android Permissions & Battery", color = TextPrimary, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(2.dp))
            Text(subtitle, color = TextSecondary, fontSize = 11.sp, lineHeight = 15.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianBg,
                checkedTrackColor = accent,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = SurfaceDark,
                uncheckedBorderColor = BorderSubtle
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun StorageInfoLine(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = TextSecondary, fontSize = 12.sp)
        Text(value, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}
