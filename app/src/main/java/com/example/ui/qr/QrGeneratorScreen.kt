package com.example.ui.qr

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.qr.QrCodeEngine
import com.example.qr.QrContentType
import com.example.qr.QrDotStyle
import com.example.qr.QrEyeShape
import com.example.qr.QrLogoShape
import com.example.qr.QrStyleConfig
import com.example.ui.theme.AuraPalette
import com.example.ui.theme.EmeraldNeon
import com.example.ui.theme.LocalAuraPalette
import com.example.ui.theme.RoseNeon
import com.example.util.AuraHaptics
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private enum class QrStudioTab(val label: String) {
    TEMPLATES("Templates"),
    CONTENT("Content"),
    COLORS("Colors"),
    STYLE("Style"),
    LOGO("Logo"),
    SCAN("Scan")
}

private enum class HexColorTarget(val label: String) {
    FG_START("Foreground Color"),
    FG_END("Foreground Gradient End"),
    BG_START("Background Color"),
    BG_END("Background Gradient End"),
    EYE_OUTER("Corner Outer Frame Color"),
    EYE_INNER("Corner Inner Dot Color")
}

/**
 * Professional offline QR Code Studio:
 * - 11 customizable templates (no random/forced social images)
 * - 9 content formats (Text, Website, Phone, SMS, Email, Wi-Fi, Contact, WhatsApp, UPI Payment)
 * - Solid & gradient foreground/background colors + custom HEX color picker + independent corner eye colors
 * - Module styles (Classic, Rounded, Circular, Diamond) + Corner eye shapes (Square, Rounded, Circle, Leaf)
 * - Center gallery logo upload with size slider, background shape (Circle, Rounded, None), and auto-EC High
 * - Save PNG, Share QR, Copy content, and Camera/Gallery QR scanner with clear result actions
 */
@Composable
fun QrGeneratorScreen(
    hapticEnabled: Boolean,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val palette = LocalAuraPalette.current

    BackHandler { onClose() }

    var activeTab by remember { mutableStateOf(QrStudioTab.CONTENT) }
    var selectedType by remember { mutableStateOf(QrContentType.TEXT) }
    var activeTemplateId by remember { mutableStateOf<String?>(null) }

    // Content Input States
    var textValue by remember { mutableStateOf("") }
    var urlValue by remember { mutableStateOf("") }
    var phoneValue by remember { mutableStateOf("") }
    var smsPhone by remember { mutableStateOf("") }
    var smsMessage by remember { mutableStateOf("") }
    var emailAddress by remember { mutableStateOf("") }
    var emailSubject by remember { mutableStateOf("") }
    var emailBody by remember { mutableStateOf("") }
    var wifiSsid by remember { mutableStateOf("") }
    var wifiPassword by remember { mutableStateOf("") }
    var wifiEncryption by remember { mutableStateOf("WPA") }
    var wifiHidden by remember { mutableStateOf(false) }
    var contactName by remember { mutableStateOf("") }
    var contactPhone by remember { mutableStateOf("") }
    var contactEmail by remember { mutableStateOf("") }
    var contactOrg by remember { mutableStateOf("") }
    var contactAddress by remember { mutableStateOf("") }
    var waPhone by remember { mutableStateOf("") }
    var waMessage by remember { mutableStateOf("") }
    var upiId by remember { mutableStateOf("") }
    var upiPayeeName by remember { mutableStateOf("") }
    var upiAmount by remember { mutableStateOf("") }
    var upiNote by remember { mutableStateOf("") }

    // Customization States
    var fgColor by remember { mutableIntStateOf(android.graphics.Color.BLACK) }
    var fgGradientEnabled by remember { mutableStateOf(false) }
    var fgGradientEnd by remember { mutableIntStateOf(0xFF06B6D4.toInt()) }

    var bgColor by remember { mutableIntStateOf(android.graphics.Color.WHITE) }
    var bgGradientEnabled by remember { mutableStateOf(false) }
    var bgGradientEnd by remember { mutableIntStateOf(0xFFF1F5F9.toInt()) }

    var customEyesEnabled by remember { mutableStateOf(false) }
    var eyeOuterColor by remember { mutableIntStateOf(0xFF0E7490.toInt()) }
    var eyeInnerColor by remember { mutableIntStateOf(0xFF06B6D4.toInt()) }

    var dotStyle by remember { mutableStateOf(QrDotStyle.ROUNDED) }
    var eyeShape by remember { mutableStateOf(QrEyeShape.ROUNDED) }
    var errorCorrection by remember { mutableStateOf(ErrorCorrectionLevel.M) }
    var includeQuietZone by remember { mutableStateOf(true) }
    var caption by remember { mutableStateOf("") }

    // Center Logo States (strictly user-uploaded, NEVER auto-inserted)
    var centerLogoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var logoSizeFraction by remember { mutableFloatStateOf(0.20f) }
    var logoShape by remember { mutableStateOf(QrLogoShape.ROUNDED_SQUARE) }
    var lastHapticLogoStep by remember { mutableIntStateOf(20) }

    // Custom HEX Color Picker Modal State
    var activeHexTarget by remember { mutableStateOf<HexColorTarget?>(null) }

    // Scanner States
    var scannedResult by remember { mutableStateOf<String?>(null) }
    var scanError by remember { mutableStateOf<String?>(null) }

    // Gallery Logo Uploader
    val logoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                } catch (_: Exception) {
                    null
                }
            }
            if (loaded != null) {
                centerLogoBitmap = loaded
                AuraHaptics.performConfirmAction(view, context, hapticEnabled)
                Toast.makeText(context, "Center logo added (High error correction enabled)", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Could not load selected image", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Gallery QR Decoder
    val galleryQrScanLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val decoded = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val bmp = BitmapFactory.decodeStream(stream) ?: return@use null
                        QrCodeEngine.decodeQrFromBitmap(bmp)
                    }
                } catch (_: Exception) {
                    null
                }
            }
            if (decoded != null) {
                scannedResult = decoded
                scanError = null
                AuraHaptics.performConfirmAction(view, context, hapticEnabled)
            } else {
                scannedResult = null
                scanError = "No valid QR code found in the selected image. Try a sharper or well-lit image."
            }
        }
    }

    // Camera Snapshot QR Decoder (uses system camera activity — no extra CAMERA permission needed)
    val cameraQrScanLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bmp ->
        if (bmp == null) return@rememberLauncherForActivityResult
        scope.launch {
            val decoded = withContext(Dispatchers.IO) {
                QrCodeEngine.decodeQrFromBitmap(bmp)
            }
            if (decoded != null) {
                scannedResult = decoded
                scanError = null
                AuraHaptics.performConfirmAction(view, context, hapticEnabled)
            } else {
                scannedResult = null
                scanError = "Could not detect a QR code in the snapshot. Move closer and ensure clear focus."
            }
        }
    }

    val payload = remember(
        selectedType,
        textValue, urlValue, phoneValue,
        smsPhone, smsMessage,
        emailAddress, emailSubject, emailBody,
        wifiSsid, wifiPassword, wifiEncryption, wifiHidden,
        contactName, contactPhone, contactEmail, contactOrg, contactAddress,
        waPhone, waMessage,
        upiId, upiPayeeName, upiAmount, upiNote
    ) {
        when (selectedType) {
            QrContentType.TEXT -> QrCodeEngine.buildTextPayload(textValue)
            QrContentType.URL -> QrCodeEngine.buildUrlPayload(urlValue)
            QrContentType.PHONE -> QrCodeEngine.buildPhonePayload(phoneValue)
            QrContentType.SMS -> QrCodeEngine.buildSmsPayload(smsPhone, smsMessage)
            QrContentType.EMAIL -> QrCodeEngine.buildEmailPayload(emailAddress, emailSubject, emailBody)
            QrContentType.WIFI -> QrCodeEngine.buildWifiPayload(wifiSsid, wifiPassword, wifiEncryption, wifiHidden)
            QrContentType.CONTACT -> QrCodeEngine.buildContactPayload(contactName, contactPhone, contactEmail, contactOrg, contactAddress)
            QrContentType.WHATSAPP -> QrCodeEngine.buildWhatsAppPayload(waPhone, waMessage)
            QrContentType.PAYMENT_UPI -> QrCodeEngine.buildUpiPaymentPayload(upiId, upiPayeeName, upiAmount, upiNote)
        }
    }

    val styleConfig = remember(
        fgColor, fgGradientEnabled, fgGradientEnd,
        bgColor, bgGradientEnabled, bgGradientEnd,
        customEyesEnabled, eyeOuterColor, eyeInnerColor,
        dotStyle, eyeShape, errorCorrection, includeQuietZone, caption,
        centerLogoBitmap, logoSizeFraction, logoShape
    ) {
        QrStyleConfig(
            foregroundColor = fgColor,
            foregroundGradientEnd = if (fgGradientEnabled) fgGradientEnd else null,
            backgroundColor = bgColor,
            backgroundGradientEnd = if (bgGradientEnabled) bgGradientEnd else null,
            eyeOuterColor = if (customEyesEnabled) eyeOuterColor else null,
            eyeInnerColor = if (customEyesEnabled) eyeInnerColor else null,
            eyeShape = eyeShape,
            dotStyle = dotStyle,
            errorCorrection = errorCorrection,
            includeQuietZone = includeQuietZone,
            caption = caption,
            logoBitmap = centerLogoBitmap,
            logoSizeFraction = logoSizeFraction,
            logoShape = logoShape
        )
    }

    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(payload, styleConfig) {
        qrBitmap = if (payload.isBlank()) {
            null
        } else {
            withContext(Dispatchers.Default) {
                QrCodeEngine.generateQrBitmap(payload = payload, sizePx = 880, style = styleConfig)
            }
        }
    }

    fun copyToClipboard(label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        AuraHaptics.performTapConfirm(view, context, hapticEnabled)
        Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bgBottom)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("qr_generator_screen")
    ) {
        // Compact Top App Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.surface)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("qr_close_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = palette.textPrimary)
                }
                Spacer(modifier = Modifier.width(4.dp))
                Column {
                    Text(
                        text = "QR Code Studio",
                        color = palette.textPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Templates • Custom Colors • Center Logo • Offline",
                        color = palette.primaryAccent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            IconButton(
                onClick = {
                    fgColor = android.graphics.Color.BLACK
                    fgGradientEnabled = false
                    bgColor = android.graphics.Color.WHITE
                    bgGradientEnabled = false
                    customEyesEnabled = false
                    dotStyle = QrDotStyle.ROUNDED
                    eyeShape = QrEyeShape.ROUNDED
                    errorCorrection = ErrorCorrectionLevel.M
                    includeQuietZone = true
                    caption = ""
                    centerLogoBitmap = null
                    logoSizeFraction = 0.20f
                    logoShape = QrLogoShape.ROUNDED_SQUARE
                    activeTemplateId = null
                    AuraHaptics.performTapConfirm(view, context, hapticEnabled)
                    Toast.makeText(context, "QR style reset to default", Toast.LENGTH_SHORT).show()
                }
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "Reset QR style", tint = palette.textSecondary)
            }
        }

        // Studio Navigation Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.surface)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            QrStudioTab.entries.forEach { tab ->
                val selected = activeTab == tab
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) palette.primaryAccent else palette.surfaceElevated,
                    border = BorderStroke(1.dp, if (selected) palette.primaryAccent else palette.borderSubtle),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            activeTab = tab
                            AuraHaptics.performTapConfirm(view, context, hapticEnabled)
                        }
                        .testTag("qr_tab_${tab.name}")
                ) {
                    Text(
                        text = tab.label,
                        color = if (selected) palette.onAccent else palette.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }

        // Main Scrollable Studio Body
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Live QR Preview Card (always visible on generator tabs)
            if (activeTab != QrStudioTab.SCAN) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val bmp = qrBitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Generated QR Preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(210.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(1.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                                    .testTag("qr_preview_image")
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "${selectedType.label} • EC ${styleConfig.effectiveErrorCorrection().name}" +
                                    if (centerLogoBitmap != null) " • Logo Ready" else "",
                                color = palette.textSecondary,
                                fontSize = 11.sp
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(168.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.surfaceElevated)
                                    .border(1.dp, palette.borderSubtle, RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(12.dp)
                                ) {
                                    Icon(
                                        Icons.Default.QrCode2,
                                        contentDescription = null,
                                        tint = palette.primaryAccent,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Enter content to generate QR",
                                        color = palette.textSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Action Bar: Save PNG | Share | Copy
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                enabled = qrBitmap != null,
                                onClick = {
                                    val target = qrBitmap ?: return@Button
                                    scope.launch {
                                        val savedPath = withContext(Dispatchers.IO) {
                                            QrCodeEngine.saveQrToDeviceGallery(context, target, "AuraQR_${selectedType.name}")
                                        }
                                        if (savedPath != null) {
                                            AuraHaptics.performConfirmAction(view, context, hapticEnabled)
                                            Toast.makeText(context, "Saved PNG: $savedPath", Toast.LENGTH_LONG).show()
                                        } else {
                                            Toast.makeText(context, "Failed to save QR image", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.primaryAccent,
                                    contentColor = palette.onAccent
                                ),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .testTag("qr_save_button")
                            ) {
                                Icon(Icons.Default.Download, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Save", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }

                            OutlinedButton(
                                enabled = qrBitmap != null,
                                onClick = {
                                    val target = qrBitmap ?: return@OutlinedButton
                                    AuraHaptics.performTapConfirm(view, context, hapticEnabled)
                                    val ok = QrCodeEngine.shareQrBitmap(context, target, "Aura QR (${selectedType.label})")
                                    if (!ok) {
                                        Toast.makeText(context, "Unable to open share sheet", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .testTag("qr_share_button")
                            ) {
                                Icon(Icons.Default.Share, null, tint = palette.textPrimary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Share", color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                            }

                            OutlinedButton(
                                enabled = payload.isNotBlank(),
                                onClick = { copyToClipboard("QR Content", payload) },
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(0.9f)
                                    .height(42.dp)
                                    .testTag("qr_copy_payload_button")
                            ) {
                                Icon(Icons.Default.ContentCopy, null, tint = palette.textPrimary, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Copy", color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            when (activeTab) {
                // ==========================================================
                // TAB 1: PROFESSIONAL TEMPLATES (11 Presets)
                // ==========================================================
                QrStudioTab.TEMPLATES -> {
                    QrSectionCard(
                        title = "Professional QR Templates",
                        subtitle = "Tap any template to apply its layout & colors — customize freely afterward",
                        palette = palette
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            QrCodeEngine.PROFESSIONAL_TEMPLATES.chunked(2).forEach { rowTemplates ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowTemplates.forEach { tpl ->
                                        val isSelected = activeTemplateId == tpl.id
                                        val fgStart = Color(tpl.style.foregroundColor)
                                        val fgEnd = Color(tpl.style.foregroundGradientEnd ?: tpl.style.foregroundColor)
                                        val bgStart = Color(tpl.style.backgroundColor)
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = palette.surfaceElevated,
                                            border = BorderStroke(
                                                width = if (isSelected) 1.6.dp else 1.dp,
                                                color = if (isSelected) palette.primaryAccent else palette.borderSubtle
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable {
                                                    activeTemplateId = tpl.id
                                                    selectedType = tpl.contentType
                                                    fgColor = tpl.style.foregroundColor
                                                    fgGradientEnabled = tpl.style.foregroundGradientEnd != null
                                                    if (tpl.style.foregroundGradientEnd != null) {
                                                        fgGradientEnd = tpl.style.foregroundGradientEnd
                                                    }
                                                    bgColor = tpl.style.backgroundColor
                                                    bgGradientEnabled = tpl.style.backgroundGradientEnd != null
                                                    if (tpl.style.backgroundGradientEnd != null) {
                                                        bgGradientEnd = tpl.style.backgroundGradientEnd
                                                    }
                                                    customEyesEnabled = tpl.style.eyeOuterColor != null || tpl.style.eyeInnerColor != null
                                                    if (tpl.style.eyeOuterColor != null) eyeOuterColor = tpl.style.eyeOuterColor
                                                    if (tpl.style.eyeInnerColor != null) eyeInnerColor = tpl.style.eyeInnerColor
                                                    eyeShape = tpl.style.eyeShape
                                                    dotStyle = tpl.style.dotStyle
                                                    errorCorrection = tpl.style.errorCorrection
                                                    if (caption.isBlank()) caption = tpl.defaultCaption
                                                    AuraHaptics.performConfirmAction(view, context, hapticEnabled)
                                                    Toast.makeText(context, "Applied ${tpl.title}", Toast.LENGTH_SHORT).show()
                                                }
                                                .testTag("qr_template_${tpl.id}")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(bgStart)
                                                        .border(1.dp, palette.borderSubtle, RoundedCornerShape(8.dp)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(20.dp)
                                                            .clip(RoundedCornerShape(4.dp))
                                                            .background(Brush.linearGradient(listOf(fgStart, fgEnd)))
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = tpl.title,
                                                        color = palette.textPrimary,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = tpl.subtitle,
                                                        color = palette.textSecondary,
                                                        fontSize = 10.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (rowTemplates.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                // ==========================================================
                // TAB 2: CONTENT FORMATS (9 Real Offline Builders)
                // ==========================================================
                QrStudioTab.CONTENT -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        QrContentType.entries.forEach { type ->
                            val selected = selectedType == type
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) palette.primaryAccent.copy(alpha = 0.16f) else palette.surface,
                                border = BorderStroke(1.dp, if (selected) palette.primaryAccent else palette.borderSubtle),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        selectedType = type
                                        AuraHaptics.performTapConfirm(view, context, hapticEnabled)
                                    }
                                    .testTag("qr_type_${type.name}")
                            ) {
                                Text(
                                    text = type.label,
                                    color = if (selected) palette.primaryAccent else palette.textSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }

                    QrSectionCard(
                        title = "${selectedType.label} Details",
                        subtitle = "Enter the data to encode inside your QR code",
                        palette = palette
                    ) {
                        when (selectedType) {
                            QrContentType.TEXT -> {
                                QrThemedTextField(
                                    value = textValue,
                                    onValueChange = { textValue = it },
                                    label = "Text or Note",
                                    placeholder = "Enter any text...",
                                    singleLine = false,
                                    palette = palette,
                                    modifier = Modifier.testTag("qr_input_text")
                                )
                            }
                            QrContentType.URL -> {
                                QrThemedTextField(
                                    value = urlValue,
                                    onValueChange = { urlValue = it },
                                    label = "Website / Social URL",
                                    placeholder = "https://example.com",
                                    palette = palette,
                                    modifier = Modifier.testTag("qr_input_url")
                                )
                            }
                            QrContentType.PHONE -> {
                                QrThemedTextField(
                                    value = phoneValue,
                                    onValueChange = { phoneValue = it },
                                    label = "Phone Number",
                                    placeholder = "+91 9876543210",
                                    palette = palette,
                                    modifier = Modifier.testTag("qr_input_phone")
                                )
                            }
                            QrContentType.SMS -> {
                                QrThemedTextField(
                                    value = smsPhone,
                                    onValueChange = { smsPhone = it },
                                    label = "Recipient Phone Number",
                                    placeholder = "+91 9876543210",
                                    palette = palette,
                                    modifier = Modifier.testTag("qr_input_sms_phone")
                                )
                                QrThemedTextField(
                                    value = smsMessage,
                                    onValueChange = { smsMessage = it },
                                    label = "SMS Message (optional)",
                                    placeholder = "Hello...",
                                    singleLine = false,
                                    palette = palette
                                )
                            }
                            QrContentType.EMAIL -> {
                                QrThemedTextField(
                                    value = emailAddress,
                                    onValueChange = { emailAddress = it },
                                    label = "Email Address",
                                    placeholder = "name@example.com",
                                    palette = palette,
                                    modifier = Modifier.testTag("qr_input_email")
                                )
                                QrThemedTextField(
                                    value = emailSubject,
                                    onValueChange = { emailSubject = it },
                                    label = "Subject (optional)",
                                    placeholder = "Subject",
                                    palette = palette
                                )
                                QrThemedTextField(
                                    value = emailBody,
                                    onValueChange = { emailBody = it },
                                    label = "Message (optional)",
                                    placeholder = "Email body...",
                                    singleLine = false,
                                    palette = palette
                                )
                            }
                            QrContentType.WIFI -> {
                                QrThemedTextField(
                                    value = wifiSsid,
                                    onValueChange = { wifiSsid = it },
                                    label = "Wi-Fi Network Name (SSID)",
                                    placeholder = "Home_WiFi",
                                    palette = palette,
                                    modifier = Modifier.testTag("qr_input_wifi_ssid")
                                )
                                QrThemedTextField(
                                    value = wifiPassword,
                                    onValueChange = { wifiPassword = it },
                                    label = "Wi-Fi Password",
                                    placeholder = "Password",
                                    palette = palette
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("WPA", "WEP", "Open").forEach { enc ->
                                        val selected = wifiEncryption == enc
                                        QrOptionChip(
                                            label = enc,
                                            selected = selected,
                                            palette = palette,
                                            onClick = { wifiEncryption = enc },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Hidden Network", color = palette.textPrimary, fontSize = 13.sp)
                                    Switch(
                                        checked = wifiHidden,
                                        onCheckedChange = { wifiHidden = it },
                                        colors = SwitchDefaults.colors(checkedThumbColor = palette.onAccent, checkedTrackColor = palette.primaryAccent)
                                    )
                                }
                            }
                            QrContentType.CONTACT -> {
                                QrThemedTextField(
                                    value = contactName,
                                    onValueChange = { contactName = it },
                                    label = "Full Name",
                                    placeholder = "Full Name",
                                    palette = palette,
                                    modifier = Modifier.testTag("qr_input_contact_name")
                                )
                                QrThemedTextField(
                                    value = contactPhone,
                                    onValueChange = { contactPhone = it },
                                    label = "Phone Number",
                                    placeholder = "+91 ...",
                                    palette = palette
                                )
                                QrThemedTextField(
                                    value = contactEmail,
                                    onValueChange = { contactEmail = it },
                                    label = "Email",
                                    placeholder = "email@example.com",
                                    palette = palette
                                )
                                QrThemedTextField(
                                    value = contactOrg,
                                    onValueChange = { contactOrg = it },
                                    label = "Company / Organization",
                                    placeholder = "Company",
                                    palette = palette
                                )
                                QrThemedTextField(
                                    value = contactAddress,
                                    onValueChange = { contactAddress = it },
                                    label = "Address (optional)",
                                    placeholder = "City, Country",
                                    palette = palette
                                )
                            }
                            QrContentType.WHATSAPP -> {
                                QrThemedTextField(
                                    value = waPhone,
                                    onValueChange = { waPhone = it },
                                    label = "WhatsApp Number (with country code)",
                                    placeholder = "919876543210",
                                    palette = palette,
                                    modifier = Modifier.testTag("qr_input_wa_phone")
                                )
                                QrThemedTextField(
                                    value = waMessage,
                                    onValueChange = { waMessage = it },
                                    label = "Pre-filled Message (optional)",
                                    placeholder = "Hi, I scanned your QR code",
                                    singleLine = false,
                                    palette = palette
                                )
                            }
                            QrContentType.PAYMENT_UPI -> {
                                QrThemedTextField(
                                    value = upiId,
                                    onValueChange = { upiId = it },
                                    label = "UPI ID (VPA)",
                                    placeholder = "merchant@upi",
                                    palette = palette,
                                    modifier = Modifier.testTag("qr_input_upi_id")
                                )
                                QrThemedTextField(
                                    value = upiPayeeName,
                                    onValueChange = { upiPayeeName = it },
                                    label = "Payee Name",
                                    placeholder = "Shop or Personal Name",
                                    palette = palette
                                )
                                QrThemedTextField(
                                    value = upiAmount,
                                    onValueChange = { upiAmount = it },
                                    label = "Fixed Amount in INR (optional)",
                                    placeholder = "250.00",
                                    palette = palette
                                )
                                QrThemedTextField(
                                    value = upiNote,
                                    onValueChange = { upiNote = it },
                                    label = "Payment Note (optional)",
                                    placeholder = "Invoice / Reference",
                                    palette = palette
                                )
                            }
                        }

                        QrThemedTextField(
                            value = caption,
                            onValueChange = { caption = it.take(36) },
                            label = "Bottom Caption (optional)",
                            placeholder = "SCAN ME",
                            palette = palette
                        )
                    }
                }

                // ==========================================================
                // TAB 3: COLORS (Solid + Gradient FG/BG + Custom HEX + Eyes)
                // ==========================================================
                QrStudioTab.COLORS -> {
                    // Preset Professional Combinations
                    QrSectionCard(
                        title = "Preset Color Combinations",
                        subtitle = "One-tap professional high-contrast palettes",
                        palette = palette
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QrCodeEngine.COLOR_PRESETS.forEach { preset ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = palette.surfaceElevated,
                                    border = BorderStroke(1.dp, palette.borderSubtle),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            fgColor = preset.fgStart
                                            fgGradientEnabled = preset.fgEnd != null
                                            if (preset.fgEnd != null) fgGradientEnd = preset.fgEnd
                                            bgColor = preset.bgStart
                                            bgGradientEnabled = preset.bgEnd != null
                                            if (preset.bgEnd != null) bgGradientEnd = preset.bgEnd
                                            customEyesEnabled = preset.eyeOuter != null || preset.eyeInner != null
                                            if (preset.eyeOuter != null) eyeOuterColor = preset.eyeOuter
                                            if (preset.eyeInner != null) eyeInnerColor = preset.eyeInner
                                            AuraHaptics.performTapConfirm(view, context, hapticEnabled)
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(Color(preset.fgStart), Color(preset.fgEnd ?: preset.fgStart))
                                                    )
                                                )
                                                .border(2.dp, Color(preset.bgStart), CircleShape)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(preset.name, color = palette.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }

                    // Foreground Color (Solid + Gradient + Custom HEX)
                    QrSectionCard(
                        title = "QR Foreground Color",
                        subtitle = "Choose solid or linear gradient modules",
                        palette = palette
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Gradient Foreground", color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Switch(
                                checked = fgGradientEnabled,
                                onCheckedChange = {
                                    fgGradientEnabled = it
                                    AuraHaptics.performTapConfirm(view, context, hapticEnabled)
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = palette.onAccent, checkedTrackColor = palette.primaryAccent)
                            )
                        }

                        QrColorSwatchRow(
                            label = if (fgGradientEnabled) "Start Color" else "Solid Color",
                            selectedColor = fgColor,
                            swatches = listOf(
                                0xFF000000.toInt(), 0xFF0E7490.toInt(), 0xFF1E3A8A.toInt(),
                                0xFFEA580C.toInt(), 0xFF065F46.toInt(), 0xFF6D28D9.toInt(),
                                0xFFBE123C.toInt(), 0xFF1F2937.toInt()
                            ),
                            palette = palette,
                            onPickColor = { fgColor = it },
                            onOpenHex = { activeHexTarget = HexColorTarget.FG_START }
                        )

                        if (fgGradientEnabled) {
                            QrColorSwatchRow(
                                label = "Gradient End Color",
                                selectedColor = fgGradientEnd,
                                swatches = listOf(
                                    0xFF06B6D4.toInt(), 0xFF2563EB.toInt(), 0xFFF97316.toInt(),
                                    0xFF10B981.toInt(), 0xFFEC4899.toInt(), 0xFF8B5CF6.toInt(),
                                    0xFFF59E0B.toInt(), 0xFF38BDF8.toInt()
                                ),
                                palette = palette,
                                onPickColor = { fgGradientEnd = it },
                                onOpenHex = { activeHexTarget = HexColorTarget.FG_END }
                            )
                        }
                    }

                    // Background Color (Solid + Gradient + Custom HEX)
                    QrSectionCard(
                        title = "QR Background Color",
                        subtitle = "Keep strong contrast with foreground for reliable scanning",
                        palette = palette
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Gradient Background", color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Switch(
                                checked = bgGradientEnabled,
                                onCheckedChange = {
                                    bgGradientEnabled = it
                                    AuraHaptics.performTapConfirm(view, context, hapticEnabled)
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = palette.onAccent, checkedTrackColor = palette.primaryAccent)
                            )
                        }

                        QrColorSwatchRow(
                            label = if (bgGradientEnabled) "Background Start" else "Solid Background",
                            selectedColor = bgColor,
                            swatches = listOf(
                                0xFFFFFFFF.toInt(), 0xFFF8FAFC.toInt(), 0xFFFFF7ED.toInt(),
                                0xFFF0FDFA.toInt(), 0xFFFAF5FF.toInt(), 0xFFFFF1F2.toInt(),
                                0xFF090D16.toInt(), 0xFF111827.toInt()
                            ),
                            palette = palette,
                            onPickColor = { bgColor = it },
                            onOpenHex = { activeHexTarget = HexColorTarget.BG_START }
                        )

                        if (bgGradientEnabled) {
                            QrColorSwatchRow(
                                label = "Background End",
                                selectedColor = bgGradientEnd,
                                swatches = listOf(
                                    0xFFF1F5F9.toInt(), 0xFFFFEDD5.toInt(), 0xFFE0F2FE.toInt(),
                                    0xFFEDE9FE.toInt(), 0xFFFCE7F3.toInt(), 0xFFECFDF5.toInt(),
                                    0xFF1E293B.toInt(), 0xFF0F172A.toInt()
                                ),
                                palette = palette,
                                onPickColor = { bgGradientEnd = it },
                                onOpenHex = { activeHexTarget = HexColorTarget.BG_END }
                            )
                        }
                    }

                    // Independent Corner Eye Colors
                    QrSectionCard(
                        title = "Corner Eye Colors",
                        subtitle = "Configure outer finder frames and inner dots independently",
                        palette = palette
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Custom Corner Eye Colors", color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Switch(
                                checked = customEyesEnabled,
                                onCheckedChange = {
                                    customEyesEnabled = it
                                    AuraHaptics.performTapConfirm(view, context, hapticEnabled)
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = palette.onAccent, checkedTrackColor = palette.primaryAccent)
                            )
                        }

                        if (customEyesEnabled) {
                            QrColorSwatchRow(
                                label = "Outer Frame Color",
                                selectedColor = eyeOuterColor,
                                swatches = listOf(
                                    0xFF000000.toInt(), 0xFF0E7490.toInt(), 0xFF1E3A8A.toInt(),
                                    0xFFEA580C.toInt(), 0xFF065F46.toInt(), 0xFF6D28D9.toInt(),
                                    0xFFBE123C.toInt(), 0xFF92400E.toInt()
                                ),
                                palette = palette,
                                onPickColor = { eyeOuterColor = it },
                                onOpenHex = { activeHexTarget = HexColorTarget.EYE_OUTER }
                            )
                            QrColorSwatchRow(
                                label = "Inner Pupil Color",
                                selectedColor = eyeInnerColor,
                                swatches = listOf(
                                    0xFF06B6D4.toInt(), 0xFF2563EB.toInt(), 0xFFF97316.toInt(),
                                    0xFF10B981.toInt(), 0xFF8B5CF6.toInt(), 0xFFF43F5E.toInt(),
                                    0xFFD97706.toInt(), 0xFF111827.toInt()
                                ),
                                palette = palette,
                                onPickColor = { eyeInnerColor = it },
                                onOpenHex = { activeHexTarget = HexColorTarget.EYE_INNER }
                            )
                        }
                    }
                }

                // ==========================================================
                // TAB 4: MODULE & CORNER EYE STYLES
                // ==========================================================
                QrStudioTab.STYLE -> {
                    QrSectionCard(
                        title = "QR Module Style",
                        subtitle = "Shape of individual QR data modules",
                        palette = palette
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QrDotStyle.entries.forEach { ds ->
                                QrOptionChip(
                                    label = ds.label,
                                    selected = dotStyle == ds,
                                    palette = palette,
                                    onClick = {
                                        dotStyle = ds
                                        AuraHaptics.performTapConfirm(view, context, hapticEnabled)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    QrSectionCard(
                        title = "Corner Eye / Frame Style",
                        subtitle = "Independent shape for the three corner alignment squares",
                        palette = palette
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QrEyeShape.entries.forEach { es ->
                                QrOptionChip(
                                    label = es.label,
                                    selected = eyeShape == es,
                                    palette = palette,
                                    onClick = {
                                        eyeShape = es
                                        AuraHaptics.performTapConfirm(view, context, hapticEnabled)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    QrSectionCard(
                        title = "Scannability & Framing",
                        subtitle = "Error correction and quiet-zone margin settings",
                        palette = palette
                    ) {
                        val lockedByLogo = centerLogoBitmap != null
                        Text(
                            text = if (lockedByLogo) {
                                "Error Correction locked to High (H — 30%) while a center logo is attached."
                            } else {
                                "Error Correction Level"
                            },
                            color = palette.textSecondary,
                            fontSize = 11.sp
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                ErrorCorrectionLevel.L to "Low",
                                ErrorCorrectionLevel.M to "Med",
                                ErrorCorrectionLevel.Q to "High",
                                ErrorCorrectionLevel.H to "Max"
                            ).forEach { (ec, lbl) ->
                                val activeEc = if (lockedByLogo) ErrorCorrectionLevel.H else errorCorrection
                                QrOptionChip(
                                    label = lbl,
                                    selected = activeEc == ec,
                                    palette = palette,
                                    onClick = {
                                        if (!lockedByLogo) {
                                            errorCorrection = ec
                                            AuraHaptics.performTapConfirm(view, context, hapticEnabled)
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Quiet Zone Margin", color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text("Recommended border for instant camera detection", color = palette.textSecondary, fontSize = 11.sp)
                            }
                            Switch(
                                checked = includeQuietZone,
                                onCheckedChange = { includeQuietZone = it },
                                colors = SwitchDefaults.colors(checkedThumbColor = palette.onAccent, checkedTrackColor = palette.primaryAccent)
                            )
                        }
                    }
                }

                // ==========================================================
                // TAB 5: INDEPENDENT CENTER LOGO UPLOAD
                // ==========================================================
                QrStudioTab.LOGO -> {
                    QrSectionCard(
                        title = "Center Logo Upload",
                        subtitle = "Upload your own logo from gallery — never auto-filled with random images",
                        palette = palette
                    ) {
                        val bmp = centerLogoBitmap
                        if (bmp != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.surfaceElevated)
                                    .border(1.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Uploaded center logo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(
                                            when (logoShape) {
                                                QrLogoShape.CIRCLE -> CircleShape
                                                QrLogoShape.ROUNDED_SQUARE -> RoundedCornerShape(12.dp)
                                                QrLogoShape.NONE -> RoundedCornerShape(4.dp)
                                            }
                                        )
                                        .border(1.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Custom Center Logo", color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    Text("High (H) error correction active", color = EmeraldNeon, fontSize = 11.sp)
                                }
                                IconButton(
                                    onClick = {
                                        centerLogoBitmap = null
                                        AuraHaptics.performTapConfirm(view, context, hapticEnabled)
                                        Toast.makeText(context, "Logo removed", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.testTag("qr_remove_logo_button")
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove logo", tint = RoseNeon)
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    logoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.primaryAccent,
                                    contentColor = palette.onAccent
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("qr_upload_logo_button")
                            ) {
                                Icon(Icons.Default.AddPhotoAlternate, null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    if (bmp == null) "Upload Logo from Gallery" else "Replace Logo",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }

                        // Logo Size Slider with discrete haptic step ticks
                        val sizePercent = (logoSizeFraction * 100f).roundToInt()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Logo Size", color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                "$sizePercent%",
                                color = palette.primaryAccent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Slider(
                            value = logoSizeFraction,
                            onValueChange = { next ->
                                logoSizeFraction = next
                                val bucket = (next * 100f).roundToInt()
                                if (bucket != lastHapticLogoStep) {
                                    lastHapticLogoStep = bucket
                                    AuraHaptics.performStepTick(view, context, hapticEnabled)
                                }
                            },
                            valueRange = 0.14f..0.26f,
                            colors = SliderDefaults.colors(
                                thumbColor = palette.primaryAccent,
                                activeTrackColor = palette.primaryAccent,
                                inactiveTrackColor = palette.borderSubtle
                            )
                        )

                        Text("Logo Background Shape", color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QrLogoShape.entries.forEach { ls ->
                                QrOptionChip(
                                    label = ls.label,
                                    selected = logoShape == ls,
                                    palette = palette,
                                    onClick = {
                                        logoShape = ls
                                        AuraHaptics.performTapConfirm(view, context, hapticEnabled)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // ==========================================================
                // TAB 6: OFFLINE QR SCANNER (Camera Snapshot + Gallery Image)
                // ==========================================================
                QrStudioTab.SCAN -> {
                    QrSectionCard(
                        title = "Scan QR Code Offline",
                        subtitle = "Decode QR codes from camera snapshot or device gallery",
                        palette = palette
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    scanError = null
                                    try {
                                        cameraQrScanLauncher.launch(null)
                                    } catch (_: Exception) {
                                        scanError = "Camera app unavailable on this device."
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.primaryAccent,
                                    contentColor = palette.onAccent
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("qr_scan_camera_button")
                            ) {
                                Icon(Icons.Default.CameraAlt, null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Camera Scan", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }

                            OutlinedButton(
                                onClick = {
                                    scanError = null
                                    galleryQrScanLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("qr_scan_gallery_button")
                            ) {
                                Icon(Icons.Default.Image, null, tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("From Gallery", color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                            }
                        }

                        scanError?.let { err ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = RoseNeon.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, RoseNeon.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = err,
                                    color = RoseNeon,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        scannedResult?.let { result ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.surfaceElevated,
                                border = BorderStroke(1.dp, EmeraldNeon.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("qr_scan_result_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "SCANNED RESULT",
                                        color = EmeraldNeon,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    Text(
                                        text = result,
                                        color = palette.textPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = { copyToClipboard("Scanned QR", result) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = palette.primaryAccent,
                                                contentColor = palette.onAccent
                                            ),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text("Copy", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }

                                        val lower = result.lowercase()
                                        if (lower.startsWith("http://") || lower.startsWith("https://") ||
                                            lower.startsWith("tel:") || lower.startsWith("mailto:") ||
                                            lower.startsWith("upi://") || lower.startsWith("smsto:")
                                        ) {
                                            OutlinedButton(
                                                onClick = {
                                                    try {
                                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(result)))
                                                    } catch (_: Exception) {
                                                        Toast.makeText(context, "No app available to open this link", Toast.LENGTH_SHORT).show()
                                                    }
                                                },
                                                border = BorderStroke(1.dp, palette.borderSubtle),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.AutoMirrored.Filled.OpenInNew, null, tint = palette.textPrimary, modifier = Modifier.size(15.dp))
                                                Spacer(modifier = Modifier.width(5.dp))
                                                Text("Open", color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    // Custom HEX Color Picker Dialog
    activeHexTarget?.let { target ->
        val initialInt = when (target) {
            HexColorTarget.FG_START -> fgColor
            HexColorTarget.FG_END -> fgGradientEnd
            HexColorTarget.BG_START -> bgColor
            HexColorTarget.BG_END -> bgGradientEnd
            HexColorTarget.EYE_OUTER -> eyeOuterColor
            HexColorTarget.EYE_INNER -> eyeInnerColor
        }
        HexColorPickerDialog(
            title = target.label,
            initialColorInt = initialInt,
            palette = palette,
            onApply = { chosen ->
                when (target) {
                    HexColorTarget.FG_START -> fgColor = chosen
                    HexColorTarget.FG_END -> fgGradientEnd = chosen
                    HexColorTarget.BG_START -> bgColor = chosen
                    HexColorTarget.BG_END -> bgGradientEnd = chosen
                    HexColorTarget.EYE_OUTER -> eyeOuterColor = chosen
                    HexColorTarget.EYE_INNER -> eyeInnerColor = chosen
                }
                AuraHaptics.performConfirmAction(view, context, hapticEnabled)
                activeHexTarget = null
            },
            onDismiss = { activeHexTarget = null }
        )
    }
}

@Composable
private fun QrSectionCard(
    title: String,
    subtitle: String,
    palette: AuraPalette,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column {
                Text(title, color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = palette.textSecondary, fontSize = 11.sp)
            }
            content()
        }
    }
}

@Composable
private fun QrThemedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    palette: AuraPalette,
    singleLine: Boolean = true,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 12.sp) },
        placeholder = { Text(placeholder, color = palette.textTertiary, fontSize = 12.sp) },
        singleLine = singleLine,
        maxLines = if (singleLine) 1 else 4,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = palette.primaryAccent,
            unfocusedBorderColor = palette.borderSubtle,
            focusedContainerColor = palette.surfaceElevated,
            unfocusedContainerColor = palette.surfaceElevated,
            focusedTextColor = palette.textPrimary,
            unfocusedTextColor = palette.textPrimary,
            focusedLabelColor = palette.primaryAccent,
            unfocusedLabelColor = palette.textSecondary,
            cursorColor = palette.primaryAccent
        ),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
private fun QrOptionChip(
    label: String,
    selected: Boolean,
    palette: AuraPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) palette.primaryAccent.copy(alpha = 0.16f) else palette.surfaceElevated,
        border = BorderStroke(1.dp, if (selected) palette.primaryAccent else palette.borderSubtle),
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (selected) palette.primaryAccent else palette.textSecondary,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QrColorSwatchRow(
    label: String,
    selectedColor: Int,
    swatches: List<Int>,
    palette: AuraPalette,
    onPickColor: (Int) -> Unit,
    onOpenHex: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = palette.surfaceElevated,
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenHex)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(Color(selectedColor))
                            .border(1.dp, palette.borderSubtle, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = QrCodeEngine.toHexColor(selectedColor),
                        color = palette.textPrimary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(Icons.Default.ColorLens, contentDescription = "Custom HEX", tint = palette.primaryAccent, modifier = Modifier.size(13.dp))
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            swatches.forEach { colorInt ->
                val isSelected = selectedColor == colorInt
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color(colorInt))
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) palette.primaryAccent else palette.borderSubtle,
                            shape = CircleShape
                        )
                        .clickable { onPickColor(colorInt) },
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        val lum = (0.299 * android.graphics.Color.red(colorInt) +
                            0.587 * android.graphics.Color.green(colorInt) +
                            0.114 * android.graphics.Color.blue(colorInt))
                        Icon(
                            Icons.Default.Check,
                            contentDescription = "Selected",
                            tint = if (lum > 145) Color.Black else Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HexColorPickerDialog(
    title: String,
    initialColorInt: Int,
    palette: AuraPalette,
    onApply: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var hexInput by remember(initialColorInt) { mutableStateOf(QrCodeEngine.toHexColor(initialColorInt)) }
    val parsedColor = remember(hexInput) { QrCodeEngine.parseHexColor(hexInput) }

    val quickCustomSwatches = listOf(
        0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0xFFEA580C.toInt(), 0xFF06B6D4.toInt(),
        0xFF1E3A8A.toInt(), 0xFF10B981.toInt(), 0xFF7C3AED.toInt(), 0xFFDC2626.toInt(),
        0xFFF59E0B.toInt(), 0xFFEC4899.toInt(), 0xFF334155.toInt(), 0xFF0F766E.toInt()
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        title = {
            Text(title, color = palette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(parsedColor ?: initialColorInt))
                            .border(1.dp, palette.borderSubtle, RoundedCornerShape(10.dp))
                    )
                    OutlinedTextField(
                        value = hexInput,
                        onValueChange = { hexInput = it.uppercase().take(9) },
                        label = { Text("HEX Color (#RRGGBB)", fontSize = 11.sp) },
                        singleLine = true,
                        isError = parsedColor == null,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.primaryAccent,
                            unfocusedBorderColor = palette.borderSubtle,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
                if (parsedColor == null) {
                    Text("Enter a valid 6-digit HEX code, e.g. #EA580C", color = RoseNeon, fontSize = 11.sp)
                }

                // Quick pick swatches inside dialog
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    quickCustomSwatches.chunked(6).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            row.forEach { c ->
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(Color(c))
                                        .border(1.dp, palette.borderSubtle, CircleShape)
                                        .clickable { hexInput = QrCodeEngine.toHexColor(c) }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = parsedColor != null,
                onClick = { parsedColor?.let(onApply) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primaryAccent,
                    contentColor = palette.onAccent
                )
            ) {
                Text("Apply", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.textSecondary)
            }
        }
    )
}
