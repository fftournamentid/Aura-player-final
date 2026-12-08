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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppTheme
import com.example.data.preferences.AuraPreferencesManager
import com.example.data.preferences.AuraUiSettings
import com.example.data.repository.AuraRepository
import com.example.ui.components.AuraAccentStrip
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
import com.example.ui.theme.RoseNeon
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletNeon
import com.example.util.MediaPermissionState
import com.example.util.RefreshRateStatus
import com.example.voice.VoiceControlManager
import kotlinx.coroutines.launch

@Composable
fun MoreScreen(
    repository: AuraRepository,
    voiceControlManager: VoiceControlManager,
    preferences: AuraPreferencesManager,
    uiSettings: AuraUiSettings,
    refreshRateStatus: RefreshRateStatus,
    permissionState: MediaPermissionState,
    hasMicPermission: Boolean,
    onHighRefreshRateChanged: (Boolean) -> Unit,
    onPreviewThemeChanged: (AppTheme?) -> Unit,
    onSelectTheme: (AppTheme) -> Unit,
    onRestoreHiddenBubble: () -> Unit,
    onRequestMediaPermissions: () -> Unit,
    onRequestMicPermission: (afterGrantAction: () -> Unit) -> Unit,
    onRequestNotificationPermission: (onResult: (Boolean) -> Unit) -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenSidebar: () -> Unit,
    onNavigateToNotebook: () -> Unit,
    onNavigateToMyHisab: () -> Unit,
    onNavigateToVideo: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val scanStatus by repository.scanStatus.collectAsState()
    var showThemeModal by remember { mutableStateOf(false) }
    var showTransferModal by remember { mutableStateOf(false) }
    var transferRole by remember { mutableStateOf<String?>(null) } // "send" or "receive"
    var pinInput by remember { mutableStateOf("") }
    var generatedPin by remember { mutableStateOf("742891") }
    var lastScanBanner by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp)
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onOpenSidebar,
                    modifier = Modifier.testTag("more_menu_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Menu,
                        contentDescription = "Open Sidebar",
                        tint = TextPrimary
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Column {
                    Text(
                        text = "More & Settings",
                        color = TextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Tools, Library Scan & Appearance",
                        color = CyanBright,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 110.dp)
        ) {
            // ==================================================================
            // CARD 0: HEY JARVIS OFFLINE VOICE CONTROL
            // ==================================================================
            item {
                VoiceControlSettingsSection(
                    voiceControlManager = voiceControlManager,
                    hasMicPermission = hasMicPermission,
                    onRequestMicPermission = onRequestMicPermission,
                    onOpenAppSettings = onOpenAppSettings
                )
            }

            // ==================================================================
            // CARD 1: P2P FAST VIDEO & FILE TRANSFER
            // ==================================================================
            item {
                AuraSectionHeader(
                    title = "Fast Video & File Transfer",
                    subtitle = "Offline peer-to-peer sharing",
                    accentColor = EmeraldNeon
                )
                Spacer(modifier = Modifier.height(6.dp))
                AuraPremiumCard(
                    accentColor = EmeraldNeon,
                    showBottomAccentStrip = true,
                    contentPadding = PaddingValues(16.dp),
                    onClick = {
                        generatedPin = "${(100000..999999).random()}"
                        showTransferModal = true
                    },
                    modifier = Modifier.testTag("more_p2p_card")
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
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(EmeraldNeon.copy(alpha = 0.2f))
                                    .border(1.dp, EmeraldNeon.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.FlashOn, null, tint = EmeraldNeon, modifier = Modifier.size(24.dp))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "P2P Video & File Transfer",
                                    color = TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Zero Data • Wi-Fi Direct • PIN Pairing",
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = EmeraldNeon, modifier = Modifier.size(20.dp))
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FeaturePill(Icons.Default.QrCodeScanner, "QR Pair", CyanNeon)
                        FeaturePill(Icons.Default.Wifi, "Wi-Fi Direct", EmeraldNeon)
                        FeaturePill(Icons.Default.Bluetooth, "Nearby", AmberNeon)
                    }
                }
            }

            // ==================================================================
            // CARD 2: NOTEBOOK SHORTCUT
            // ==================================================================
            item {
                AuraSectionHeader(
                    title = "Notebook",
                    subtitle = "Full-screen note writing & search",
                    accentColor = CyanNeon
                )
                Spacer(modifier = Modifier.height(6.dp))
                AuraPremiumCard(
                    accentColor = CyanNeon,
                    showBottomAccentStrip = true,
                    contentPadding = PaddingValues(16.dp),
                    onClick = onNavigateToNotebook,
                    modifier = Modifier.testTag("more_notebook_card")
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
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(CyanNeon.copy(alpha = 0.18f))
                                    .border(1.dp, CyanNeon.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Notes, null, tint = CyanNeon, modifier = Modifier.size(24.dp))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Open Notebook",
                                    color = TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Create, search, and edit full-screen notes locally",
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        AuraStatBadge(text = "Open", accentColor = CyanNeon)
                    }
                }
            }

            // ==================================================================
            // CARD 3: SETTINGS — MEDIA PERMISSIONS & LIBRARY SCAN
            // ==================================================================
            item {
                AuraSectionHeader(
                    title = "Settings & Library",
                    subtitle = "MediaStore permissions and scanning",
                    accentColor = BlueNeon
                )
                Spacer(modifier = Modifier.height(6.dp))
                AuraPremiumCard(
                    accentColor = BlueNeon,
                    showBottomAccentStrip = true,
                    contentPadding = PaddingValues(16.dp),
                    modifier = Modifier.testTag("more_settings_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(BlueNeon.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Security, null, tint = BlueNeon, modifier = Modifier.size(22.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Media Access Permissions",
                                color = TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Music: ${if (permissionState.hasAudioPermission) "Granted" else "Not Granted"}  •  Video: ${
                                    when {
                                        permissionState.hasFullVideoPermission -> "Full"
                                        permissionState.hasPartialVideoPermission -> "Partial"
                                        else -> "Not Granted"
                                    }
                                }",
                                color = if (permissionState.hasAllFullMediaAccess) EmeraldNeon else AmberNeon,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (!permissionState.hasAnyMediaAccess) {
                                    onRequestMediaPermissions()
                                } else {
                                    scope.launch {
                                        repository.scanDeviceMedia()
                                        val s = repository.scanStatus.value
                                        lastScanBanner = "Scanned ${s.lastScannedAudioCount} songs & ${s.lastScannedVideoCount} videos"
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CyanNeon,
                                contentColor = ObsidianBg
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("settings_rescan_button")
                        ) {
                            if (scanStatus.isScanning) {
                                CircularProgressIndicator(
                                    color = ObsidianBg,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (permissionState.hasAnyMediaAccess) "Rescan Media" else "Grant Access",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }

                        OutlinedButton(
                            onClick = onOpenAppSettings,
                            border = BorderStroke(1.dp, BorderSubtle),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(46.dp)
                                .testTag("settings_open_android_settings")
                        ) {
                            Icon(Icons.Default.Settings, null, tint = TextPrimary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("App Settings", color = TextPrimary, fontSize = 12.sp)
                        }
                    }

                    lastScanBanner?.let { msg ->
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(text = msg, color = CyanBright, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            // ==================================================================
            // CARD 4: APPEARANCE, 15 THEMES, ANIMATED CURSOR & FLOATING BUBBLE
            // ==================================================================
            item {
                AppearanceAndControlsSettingsSection(
                    uiSettings = uiSettings,
                    preferences = preferences,
                    onOpenThemeChanger = { showThemeModal = true },
                    onRestoreHiddenBubble = onRestoreHiddenBubble
                )
            }

            // ==================================================================
            // CARD 5: QUICK TOOLS IN SIDEBAR
            // ==================================================================
            item {
                AuraPremiumCard(
                    accentColor = AmberNeon,
                    contentPadding = PaddingValues(16.dp),
                    onClick = onOpenSidebar,
                    modifier = Modifier.testTag("more_quick_tools_card")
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
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(AmberNeon.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Equalizer, null, tint = AmberNeon, modifier = Modifier.size(22.dp))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Audio Tools & Quick Drawer",
                                    color = TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Equalizer presets, Volume Booster (200%), Sleep Timer & Drive Mode",
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = AmberNeon, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // ==================================================================
            // CARD 6+: ORGANIZED PERFORMANCE, NOTEBOOK/HISAB, NOTIFICATIONS, STORAGE & APP INFO
            // ==================================================================
            item {
                MasterOrganizedSettingsCards(
                    repository = repository,
                    preferences = preferences,
                    uiSettings = uiSettings,
                    refreshRateStatus = refreshRateStatus,
                    onHighRefreshRateChanged = onHighRefreshRateChanged,
                    onRequestNotificationPermission = onRequestNotificationPermission,
                    onOpenAppSettings = onOpenAppSettings,
                    onNavigateToMyHisab = onNavigateToMyHisab
                )
            }
        }
    }

    // 15-Theme Live Preview Theme Changer Dialog
    if (showThemeModal) {
        ThemeChangerDialog(
            currentTheme = uiSettings.selectedTheme,
            reducedMotion = uiSettings.reducedMotion,
            onPreviewThemeChanged = onPreviewThemeChanged,
            onApplyTheme = onSelectTheme,
            onDismiss = { showThemeModal = false }
        )
    }

    // P2P Transfer Modal
    if (showTransferModal) {
        AlertDialog(
            onDismissRequest = {
                showTransferModal = false
                transferRole = null
            },
            containerColor = SurfaceElevated,
            title = { Text("P2P Video & File Transfer", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (transferRole == null) {
                        Text(
                            text = "Transfer videos and songs between phones at high speed without using mobile data.",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { transferRole = "send" },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldNeon, contentColor = ObsidianBg),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(46.dp)
                            ) {
                                Text("Send Files", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { transferRole = "receive" },
                                colors = ButtonDefaults.buttonColors(containerColor = CyanNeon, contentColor = ObsidianBg),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(46.dp)
                            ) {
                                Text("Receive", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else if (transferRole == "send") {
                        Text(
                            text = "Receiver connection PIN:",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = generatedPin,
                            color = EmeraldNeon,
                            fontSize = 32.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Tell your friend to tap \"Receive\" and enter this 6-digit PIN code.",
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                    } else {
                        Text(
                            text = "Enter 6-digit PIN from sender's phone:",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = { if (it.length <= 6) pinInput = it },
                            placeholder = { Text("e.g. 742891") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showTransferModal = false
                        transferRole = null
                    }
                ) {
                    Text("Done", color = CyanNeon, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun FeaturePill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accent: Color
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.3f))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(12.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(label, color = TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Medium)
        }
    }
}
