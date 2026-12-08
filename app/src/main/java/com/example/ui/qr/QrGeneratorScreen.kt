package com.example.ui.qr

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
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
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.qr.QrCodeEngine
import com.example.qr.QrContentType
import com.example.qr.QrDotStyle
import com.example.qr.QrStyleConfig
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CyanBright
import com.example.ui.theme.CyanNeon
import com.example.ui.theme.EmeraldNeon
import com.example.ui.theme.LocalAuraPalette
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RoseNeon
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletNeon
import com.example.util.AuraHaptics
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

    var activeTab by remember { mutableStateOf("generate") } // "generate" | "scan"
    var contentType by remember { mutableStateOf(QrContentType.TEXT) }

    // Content inputs
    var plainText by remember { mutableStateOf("") }
    var websiteUrl by remember { mutableStateOf("") }
    var phoneNumber by remember { mutableStateOf("") }
    var emailTo by remember { mutableStateOf("") }
    var emailSubject by remember { mutableStateOf("") }
    var emailBody by remember { mutableStateOf("") }
    var wifiSsid by remember { mutableStateOf("") }
    var wifiPass by remember { mutableStateOf("") }
    var wifiEnc by remember { mutableStateOf("WPA") }
    var wifiHidden by remember { mutableStateOf(false) }
    var contactName by remember { mutableStateOf("") }
    var contactPhone by remember { mutableStateOf("") }
    var contactEmail by remember { mutableStateOf("") }
    var contactOrg by remember { mutableStateOf("") }
    var contactAddress by remember { mutableStateOf("") }

    // Style options
    var fgColorInt by remember { mutableIntStateOf(AndroidColor.BLACK) }
    var bgColorInt by remember { mutableIntStateOf(AndroidColor.WHITE) }
    var dotStyle by remember { mutableStateOf(QrDotStyle.ROUNDED) }
    var ecLevel by remember { mutableStateOf(ErrorCorrectionLevel.M) }
    var quietZone by remember { mutableStateOf(true) }
    var caption by remember { mutableStateOf("") }

    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    // Scan state
    var scannedResult by remember { mutableStateOf<String?>(null) }
    var scanError by remember { mutableStateOf<String?>(null) }

    val payload = remember(
        contentType, plainText, websiteUrl, phoneNumber,
        emailTo, emailSubject, emailBody,
        wifiSsid, wifiPass, wifiEnc, wifiHidden,
        contactName, contactPhone, contactEmail, contactOrg, contactAddress
    ) {
        when (contentType) {
            QrContentType.TEXT -> QrCodeEngine.buildTextPayload(plainText)
            QrContentType.URL -> QrCodeEngine.buildUrlPayload(websiteUrl)
            QrContentType.PHONE -> QrCodeEngine.buildPhonePayload(phoneNumber)
            QrContentType.EMAIL -> QrCodeEngine.buildEmailPayload(emailTo, emailSubject, emailBody)
            QrContentType.WIFI -> QrCodeEngine.buildWifiPayload(wifiSsid, wifiPass, wifiEnc, wifiHidden)
            QrContentType.CONTACT -> QrCodeEngine.buildContactPayload(
                fullName = contactName,
                phone = contactPhone,
                email = contactEmail,
                organization = contactOrg,
                address = contactAddress
            )
        }
    }

    val styleConfig = remember(fgColorInt, bgColorInt, dotStyle, ecLevel, quietZone, caption) {
        QrStyleConfig(
            foregroundColor = fgColorInt,
            backgroundColor = bgColorInt,
            dotStyle = dotStyle,
            errorCorrection = ecLevel,
            includeQuietZone = quietZone,
            caption = caption
        )
    }

    LaunchedEffect(payload, styleConfig) {
        previewBitmap = if (payload.isBlank()) {
            null
        } else {
            withContext(Dispatchers.Default) {
                QrCodeEngine.generateQrBitmap(payload = payload, sizePx = 760, style = styleConfig)
            }
        }
    }

    val galleryScannerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            scanError = null
            val decoded = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        val bmp = BitmapFactory.decodeStream(input)
                        bmp?.let { QrCodeEngine.decodeQrFromBitmap(it) }
                    }
                } catch (_: Exception) {
                    null
                }
            }
            if (decoded != null) {
                scannedResult = decoded
                AuraHaptics.performSettingChanged(view, context, hapticEnabled)
            } else {
                scannedResult = null
                scanError = "No QR code detected in the selected image. Try a clearer or cropped QR image."
            }
        }
    }

    val cameraSnapLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap: Bitmap? ->
        if (bitmap == null) return@rememberLauncherForActivityResult
        scope.launch {
            scanError = null
            val decoded = withContext(Dispatchers.Default) {
                QrCodeEngine.decodeQrFromBitmap(bitmap)
            }
            if (decoded != null) {
                scannedResult = decoded
                AuraHaptics.performSettingChanged(view, context, hapticEnabled)
            } else {
                scannedResult = null
                scanError = "Could not read a QR code from that photo. Hold closer or pick a crisp QR image."
            }
        }
    }

    val fgPresets = remember {
        listOf(
            "Black" to AndroidColor.BLACK,
            "Navy" to AndroidColor.parseColor("#0F172A"),
            "Cyan" to AndroidColor.parseColor("#007EA7"),
            "Emerald" to AndroidColor.parseColor("#047857"),
            "Violet" to AndroidColor.parseColor("#6D28D9"),
            "Crimson" to AndroidColor.parseColor("#BE123C")
        )
    }

    val bgPresets = remember {
        listOf(
            "White" to AndroidColor.WHITE,
            "Ice" to AndroidColor.parseColor("#ECFEFF"),
            "Cream" to AndroidColor.parseColor("#FFFBEB"),
            "Dark" to AndroidColor.parseColor("#0F172A")
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bgBottom)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("qr_screen_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = TextPrimary
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "QR Code Studio",
                    color = TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Offline QR generator, customization & image scanner",
                    color = TextSecondary,
                    fontSize = 11.sp
                )
            }
            Icon(
                imageVector = Icons.Default.QrCode2,
                contentDescription = null,
                tint = CyanNeon,
                modifier = Modifier.size(26.dp)
            )
        }

        // Top Mode Switcher: Generate | Scan
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(SurfaceDark)
                .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            QrSegmentTab(
                label = "Generate QR",
                icon = Icons.Default.QrCode2,
                selected = activeTab == "generate",
                onClick = { activeTab = "generate" },
                modifier = Modifier
                    .weight(1f)
                    .testTag("qr_tab_generate")
            )
            QrSegmentTab(
                label = "Scan QR",
                icon = Icons.Default.QrCodeScanner,
                selected = activeTab == "scan",
                onClick = { activeTab = "scan" },
                modifier = Modifier
                    .weight(1f)
                    .testTag("qr_tab_scan")
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (activeTab == "generate") {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Content Type Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (type in QrContentType.entries) {
                        FilterChip(
                            selected = contentType == type,
                            onClick = { contentType = type },
                            label = { Text(type.label, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanNeon.copy(alpha = 0.22f),
                                selectedLabelColor = CyanBright
                            ),
                            modifier = Modifier.testTag("qr_type_${type.name.lowercase()}")
                        )
                    }
                }

                // Live QR Preview Card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SurfaceDark,
                    border = BorderStroke(1.dp, CyanNeon.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val bmp = previewBitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Generated QR Code",
                                modifier = Modifier
                                    .size(220.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, BorderSubtle, RoundedCornerShape(12.dp))
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = {
                                        scope.launch {
                                            val hiRes = withContext(Dispatchers.Default) {
                                                QrCodeEngine.generateQrBitmap(payload, 1080, styleConfig)
                                            }
                                            val savedPath = hiRes?.let {
                                                withContext(Dispatchers.IO) {
                                                    QrCodeEngine.saveQrToDeviceGallery(
                                                        context,
                                                        it,
                                                        "AuraQR_${contentType.label}"
                                                    )
                                                }
                                            }
                                            if (savedPath != null) {
                                                AuraHaptics.performSettingChanged(view, context, hapticEnabled)
                                                statusMessage = "Saved to $savedPath"
                                                Toast.makeText(context, "QR saved to gallery", Toast.LENGTH_SHORT).show()
                                            } else {
                                                statusMessage = "Failed to save QR image."
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = CyanNeon,
                                        contentColor = ObsidianBg
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("qr_save_button")
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Save PNG", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }

                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            val hiRes = withContext(Dispatchers.Default) {
                                                QrCodeEngine.generateQrBitmap(payload, 1080, styleConfig)
                                            }
                                            val shared = hiRes?.let {
                                                withContext(Dispatchers.IO) {
                                                    QrCodeEngine.shareQrBitmap(context, it, "Aura QR - ${contentType.label}")
                                                }
                                            } ?: false
                                            if (shared) {
                                                AuraHaptics.performTapConfirm(view, context, hapticEnabled)
                                            } else {
                                                Toast.makeText(context, "Could not share QR image", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    border = BorderStroke(1.dp, VioletNeon.copy(alpha = 0.7f)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("qr_share_button")
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null, tint = VioletNeon, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Share", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(170.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(SurfaceElevated)
                                    .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Default.QrCode2,
                                        contentDescription = null,
                                        tint = TextSecondary,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Enter details below",
                                        color = TextSecondary,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }

                        statusMessage?.let { msg ->
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(text = msg, color = EmeraldNeon, fontSize = 11.sp)
                        }
                    }
                }

                // Dynamic Form Inputs per QR Type
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceDark,
                    border = BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "${contentType.label} Details",
                            color = CyanBright,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        when (contentType) {
                            QrContentType.TEXT -> {
                                OutlinedTextField(
                                    value = plainText,
                                    onValueChange = { plainText = it },
                                    label = { Text("Enter text or note") },
                                    minLines = 2,
                                    maxLines = 5,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("qr_input_text")
                                )
                            }
                            QrContentType.URL -> {
                                OutlinedTextField(
                                    value = websiteUrl,
                                    onValueChange = { websiteUrl = it },
                                    label = { Text("Website URL (e.g. example.com)") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("qr_input_url")
                                )
                            }
                            QrContentType.PHONE -> {
                                OutlinedTextField(
                                    value = phoneNumber,
                                    onValueChange = { phoneNumber = it },
                                    label = { Text("Phone Number (with country code)") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("qr_input_phone")
                                )
                            }
                            QrContentType.EMAIL -> {
                                OutlinedTextField(
                                    value = emailTo,
                                    onValueChange = { emailTo = it },
                                    label = { Text("Recipient Email") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = emailSubject,
                                    onValueChange = { emailSubject = it },
                                    label = { Text("Subject (Optional)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = emailBody,
                                    onValueChange = { emailBody = it },
                                    label = { Text("Message Body (Optional)") },
                                    minLines = 2,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            QrContentType.WIFI -> {
                                OutlinedTextField(
                                    value = wifiSsid,
                                    onValueChange = { wifiSsid = it },
                                    label = { Text("Wi-Fi Network Name (SSID)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("WPA", "WEP", "None").forEach { sec ->
                                        FilterChip(
                                            selected = wifiEnc == sec,
                                            onClick = { wifiEnc = sec },
                                            label = { Text(sec, fontSize = 12.sp) }
                                        )
                                    }
                                }
                                if (wifiEnc != "None") {
                                    OutlinedTextField(
                                        value = wifiPass,
                                        onValueChange = { wifiPass = it },
                                        label = { Text("Wi-Fi Password") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Hidden Network", color = TextPrimary, fontSize = 13.sp)
                                    Switch(
                                        checked = wifiHidden,
                                        onCheckedChange = { wifiHidden = it },
                                        colors = SwitchDefaults.colors(checkedTrackColor = CyanNeon)
                                    )
                                }
                            }
                            QrContentType.CONTACT -> {
                                OutlinedTextField(
                                    value = contactName,
                                    onValueChange = { contactName = it },
                                    label = { Text("Full Name *") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = contactPhone,
                                    onValueChange = { contactPhone = it },
                                    label = { Text("Mobile Number") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = contactEmail,
                                    onValueChange = { contactEmail = it },
                                    label = { Text("Email") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = contactOrg,
                                    onValueChange = { contactOrg = it },
                                    label = { Text("Business / Organization") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = contactAddress,
                                    onValueChange = { contactAddress = it },
                                    label = { Text("Address") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                // Style & Color Customization Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceDark,
                    border = BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Color & Style Customization",
                            color = VioletNeon,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Text("QR Foreground Color", color = TextSecondary, fontSize = 11.sp)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            fgPresets.forEach { (name, col) ->
                                val selected = fgColorInt == col
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.clickable { fgColorInt = col }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(Color(col))
                                            .border(
                                                width = if (selected) 3.dp else 1.dp,
                                                color = if (selected) CyanNeon else BorderSubtle,
                                                shape = CircleShape
                                            )
                                    )
                                    Text(name, color = TextSecondary, fontSize = 10.sp)
                                }
                            }
                        }

                        Text("Background Color", color = TextSecondary, fontSize = 11.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            bgPresets.forEach { (name, col) ->
                                val selected = bgColorInt == col
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.clickable {
                                        bgColorInt = col
                                        if (col == AndroidColor.parseColor("#0F172A") && fgColorInt == AndroidColor.BLACK) {
                                            fgColorInt = AndroidColor.parseColor("#22D3EE")
                                        }
                                    }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(Color(col))
                                            .border(
                                                width = if (selected) 3.dp else 1.dp,
                                                color = if (selected) CyanNeon else BorderSubtle,
                                                shape = CircleShape
                                            )
                                    )
                                    Text(name, color = TextSecondary, fontSize = 10.sp)
                                }
                            }
                        }

                        Text("Module Style", color = TextSecondary, fontSize = 11.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            QrDotStyle.entries.forEach { styleOption ->
                                FilterChip(
                                    selected = dotStyle == styleOption,
                                    onClick = { dotStyle = styleOption },
                                    label = { Text(styleOption.label, fontSize = 12.sp) }
                                )
                            }
                        }

                        Text("Error Correction", color = TextSecondary, fontSize = 11.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                ErrorCorrectionLevel.L to "Low (7%)",
                                ErrorCorrectionLevel.M to "Med (15%)",
                                ErrorCorrectionLevel.Q to "High (25%)",
                                ErrorCorrectionLevel.H to "Max (30%)"
                            ).forEach { (lvl, lbl) ->
                                FilterChip(
                                    selected = ecLevel == lvl,
                                    onClick = { ecLevel = lvl },
                                    label = { Text(lbl, fontSize = 11.sp) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = caption,
                            onValueChange = { caption = it },
                            label = { Text("Bottom Caption Label (Optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Include Quiet Border Margin", color = TextPrimary, fontSize = 13.sp)
                            Switch(
                                checked = quietZone,
                                onCheckedChange = { quietZone = it },
                                colors = SwitchDefaults.colors(checkedTrackColor = CyanNeon)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        } else {
            // SCAN QR TAB (Gallery Photo Picker + Camera Snapshot, zero CameraX bloat)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceDark,
                    border = BorderStroke(1.dp, CyanNeon.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Offline QR Code Scanner",
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Scan any QR code locally using your device's system camera snapshot or pick an image from your gallery (no background camera permissions required).",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    galleryScannerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CyanNeon,
                                    contentColor = ObsidianBg
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("qr_scan_gallery_button")
                            ) {
                                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("From Gallery", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }

                            OutlinedButton(
                                onClick = {
                                    try {
                                        cameraSnapLauncher.launch(null)
                                    } catch (_: Exception) {
                                        scanError = "Camera app unavailable on this device. Use Gallery scan instead."
                                    }
                                },
                                border = BorderStroke(1.dp, VioletNeon.copy(alpha = 0.7f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("qr_scan_camera_button")
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null, tint = VioletNeon, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Camera Snap", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }

                scanError?.let { err ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = RoseNeon.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, RoseNeon.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = err,
                            color = TextPrimary,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                scannedResult?.let { result ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SurfaceDark,
                        border = BorderStroke(1.dp, EmeraldNeon.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("qr_scan_result_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Decoded QR Result",
                                color = EmeraldNeon,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = result,
                                color = TextPrimary,
                                fontSize = 13.sp,
                                lineHeight = 18.sp
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("QR Result", result))
                                        AuraHaptics.performTapConfirm(view, context, hapticEnabled)
                                        Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = CyanNeon,
                                        contentColor = ObsidianBg
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Copy", fontWeight = FontWeight.Bold)
                                }

                                val isSafeWebUrl = result.startsWith("https://", ignoreCase = true) ||
                                    result.startsWith("http://", ignoreCase = true)
                                if (isSafeWebUrl) {
                                    OutlinedButton(
                                        onClick = {
                                            try {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(result)))
                                            } catch (_: Exception) {
                                                Toast.makeText(context, "No browser found", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Open Link")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QrSegmentTab(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (selected) CyanNeon.copy(alpha = 0.22f) else Color.Transparent
    val border = if (selected) CyanNeon.copy(alpha = 0.6f) else Color.Transparent
    Row(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) CyanBright else TextSecondary,
            modifier = Modifier.size(17.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            color = if (selected) TextPrimary else TextSecondary,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}
