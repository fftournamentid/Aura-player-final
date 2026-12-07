package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Memory-safe, downsampled LRU cache for embedded audio album artwork.
 * Shared across MiniPlayer, FloatingMusicBubble, and MediaPlaybackService notification.
 */
object AudioArtworkLoader {
    private val cache = object : LruCache<String, Bitmap>(24) {}
    private val missingUris = LinkedHashSet<String>()

    suspend fun loadAlbumArt(context: Context, uriString: String, targetSizePx: Int = 256): Bitmap? {
        if (uriString.isBlank()) return null
        synchronized(cache) {
            cache.get(uriString)?.let { return it }
            if (uriString in missingUris) return null
        }

        val decoded = withContext(Dispatchers.IO) {
            var retriever: MediaMetadataRetriever? = null
            try {
                retriever = MediaMetadataRetriever()
                val uri = Uri.parse(uriString)
                if (uri.scheme == "content" || uri.scheme == "file") {
                    retriever.setDataSource(context, uri)
                } else {
                    retriever.setDataSource(uriString)
                }
                val bytes = retriever.embeddedPicture ?: return@withContext null
                decodeSampledBitmap(bytes, targetSizePx, targetSizePx)
            } catch (_: Exception) {
                null
            } finally {
                try {
                    retriever?.release()
                } catch (_: Exception) {}
            }
        }

        synchronized(cache) {
            if (decoded != null) {
                cache.put(uriString, decoded)
            } else {
                if (missingUris.size > 128) missingUris.clear()
                missingUris.add(uriString)
            }
        }
        return decoded
    }

    private fun decodeSampledBitmap(data: ByteArray, reqWidth: Int, reqHeight: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var inSampleSize = 1
        while ((bounds.outHeight / inSampleSize) > reqHeight * 2 ||
            (bounds.outWidth / inSampleSize) > reqWidth * 2
        ) {
            inSampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply {
            this.inSampleSize = inSampleSize
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        return BitmapFactory.decodeByteArray(data, 0, data.size, opts)
    }
}
