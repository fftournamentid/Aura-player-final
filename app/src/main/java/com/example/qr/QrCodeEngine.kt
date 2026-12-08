package com.example.qr

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.EnumMap
import java.util.Locale

enum class QrContentType(val label: String) {
    TEXT("Text"),
    URL("Website"),
    PHONE("Phone"),
    EMAIL("Email"),
    WIFI("Wi-Fi"),
    CONTACT("Contact")
}

enum class QrDotStyle(val label: String) {
    SQUARE("Classic"),
    ROUNDED("Rounded"),
    DOTS("Circular")
}

data class QrStyleConfig(
    val foregroundColor: Int = Color.BLACK,
    val backgroundColor: Int = Color.WHITE,
    val dotStyle: QrDotStyle = QrDotStyle.ROUNDED,
    val errorCorrection: ErrorCorrectionLevel = ErrorCorrectionLevel.M,
    val includeQuietZone: Boolean = true,
    val caption: String = ""
)

/**
 * Pure, offline QR Code payload encoder, stylized bitmap renderer, file saver/sharer,
 * and image-based QR decoder powered by ZXing Core.
 */
object QrCodeEngine {

    fun buildTextPayload(text: String): String = text.trim()

    fun buildUrlPayload(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return ""
        val lower = trimmed.lowercase(Locale.US)
        return if (lower.startsWith("http://") || lower.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    fun buildPhonePayload(phone: String): String {
        val cleaned = phone.trim().replace(" ", "")
        if (cleaned.isEmpty()) return ""
        return if (cleaned.startsWith("tel:", ignoreCase = true)) cleaned else "tel:$cleaned"
    }

    fun buildEmailPayload(to: String, subject: String = "", body: String = ""): String {
        val addr = to.trim()
        if (addr.isEmpty()) return ""
        val params = mutableListOf<String>()
        if (subject.isNotBlank()) {
            params.add("subject=${android.net.Uri.encode(subject.trim())}")
        }
        if (body.isNotBlank()) {
            params.add("body=${android.net.Uri.encode(body.trim())}")
        }
        return if (params.isEmpty()) "mailto:$addr" else "mailto:$addr?${params.joinToString("&")}"
    }

    /**
     * Standard Wi-Fi QR format: WIFI:T:<WPA|WEP|nopass>;S:<ssid>;P:<pass>;H:<true|false>;;
     */
    fun buildWifiPayload(
        ssid: String,
        password: String,
        encryption: String = "WPA",
        hidden: Boolean = false
    ): String {
        val cleanSsid = escapeWifiField(ssid.trim())
        if (cleanSsid.isEmpty()) return ""
        val encType = when (encryption.uppercase(Locale.US)) {
            "WPA", "WPA2", "WPA3" -> "WPA"
            "WEP" -> "WEP"
            else -> "nopass"
        }
        val cleanPass = if (encType == "nopass") "" else escapeWifiField(password)
        val hiddenPart = if (hidden) "H:true;" else ""
        return "WIFI:T:$encType;S:$cleanSsid;P:$cleanPass;$hiddenPart;"
    }

    private fun escapeWifiField(raw: String): String {
        return raw
            .replace("\\", "\\\\")
            .replace(";", "\\;")
            .replace(",", "\\,")
            .replace(":", "\\:")
    }

    /**
     * Standard vCard 3.0 payload for universal Android/iOS contact scanning.
     */
    fun buildContactPayload(
        fullName: String,
        phone: String = "",
        email: String = "",
        organization: String = "",
        address: String = ""
    ): String {
        val name = fullName.trim()
        if (name.isEmpty()) return ""
        return buildString {
            appendLine("BEGIN:VCARD")
            appendLine("VERSION:3.0")
            appendLine("FN:$name")
            if (organization.isNotBlank()) appendLine("ORG:${organization.trim()}")
            if (phone.isNotBlank()) appendLine("TEL;TYPE=CELL:${phone.trim()}")
            if (email.isNotBlank()) appendLine("EMAIL:${email.trim()}")
            if (address.isNotBlank()) appendLine("ADR:;;${address.trim()};;;;")
            append("END:VCARD")
        }
    }

    fun generateQrBitmap(
        payload: String,
        sizePx: Int = 900,
        style: QrStyleConfig = QrStyleConfig()
    ): Bitmap? {
        if (payload.isBlank()) return null
        return try {
            val hints = EnumMap<EncodeHintType, Any>(EncodeHintType::class.java).apply {
                put(EncodeHintType.CHARACTER_SET, "UTF-8")
                put(EncodeHintType.ERROR_CORRECTION, style.errorCorrection)
                put(EncodeHintType.MARGIN, if (style.includeQuietZone) 2 else 0)
            }
            val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 0, 0, hints)
            val matrixW = matrix.width
            val matrixH = matrix.height
            val hasCaption = style.caption.isNotBlank()
            val extraBottom = if (hasCaption) (sizePx * 0.12f).toInt() else 0
            val bmp = Bitmap.createBitmap(sizePx, sizePx + extraBottom, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)

            // Background
            canvas.drawColor(style.backgroundColor)

            val padding = if (style.includeQuietZone) sizePx * 0.06f else sizePx * 0.02f
            val drawArea = sizePx - padding * 2f
            val cellSize = drawArea / maxOf(matrixW, matrixH).toFloat()

            val fgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = style.foregroundColor
                this.style = Paint.Style.FILL
            }

            for (y in 0 until matrixH) {
                for (x in 0 until matrixW) {
                    if (!matrix.get(x, y)) continue
                    val left = padding + x * cellSize
                    val top = padding + y * cellSize
                    val right = left + cellSize
                    val bottom = top + cellSize

                    val isFinderZone = isInsideFinderPattern(x, y, matrixW, matrixH)
                    when {
                        style.dotStyle == QrDotStyle.SQUARE || isFinderZone -> {
                            if (style.dotStyle == QrDotStyle.ROUNDED && isFinderZone) {
                                canvas.drawRoundRect(
                                    RectF(left, top, right, bottom),
                                    cellSize * 0.22f,
                                    cellSize * 0.22f,
                                    fgPaint
                                )
                            } else {
                                canvas.drawRect(left, top, right + 0.5f, bottom + 0.5f, fgPaint)
                            }
                        }
                        style.dotStyle == QrDotStyle.ROUNDED -> {
                            val inset = cellSize * 0.06f
                            canvas.drawRoundRect(
                                RectF(left + inset, top + inset, right - inset, bottom - inset),
                                cellSize * 0.34f,
                                cellSize * 0.34f,
                                fgPaint
                            )
                        }
                        style.dotStyle == QrDotStyle.DOTS -> {
                            val cx = (left + right) / 2f
                            val cy = (top + bottom) / 2f
                            canvas.drawCircle(cx, cy, cellSize * 0.44f, fgPaint)
                        }
                    }
                }
            }

            if (hasCaption) {
                val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = style.foregroundColor
                    textSize = sizePx * 0.042f
                    textAlign = Paint.Align.CENTER
                    isFakeBoldText = true
                }
                val captionText = style.caption.trim().take(36)
                canvas.drawText(
                    captionText,
                    sizePx / 2f,
                    sizePx + extraBottom * 0.62f,
                    textPaint
                )
            }

            bmp
        } catch (_: Exception) {
            null
        }
    }

    private fun isInsideFinderPattern(x: Int, y: Int, w: Int, h: Int): Boolean {
        val finderSize = 9 // 7x7 finder + quiet border
        return (x < finderSize && y < finderSize) ||
            (x >= w - finderSize && y < finderSize) ||
            (x < finderSize && y >= h - finderSize)
    }

    /**
     * Decodes a QR code from any Bitmap (gallery pick or camera snapshot).
     */
    fun decodeQrFromBitmap(bitmap: Bitmap): String? {
        return try {
            val scaled = if (maxOf(bitmap.width, bitmap.height) > 1200) {
                val ratio = 1200f / maxOf(bitmap.width, bitmap.height).toFloat()
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * ratio).toInt().coerceAtLeast(1),
                    (bitmap.height * ratio).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                bitmap
            }
            val w = scaled.width
            val h = scaled.height
            val pixels = IntArray(w * h)
            scaled.getPixels(pixels, 0, w, 0, 0, w, h)
            val source = RGBLuminanceSource(w, h, pixels)
            val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
            val hints = EnumMap<DecodeHintType, Any>(DecodeHintType::class.java).apply {
                put(DecodeHintType.TRY_HARDER, true)
                put(DecodeHintType.POSSIBLE_FORMATS, listOf(BarcodeFormat.QR_CODE))
            }
            MultiFormatReader().decode(binaryBitmap, hints).text
        } catch (_: Exception) {
            null
        }
    }

    fun saveQrToDeviceGallery(context: Context, bitmap: Bitmap, label: String = "AuraQR"): String? {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safeLabel = label.replace(Regex("[^A-Za-z0-9_-]"), "_").take(20).ifBlank { "AuraQR" }
        val fileName = "${safeLabel}_$stamp.png"

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/AuraPlayerQR")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
                resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                "Pictures/AuraPlayerQR/$fileName"
            } else {
                val dir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: context.filesDir
                val targetDir = File(dir, "AuraPlayerQR").apply { mkdirs() }
                val outFile = File(targetDir, fileName)
                FileOutputStream(outFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                outFile.absolutePath
            }
        } catch (_: Exception) {
            null
        }
    }

    fun shareQrBitmap(context: Context, bitmap: Bitmap, title: String = "Aura Player QR Code"): Boolean {
        return try {
            val cacheDir = File(context.cacheDir, "qr_codes").apply { mkdirs() }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val file = File(cacheDir, "aura_qr_$stamp.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share QR Code"))
            true
        } catch (_: Exception) {
            false
        }
    }
}
