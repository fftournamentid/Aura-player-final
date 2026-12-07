package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

@Composable
fun SidebarDrawer(
    player: AuraAudioPlayer,
    onNavigate: (String) -> Unit,
    onOpenRecordCamera: () -> Unit,
    onClose: () -> Unit
) {
    var isDriveMode by remember { mutableStateOf(false) }
    val boostOptions = listOf(100, 150, 200)
    var boostIndex by remember { mutableIntStateOf(0) }

    Box(
        modifier = Modifier
            .fillMaxWidth(0.82f)
            .fillMaxHeight()
            .background(SurfaceDark)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(18.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                // Header: Logo, Title, Close Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Brush.linearGradient(listOf(CyanNeon, Color(0xFF2563EB)))),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("AP", color = ObsidianBg, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("Aura Player", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Text("Quick Tools & Vault", color = CyanNeon, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                        }
                    }

                    IconButton(onClick = onClose) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.Gray)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Device Status Card
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SurfaceElevated)
                        .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.PhoneAndroid, null, tint = CyanNeon, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("My Android Phone", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text("Local Hardware Ready", color = EmeraldNeon, fontSize = 10.sp)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Main Navigation Links
                Text(
                    text = "MAIN SECTIONS",
                    color = Color.Gray,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                )

                // Music Player
                DrawerRowItem(
                    icon = Icons.Default.MusicNote,
                    iconColor = CyanNeon,
                    title = "Music Player",
                    onClick = {
                        onNavigate("music")
                        onClose()
                    }
                )

                // Video Player
                DrawerRowItem(
                    icon = Icons.Default.Videocam,
                    iconColor = CyanNeon,
                    title = "Video Player (Folders)",
                    onClick = {
                        onNavigate("video")
                        onClose()
                    }
                )

                // Private Vault
                DrawerRowItem(
                    icon = Icons.Default.FolderSpecial,
                    iconColor = AmberNeon,
                    title = "Private Vault (Lock Video & Notes)",
                    onClick = {
                        onNavigate("vault")
                        onClose()
                    }
                )

                // More & Transfer
                DrawerRowItem(
                    icon = Icons.Default.MoreHoriz,
                    iconColor = EmeraldNeon,
                    title = "Fast Transfer & Tools",
                    onClick = {
                        onNavigate("more")
                        onClose()
                    }
                )

                // Camera Studio
                DrawerRowItem(
                    icon = Icons.Default.CameraAlt,
                    iconColor = RoseNeon,
                    title = "Camera Studio (Shoot Video)",
                    onClick = {
                        onClose()
                        onOpenRecordCamera()
                    }
                )

                Spacer(modifier = Modifier.height(14.dp))
                Divider(color = BorderSubtle)
                Spacer(modifier = Modifier.height(12.dp))

                // Quick Tools
                Text(
                    text = "QUICK TOOLS",
                    color = Color.Gray,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                )

                // Equalizer Trigger
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            player.setFullPlayerOpen(true)
                            onClose()
                        }
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Equalizer, null, tint = VioletNeon, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Equalizer & Presets", color = Color.White, fontSize = 13.sp)
                    }
                    Text("20+ EQ", color = Color.Gray, fontSize = 10.sp)
                }

                // Volume Booster
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            boostIndex = (boostIndex + 1) % boostOptions.size
                            player.setVolumeBoost(boostOptions[boostIndex])
                        }
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.VolumeUp, null, tint = AmberNeon, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Volume Booster", color = Color.White, fontSize = 13.sp)
                    }
                    Text("${boostOptions[boostIndex]}%", color = AmberNeon, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                }

                // Drive Mode
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { isDriveMode = !isDriveMode }
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.DirectionsCar, null, tint = EmeraldNeon, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Drive Mode", color = Color.White, fontSize = 13.sp)
                    }
                    Text(if (isDriveMode) "ON" else "OFF", color = if (isDriveMode) EmeraldNeon else Color.Gray, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Bottom Footer
            Column {
                Text(
                    text = "Aura Player v2.4",
                    color = Color.Gray,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "All-In-One Media & Camera Engine",
                    color = Color.DarkGray,
                    fontSize = 10.sp
                )
            }
        }
    }
}

@Composable
private fun DrawerRowItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconColor: Color,
    title: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Text(text = title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}
