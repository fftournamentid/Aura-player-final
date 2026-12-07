package com.example.data.repository

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import com.example.data.local.AuraDatabase
import com.example.data.model.MediaItem
import com.example.data.model.VaultItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

class AuraRepository(private val context: Context) {
    private val database = AuraDatabase.getDatabase(context)
    private val mediaDao = database.mediaDao()
    private val vaultDao = database.vaultDao()

    val allMedia: Flow<List<MediaItem>> = mediaDao.getAllMedia()
    val audioTracks: Flow<List<MediaItem>> = mediaDao.getMediaByType("audio")
    val videos: Flow<List<MediaItem>> = mediaDao.getMediaByType("video")
    val allVaultItems: Flow<List<VaultItem>> = vaultDao.getAllVaultItems()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    init {
        CoroutineScope(Dispatchers.IO).launch {
            seedInitialDataIfNeeded()
            scanDeviceMedia()
        }
    }

    private suspend fun seedInitialDataIfNeeded() {
        val existingMedia = allMedia.first()
        if (existingMedia.isEmpty()) {
            val now = System.currentTimeMillis()
            val initialTracks = listOf(
                MediaItem(
                    id = "sample-track-1",
                    name = "BAILA LENTO",
                    type = "audio",
                    size = 5_240_000L,
                    duration = 195L,
                    uri = "asset:///samples/baila_lento.mp3",
                    folder = "YMusic",
                    format = "MP3",
                    artist = "The Vibe Guide",
                    album = "YMusic Hits",
                    bitrate = "320kbps",
                    addedAt = now - 1000 * 3600 * 4,
                    isFavorite = true
                ),
                MediaItem(
                    id = "sample-track-2",
                    name = "Tu Chaand Sa (Aura Reprise)",
                    type = "audio",
                    size = 4_800_000L,
                    duration = 210L,
                    uri = "asset:///samples/tu_chaand_sa.mp3",
                    folder = "Download",
                    format = "M4A",
                    artist = "The Ram-Krishna",
                    album = "HAWA BA",
                    bitrate = "320kbps",
                    addedAt = now - 1000 * 3600 * 3,
                    isFavorite = true
                ),
                MediaItem(
                    id = "sample-track-3",
                    name = "Bhaiya Ji Ismile #shorts",
                    type = "audio",
                    size = 2_150_000L,
                    duration = 58L,
                    uri = "asset:///samples/bhaiya_ji.mp3",
                    folder = "YMusic",
                    format = "MP3",
                    artist = "Angry Prash Shots",
                    album = "Shorts Audio",
                    bitrate = "256kbps",
                    addedAt = now - 1000 * 3600 * 2,
                    isFavorite = false
                ),
                MediaItem(
                    id = "sample-track-4",
                    name = "Midnight Lo-Fi Cyber Beats",
                    type = "audio",
                    size = 3_900_000L,
                    duration = 145L,
                    uri = "asset:///samples/lofi_beats.mp3",
                    folder = "Download",
                    format = "MP3",
                    artist = "Aura Studio",
                    album = "Night Drive",
                    bitrate = "320kbps",
                    addedAt = now - 1000 * 3600,
                    isFavorite = true
                ),
                MediaItem(
                    id = "sample-video-1",
                    name = "Demo 4K Motion Reel (Sample)",
                    type = "video",
                    size = 18_400_000L,
                    duration = 45L,
                    uri = "asset:///samples/demo_reel.mp4",
                    folder = "Movies",
                    format = "MP4",
                    artist = "Aura Cinema",
                    album = "Motion 4K",
                    bitrate = "1080p 60FPS",
                    addedAt = now - 1000 * 3600 * 5,
                    isFavorite = false
                )
            )
            mediaDao.insertAll(initialTracks)

            val welcomeText = VaultItem(
                id = "vault-welcome-1",
                itemNumber = 1,
                title = "Welcome to Aura Vault",
                type = "text",
                content = "This private vault keeps your locked videos, secret notes, and photos secure with SHA-256 encrypted PIN protection. You can set password/PIN on individual items or lock videos directly from the Video Player.",
                createdAt = now,
                isPinned = true,
                isLocked = false,
                notes = "Getting Started"
            )
            vaultDao.insert(welcomeText)
        }
    }

    /**
     * Genuine Android MediaStore scanner:
     * Scans real songs and videos on the device, including recorded camera files.
     */
    suspend fun scanDeviceMedia(): Int = withContext(Dispatchers.IO) {
        _isScanning.value = true
        val discoveredMedia = mutableListOf<MediaItem>()

        try {
            // 1. Scan Real Audio Tracks from MediaStore
            val audioUri: Uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            val audioProjection = arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.SIZE,
                MediaStore.Audio.Media.DATA,
                MediaStore.Audio.Media.DATE_ADDED
            )

            context.contentResolver.query(
                audioUri,
                audioProjection,
                "${MediaStore.Audio.Media.IS_MUSIC} != 0",
                null,
                "${MediaStore.Audio.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                val dateAddedCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val title = cursor.getString(titleCol) ?: "Unknown Track"
                    val artist = cursor.getString(artistCol) ?: "Unknown Artist"
                    val album = cursor.getString(albumCol) ?: "Unknown Album"
                    val durationMs = cursor.getLong(durCol)
                    val sizeBytes = cursor.getLong(sizeCol)
                    val filePath = if (dataCol != -1) cursor.getString(dataCol) else null
                    val dateAdded = if (dateAddedCol != -1) cursor.getLong(dateAddedCol) else System.currentTimeMillis() / 1000

                    val contentUri = ContentUris.withAppendedId(audioUri, id).toString()
                    val folderName = filePath?.let {
                        val parent = File(it).parentFile?.name
                        if (!parent.isNullOrEmpty()) parent else "Music"
                    } ?: "Music"

                    val extension = filePath?.substringAfterLast('.', "mp3")?.uppercase() ?: "MP3"

                    discoveredMedia.add(
                        MediaItem(
                            id = "device-audio-$id",
                            name = title,
                            type = "audio",
                            size = sizeBytes,
                            duration = (durationMs / 1000L).coerceAtLeast(1L),
                            uri = contentUri,
                            folder = folderName,
                            format = extension,
                            artist = if (artist.contains("unknown", ignoreCase = true)) "Local Artist" else artist,
                            album = if (album.contains("unknown", ignoreCase = true)) "Local Album" else album,
                            bitrate = "320kbps",
                            addedAt = dateAdded * 1000L,
                            isFavorite = false
                        )
                    )
                }
            }

            // 2. Scan Real Videos from MediaStore
            val videoUri: Uri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            val videoProjection = arrayOf(
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.TITLE,
                MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.DURATION,
                MediaStore.Video.Media.SIZE,
                MediaStore.Video.Media.DATA,
                MediaStore.Video.Media.DATE_ADDED
            )

            context.contentResolver.query(
                videoUri,
                videoProjection,
                null,
                null,
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val dataCol = cursor.getColumnIndex(MediaStore.Video.Media.DATA)
                val dateAddedCol = cursor.getColumnIndex(MediaStore.Video.Media.DATE_ADDED)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val title = cursor.getString(nameCol) ?: cursor.getString(titleCol) ?: "Video_$id"
                    val durationMs = cursor.getLong(durCol)
                    val sizeBytes = cursor.getLong(sizeCol)
                    val filePath = if (dataCol != -1) cursor.getString(dataCol) else null
                    val dateAdded = if (dateAddedCol != -1) cursor.getLong(dateAddedCol) else System.currentTimeMillis() / 1000

                    val contentUri = ContentUris.withAppendedId(videoUri, id).toString()
                    val folderName = filePath?.let {
                        val parent = File(it).parentFile?.name
                        if (!parent.isNullOrEmpty()) parent else "Movies"
                    } ?: "Movies"

                    val extension = title.substringAfterLast('.', "mp4").uppercase()

                    discoveredMedia.add(
                        MediaItem(
                            id = "device-video-$id",
                            name = title,
                            type = "video",
                            size = sizeBytes,
                            duration = (durationMs / 1000L).coerceAtLeast(1L),
                            uri = contentUri,
                            folder = folderName,
                            format = extension,
                            artist = "Local Video",
                            album = folderName,
                            bitrate = "1080p HD",
                            addedAt = dateAdded * 1000L,
                            isFavorite = false
                        )
                    )
                }
            }

            // 3. Scan Recorded Camera Videos in app external storage directory
            val moviesDir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir
            moviesDir.listFiles()?.forEach { file ->
                if (file.isFile && file.name.endsWith(".mp4", ignoreCase = true)) {
                    val id = "recorded-${file.name.hashCode()}"
                    discoveredMedia.add(
                        MediaItem(
                            id = id,
                            name = file.name,
                            type = "video",
                            size = file.length(),
                            duration = 30L,
                            uri = file.absolutePath,
                            folder = "Camera Recordings",
                            format = "MP4",
                            artist = "Camera Studio",
                            album = "Recordings",
                            bitrate = "1080p HD",
                            addedAt = file.lastModified(),
                            isFavorite = false
                        )
                    )
                }
            }

            if (discoveredMedia.isNotEmpty()) {
                mediaDao.insertAll(discoveredMedia)
            }
        } catch (e: Exception) {
            Log.e("AuraRepository", "Media scan error: ${e.message}", e)
        } finally {
            _isScanning.value = false
        }
        discoveredMedia.size
    }

    suspend fun insertMedia(item: MediaItem) {
        mediaDao.insert(item)
    }

    suspend fun deleteMedia(id: String) {
        mediaDao.deleteById(id)
    }

    suspend fun updateMedia(item: MediaItem) {
        mediaDao.update(item)
    }

    suspend fun saveRecordedVideo(
        file: File,
        durationSeconds: Long,
        facingLabel: String
    ): MediaItem {
        val all = allMedia.first()
        val recCount = all.count { it.folder == "Camera Recordings" || it.id.startsWith("recorded-") }
        val itemNum = "#REC-${101 + recCount}"
        val title = "Recording_${itemNum}_${facingLabel.replace(" ", "")}"
        val now = System.currentTimeMillis()

        val mediaItem = MediaItem(
            id = "recorded-$now",
            name = "$title.mp4",
            type = "video",
            size = if (file.exists()) file.length() else 1_500_000L,
            duration = durationSeconds.coerceAtLeast(1L),
            uri = file.absolutePath,
            folder = "Camera Recordings",
            format = "MP4",
            artist = "Camera Studio ($facingLabel)",
            album = "Recordings",
            bitrate = "1080p HD",
            addedAt = now
        )
        mediaDao.insert(mediaItem)
        return mediaItem
    }

    // SHA-256 PIN Security Implementation
    fun hashPin(pin: String): String {
        if (pin.isEmpty()) return ""
        val md = MessageDigest.getInstance("SHA-256")
        val digest = md.digest(pin.toByteArray(Charsets.UTF_8))
        return digest.fold("") { str, it -> str + "%02x".format(it) }
    }

    fun verifyPin(inputPin: String, storedHash: String?): Boolean {
        if (storedHash.isNullOrEmpty()) return true
        val inputHash = hashPin(inputPin)
        return inputHash == storedHash || inputPin == storedHash // Supports smooth migration from legacy plaintext
    }

    suspend fun lockVideoToVault(video: MediaItem, pin: String): VaultItem {
        val existingVault = allVaultItems.first()
        val nextNumber = existingVault.size + 1
        val hashedPin = if (pin.isNotEmpty()) hashPin(pin) else null

        val vaultItem = VaultItem(
            id = "vault-locked-${System.currentTimeMillis()}",
            itemNumber = nextNumber,
            title = video.name.substringBeforeLast('.'),
            type = "video",
            uri = video.uri,
            size = video.size,
            createdAt = System.currentTimeMillis(),
            isPinned = false,
            isLocked = !hashedPin.isNullOrEmpty(),
            lockPin = hashedPin,
            notes = "Locked from Video Player (${video.folder})",
            originalFolder = video.folder,
            originalMediaId = video.id
        )
        vaultDao.insert(vaultItem)
        mediaDao.deleteById(video.id)
        return vaultItem
    }

    suspend fun unlockAndRestoreVideo(vaultItem: VaultItem): MediaItem {
        val now = System.currentTimeMillis()
        val restoredMedia = MediaItem(
            id = vaultItem.originalMediaId ?: "restored-$now",
            name = "${vaultItem.title}.mp4",
            type = "video",
            size = vaultItem.size,
            duration = 30L,
            uri = vaultItem.uri ?: "",
            folder = vaultItem.originalFolder.ifEmpty { "Movies" },
            format = "MP4",
            artist = "Restored from Vault",
            album = "Local Videos",
            addedAt = now
        )
        mediaDao.insert(restoredMedia)
        vaultDao.deleteById(vaultItem.id)
        return restoredMedia
    }

    suspend fun insertVaultItem(item: VaultItem) {
        val secureItem = if (!item.lockPin.isNullOrEmpty() && item.lockPin.length < 64) {
            item.copy(lockPin = hashPin(item.lockPin))
        } else {
            item
        }
        vaultDao.insert(secureItem)
    }

    suspend fun deleteVaultItem(id: String) {
        vaultDao.deleteById(id)
    }

    suspend fun updateVaultItem(item: VaultItem) {
        val secureItem = if (!item.lockPin.isNullOrEmpty() && item.lockPin.length < 64) {
            item.copy(lockPin = hashPin(item.lockPin))
        } else {
            item
        }
        vaultDao.update(secureItem)
    }
}
