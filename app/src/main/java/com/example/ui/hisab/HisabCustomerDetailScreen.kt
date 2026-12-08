package com.example.ui.hisab

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.HisabTransactionEntity
import com.example.data.preferences.AuraUiSettings
import com.example.data.repository.AuraRepository
import com.example.hisab.HisabLedgerCalculator
import com.example.hisab.HisabPdfGenerator
import com.example.hisab.HisabReminderScheduler
import com.example.hisab.HisabShareHelper
import com.example.ui.components.AuraAccentStrip
import com.example.ui.components.AuraEmptyStateCard
import com.example.ui.components.AuraPremiumCard
import com.example.ui.theme.AmberNeon
import com.example.ui.theme.BlueNeon
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CyanBright
import com.example.ui.theme.CyanNeon
import com.example.ui.theme.EmeraldNeon
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RoseNeon
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.VioletNeon
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs

@Composable
fun HisabCustomerDetailScreen(
    customerId: String,
    repository: AuraRepository,
    uiSettings: AuraUiSettings,
    onBack: () -> Unit,
    onRequestNotificationPermission: (onResult: (Boolean) -> Unit) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val allCustomers by repository.allHisabCustomers.collectAsState(initial = emptyList())
    val transactions by repository.getTransactionsForCustomer(customerId).collectAsState(initial = emptyList())
    val customer = remember(allCustomers, customerId) { allCustomers.firstOrNull { it.id == customerId } }

    BackHandler { onBack() }

    if (customer == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBg)
                .statusBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Customer not found", color = TextPrimary, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(10.dp))
                Button(onClick = onBack) { Text("Back to My Hisab") }
            }
        }
        return
    }

    val summary = remember(customer, transactions) {
        HisabLedgerCalculator.computeCustomerSummary(customer, transactions)
    }

    // Dialog states
    var showEditCustomer by remember { mutableStateOf(false) }
    var txDialogType by remember { mutableStateOf<String?>(null) }
    var editTargetTx by remember { mutableStateOf<HisabTransactionEntity?>(null) }
    var deleteTargetTx by remember { mutableStateOf<HisabTransactionEntity?>(null) }
    var postSaveTx by remember { mutableStateOf<HisabTransactionEntity?>(null) }
    var showReminderDialog by remember { mutableStateOf(false) }
    var scheduleReminderMsg by remember { mutableStateOf<String?>(null) }
    var generatedPdfFile by remember { mutableStateOf<File?>(null) }

    fun generateAndShowPdfOptions() {
        scope.launch {
            try {
                val chronological = repository.getTransactionsForCustomerChronological(customer.id)
                val file = HisabPdfGenerator.generateCustomerStatementPdf(context, customer, chronological)
                generatedPdfFile = file
            } catch (_: Exception) {
                Toast.makeText(context, "Could not generate PDF statement", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val balColor = when {
        summary.netBalancePaise > 0L -> EmeraldNeon
        summary.netBalancePaise < 0L -> RoseNeon
        else -> CyanBright
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(ObsidianBg, Color(0xFF0A1120), ObsidianBg)))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            // Top Bar
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SurfaceElevated.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, balColor.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("hisab_detail_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = customer.name,
                                color = TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${customer.phone} • ${customer.category}",
                                color = CyanBright,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = { showEditCustomer = true },
                        modifier = Modifier.testTag("hisab_detail_edit_customer_button")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit Customer", tint = CyanNeon)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Account Balance Summary Card
            AuraPremiumCard(
                accentColor = balColor,
                showBottomAccentStrip = true,
                contentPadding = PaddingValues(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = HisabLedgerCalculator.balanceStatusLabel(summary.netBalancePaise),
                            color = TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = HisabLedgerCalculator.formatRupees(abs(summary.netBalancePaise)),
                            color = balColor,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Given: ${HisabLedgerCalculator.formatRupees(summary.totalGivenPaise)}",
                            color = RoseNeon,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Received: ${HisabLedgerCalculator.formatRupees(summary.totalReceivedPaise)}",
                            color = EmeraldNeon,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (customer.address.isNotBlank() || customer.notes.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = listOfNotNull(
                            customer.address.takeIf { it.isNotBlank() },
                            customer.notes.takeIf { it.isNotBlank() }
                        ).joinToString(" • "),
                        color = TextTertiary,
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Quick Actions: PDF Statement | Send Reminder | Share Statement
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DetailChipButton(
                        label = "PDF",
                        icon = Icons.Default.PictureAsPdf,
                        accent = VioletNeon,
                        testTag = "hisab_detail_pdf_button",
                        onClick = { generateAndShowPdfOptions() },
                        modifier = Modifier.weight(1f)
                    )
                    DetailChipButton(
                        label = "Reminder",
                        icon = Icons.Default.NotificationsActive,
                        accent = AmberNeon,
                        testTag = "hisab_detail_reminder_button",
                        onClick = { showReminderDialog = true },
                        modifier = Modifier.weight(1f)
                    )
                    DetailChipButton(
                        label = "Share",
                        icon = Icons.Default.Share,
                        accent = CyanNeon,
                        testTag = "hisab_detail_share_button",
                        onClick = {
                            val txt = HisabLedgerCalculator.buildStatementShareText(customer, summary, transactions)
                            HisabShareHelper.sharePlainText(context, "My Hisab Statement - ${customer.name}", txt)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Primary Entry Buttons: Add Received Payment | Add Given Payment
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { txDialogType = HisabTransactionEntity.TYPE_RECEIVED },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldNeon, contentColor = ObsidianBg),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("hisab_add_received_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Received", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }

                Button(
                    onClick = { txDialogType = HisabTransactionEntity.TYPE_GIVEN },
                    colors = ButtonDefaults.buttonColors(containerColor = RoseNeon, contentColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("hisab_add_given_button")
                ) {
                    Icon(Icons.Default.Remove, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Given", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Transaction History (${transactions.size})",
                color = TextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            if (transactions.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    AuraEmptyStateCard(
                        icon = Icons.Default.ReceiptLong,
                        title = "No Entries Yet",
                        subtitle = "Tap Received or Given above to record your first payment entry for ${customer.name}.",
                        accentColor = CyanNeon
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 32.dp)
                ) {
                    itemsIndexed(transactions, key = { _, tx -> tx.id }) { _, tx ->
                        var txMenuOpen by remember { mutableStateOf(false) }
                        val isReceived = tx.type == HisabTransactionEntity.TYPE_RECEIVED
                        val accent = if (isReceived) EmeraldNeon else RoseNeon

                        AuraPremiumCard(
                            accentColor = accent,
                            contentPadding = PaddingValues(12.dp),
                            modifier = Modifier.testTag("hisab_tx_row_${tx.id}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AuraAccentStrip(color = accent, height = 34.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tx.description.ifBlank {
                                            if (isReceived) "Payment Received" else "Payment Given"
                                        },
                                        color = TextPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = HisabLedgerCalculator.formatDateTime(tx.timestamp),
                                        color = TextTertiary,
                                        fontSize = 11.sp
                                    )
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = (if (isReceived) "+ " else "- ") + HisabLedgerCalculator.formatRupees(tx.amountPaise),
                                        color = accent,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = if (isReceived) "Received" else "Given",
                                        color = accent.copy(alpha = 0.85f),
                                        fontSize = 10.sp
                                    )
                                }

                                Box {
                                    IconButton(
                                        onClick = { txMenuOpen = true },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(Icons.Default.MoreVert, contentDescription = "Entry options", tint = TextSecondary)
                                    }
                                    DropdownMenu(
                                        expanded = txMenuOpen,
                                        onDismissRequest = { txMenuOpen = false },
                                        modifier = Modifier.background(SurfaceElevated)
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Edit Entry", color = TextPrimary) },
                                            leadingIcon = { Icon(Icons.Default.Edit, null, tint = CyanNeon) },
                                            onClick = {
                                                txMenuOpen = false
                                                editTargetTx = tx
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Share Receipt", color = TextPrimary) },
                                            leadingIcon = { Icon(Icons.Default.Share, null, tint = EmeraldNeon) },
                                            onClick = {
                                                txMenuOpen = false
                                                val msg = HisabLedgerCalculator.buildTransactionShareMessage(
                                                    customer,
                                                    tx,
                                                    summary.netBalancePaise,
                                                    uiSettings.hisabReminderLang
                                                )
                                                HisabShareHelper.sharePlainText(context, "Payment Receipt", msg)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Delete Entry", color = RoseNeon) },
                                            leadingIcon = { Icon(Icons.Default.Delete, null, tint = RoseNeon) },
                                            onClick = {
                                                txMenuOpen = false
                                                deleteTargetTx = tx
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditCustomer) {
        AddEditCustomerDialog(
            existingCustomer = customer,
            repository = repository,
            onSaved = {
                showEditCustomer = false
                Toast.makeText(context, "Customer updated", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showEditCustomer = false }
        )
    }

    val activeTxType = txDialogType ?: editTargetTx?.type
    if (activeTxType != null) {
        AddEditTransactionDialog(
            customer = customer,
            initialType = activeTxType,
            existingTransaction = editTargetTx,
            repository = repository,
            onSaved = { savedTx ->
                val wasNew = editTargetTx == null
                txDialogType = null
                editTargetTx = null
                if (wasNew) {
                    postSaveTx = savedTx
                } else {
                    Toast.makeText(context, "Entry updated", Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = {
                txDialogType = null
                editTargetTx = null
            }
        )
    }

    postSaveTx?.let { savedTx ->
        PostTransactionActionDialog(
            customer = customer,
            transaction = savedTx,
            updatedBalancePaise = summary.netBalancePaise,
            defaultLanguage = uiSettings.hisabReminderLang,
            onShareInfo = {
                val msg = HisabLedgerCalculator.buildTransactionShareMessage(
                    customer, savedTx, summary.netBalancePaise, uiSettings.hisabReminderLang
                )
                postSaveTx = null
                HisabShareHelper.sharePlainText(context, "My Hisab Receipt", msg)
            },
            onShareWhatsApp = {
                val msg = HisabLedgerCalculator.buildTransactionShareMessage(
                    customer, savedTx, summary.netBalancePaise, uiSettings.hisabReminderLang
                )
                postSaveTx = null
                HisabShareHelper.shareViaWhatsApp(context, customer.phone, msg)
            },
            onCreateReminder = {
                postSaveTx = null
                showReminderDialog = true
            },
            onGeneratePdf = {
                postSaveTx = null
                generateAndShowPdfOptions()
            },
            onDismiss = { postSaveTx = null }
        )
    }

    if (showReminderDialog) {
        WhatsAppSmsReminderDialog(
            customer = customer,
            netBalancePaise = summary.netBalancePaise,
            defaultLang = uiSettings.hisabReminderLang,
            onScheduleLocalAlert = { msg ->
                showReminderDialog = false
                scheduleReminderMsg = msg
            },
            onDismiss = { showReminderDialog = false }
        )
    }

    scheduleReminderMsg?.let { msg ->
        ScheduleReminderDialog(
            customer = customer,
            netBalancePaise = summary.netBalancePaise,
            initialMessage = msg,
            onConfirmSchedule = { reminder ->
                scheduleReminderMsg = null
                fun commitReminder() {
                    scope.launch {
                        repository.saveHisabReminder(reminder)
                        val scheduled = HisabReminderScheduler.scheduleReminder(context, reminder)
                        Toast.makeText(
                            context,
                            if (scheduled) "Reminder scheduled" else "Reminder saved locally",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
                if (HisabReminderScheduler.hasNotificationPermission(context)) {
                    commitReminder()
                } else {
                    onRequestNotificationPermission { granted ->
                        commitReminder()
                        if (!granted) {
                            Toast.makeText(context, "Notification permission denied — saved in Alerts tab", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            },
            onDismiss = { scheduleReminderMsg = null }
        )
    }

    generatedPdfFile?.let { pdfFile ->
        AlertDialog(
            onDismissRequest = { generatedPdfFile = null },
            containerColor = SurfaceElevated,
            title = { Text("PDF Statement Ready", color = VioletNeon, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Generated offline statement for ${customer.name} (${pdfFile.name}).",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                    Button(
                        onClick = {
                            scope.launch {
                                val savedPath = HisabPdfGenerator.savePdfToDevice(context, pdfFile)
                                Toast.makeText(context, "Saved to $savedPath", Toast.LENGTH_LONG).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CyanNeon, contentColor = ObsidianBg),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Download, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save PDF to Device", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            HisabShareHelper.sharePdfViaWhatsApp(
                                context,
                                pdfFile,
                                "Account Statement for ${customer.name} — Aura Player • My Hisab"
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldNeon, contentColor = ObsidianBg),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Share, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share PDF via WhatsApp", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            HisabShareHelper.shareFile(context, pdfFile, "application/pdf", "Share Statement PDF")
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BlueNeon, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Share, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share PDF (Any App)", fontWeight = FontWeight.Bold)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { generatedPdfFile = null }) {
                    Text("Close", color = TextSecondary)
                }
            }
        )
    }

    deleteTargetTx?.let { tx ->
        AlertDialog(
            onDismissRequest = { deleteTargetTx = null },
            containerColor = SurfaceElevated,
            title = { Text("Delete Transaction?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Remove this ${HisabLedgerCalculator.formatRupees(tx.amountPaise)} entry? Balance will be recalculated immediately.",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch { repository.deleteHisabTransaction(tx.id, tx.customerId) }
                        deleteTargetTx = null
                        Toast.makeText(context, "Entry deleted & balance updated", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoseNeon, contentColor = Color.White)
                ) {
                    Text("Delete", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTargetTx = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun DetailChipButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.width(5.dp))
            Text(label, color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}
