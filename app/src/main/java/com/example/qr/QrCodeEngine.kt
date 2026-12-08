package com.example.qr

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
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
import com.google.zxing.common.GlobalHistogramBinarizer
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
    SMS("SMS"),
    EMAIL("Email"),
    WIFI("Wi-Fi"),
    CONTACT("Contact"),
    WHATSAPP("WhatsApp"),
    PAYMENT_UPI("UPI Pay")
}

enum class QrDotStyle(val label: String) {
    SQUARE("Classic"),
    ROUNDED("Rounded"),
    DOTS("Circular"),
    DIAMOND("Diamond")
}

enum class QrEyeShape(val label: String) {
    SQUARE("Square"),
    ROUNDED("Rounded"),
    CIRCLE("Circle"),
    LEAF("Leaf")
}

enum class QrLogoShape(val label: String) {
    CIRCLE("Circle"),
    ROUNDED_SQUARE("Rounded"),
    NONE("None")
}

data class QrColorPreset(
    val id: String,
    val name: String,
    val fgStart: Int,
    val fgEnd: Int? = null,
    val bgStart: Int = Color.WHITE,
    val bgEnd: Int? = null,
    val eyeOuter: Int? = null,
    val eyeInner: Int? = null
)

data class QrTemplatePreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val contentType: QrContentType,
    val defaultCaption: String,
    val style: QrStyleConfig
)

data class QrStyleConfig(
    val foregroundColor: Int = Color.BLACK,
    val foregroundGradientEnd: Int? = null,
    val backgroundColor: Int = Color.WHITE,
    val backgroundGradientEnd: Int? = null,
    val eyeOuterColor: Int? = null,
    val eyeInnerColor: Int? = null,
    val eyeShape: QrEyeShape = QrEyeShape.ROUNDED,
    val dotStyle: QrDotStyle = QrDotStyle.ROUNDED,
    val errorCorrection: ErrorCorrectionLevel = ErrorCorrectionLevel.M,
    val includeQuietZone: Boolean = true,
    val caption: String = "",
    val logoBitmap: Bitmap? = null,
    val logoSizeFraction: Float = 0.20f,
    val logoShape: QrLogoShape = QrLogoShape.ROUNDED_SQUARE
) {
    fun effectiveErrorCorrection(): ErrorCorrectionLevel {
        return if (logoBitmap != null) ErrorCorrectionLevel.H else errorCorrection
    }

    fun clampedLogoFraction(): Float = logoSizeFraction.coerceIn(0.14f, 0.26f)
}

/**
 * Pure, offline QR Code payload encoder, stylized bitmap renderer (solid/gradient fg & bg,
 * custom corner eyes, module styles, optional user-uploaded center logo), file saver/sharer,
 * and image-based QR decoder powered by ZXing Core.
 */
object QrCodeEngine {

    val COLOR_PRESETS: List<QrColorPreset> = listOf(
        QrColorPreset("classic_bw", "Classic B&W", 0xFF000000.toInt(), null, 0xFFFFFFFF.toInt()),
        QrColorPreset("modern_cyan", "Modern Cyan", 0xFF0E7490.toInt(), 0xFF06B6D4.toInt(), 0xFFFFFFFF.toInt(), null, 0xFF083344.toInt(), 0xFF06B6D4.toInt()),
        QrColorPreset("navy_pro", "Executive Navy", 0xFF1E3A8A.toInt(), 0xFF2563EB.toInt(), 0xFFF8FAFC.toInt(), null, 0xFF0F172A.toInt(), 0xFF2563EB.toInt()),
        QrColorPreset("orange_studio", "Orange Studio", 0xFFC2410C.toInt(), 0xFFF97316.toInt(), 0xFFFFFBF7.toInt(), 0xFFFFF7ED.toInt(), 0xFF9A3412.toInt(), 0xFFEA580C.toInt()),
        QrColorPreset("emerald_pay", "Emerald Pay", 0xFF065F46.toInt(), 0xFF10B981.toInt(), 0xFFFFFFFF.toInt(), null, 0xFF064E3B.toInt(), 0xFF059669.toInt()),
        QrColorPreset("royal_purple", "Royal Violet", 0xFF5B21B6.toInt(), 0xFF8B5CF6.toInt(), 0xFFFAF5FF.toInt(), null, 0xFF4C1D95.toInt(), 0xFF7C3AED.toInt()),
        QrColorPreset("crimson_promo", "Crimson Promo", 0xFF9F1239.toInt(), 0xFFF43F5E.toInt(), 0xFFFFF1F2.toInt(), 0xFFFFFFFF.toInt(), 0xFF881337.toInt(), 0xFFE11D48.toInt()),
        QrColorPreset("dark_cyan", "Dark Obsidian", 0xFF22D3EE.toInt(), 0xFF60A5FA.toInt(), 0xFF090D16.toInt(), 0xFF111827.toInt(), 0xFF38BDF8.toInt(), 0xFF22D3EE.toInt())
    )

    /**
     * 11 Professional QR Templates (never insert random photos or default social icons automatically).
     */
    val PROFESSIONAL_TEMPLATES: List<QrTemplatePreset> = listOf(
        QrTemplatePreset(
            id = "business",
            title = "Business QR",
            subtitle = "Executive navy & structured eyes",
            contentType = QrContentType.CONTACT,
            defaultCaption = "SCAN FOR BUSINESS CARD",
            style = QrStyleConfig(
                foregroundColor = 0xFF0F172A.toInt(),
                foregroundGradientEnd = 0xFF1E3A8A.toInt(),
                backgroundColor = 0xFFFFFFFF.toInt(),
                eyeOuterColor = 0xFF1E3A8A.toInt(),
                eyeInnerColor = 0xFF2563EB.toInt(),
                eyeShape = QrEyeShape.ROUNDED,
                dotStyle = QrDotStyle.ROUNDED
            )
        ),
        QrTemplatePreset(
            id = "contact",
            title = "Contact QR",
            subtitle = "Clean vCard contact exchange",
            contentType = QrContentType.CONTACT,
            defaultCaption = "SAVE CONTACT",
            style = QrStyleConfig(
                foregroundColor = 0xFF111827.toInt(),
                backgroundColor = 0xFFFFFFFF.toInt(),
                eyeOuterColor = 0xFF0F766E.toInt(),
                eyeInnerColor = 0xFF14B8A6.toInt(),
                eyeShape = QrEyeShape.ROUNDED,
                dotStyle = QrDotStyle.ROUNDED
            )
        ),
        QrTemplatePreset(
            id = "whatsapp",
            title = "WhatsApp QR",
            subtitle = "Direct chat link styling",
            contentType = QrContentType.WHATSAPP,
            defaultCaption = "CHAT ON WHATSAPP",
            style = QrStyleConfig(
                foregroundColor = 0xFF065F46.toInt(),
                foregroundGradientEnd = 0xFF16A34A.toInt(),
                backgroundColor = 0xFFFFFFFF.toInt(),
                eyeOuterColor = 0xFF15803D.toInt(),
                eyeInnerColor = 0xFF22C55E.toInt(),
                eyeShape = QrEyeShape.LEAF,
                dotStyle = QrDotStyle.ROUNDED
            )
        ),
        QrTemplatePreset(
            id = "instagram",
            title = "Instagram QR",
            subtitle = "Warm sunset gradient profile",
            contentType = QrContentType.URL,
            defaultCaption = "FOLLOW ON INSTAGRAM",
            style = QrStyleConfig(
                foregroundColor = 0xFFC026D3.toInt(),
                foregroundGradientEnd = 0xFFF97316.toInt(),
                backgroundColor = 0xFFFFFFFF.toInt(),
                eyeOuterColor = 0xFFBE185D.toInt(),
                eyeInnerColor = 0xFFF59E0B.toInt(),
                eyeShape = QrEyeShape.CIRCLE,
                dotStyle = QrDotStyle.DOTS
            )
        ),
        QrTemplatePreset(
            id = "youtube",
            title = "YouTube QR",
            subtitle = "Bold crimson channel & video link",
            contentType = QrContentType.URL,
            defaultCaption = "WATCH ON YOUTUBE",
            style = QrStyleConfig(
                foregroundColor = 0xFF991B1B.toInt(),
                foregroundGradientEnd = 0xFFDC2626.toInt(),
                backgroundColor = 0xFFFFFFFF.toInt(),
                eyeOuterColor = 0xFF7F1D1D.toInt(),
                eyeInnerColor = 0xFFEF4444.toInt(),
                eyeShape = QrEyeShape.ROUNDED,
                dotStyle = QrDotStyle.ROUNDED
            )
        ),
        QrTemplatePreset(
            id = "website",
            title = "Website QR",
            subtitle = "Crisp sapphire web link",
            contentType = QrContentType.URL,
            defaultCaption = "VISIT WEBSITE",
            style = QrStyleConfig(
                foregroundColor = 0xFF1D4ED8.toInt(),
                foregroundGradientEnd = 0xFF0284C7.toInt(),
                backgroundColor = 0xFFFFFFFF.toInt(),
                eyeOuterColor = 0xFF1E3A8A.toInt(),
                eyeInnerColor = 0xFF0EA5E9.toInt(),
                eyeShape = QrEyeShape.ROUNDED,
                dotStyle = QrDotStyle.ROUNDED
            )
        ),
        QrTemplatePreset(
            id = "payment",
            title = "Payment QR",
            subtitle = "High-contrast UPI / payment link",
            contentType = QrContentType.PAYMENT_UPI,
            defaultCaption = "SCAN & PAY",
            style = QrStyleConfig(
                foregroundColor = 0xFF111827.toInt(),
                backgroundColor = 0xFFFFFFFF.toInt(),
                eyeOuterColor = 0xFFEA580C.toInt(),
                eyeInnerColor = 0xFF047857.toInt(),
                eyeShape = QrEyeShape.ROUNDED,
                dotStyle = QrDotStyle.SQUARE,
                errorCorrection = ErrorCorrectionLevel.H
            )
        ),
        QrTemplatePreset(
            id = "minimal_bw",
            title = "Minimal B&W",
            subtitle = "Pure high-contrast monochrome",
            contentType = QrContentType.TEXT,
            defaultCaption = "",
            style = QrStyleConfig(
                foregroundColor = Color.BLACK,
                backgroundColor = Color.WHITE,
                eyeShape = QrEyeShape.SQUARE,
                dotStyle = QrDotStyle.SQUARE
            )
        ),
        QrTemplatePreset(
            id = "modern_cyan",
            title = "Modern Cyan",
            subtitle = "Aura signature cyan-blue look",
            contentType = QrContentType.TEXT,
            defaultCaption = "AURA QR",
            style = QrStyleConfig(
                foregroundColor = 0xFF0E7490.toInt(),
                foregroundGradientEnd = 0xFF2563EB.toInt(),
                backgroundColor = 0xFFFFFFFF.toInt(),
                eyeOuterColor = 0xFF0891B2.toInt(),
                eyeInnerColor = 0xFF06B6D4.toInt(),
                eyeShape = QrEyeShape.LEAF,
                dotStyle = QrDotStyle.DOTS
            )
        ),
        QrTemplatePreset(
            id = "elegant_pro",
            title = "Elegant Pro",
            subtitle = "Deep charcoal & warm bronze eyes",
            contentType = QrContentType.URL,
            defaultCaption = "SCAN HERE",
            style = QrStyleConfig(
                foregroundColor = 0xFF1F2937.toInt(),
                backgroundColor = 0xFFFFFBF5.toInt(),
                eyeOuterColor = 0xFF92400E.toInt(),
                eyeInnerColor = 0xFFD97706.toInt(),
                eyeShape = QrEyeShape.ROUNDED,
                dotStyle = QrDotStyle.DIAMOND
            )
        ),
        QrTemplatePreset(
            id = "colorful_promo",
            title = "Colorful Promo",
            subtitle = "Vibrant violet-to-orange gradient",
            contentType = QrContentType.URL,
            defaultCaption = "SPECIAL OFFER",
            style = QrStyleConfig(
                foregroundColor = 0xFF7C3AED.toInt(),
                foregroundGradientEnd = 0xFFEA580C.toInt(),
                backgroundColor = 0xFFFFF7ED.toInt(),
                backgroundGradientEnd = 0xFFF5F3FF.toInt(),
                eyeOuterColor = 0xFF6D28D9.toInt(),
                eyeInnerColor = 0xFFF97316.toInt(),
                eyeShape = QrEyeShape.CIRCLE,
                dotStyle = QrDotStyle.DOTS
            )
        )
    )

    fun parseHexColor(rawHex: String): Int? {
        val cleaned = rawHex.trim().removePrefix("#").uppercase(Locale.US)
        if (cleaned.length != 6 && cleaned.length != 8) return null
        if (!cleaned.all { it in '0'..'9' || it in 'A'..'F' }) return null
        return try {
            val parsed = cleaned.toLong(16)
            if (cleaned.length == 6) {
                (0xFF000000L or parsed).toInt()
            } else {
                parsed.toInt()
            }
        } catch (_: Exception) {
            null
        }
    }

    fun toHexColor(colorInt: Int): String {
        return String.format(Locale.US, "#%06X", 0xFFFFFF and colorInt)
    }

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

    fun buildSmsPayload(phone: String, message: String = ""): String {
        val cleanedPhone = phone.trim().replace(" ", "")
        if (cleanedPhone.isEmpty()) return ""
        val msg = message.trim()
        return if (msg.isEmpty()) "SMSTO:$cleanedPhone" else "SMSTO:$cleanedPhone:$msg"
    }

    fun buildWhatsAppPayload(phone: String, message: String = ""): String {
        val digits = phone.filter { it.isDigit() }
        if (digits.isEmpty()) return ""
        val msg = message.trim()
        return if (msg.isEmpty()) {
            "https://wa.me/$digits"
        } else {
            "https://wa.me/$digits?text=${encodeUriQuery(msg)}"
        }
    }

    fun buildUpiPaymentPayload(
        upiId: String,
        payeeName: String = "",
        amount: String = "",
        note: String = ""
    ): String {
        val pa = upiId.trim()
        if (pa.isEmpty()) return ""
        val params = mutableListOf("pa=${encodeUriQuery(pa)}")
        if (payeeName.isNotBlank()) params.add("pn=${encodeUriQuery(payeeName.trim())}")
        val cleanAmount = amount.trim().filter { it.isDigit() || it == '.' }
        if (cleanAmount.isNotBlank()) params.add("am=$cleanAmount")
        if (note.isNotBlank()) params.add("tn=${encodeUriQuery(note.trim())}")
        params.add("cu=INR")
        return "upi://pay?${params.joinToString("&")}"
    }

    private fun encodeUriQuery(value: String): String {
        return try {
            java.net.URLEncoder.encode(value, "UTF-8").replace("+", "%20")
        } catch (_: Exception) {
            value.replace(" ", "%20")
        }
    }

    fun buildEmailPayload(to: String, subject: String = "", body: String = ""): String {
        val addr = to.trim()
        if (addr.isEmpty()) return ""
        val params = mutableListOf<String>()
        if (subject.isNotBlank()) {
            params.add("subject=${encodeUriQuery(subject.trim())}")
        }
        if (body.isNotBlank()) {
            params.add("body=${encodeUriQuery(body.trim())}")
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
        sizePx: Int = 960,
        style: QrStyleConfig = QrStyleConfig()
    ): Bitmap? {
        if (payload.isBlank()) return null
        return try {
            val hints = EnumMap<EncodeHintType, Any>(EncodeHintType::class.java).apply {
                put(EncodeHintType.CHARACTER_SET, "UTF-8")
                put(EncodeHintType.ERROR_CORRECTION, style.effectiveErrorCorrection())
                // Use margin=0 in matrix so we control exact quiet zone and corner finder coordinates
                put(EncodeHintType.MARGIN, 0)
            }
            val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 0, 0, hints)
            val matrixW = matrix.width
            val matrixH = matrix.height
            val hasCaption = style.caption.isNotBlank()
            val extraBottom = if (hasCaption) (sizePx * 0.11f).toInt() else 0
            val totalHeight = sizePx + extraBottom
            val bmp = Bitmap.createBitmap(sizePx, totalHeight, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)

            // 1. Background (Solid or Gradient)
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.FILL
                val bgEnd = style.backgroundGradientEnd
                if (bgEnd != null && bgEnd != style.backgroundColor) {
                    shader = LinearGradient(
                        0f, 0f, sizePx.toFloat(), totalHeight.toFloat(),
                        style.backgroundColor, bgEnd, Shader.TileMode.CLAMP
                    )
                } else {
                    color = style.backgroundColor
                }
            }
            canvas.drawRect(0f, 0f, sizePx.toFloat(), totalHeight.toFloat(), bgPaint)

            val padding = if (style.includeQuietZone) sizePx * 0.08f else sizePx * 0.03f
            val drawArea = sizePx - padding * 2f
            val cellSize = drawArea / maxOf(matrixW, matrixH).toFloat()

            // Center logo exclusion area (only when user uploaded a logo)
            val logoBmp = style.logoBitmap
            val logoBoxPx = if (logoBmp != null) drawArea * style.clampedLogoFraction() else 0f
            val centerPx = sizePx / 2f
            val logoClearHalf = if (logoBmp != null && style.logoShape != QrLogoShape.NONE) {
                logoBoxPx * 0.54f
            } else {
                0f
            }

            // 2. Foreground Paint (Solid or Gradient)
            val fgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.FILL
                val fgEnd = style.foregroundGradientEnd
                if (fgEnd != null && fgEnd != style.foregroundColor) {
                    shader = LinearGradient(
                        padding, padding, padding + drawArea, padding + drawArea,
                        style.foregroundColor, fgEnd, Shader.TileMode.CLAMP
                    )
                } else {
                    color = style.foregroundColor
                }
            }

            // 3. Draw data modules (excluding the 3 7x7 finder corners & optional center logo clearing)
            for (y in 0 until matrixH) {
                for (x in 0 until matrixW) {
                    if (!matrix.get(x, y)) continue
                    if (isInsideCornerEye(x, y, matrixW, matrixH)) continue

                    val left = padding + x * cellSize
                    val top = padding + y * cellSize
                    val right = left + cellSize
                    val bottom = top + cellSize
                    val cx = (left + right) / 2f
                    val cy = (top + bottom) / 2f

                    if (logoClearHalf > 0f &&
                        kotlin.math.abs(cx - centerPx) < logoClearHalf &&
                        kotlin.math.abs(cy - centerPx) < logoClearHalf
                    ) {
                        continue
                    }

                    when (style.dotStyle) {
                        QrDotStyle.SQUARE -> {
                            canvas.drawRect(left, top, right + 0.6f, bottom + 0.6f, fgPaint)
                        }
                        QrDotStyle.ROUNDED -> {
                            val inset = cellSize * 0.06f
                            canvas.drawRoundRect(
                                RectF(left + inset, top + inset, right - inset, bottom - inset),
                                cellSize * 0.34f,
                                cellSize * 0.34f,
                                fgPaint
                            )
                        }
                        QrDotStyle.DOTS -> {
                            canvas.drawCircle(cx, cy, cellSize * 0.44f, fgPaint)
                        }
                        QrDotStyle.DIAMOND -> {
                            val half = cellSize * 0.48f
                            val path = Path().apply {
                                moveTo(cx, cy - half)
                                lineTo(cx + half, cy)
                                lineTo(cx, cy + half)
                                lineTo(cx - half, cy)
                                close()
                            }
                            canvas.drawPath(path, fgPaint)
                        }
                    }
                }
            }

            // 4. Draw the 3 Corner Finder Eyes independently with custom eyeShape & eye colors
            val eyeOuterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE
                strokeWidth = cellSize
                if (style.eyeOuterColor != null) {
                    color = style.eyeOuterColor
                } else if (style.foregroundGradientEnd != null && style.foregroundGradientEnd != style.foregroundColor) {
                    shader = LinearGradient(
                        padding, padding, padding + drawArea, padding + drawArea,
                        style.foregroundColor, style.foregroundGradientEnd, Shader.TileMode.CLAMP
                    )
                } else {
                    color = style.foregroundColor
                }
            }
            val eyeInnerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.FILL
                if (style.eyeInnerColor != null) {
                    color = style.eyeInnerColor
                } else if (style.foregroundGradientEnd != null && style.foregroundGradientEnd != style.foregroundColor) {
                    shader = LinearGradient(
                        padding, padding, padding + drawArea, padding + drawArea,
                        style.foregroundColor, style.foregroundGradientEnd, Shader.TileMode.CLAMP
                    )
                } else {
                    color = style.foregroundColor
                }
            }

            val finderOrigins = listOf(
                0 to 0,
                (matrixW - 7) to 0,
                0 to (matrixH - 7)
            )
            for ((fx, fy) in finderOrigins) {
                drawFinderEye(
                    canvas = canvas,
                    left = padding + fx * cellSize,
                    top = padding + fy * cellSize,
                    cellSize = cellSize,
                    eyeShape = style.eyeShape,
                    outerPaint = eyeOuterPaint,
                    innerPaint = eyeInnerPaint
                )
            }

            // 5. Optional User-Uploaded Center Logo
            if (logoBmp != null) {
                drawCenterLogo(
                    canvas = canvas,
                    centerX = centerPx,
                    centerY = centerPx,
                    logoSize = logoBoxPx,
                    logoBitmap = logoBmp,
                    shape = style.logoShape,
                    backdropColor = style.backgroundColor
                )
            }

            // 6. Optional Bottom Caption
            if (hasCaption) {
                val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = style.eyeOuterColor ?: style.foregroundColor
                    textSize = sizePx * 0.040f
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

    private fun isInsideCornerEye(x: Int, y: Int, w: Int, h: Int): Boolean {
        val topLeft = x < 7 && y < 7
        val topRight = x >= w - 7 && y < 7
        val bottomLeft = x < 7 && y >= h - 7
        return topLeft || topRight || bottomLeft
    }

    private fun drawFinderEye(
        canvas: Canvas,
        left: Float,
        top: Float,
        cellSize: Float,
        eyeShape: QrEyeShape,
        outerPaint: Paint,
        innerPaint: Paint
    ) {
        // Outer 7x7 ring stroked along center of the 1-cell border (inset by 0.5 * cellSize)
        val half = cellSize * 0.5f
        val outerRect = RectF(
            left + half,
            top + half,
            left + 7f * cellSize - half,
            top + 7f * cellSize - half
        )
        // Inner 3x3 pupil sits from 2*cellSize to 5*cellSize
        val innerRect = RectF(
            left + 2f * cellSize,
            top + 2f * cellSize,
            left + 5f * cellSize,
            top + 5f * cellSize
        )

        when (eyeShape) {
            QrEyeShape.SQUARE -> {
                canvas.drawRect(outerRect, outerPaint)
                canvas.drawRect(innerRect, innerPaint)
            }
            QrEyeShape.ROUNDED -> {
                canvas.drawRoundRect(outerRect, cellSize * 1.45f, cellSize * 1.45f, outerPaint)
                canvas.drawRoundRect(innerRect, cellSize * 0.85f, cellSize * 0.85f, innerPaint)
            }
            QrEyeShape.CIRCLE -> {
                val cx = left + 3.5f * cellSize
                val cy = top + 3.5f * cellSize
                canvas.drawCircle(cx, cy, 3.0f * cellSize, outerPaint)
                canvas.drawCircle(cx, cy, 1.5f * cellSize, innerPaint)
            }
            QrEyeShape.LEAF -> {
                val rOuter = cellSize * 2.2f
                val outerPath = Path().apply {
                    addRoundRect(
                        outerRect,
                        floatArrayOf(rOuter, rOuter, 0f, 0f, rOuter, rOuter, rOuter, rOuter),
                        Path.Direction.CW
                    )
                }
                val rInner = cellSize * 1.1f
                val innerPath = Path().apply {
                    addRoundRect(
                        innerRect,
                        floatArrayOf(rInner, rInner, 0f, 0f, rInner, rInner, rInner, rInner),
                        Path.Direction.CW
                    )
                }
                canvas.drawPath(outerPath, outerPaint)
                canvas.drawPath(innerPath, innerPaint)
            }
        }
    }

    private fun drawCenterLogo(
        canvas: Canvas,
        centerX: Float,
        centerY: Float,
        logoSize: Float,
        logoBitmap: Bitmap,
        shape: QrLogoShape,
        backdropColor: Int
    ) {
        val pad = logoSize * 0.12f
        val bgHalf = (logoSize / 2f) + pad
        val bgRect = RectF(centerX - bgHalf, centerY - bgHalf, centerX + bgHalf, centerY + bgHalf)

        if (shape != QrLogoShape.NONE) {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = backdropColor
                style = Paint.Style.FILL
            }
            when (shape) {
                QrLogoShape.CIRCLE -> canvas.drawCircle(centerX, centerY, bgHalf, bgPaint)
                QrLogoShape.ROUNDED_SQUARE -> canvas.drawRoundRect(bgRect, logoSize * 0.22f, logoSize * 0.22f, bgPaint)
                QrLogoShape.NONE -> Unit
            }
        }

        // Center-crop square from user bitmap
        val side = minOf(logoBitmap.width, logoBitmap.height).coerceAtLeast(1)
        val srcLeft = (logoBitmap.width - side) / 2
        val srcTop = (logoBitmap.height - side) / 2
        val targetSize = logoSize.toInt().coerceAtLeast(24)

        val masked = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val mCanvas = Canvas(masked)
        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val dstRectF = RectF(0f, 0f, targetSize.toFloat(), targetSize.toFloat())
        when (shape) {
            QrLogoShape.CIRCLE -> mCanvas.drawOval(dstRectF, maskPaint)
            QrLogoShape.ROUNDED_SQUARE -> mCanvas.drawRoundRect(dstRectF, targetSize * 0.20f, targetSize * 0.20f, maskPaint)
            QrLogoShape.NONE -> mCanvas.drawRect(dstRectF, maskPaint)
        }
        val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        }
        mCanvas.drawBitmap(
            logoBitmap,
            Rect(srcLeft, srcTop, srcLeft + side, srcTop + side),
            Rect(0, 0, targetSize, targetSize),
            imgPaint
        )

        val drawLeft = centerX - targetSize / 2f
        val drawTop = centerY - targetSize / 2f
        canvas.drawBitmap(masked, drawLeft, drawTop, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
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
            val hints = EnumMap<DecodeHintType, Any>(DecodeHintType::class.java).apply {
                put(DecodeHintType.TRY_HARDER, true)
                put(DecodeHintType.POSSIBLE_FORMATS, listOf(BarcodeFormat.QR_CODE))
            }
            val reader = MultiFormatReader()
            try {
                reader.decode(BinaryBitmap(HybridBinarizer(source)), hints).text
            } catch (_: Exception) {
                reader.reset()
                reader.decode(BinaryBitmap(GlobalHistogramBinarizer(source)), hints).text
            }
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
