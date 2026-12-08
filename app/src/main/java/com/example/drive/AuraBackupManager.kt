package com.example.drive

import android.content.Context
import com.example.data.local.AuraDatabase
import com.example.data.model.CustomLabelEntity
import com.example.data.model.HisabCustomerEntity
import com.example.data.model.HisabReminderEntity
import com.example.data.model.HisabTransactionEntity
import com.example.data.model.NoteItem
import com.example.data.model.PlaylistEntity
import com.example.data.model.PlaylistTrackCrossRef
import com.example.data.preferences.AuraPreferencesManager
import com.example.hisab.HisabLedgerCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class BackupCategory(val key: String, val label: String, val description: String) {
    NOTEBOOK_NOTES(
        "notebook_notes",
        "Notebook Notes",
        "All personal notes, titles, pinned states & edit timestamps"
    ),
    HISAB_CUSTOMERS(
        "hisab_customers",
        "My Hisaab Customers",
        "Customer & supplier profiles, phone numbers, addresses & opening balances"
    ),
    HISAB_TRANSACTIONS(
        "hisab_transactions",
        "My Hisaab Transactions",
        "Complete ledger entries, amounts, types, dates & notes"
    ),
    HISAB_BALANCES_HISTORY(
        "hisab_balances_history",
        "Customer Balances & Payment History",
        "Computed balance snapshots & scheduled payment reminders"
    ),
    APP_SETTINGS(
        "app_settings",
        "App Settings & Preferences",
        "Theme, 90 FPS preference, haptics, bubble, cursor & defaults"
    ),
    OTHER_PERSONAL_DATA(
        "other_personal_data",
        "Other Personal Text App Data",
        "Custom playlists & local display rename labels"
    )
}

data class BackupPreviewInfo(
    val schemaVersion: Int,
    val createdAtMs: Long,
    val availableCategories: Set<BackupCategory>,
    val noteCount: Int,
    val customerCount: Int,
    val transactionCount: Int,
    val reminderCount: Int,
    val hasSettings: Boolean,
    val otherItemsCount: Int
)

data class RestoreSummary(
    val safetyBackupFilePath: String,
    val restoredNotes: Int = 0,
    val restoredCustomers: Int = 0,
    val restoredTransactions: Int = 0,
    val restoredReminders: Int = 0,
    val restoredSettings: Boolean = false,
    val restoredOtherItems: Int = 0
)

/**
 * Structured, versioned JSON backup & deduplicating restore engine for Aura Player.
 * - Preserves customer IDs, transaction IDs, dates, amounts, and notes.
 * - Automatically creates a local safety backup before any restore operation.
 * - Supports selective category backup and selective category restore.
 */
class AuraBackupManager(
    private val context: Context,
    private val preferences: AuraPreferencesManager
) {
    private val db = AuraDatabase.getDatabase(context)

    suspend fun createBackupJson(
        selectedCategories: Set<BackupCategory> = BackupCategory.entries.toSet()
    ): String = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val root = JSONObject().apply {
            put("app", "Aura Player")
            put("schemaVersion", SCHEMA_VERSION)
            put("createdAtMs", now)
            put("createdAtIso", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US).format(Date(now)))
            put("categories", JSONArray(selectedCategories.map { it.key }))
        }

        val data = JSONObject()

        if (BackupCategory.NOTEBOOK_NOTES in selectedCategories) {
            val notes = db.noteDao().getAllNotesSnapshot()
            val arr = JSONArray()
            notes.forEach { n ->
                arr.put(JSONObject().apply {
                    put("id", n.id)
                    put("title", n.title)
                    put("content", n.content)
                    put("createdAt", n.createdAt)
                    put("updatedAt", n.updatedAt)
                    put("isPinned", n.isPinned)
                })
            }
            data.put("notes", arr)
        }

        val needCustomers = BackupCategory.HISAB_CUSTOMERS in selectedCategories ||
            BackupCategory.HISAB_BALANCES_HISTORY in selectedCategories
        val customers = if (needCustomers) db.hisabDao().getAllCustomersSnapshot() else emptyList()

        val needTx = BackupCategory.HISAB_TRANSACTIONS in selectedCategories ||
            BackupCategory.HISAB_BALANCES_HISTORY in selectedCategories
        val transactions = if (needTx) db.hisabDao().getAllTransactionsSnapshot() else emptyList()

        if (BackupCategory.HISAB_CUSTOMERS in selectedCategories) {
            val arr = JSONArray()
            customers.forEach { c ->
                arr.put(JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("phone", c.phone)
                    put("normalizedPhone", c.normalizedPhone)
                    put("address", c.address)
                    put("notes", c.notes)
                    put("customerType", c.customerType)
                    put("category", c.category)
                    put("openingBalancePaise", c.openingBalancePaise)
                    put("createdAt", c.createdAt)
                    put("updatedAt", c.updatedAt)
                })
            }
            data.put("hisabCustomers", arr)
        }

        if (BackupCategory.HISAB_TRANSACTIONS in selectedCategories) {
            val arr = JSONArray()
            transactions.forEach { t ->
                arr.put(JSONObject().apply {
                    put("id", t.id)
                    put("customerId", t.customerId)
                    put("amountPaise", t.amountPaise)
                    put("type", t.type)
                    put("description", t.description)
                    put("timestamp", t.timestamp)
                    put("createdAt", t.createdAt)
                    put("updatedAt", t.updatedAt)
                })
            }
            data.put("hisabTransactions", arr)
        }

        if (BackupCategory.HISAB_BALANCES_HISTORY in selectedCategories) {
            val reminders = db.hisabDao().getAllRemindersSnapshot()
            val remArr = JSONArray()
            reminders.forEach { r ->
                remArr.put(JSONObject().apply {
                    put("id", r.id)
                    put("customerId", r.customerId)
                    put("customerName", r.customerName)
                    put("amountPaise", r.amountPaise)
                    put("message", r.message)
                    put("scheduledAt", r.scheduledAt)
                    put("isCompleted", r.isCompleted)
                    put("createdAt", r.createdAt)
                })
            }
            data.put("hisabReminders", remArr)

            val txByCust = transactions.groupBy { it.customerId }
            val balArr = JSONArray()
            customers.forEach { c ->
                val summary = HisabLedgerCalculator.computeCustomerSummary(c, txByCust[c.id].orEmpty())
                balArr.put(JSONObject().apply {
                    put("customerId", c.id)
                    put("customerName", c.name)
                    put("totalGivenPaise", summary.totalGivenPaise)
                    put("totalReceivedPaise", summary.totalReceivedPaise)
                    put("netBalancePaise", summary.netBalancePaise)
                    put("transactionCount", summary.transactionCount)
                    put("lastTransactionAt", summary.lastTransactionAt ?: 0L)
                })
            }
            data.put("hisabBalanceSnapshots", balArr)
        }

        if (BackupCategory.APP_SETTINGS in selectedCategories) {
            data.put("settings", preferences.exportSettingsJson())
        }

        if (BackupCategory.OTHER_PERSONAL_DATA in selectedCategories) {
            val playlists = db.playlistDao().getAllPlaylists().first()
            val playlistTracks = db.playlistDao().getAllPlaylistTracks().first()
            val labels = db.customLabelDao().getAllCustomLabels().first()

            val plArr = JSONArray()
            playlists.forEach { p ->
                plArr.put(JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("description", p.description)
                    put("createdAt", p.createdAt)
                    put("updatedAt", p.updatedAt)
                })
            }
            val ptArr = JSONArray()
            playlistTracks.forEach { pt ->
                ptArr.put(JSONObject().apply {
                    put("playlistId", pt.playlistId)
                    put("mediaId", pt.mediaId)
                    put("addedAt", pt.addedAt)
                })
            }
            val lbArr = JSONArray()
            labels.forEach { l ->
                lbArr.put(JSONObject().apply {
                    put("targetKey", l.targetKey)
                    put("customTitle", l.customTitle)
                    put("note", l.note)
                    put("updatedAt", l.updatedAt)
                })
            }
            data.put("playlists", plArr)
            data.put("playlistTracks", ptArr)
            data.put("customLabels", lbArr)
        }

        root.put("data", data)
        root.toString(2)
    }

    suspend fun saveSafetyLocalBackup(): File = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "safety_backups").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val outFile = File(dir, "aura_safety_backup_$stamp.json")
        val fullJson = createBackupJson(BackupCategory.entries.toSet())
        outFile.writeText(fullJson)
        outFile
    }

    /**
     * Restores only the selected categories from a structured Aura Player backup JSON.
     * Always creates a local safety backup BEFORE writing any restored record.
     * Prevents duplicate records by matching primary keys & normalized customer phone numbers.
     */
    suspend fun restoreFromBackupJson(
        backupJson: String,
        selectedCategories: Set<BackupCategory>
    ): Result<RestoreSummary> = withContext(Dispatchers.IO) {
        try {
            val root = JSONObject(backupJson)
            val data = root.optJSONObject("data") ?: root // backwards compatibility with older exports
            val safetyFile = saveSafetyLocalBackup()

            var notesRestored = 0
            var customersRestored = 0
            var transactionsRestored = 0
            var remindersRestored = 0
            var settingsRestored = false
            var otherRestored = 0

            // 1. Notebook Notes (deduplicated by note ID)
            if (BackupCategory.NOTEBOOK_NOTES in selectedCategories) {
                val arr = data.optJSONArray("notes")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val id = o.optString("id").ifBlank { continue }
                        db.noteDao().insert(
                            NoteItem(
                                id = id,
                                title = o.optString("title", ""),
                                content = o.optString("content", ""),
                                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                                updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
                                isPinned = o.optBoolean("isPinned", false)
                            )
                        )
                        notesRestored++
                    }
                }
            }

            // 2. My Hisaab Customers (must be restored before transactions/reminders if needed for FK integrity)
            val needCustomersForFk = BackupCategory.HISAB_CUSTOMERS in selectedCategories ||
                BackupCategory.HISAB_TRANSACTIONS in selectedCategories ||
                BackupCategory.HISAB_BALANCES_HISTORY in selectedCategories
            val customerIdRemap = mutableMapOf<String, String>()

            if (needCustomersForFk) {
                val arr = data.optJSONArray("hisabCustomers")
                if (arr != null) {
                    val existingById = db.hisabDao().getAllCustomersSnapshot().associateBy { it.id }
                    val existingByPhone = existingById.values.associateBy { it.normalizedPhone }
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val rawId = o.optString("id").ifBlank { continue }
                        val phone = o.optString("phone", "")
                        val normPhone = o.optString("normalizedPhone").ifBlank {
                            HisabLedgerCalculator.normalizePhone(phone)
                        }
                        val existingMatch = existingById[rawId]
                            ?: if (normPhone.isNotBlank()) existingByPhone[normPhone] else null
                        val targetId = existingMatch?.id ?: rawId
                        customerIdRemap[rawId] = targetId

                        if (BackupCategory.HISAB_CUSTOMERS in selectedCategories || existingMatch == null) {
                            db.hisabDao().upsertCustomer(
                                HisabCustomerEntity(
                                    id = targetId,
                                    name = o.optString("name", existingMatch?.name ?: "Customer"),
                                    phone = phone.ifBlank { existingMatch?.phone ?: "" },
                                    normalizedPhone = normPhone.ifBlank { existingMatch?.normalizedPhone ?: "" },
                                    address = o.optString("address", existingMatch?.address ?: ""),
                                    notes = o.optString("notes", existingMatch?.notes ?: ""),
                                    customerType = o.optString("customerType", HisabCustomerEntity.TYPE_CUSTOMER),
                                    category = o.optString("category", "General"),
                                    openingBalancePaise = o.optLong("openingBalancePaise", 0L),
                                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                                )
                            )
                            if (BackupCategory.HISAB_CUSTOMERS in selectedCategories) {
                                customersRestored++
                            }
                        }
                    }
                }
            }

            // 3. My Hisaab Transactions (preserving IDs, dates, amounts, notes, no duplicates)
            if (BackupCategory.HISAB_TRANSACTIONS in selectedCategories) {
                val arr = data.optJSONArray("hisabTransactions")
                if (arr != null) {
                    val validCustomerIds = db.hisabDao().getAllCustomersSnapshot().map { it.id }.toSet()
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val txId = o.optString("id").ifBlank { continue }
                        val rawCustomerId = o.optString("customerId").ifBlank { continue }
                        val resolvedCustomerId = customerIdRemap[rawCustomerId] ?: rawCustomerId
                        if (resolvedCustomerId !in validCustomerIds) continue
                        val amount = o.optLong("amountPaise", 0L)
                        if (amount <= 0L) continue
                        db.hisabDao().upsertTransaction(
                            HisabTransactionEntity(
                                id = txId,
                                customerId = resolvedCustomerId,
                                amountPaise = amount,
                                type = o.optString("type", HisabTransactionEntity.TYPE_GIVEN),
                                description = o.optString("description", ""),
                                timestamp = o.optLong("timestamp", System.currentTimeMillis()),
                                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                                updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                            )
                        )
                        transactionsRestored++
                    }
                }
            }

            // 4. Reminders / Payment History
            if (BackupCategory.HISAB_BALANCES_HISTORY in selectedCategories) {
                val remArr = data.optJSONArray("hisabReminders")
                if (remArr != null) {
                    val validCustomerIds = db.hisabDao().getAllCustomersSnapshot().map { it.id }.toSet()
                    for (i in 0 until remArr.length()) {
                        val o = remArr.optJSONObject(i) ?: continue
                        val remId = o.optString("id").ifBlank { continue }
                        val rawCustomerId = o.optString("customerId").ifBlank { continue }
                        val resolvedCustomerId = customerIdRemap[rawCustomerId] ?: rawCustomerId
                        if (resolvedCustomerId !in validCustomerIds) continue
                        db.hisabDao().upsertReminder(
                            HisabReminderEntity(
                                id = remId,
                                customerId = resolvedCustomerId,
                                customerName = o.optString("customerName", "Customer"),
                                amountPaise = o.optLong("amountPaise", 0L),
                                message = o.optString("message", ""),
                                scheduledAt = o.optLong("scheduledAt", System.currentTimeMillis()),
                                isCompleted = o.optBoolean("isCompleted", false),
                                createdAt = o.optLong("createdAt", System.currentTimeMillis())
                            )
                        )
                        remindersRestored++
                    }
                }
            }

            // 5. App Settings
            if (BackupCategory.APP_SETTINGS in selectedCategories) {
                val settingsObj = data.optJSONObject("settings")
                if (settingsObj != null) {
                    preferences.importSettingsJson(settingsObj)
                    settingsRestored = true
                }
            }

            // 6. Other personal text data (Playlists & Custom Labels)
            if (BackupCategory.OTHER_PERSONAL_DATA in selectedCategories) {
                val plArr = data.optJSONArray("playlists")
                if (plArr != null) {
                    for (i in 0 until plArr.length()) {
                        val o = plArr.optJSONObject(i) ?: continue
                        val id = o.optString("id").ifBlank { continue }
                        db.playlistDao().upsertPlaylist(
                            PlaylistEntity(
                                id = id,
                                name = o.optString("name", "Playlist"),
                                description = o.optString("description", ""),
                                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                                updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                            )
                        )
                        otherRestored++
                    }
                }
                val ptArr = data.optJSONArray("playlistTracks")
                if (ptArr != null) {
                    val validPlIds = db.playlistDao().getAllPlaylists().first().map { it.id }.toSet()
                    for (i in 0 until ptArr.length()) {
                        val o = ptArr.optJSONObject(i) ?: continue
                        val plId = o.optString("playlistId")
                        val mediaId = o.optString("mediaId")
                        if (plId in validPlIds && mediaId.isNotBlank()) {
                            db.playlistDao().addTrackToPlaylist(
                                PlaylistTrackCrossRef(
                                    playlistId = plId,
                                    mediaId = mediaId,
                                    addedAt = o.optLong("addedAt", System.currentTimeMillis())
                                )
                            )
                        }
                    }
                }
                val lbArr = data.optJSONArray("customLabels")
                if (lbArr != null) {
                    for (i in 0 until lbArr.length()) {
                        val o = lbArr.optJSONObject(i) ?: continue
                        val key = o.optString("targetKey").ifBlank { continue }
                        val title = o.optString("customTitle").ifBlank { continue }
                        db.customLabelDao().upsertLabel(
                            CustomLabelEntity(
                                targetKey = key,
                                customTitle = title,
                                note = o.optString("note", ""),
                                updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                            )
                        )
                        otherRestored++
                    }
                }
            }

            Result.success(
                RestoreSummary(
                    safetyBackupFilePath = safetyFile.absolutePath,
                    restoredNotes = notesRestored,
                    restoredCustomers = customersRestored,
                    restoredTransactions = transactionsRestored,
                    restoredReminders = remindersRestored,
                    restoredSettings = settingsRestored,
                    restoredOtherItems = otherRestored
                )
            )
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Backup file could not be parsed: ${e.message}"))
        }
    }

    companion object {
        const val SCHEMA_VERSION = 1

        fun inspectBackupJson(backupJson: String): Result<BackupPreviewInfo> {
            return try {
                val root = JSONObject(backupJson)
                val data = root.optJSONObject("data") ?: root
                val noteCount = data.optJSONArray("notes")?.length() ?: 0
                val customerCount = data.optJSONArray("hisabCustomers")?.length() ?: 0
                val txCount = data.optJSONArray("hisabTransactions")?.length() ?: 0
                val remCount = data.optJSONArray("hisabReminders")?.length() ?: 0
                val hasSettings = data.optJSONObject("settings") != null
                val otherCount = (data.optJSONArray("playlists")?.length() ?: 0) +
                    (data.optJSONArray("customLabels")?.length() ?: 0)

                val available = mutableSetOf<BackupCategory>()
                if (data.has("notes")) available.add(BackupCategory.NOTEBOOK_NOTES)
                if (data.has("hisabCustomers")) available.add(BackupCategory.HISAB_CUSTOMERS)
                if (data.has("hisabTransactions")) available.add(BackupCategory.HISAB_TRANSACTIONS)
                if (data.has("hisabReminders") || data.has("hisabBalanceSnapshots")) {
                    available.add(BackupCategory.HISAB_BALANCES_HISTORY)
                }
                if (hasSettings) available.add(BackupCategory.APP_SETTINGS)
                if (data.has("playlists") || data.has("customLabels")) {
                    available.add(BackupCategory.OTHER_PERSONAL_DATA)
                }

                Result.success(
                    BackupPreviewInfo(
                        schemaVersion = root.optInt("schemaVersion", 1),
                        createdAtMs = root.optLong("createdAtMs", root.optLong("exportedAt", 0L)),
                        availableCategories = available,
                        noteCount = noteCount,
                        customerCount = customerCount,
                        transactionCount = txCount,
                        reminderCount = remCount,
                        hasSettings = hasSettings,
                        otherItemsCount = otherCount
                    )
                )
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }
}
