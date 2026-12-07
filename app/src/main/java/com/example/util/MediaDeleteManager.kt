package com.example.util

import android.app.RecoverableSecurityException
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import com.example.data.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

sealed interface PermanentDeleteOutcome {
    /** File was verified deleted directly from device storage (e.g., API <= 29 when app has direct permission). */
    data class DeletedFromStorage(val exactFileName: String) : PermanentDeleteOutcome

    /** Android 10+ Scoped Storage requires explicit OS user-consent confirmation via IntentSender. */
    data class RequiresUserConsent(
        val intentSender: IntentSender,
        val item: MediaItem,
        val exactFileName: String
    ) : PermanentDeleteOutcome

    /** Deletion failed or permission was denied; file was NOT permanently deleted. */
    data class Failed(val reason: String) : PermanentDeleteOutcome
}

/**
 * Android Scoped Storage compliant permanent device media deletion helper.
 *
 * - Android 11+ (API 30+): Uses MediaStore.createDeleteRequest() system consent prompt.
 * - Android 10 (API 29): Attempts ContentResolver.delete() and handles RecoverableSecurityException
 *   by surfacing the OS userAction IntentSender.
 * - Android 7-9 (API 24-28): Uses ContentResolver.delete() / File.delete() and verifies deletion count.
 *
 * Never silently deletes files and never reports success unless Android actually deleted the media item.
 */
object MediaDeleteManager {
    private const val TAG = "MediaDeleteManager"

    suspend fun resolveExactFileName(context: Context, item: MediaItem): String = withContext(Dispatchers.IO) {
        val rawUri = item.uri.trim()
        if (rawUri.startsWith("content://")) {
            try {
                context.contentResolver.query(
                    Uri.parse(rawUri),
                    arrayOf(MediaStore.MediaColumns.DISPLAY_NAME),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                        if (idx >= 0) {
                            val displayName = cursor.getString(idx)
                            if (!displayName.isNullOrBlank()) return@withContext displayName
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Could not query DISPLAY_NAME for ${item.uri}: ${e.message}")
            }
        } else if (rawUri.isNotBlank()) {
            val fileName = File(rawUri.removePrefix("file://")).name
            if (fileName.isNotBlank()) return@withContext fileName
        }

        val ext = item.format.lowercase(Locale.ROOT).takeIf { it.isNotBlank() }
        if (ext != null && !item.name.lowercase(Locale.ROOT).endsWith(".$ext")) {
            "${item.name}.$ext"
        } else {
            item.name
        }
    }

    suspend fun requestPermanentDeviceDelete(
        context: Context,
        item: MediaItem,
        resolvedFileName: String? = null
    ): PermanentDeleteOutcome = withContext(Dispatchers.IO) {
        val exactFileName = resolvedFileName ?: resolveExactFileName(context, item)
        val rawUri = item.uri.trim()
        if (rawUri.isBlank()) {
            return@withContext PermanentDeleteOutcome.Failed("Media file URI is missing; cannot delete from device.")
        }

        if (rawUri.startsWith("content://")) {
            val uri = Uri.parse(rawUri)
            // Android 11+ (API 30+): Official MediaStore user-consent delete request
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                return@withContext try {
                    val pendingIntent = MediaStore.createDeleteRequest(
                        context.contentResolver,
                        listOf(uri)
                    )
                    PermanentDeleteOutcome.RequiresUserConsent(
                        intentSender = pendingIntent.intentSender,
                        item = item,
                        exactFileName = exactFileName
                    )
                } catch (se: SecurityException) {
                    Log.w(TAG, "createDeleteRequest SecurityException: ${se.message}")
                    PermanentDeleteOutcome.Failed("Storage permission denied. Cannot delete \"$exactFileName\" from device.")
                } catch (iae: IllegalArgumentException) {
                    Log.w(TAG, "createDeleteRequest IllegalArgumentException: ${iae.message}")
                    PermanentDeleteOutcome.Failed("This file is no longer accessible in Android MediaStore.")
                } catch (e: Exception) {
                    Log.e(TAG, "createDeleteRequest error: ${e.message}", e)
                    PermanentDeleteOutcome.Failed("Could not request deletion: ${e.message ?: "unknown error"}")
                }
            }

            // Android 10 (API 29) & older (API 24-28)
            return@withContext try {
                val rowsDeleted = context.contentResolver.delete(uri, null, null)
                if (rowsDeleted > 0) {
                    PermanentDeleteOutcome.DeletedFromStorage(exactFileName)
                } else {
                    PermanentDeleteOutcome.Failed("Android did not delete \"$exactFileName\" from storage.")
                }
            } catch (se: SecurityException) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && se is RecoverableSecurityException) {
                    PermanentDeleteOutcome.RequiresUserConsent(
                        intentSender = se.userAction.actionIntent.intentSender,
                        item = item,
                        exactFileName = exactFileName
                    )
                } else {
                    PermanentDeleteOutcome.Failed("Permission denied — Android blocked deleting \"$exactFileName\".")
                }
            } catch (e: Exception) {
                Log.e(TAG, "ContentResolver delete failed: ${e.message}", e)
                PermanentDeleteOutcome.Failed("Could not delete \"$exactFileName\": ${e.message ?: "unknown error"}")
            }
        }

        // Direct file path fallback (only if app owns or has write access to the file)
        return@withContext try {
            val file = File(rawUri.removePrefix("file://"))
            if (!file.exists()) {
                PermanentDeleteOutcome.Failed("File \"$exactFileName\" was not found on device storage.")
            } else if (file.delete()) {
                PermanentDeleteOutcome.DeletedFromStorage(exactFileName)
            } else {
                PermanentDeleteOutcome.Failed("Android denied direct file deletion for \"$exactFileName\".")
            }
        } catch (e: Exception) {
            PermanentDeleteOutcome.Failed("Could not delete \"$exactFileName\": ${e.message ?: "unknown error"}")
        }
    }
}
