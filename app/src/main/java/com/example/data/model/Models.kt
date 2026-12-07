package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "media_items")
data class MediaItem(
    @PrimaryKey val id: String,
    val name: String,
    val type: String, // "audio" or "video"
    val size: Long,
    val duration: Long = 0L, // in seconds
    val uri: String,
    val folder: String = "Download",
    val format: String = "MP4",
    val artist: String? = null,
    val album: String? = null,
    val bitrate: String? = null,
    val addedAt: Long = System.currentTimeMillis(),
    val isFavorite: Boolean = false,
    val lastPlayedPosition: Long = 0L // in seconds
)

@Entity(tableName = "vault_items")
data class VaultItem(
    @PrimaryKey val id: String,
    val itemNumber: Int,
    val title: String,
    val type: String, // "video", "photo", or "text"
    val uri: String? = null,
    val content: String = "",
    val size: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val isPinned: Boolean = false,
    val isLocked: Boolean = false,
    val lockPin: String? = null,
    val notes: String = "",
    val originalFolder: String = "Movies",
    val originalMediaId: String? = null
)

data class EqualizerPreset(
    val id: String,
    val name: String,
    val gains: List<Int> // 5 bands: 60Hz, 230Hz, 910Hz, 3.6kHz, 14kHz in dB
)

val DEFAULT_EQUALIZER_PRESETS = listOf(
    EqualizerPreset("flat", "Flat / Normal", listOf(0, 0, 0, 0, 0)),
    EqualizerPreset("bass", "Bass Boost", listOf(7, 5, 1, 0, -1)),
    EqualizerPreset("vocal", "Vocal Clarity", listOf(-2, 1, 6, 4, 1)),
    EqualizerPreset("pop", "Pop Hits", listOf(3, 2, 0, 2, 5)),
    EqualizerPreset("rock", "Rock Power", listOf(6, 4, -1, 3, 6)),
    EqualizerPreset("electronic", "Electronic Dance", listOf(7, 4, 0, 4, 6))
)

enum class AppTheme(val displayName: String, val subtitle: String) {
    NEON_ANIME("Neon Anime", "Cyan & purple glow"),
    CYBER_NINJA("Cyber Ninja", "Black & red energy"),
    SAKURA_DREAM("Sakura Dream", "Pink & violet blossoms"),
    DARK_SHADOW("Dark Shadow", "Deep violet planetary orbs"),
    GALAXY_ANIME("Galaxy Anime", "Cosmic nebulae & starfield"),
    ELECTRIC_AURA("Electric Aura", "Electric blue sinusoidal ribbons"),
    CUSTOM("Custom Photo", "Gallery wallpaper")
}

enum class PlayerTemplate(val displayName: String, val desc: String) {
    CYBER_NEON("Cyberpunk Neon Wave", "Glowing cyan-violet frequency visualizer & HUD"),
    VINYL_RETRO("Vinyl Turntable Classic", "33 RPM spinning phonograph disc & tonearm"),
    GLASS_AURORA("Glassmorphism Aurora", "Frosted glass card with dynamic pastel light bloom"),
    STUDIO_CASSETTE("Studio Cassette Deck", "Dual rotating spools & analog LED VU meter"),
    PULSAR_RADIAL("Radial Pulsar Visualizer", "360-degree circular audio wave pulse ring"),
    ALBUM_STAGE("Cinematic Album Stage", "High-res full-bleed album showcase with peeking disc")
}

enum class CameraAspect(val label: String, val ratioWidth: Int, val ratioHeight: Int) {
    ASPECT_9_16("9:16", 9, 16),
    ASPECT_16_9("16:9", 16, 9),
    ASPECT_4_3("4:3", 4, 3),
    ASPECT_1_1("1:1", 1, 1)
}

enum class CameraFacingMode(val label: String) {
    BACK("Rear (Main)"),
    FRONT("Front (Selfie)")
}
