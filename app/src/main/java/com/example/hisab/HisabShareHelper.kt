package com.example.hisab

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.net.URLEncoder

/**
 * Policy-compliant sharing helpers for My Hisab and Notebook:
 * - Official WhatsApp deep-link (https://wa.me/...) or ACTION_SEND with user confirmation.
 * - Standard SMS composer via ACTION_SENDTO (smsto:) — zero SEND_SMS permission required.
 * - FileProvider PDF & JSON backup sharing.
 */
object HisabShareHelper {

    fun sharePlainText(context: Context, title: String, message: String) {
        try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, message)
            }
            context.startActivity(Intent.createChooser(intent, title))
        } catch (_: Exception) {
            Toast.makeText(context, "Unable to open share menu", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Opens official WhatsApp chat composer with pre-filled message for user confirmation.
     * Falls back cleanly to Android's share sheet if WhatsApp is not installed.
     */
    fun shareViaWhatsApp(context: Context, phone: String?, message: String) {
        try {
            val digits = phone?.let { HisabLedgerCalculator.formatWhatsAppDigits(it) }.orEmpty()
            if (digits.length >= 10) {
                val encoded = URLEncoder.encode(message, "UTF-8")
                val waUri = Uri.parse("https://wa.me/$digits?text=$encoded")
                val intent = Intent(Intent.ACTION_VIEW, waUri)
                if (intent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(intent)
                    return
                }
            }

            // Fallback: try WhatsApp package directly via ACTION_SEND
            for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
                val waIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    setPackage(pkg)
                    putExtra(Intent.EXTRA_TEXT, message)
                }
                if (waIntent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(waIntent)
                    return
                }
            }

            // Graceful fallback to system share sheet
            sharePlainText(context, "Share Reminder", message)
        } catch (_: Exception) {
            sharePlainText(context, "Share Reminder", message)
        }
    }

    /**
     * Opens the device's default SMS app pre-filled with the recipient and reminder message.
     * The user reviews and taps Send; standard carrier SMS charges may apply.
     */
    fun openSmsComposer(context: Context, phone: String, message: String) {
        try {
            val smsIntent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("smsto:${Uri.encode(phone.trim())}")
                putExtra("sms_body", message)
            }
            context.startActivity(smsIntent)
        } catch (_: Exception) {
            Toast.makeText(context, "No SMS app available on this device", Toast.LENGTH_SHORT).show()
        }
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, chooserTitle))
        } catch (_: Exception) {
            Toast.makeText(context, "Unable to share file", Toast.LENGTH_SHORT).show()
        }
    }

    fun sharePdfViaWhatsApp(context: Context, pdfFile: File, caption: String) {
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
            for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
                val waIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    setPackage(pkg)
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_TEXT, caption)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                if (waIntent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(waIntent)
                    return
                }
            }
            shareFile(context, pdfFile, "application/pdf", "Share Statement PDF")
        } catch (_: Exception) {
            shareFile(context, pdfFile, "application/pdf", "Share Statement PDF")
        }
    }
}
