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

@Entity(tableName = "notes")
data class NoteItem(
    @PrimaryKey val id: String,
    val title: String,
    val content: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isPinned: Boolean = false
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

enum class AppTheme(
    val displayName: String,
    val subtitle: String,
    val badgeTag: String
) {
    AURORA_GLOW("Aurora Glow", "Northern teal & emerald ribbons", "Aurora"),
    CYBERPUNK_NEON("Cyberpunk Neon", "Electric cyan & magenta grid", "Cyber"),
    AMOLED_BLACK("AMOLED Black", "Pure pitch black & ice accent", "AMOLED"),
    OCEAN_BLUE("Ocean Blue", "Abyssal sapphire & aqua tide", "Ocean"),
    PURPLE_GALAXY("Purple Galaxy", "Cosmic violet & stardust mist", "Galaxy"),
    SUNSET_GRADIENT("Sunset Gradient", "Amber horizon & coral dusk", "Sunset"),
    EMERALD_GLASS("Emerald Glass", "Frosted jade & mint refraction", "Glass"),
    CRIMSON_NEON("Crimson Neon", "Ruby laser & obsidian edge", "Crimson"),
    ARCTIC_FROST("Arctic Frost", "Glacier ice & crisp silver", "Frost"),
    MIDNIGHT_LUXURY("Midnight Luxury", "Champagne gold & velvet navy", "Luxury"),
    ELECTRIC_VIOLET("Electric Violet", "High-voltage indigo & ultraviolet", "Violet"),
    MATRIX_GREEN("Matrix Green", "Phosphor green digital rain", "Matrix"),
    ROSE_GOLD("Rose Gold", "Blush metallic & warm plum", "Rose"),
    HOLOGRAPHIC("Holographic", "Iridescent prism shimmer", "Holo"),
    DEEP_SPACE("Deep Space", "Infinite cosmos & pulsar rings", "Space");

    companion object {
        fun fromStoredName(stored: String?): AppTheme {
            if (stored.isNullOrBlank()) return CYBERPUNK_NEON
            entries.firstOrNull { it.name == stored }?.let { return it }
            // Graceful migration for legacy theme names from earlier versions
            return when (stored) {
                "NEON_ANIME" -> CYBERPUNK_NEON
                "CYBER_NINJA" -> CRIMSON_NEON
                "SAKURA_DREAM" -> ROSE_GOLD
                "DARK_SHADOW" -> PURPLE_GALAXY
                "GALAXY_ANIME" -> DEEP_SPACE
                "ELECTRIC_AURA" -> OCEAN_BLUE
                "CUSTOM" -> AMOLED_BLACK
                else -> CYBERPUNK_NEON
            }
        }
    }
}

enum class PlayerTemplate(val displayName: String, val desc: String) {
    CYBER_NEON("Cyberpunk Neon Wave", "Glowing cyan-violet frequency visualizer & HUD"),
    VINYL_RETRO("Vinyl Turntable Classic", "33 RPM spinning phonograph disc & tonearm"),
    GLASS_AURORA("Glassmorphism Aurora", "Frosted glass card with dynamic pastel light bloom"),
    STUDIO_CASSETTE("Studio Cassette Deck", "Dual rotating spools & analog LED VU meter"),
    PULSAR_RADIAL("Radial Pulsar Visualizer", "360-degree circular audio wave pulse ring"),
    ALBUM_STAGE("Cinematic Album Stage", "High-res full-bleed album showcase with peeking disc")
}
