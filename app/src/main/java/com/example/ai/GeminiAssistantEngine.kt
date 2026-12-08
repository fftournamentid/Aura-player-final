package com.example.ai

import android.content.Context
import android.media.AudioManager
import com.example.data.model.HisabCustomerEntity
import com.example.data.model.HisabTransactionEntity
import com.example.data.repository.AuraRepository
import com.example.hisab.HisabLedgerCalculator
import com.example.player.AuraAudioPlayer
import com.example.security.SecureCredentialStore
import com.example.voice.SongTitleFuzzyMatcher
import com.example.voice.VoiceNavTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Structured command intent produced either by the local offline parser
 * or by the optional Gemini API (when user configures their personal API key).
 */
sealed interface AssistantIntent {
    data class PlaySong(val query: String) : AssistantIntent
    data object PauseMusic : AssistantIntent
    data object ResumeMusic : AssistantIntent
    data object NextSong : AssistantIntent
    data object PreviousSong : AssistantIntent
    data object VolumeUp : AssistantIntent
    data object VolumeDown : AssistantIntent
    data object AddCurrentToFavorites : AssistantIntent
    data object OpenNotebook : AssistantIntent
    data class CreateNote(val title: String, val content: String) : AssistantIntent
    data class SearchNotes(val query: String) : AssistantIntent
    data object OpenMyHisab : AssistantIntent
    data class AddCustomerRequest(val name: String, val phone: String) : AssistantIntent
    data class RecordTransactionRequest(
        val customerName: String,
        val amountPaise: Long,
        val type: String, // TYPE_RECEIVED or TYPE_GIVEN
        val description: String = ""
    ) : AssistantIntent
    data object QueryTotalReceivable : AssistantIntent
    data object QueryTotalPayable : AssistantIntent
    data class QueryCustomerBalance(val customerName: String) : AssistantIntent
    data class ClarificationNeeded(val message: String) : AssistantIntent
}

/**
 * Financial mutations NEVER execute automatically. They produce a PendingFinancialAction
 * that must be read back and explicitly confirmed by the user before saving to Room.
 */
sealed interface PendingFinancialAction {
    data class SaveTransaction(
        val customer: HisabCustomerEntity,
        val amountPaise: Long,
        val type: String,
        val description: String
    ) : PendingFinancialAction

    data class CreateCustomer(
        val name: String,
        val phone: String
    ) : PendingFinancialAction
}

data class AssistantResponse(
    val replyText: String,
    val usedGeminiApi: Boolean,
    val pendingFinancialAction: PendingFinancialAction? = null
)

/**
 * Optional Gemini API + 100% Local-Fallback App Control Assistant.
 * - Never hardcodes any API key.
 * - Works offline for all 17 supported music, notebook, and My Hisaab commands.
 * - Strictly enforces read-back confirmation before saving any financial transaction or customer.
 */
class GeminiAssistantEngine(
    private val context: Context,
    private val repository: AuraRepository,
    private val audioPlayer: AuraAudioPlayer,
    private val credentialStore: SecureCredentialStore
) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun handleCommand(
        rawInput: String,
        localOnlyMode: Boolean,
        onNavigate: (VoiceNavTarget) -> Unit
    ): AssistantResponse {
        val text = rawInput.trim()
        if (text.isEmpty()) {
            return AssistantResponse("Please type or speak a command.", usedGeminiApi = false)
        }

        val apiKey = if (localOnlyMode) null else credentialStore.getGeminiApiKey()
        var usedCloud = false
        val parsedIntent: AssistantIntent = if (!apiKey.isNullOrBlank()) {
            val cloudResult = parseWithGeminiApi(text, apiKey)
            if (cloudResult != null) {
                usedCloud = true
                cloudResult
            } else {
                parseLocally(text)
            }
        } else {
            parseLocally(text)
        }

        return executeIntent(parsedIntent, usedCloud, onNavigate)
    }

    suspend fun executeConfirmedFinancialAction(action: PendingFinancialAction): Result<String> {
        return runCatching {
            val now = System.currentTimeMillis()
            when (action) {
                is PendingFinancialAction.SaveTransaction -> {
                    val entity = HisabTransactionEntity(
                        id = "htx-${UUID.randomUUID()}",
                        customerId = action.customer.id,
                        amountPaise = action.amountPaise,
                        type = action.type,
                        description = action.description,
                        timestamp = now,
                        createdAt = now,
                        updatedAt = now
                    )
                    repository.saveHisabTransaction(entity)
                    val dir = HisabTransactionEntity.displayLabel(action.type)
                    "Confirmed & saved: $dir ${HisabLedgerCalculator.formatRupees(action.amountPaise)} for ${action.customer.name}."
                }
                is PendingFinancialAction.CreateCustomer -> {
                    val normPhone = HisabLedgerCalculator.normalizePhone(action.phone)
                    val entity = HisabCustomerEntity(
                        id = "hcust-${UUID.randomUUID()}",
                        name = action.name.trim(),
                        phone = action.phone.trim(),
                        normalizedPhone = normPhone,
                        address = "",
                        notes = "Added via Aura Assistant",
                        customerType = HisabCustomerEntity.TYPE_CUSTOMER,
                        category = "General",
                        openingBalancePaise = 0L,
                        createdAt = now,
                        updatedAt = now
                    )
                    val saved = repository.saveHisabCustomer(entity)
                    "Confirmed & added customer: ${saved.name} (${saved.phone})."
                }
            }
        }
    }

    private suspend fun executeIntent(
        intent: AssistantIntent,
        usedGemini: Boolean,
        onNavigate: (VoiceNavTarget) -> Unit
    ): AssistantResponse {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        return when (intent) {
            is AssistantIntent.PlaySong -> {
                val tracks = withContext(Dispatchers.IO) { repository.audioTracks.first() }
                val match = SongTitleFuzzyMatcher.findBestTrack(intent.query, tracks)
                if (match != null) {
                    withContext(Dispatchers.Main) { audioPlayer.playTrack(match, tracks) }
                    AssistantResponse("Playing \"${match.name}\".", usedGemini)
                } else {
                    AssistantResponse("No local song matching \"${intent.query}\" was found in your library.", usedGemini)
                }
            }
            AssistantIntent.PauseMusic -> {
                withContext(Dispatchers.Main) { audioPlayer.pause() }
                AssistantResponse("Music paused.", usedGemini)
            }
            AssistantIntent.ResumeMusic -> {
                val cur = audioPlayer.state.value.currentTrack
                if (cur != null) {
                    withContext(Dispatchers.Main) { audioPlayer.resume() }
                    AssistantResponse("Resumed \"${cur.name}\".", usedGemini)
                } else {
                    val tracks = withContext(Dispatchers.IO) { repository.audioTracks.first() }
                    if (tracks.isNotEmpty()) {
                        withContext(Dispatchers.Main) { audioPlayer.playTrack(tracks.first(), tracks) }
                        AssistantResponse("Started \"${tracks.first().name}\".", usedGemini)
                    } else {
                        AssistantResponse("No local audio tracks found to play.", usedGemini)
                    }
                }
            }
            AssistantIntent.NextSong -> {
                withContext(Dispatchers.Main) { audioPlayer.nextTrack() }
                AssistantResponse("Skipped to next song.", usedGemini)
            }
            AssistantIntent.PreviousSong -> {
                withContext(Dispatchers.Main) { audioPlayer.prevTrack() }
                AssistantResponse("Played previous song.", usedGemini)
            }
            AssistantIntent.VolumeUp -> {
                audioManager?.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                AssistantResponse("Increased media volume.", usedGemini)
            }
            AssistantIntent.VolumeDown -> {
                audioManager?.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                AssistantResponse("Decreased media volume.", usedGemini)
            }
            AssistantIntent.AddCurrentToFavorites -> {
                val cur = audioPlayer.state.value.currentTrack
                if (cur != null) {
                    repository.toggleFavorite(cur.id, true)
                    AssistantResponse("Added \"${cur.name}\" to Favorites.", usedGemini)
                } else {
                    AssistantResponse("No song is currently playing to add to Favorites.", usedGemini)
                }
            }
            AssistantIntent.OpenNotebook -> {
                withContext(Dispatchers.Main) { onNavigate(VoiceNavTarget.NOTEBOOK) }
                AssistantResponse("Opening Notebook.", usedGemini)
            }
            is AssistantIntent.CreateNote -> {
                repository.saveNote(existingId = null, title = intent.title, content = intent.content, isPinned = false)
                AssistantResponse("Created note \"${intent.title}\".", usedGemini)
            }
            is AssistantIntent.SearchNotes -> {
                val notes = withContext(Dispatchers.IO) { repository.allNotes.first() }
                val q = intent.query.lowercase(Locale.US)
                val matches = notes.filter {
                    it.title.lowercase(Locale.US).contains(q) || it.content.lowercase(Locale.US).contains(q)
                }
                if (matches.isEmpty()) {
                    AssistantResponse("No notes found matching \"${intent.query}\".", usedGemini)
                } else {
                    val listText = matches.take(5).joinToString("\n") { "• ${it.title.ifBlank { "Untitled" }}" }
                    AssistantResponse("Found ${matches.size} note(s):\n$listText", usedGemini)
                }
            }
            AssistantIntent.OpenMyHisab -> {
                withContext(Dispatchers.Main) { onNavigate(VoiceNavTarget.MY_HISAB) }
                AssistantResponse("Opening My Hisaab.", usedGemini)
            }
            is AssistantIntent.AddCustomerRequest -> {
                if (intent.name.isBlank() || !HisabLedgerCalculator.isValidPhone(intent.phone)) {
                    AssistantResponse(
                        "To add a customer safely, please include both the customer name and a valid mobile number (e.g., \"Add customer Rahul 9876543210\").",
                        usedGemini
                    )
                } else {
                    AssistantResponse(
                        replyText = "Please confirm adding customer:\n• Name: ${intent.name}\n• Mobile: ${intent.phone}\nNothing has been saved yet.",
                        usedGeminiApi = usedGemini,
                        pendingFinancialAction = PendingFinancialAction.CreateCustomer(intent.name, intent.phone)
                    )
                }
            }
            is AssistantIntent.RecordTransactionRequest -> {
                val customers = withContext(Dispatchers.IO) { repository.allHisabCustomers.first() }
                val match = findMatchingCustomer(intent.customerName, customers)
                if (match == null) {
                    AssistantResponse(
                        "I couldn't find an exact customer named \"${intent.customerName}\" in My Hisaab. Please check the name or add the customer first — no transaction was saved.",
                        usedGemini
                    )
                } else {
                    val dir = if (intent.type == HisabTransactionEntity.TYPE_RECEIVED) "Money Received" else "Money Given"
                    val formatted = HisabLedgerCalculator.formatRupees(intent.amountPaise)
                    val descPart = if (intent.description.isNotBlank()) "\n• Note: ${intent.description}" else ""
                    AssistantResponse(
                        replyText = "Confirm Financial Transaction:\n• Customer: ${match.name}\n• Amount: $formatted\n• Type: $dir$descPart\n\nTap Confirm below to save this entry.",
                        usedGeminiApi = usedGemini,
                        pendingFinancialAction = PendingFinancialAction.SaveTransaction(
                            customer = match,
                            amountPaise = intent.amountPaise,
                            type = intent.type,
                            description = intent.description
                        )
                    )
                }
            }
            AssistantIntent.QueryTotalReceivable -> {
                val customers = withContext(Dispatchers.IO) { repository.allHisabCustomers.first() }
                val txs = withContext(Dispatchers.IO) { repository.allHisabTransactions.first() }
                val dash = HisabLedgerCalculator.computeDashboardSummary(customers, txs)
                AssistantResponse(
                    "Total money you have to receive (पैसे लेने हैं): ${HisabLedgerCalculator.formatRupees(dash.totalReceivablePaise)} across ${dash.totalCustomers} customer(s).",
                    usedGemini
                )
            }
            AssistantIntent.QueryTotalPayable -> {
                val customers = withContext(Dispatchers.IO) { repository.allHisabCustomers.first() }
                val txs = withContext(Dispatchers.IO) { repository.allHisabTransactions.first() }
                val dash = HisabLedgerCalculator.computeDashboardSummary(customers, txs)
                AssistantResponse(
                    "Total money you have to pay (पैसे देने हैं): ${HisabLedgerCalculator.formatRupees(dash.totalPayablePaise)}.",
                    usedGemini
                )
            }
            is AssistantIntent.QueryCustomerBalance -> {
                val customers = withContext(Dispatchers.IO) { repository.allHisabCustomers.first() }
                val match = findMatchingCustomer(intent.customerName, customers)
                if (match == null) {
                    AssistantResponse("No customer matching \"${intent.customerName}\" found in My Hisaab.", usedGemini)
                } else {
                    val txs = withContext(Dispatchers.IO) { repository.allHisabTransactions.first() }
                    val summary = HisabLedgerCalculator.computeCustomerSummary(match, txs)
                    val amount = HisabLedgerCalculator.formatRupees(kotlin.math.abs(summary.netBalancePaise))
                    val status = HisabLedgerCalculator.balanceStatusLabel(summary.netBalancePaise)
                    AssistantResponse("${match.name}: $amount — $status (${summary.transactionCount} entries).", usedGemini)
                }
            }
            is AssistantIntent.ClarificationNeeded -> {
                AssistantResponse(intent.message, usedGemini)
            }
        }
    }

    private suspend fun parseWithGeminiApi(userPrompt: String, apiKey: String): AssistantIntent? = withContext(Dispatchers.IO) {
        try {
            val systemInstruction = """
                You are Aura Player's command router. Convert the user's request into a single JSON object with keys:
                "action" (one of: PLAY_SONG, PAUSE_MUSIC, RESUME_MUSIC, NEXT_SONG, PREVIOUS_SONG, VOLUME_UP, VOLUME_DOWN, ADD_FAVORITE, OPEN_NOTEBOOK, CREATE_NOTE, SEARCH_NOTES, OPEN_MY_HISAB, ADD_CUSTOMER, RECORD_RECEIVED, RECORD_GIVEN, TOTAL_RECEIVABLE, TOTAL_PAYABLE, CUSTOMER_BALANCE, CLARIFY),
                "query" (string), "title" (string), "content" (string), "customerName" (string), "phone" (string), "amount" (number in rupees), "description" (string), "message" (string).
                NEVER guess a missing financial amount, customer name, or whether money was received or given—use action CLARIFY instead.
                Return ONLY valid raw JSON.
            """.trimIndent()

            val payload = JSONObject().apply {
                put("contents", JSONArray().put(
                    JSONObject().put("parts", JSONArray().put(
                        JSONObject().put("text", "$systemInstruction\n\nUser command: $userPrompt")
                    ))
                ))
                put("generationConfig", JSONObject().apply {
                    put("temperature", 0.1)
                    put("responseMimeType", "application/json")
                })
            }

            val req = Request.Builder()
                .url("$GEMINI_ENDPOINT?key=$apiKey")
                .post(payload.toString().toRequestBody("application/json; charset=UTF-8".toMediaType()))
                .build()

            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val raw = resp.body?.string().orEmpty()
                val text = JSONObject(raw)
                    .optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?.optJSONObject(0)
                    ?.optString("text")
                    ?.trim()
                    ?: return@withContext null

                val cleanJson = text.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
                val obj = JSONObject(cleanJson)
                mapJsonToIntent(obj)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun mapJsonToIntent(obj: JSONObject): AssistantIntent? {
        return when (obj.optString("action").uppercase(Locale.US)) {
            "PLAY_SONG" -> obj.optString("query").takeIf { it.isNotBlank() }?.let { AssistantIntent.PlaySong(it) }
            "PAUSE_MUSIC" -> AssistantIntent.PauseMusic
            "RESUME_MUSIC" -> AssistantIntent.ResumeMusic
            "NEXT_SONG" -> AssistantIntent.NextSong
            "PREVIOUS_SONG" -> AssistantIntent.PreviousSong
            "VOLUME_UP" -> AssistantIntent.VolumeUp
            "VOLUME_DOWN" -> AssistantIntent.VolumeDown
            "ADD_FAVORITE" -> AssistantIntent.AddCurrentToFavorites
            "OPEN_NOTEBOOK" -> AssistantIntent.OpenNotebook
            "CREATE_NOTE" -> {
                val title = obj.optString("title").ifBlank { "Quick Note" }
                val content = obj.optString("content")
                AssistantIntent.CreateNote(title, content)
            }
            "SEARCH_NOTES" -> AssistantIntent.SearchNotes(obj.optString("query"))
            "OPEN_MY_HISAB" -> AssistantIntent.OpenMyHisab
            "ADD_CUSTOMER" -> AssistantIntent.AddCustomerRequest(obj.optString("customerName"), obj.optString("phone"))
            "RECORD_RECEIVED" -> {
                val name = obj.optString("customerName").trim()
                val paise = HisabLedgerCalculator.parseAmountToPaise(obj.optString("amount"))
                if (name.isBlank() || paise == null) {
                    AssistantIntent.ClarificationNeeded("Please specify both customer name and a valid amount for Money Received.")
                } else {
                    AssistantIntent.RecordTransactionRequest(name, paise, HisabTransactionEntity.TYPE_RECEIVED, obj.optString("description"))
                }
            }
            "RECORD_GIVEN" -> {
                val name = obj.optString("customerName").trim()
                val paise = HisabLedgerCalculator.parseAmountToPaise(obj.optString("amount"))
                if (name.isBlank() || paise == null) {
                    AssistantIntent.ClarificationNeeded("Please specify both customer name and a valid amount for Money Given.")
                } else {
                    AssistantIntent.RecordTransactionRequest(name, paise, HisabTransactionEntity.TYPE_GIVEN, obj.optString("description"))
                }
            }
            "TOTAL_RECEIVABLE" -> AssistantIntent.QueryTotalReceivable
            "TOTAL_PAYABLE" -> AssistantIntent.QueryTotalPayable
            "CUSTOMER_BALANCE" -> AssistantIntent.QueryCustomerBalance(obj.optString("customerName"))
            "CLARIFY" -> AssistantIntent.ClarificationNeeded(
                obj.optString("message").ifBlank { "Could you clarify your command?" }
            )
            else -> null
        }
    }

    companion object {
        private const val GEMINI_ENDPOINT =
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"

        fun findMatchingCustomer(queryName: String, customers: List<HisabCustomerEntity>): HisabCustomerEntity? {
            val cleaned = queryName.trim().lowercase(Locale.US)
            if (cleaned.isEmpty()) return null
            customers.firstOrNull { it.name.trim().lowercase(Locale.US) == cleaned }?.let { return it }
            val partials = customers.filter { it.name.lowercase(Locale.US).contains(cleaned) }
            return if (partials.size == 1) partials.first() else null
        }

        /**
         * Pure, deterministic, 100% offline parser covering all 17 assistant commands.
         * Strictly rejects ambiguous financial inputs by returning ClarificationNeeded.
         */
        fun parseLocally(raw: String): AssistantIntent {
            val trimmed = raw.trim()
            val lower = trimmed.lowercase(Locale.US)

            // Music controls
            if (lower in setOf("pause", "pause music", "stop music", "gaana band")) return AssistantIntent.PauseMusic
            if (lower in setOf("resume", "resume music", "play music", "play song", "gaana chalao")) return AssistantIntent.ResumeMusic
            if (lower in setOf("next", "next song", "agla gaana")) return AssistantIntent.NextSong
            if (lower in setOf("previous", "previous song", "prev", "pichla gaana")) return AssistantIntent.PreviousSong
            if (lower.contains("volume up") || lower.contains("increase volume") || lower.contains("awaaz badhao")) {
                return AssistantIntent.VolumeUp
            }
            if (lower.contains("volume down") || lower.contains("decrease volume") || lower.contains("awaaz kam")) {
                return AssistantIntent.VolumeDown
            }
            if (lower.contains("add to favorite") || lower.contains("add song to favorite") || lower.contains("like this song")) {
                return AssistantIntent.AddCurrentToFavorites
            }

            // Navigation
            if (lower == "open notebook" || lower == "notebook kholo") return AssistantIntent.OpenNotebook
            if (lower == "open my hisab" || lower == "open my hisaab" || lower == "open hisab" || lower == "hisab kholo") {
                return AssistantIntent.OpenMyHisab
            }

            // Notebook create / search
            Regex("^(?:create|add|new)\\s+note\\s+(.+)$", RegexOption.IGNORE_CASE).find(trimmed)?.let { m ->
                val body = m.groupValues[1].trim()
                val parts = body.split(":", limit = 2)
                return if (parts.size == 2) {
                    AssistantIntent.CreateNote(parts[0].trim().ifBlank { "Quick Note" }, parts[1].trim())
                } else {
                    AssistantIntent.CreateNote(body.take(40), body)
                }
            }
            Regex("^(?:search|find)\\s+notes?\\s+(?:for\\s+)?(.+)$", RegexOption.IGNORE_CASE).find(trimmed)?.let { m ->
                return AssistantIntent.SearchNotes(m.groupValues[1].trim())
            }

            // Accounting Queries
            if (lower.contains("how much") && (lower.contains("receive") || lower.contains("lena") || lower.contains("receivable"))) {
                return AssistantIntent.QueryTotalReceivable
            }
            if (lower.contains("total receivable")) return AssistantIntent.QueryTotalReceivable
            if (lower.contains("how much") && (lower.contains("pay") || lower.contains("dena") || lower.contains("payable"))) {
                return AssistantIntent.QueryTotalPayable
            }
            if (lower.contains("total payable")) return AssistantIntent.QueryTotalPayable

            Regex("^(?:show|check|what is|tell me)?\\s*(.+?)(?:'s)?\\s+balance$", RegexOption.IGNORE_CASE).find(trimmed)?.let { m ->
                val name = m.groupValues[1].replace(Regex("^(?:show|check|balance of|customer)\\s+", RegexOption.IGNORE_CASE), "").trim()
                if (name.isNotBlank()) return AssistantIntent.QueryCustomerBalance(name)
            }
            Regex("^balance\\s+(?:of|for)\\s+(.+)$", RegexOption.IGNORE_CASE).find(trimmed)?.let { m ->
                return AssistantIntent.QueryCustomerBalance(m.groupValues[1].trim())
            }

            // Add Customer: "Add customer Rahul 9876543210"
            Regex("^add\\s+customer\\s+(.+?)\\s+(\\+?\\d[\\d\\s-]{6,15})$", RegexOption.IGNORE_CASE).find(trimmed)?.let { m ->
                return AssistantIntent.AddCustomerRequest(m.groupValues[1].trim(), m.groupValues[2].trim())
            }

            // Record Money Received: "Received 500 from Rahul" or "Record received 500 from Rahul for milk"
            Regex("^(?:record\\s+)?(?:money\\s+)?received\\s+₹?([0-9,]+(?:\\.\\d{1,2})?)\\s+from\\s+([a-zA-Z0-9 ._-]+?)(?:\\s+for\\s+(.+))?$", RegexOption.IGNORE_CASE)
                .find(trimmed)?.let { m ->
                    val paise = HisabLedgerCalculator.parseAmountToPaise(m.groupValues[1])
                    val customer = m.groupValues[2].trim()
                    val note = m.groupValues[3].trim()
                    if (paise != null && customer.isNotBlank()) {
                        return AssistantIntent.RecordTransactionRequest(customer, paise, HisabTransactionEntity.TYPE_RECEIVED, note)
                    }
                }

            // Record Money Given: "Given 500 to Rahul" or "Record given 500 to Rahul for stock"
            Regex("^(?:record\\s+)?(?:money\\s+)?(?:given|gave)\\s+₹?([0-9,]+(?:\\.\\d{1,2})?)\\s+to\\s+([a-zA-Z0-9 ._-]+?)(?:\\s+for\\s+(.+))?$", RegexOption.IGNORE_CASE)
                .find(trimmed)?.let { m ->
                    val paise = HisabLedgerCalculator.parseAmountToPaise(m.groupValues[1])
                    val customer = m.groupValues[2].trim()
                    val note = m.groupValues[3].trim()
                    if (paise != null && customer.isNotBlank()) {
                        return AssistantIntent.RecordTransactionRequest(customer, paise, HisabTransactionEntity.TYPE_GIVEN, note)
                    }
                }

            // Ambiguous financial keyword safety check
            if (lower.contains("received") || lower.contains("given") || lower.contains("credit") || lower.contains("debit") || lower.contains("customer")) {
                return AssistantIntent.ClarificationNeeded(
                    "Financial command was ambiguous. Please specify customer name, exact amount, and direction — for example: \"Received 500 from Ramesh\" or \"Given 1200 to Suresh\"."
                )
            }

            // Play specific song: "Play Kesariya"
            Regex("^play\\s+(.+)$", RegexOption.IGNORE_CASE).find(trimmed)?.let { m ->
                val q = m.groupValues[1].trim()
                if (q.isNotBlank()) return AssistantIntent.PlaySong(q)
            }

            return AssistantIntent.ClarificationNeeded(
                "I didn't recognize that command. Try: \"Play [song]\", \"Pause music\", \"Create note Title: Body\", \"Total receivable\", \"Show Ramesh balance\", \"Received 500 from Ramesh\", or \"Given 300 to Suresh\"."
            )
        }
    }
}
