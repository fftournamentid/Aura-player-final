package com.example

import com.example.ai.AssistantIntent
import com.example.ai.GeminiAssistantEngine
import com.example.data.model.HisabCustomerEntity
import com.example.data.model.HisabTransactionEntity
import com.example.data.model.MediaItem
import com.example.hisab.HisabLedgerCalculator
import com.example.player.PlaybackQueueNavigator
import com.example.player.RepeatMode
import com.example.qr.QrCodeEngine
import com.example.ui.video.VideoPlaybackMath
import com.example.util.DisplayModeInfo
import com.example.util.DisplayRefreshRateHelper
import com.example.voice.GateDecision
import com.example.voice.SongTitleFuzzyMatcher
import com.example.voice.VoiceCommand
import com.example.voice.VoiceCommandGateStateMachine
import com.example.voice.VoiceKeywordParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MasterUpgradeUnitTest {

    // -------------------------------------------------------------------------
    // 1. My Hisab Financial Ledger & Precision Arithmetic Tests
    // -------------------------------------------------------------------------

    @Test
    fun parseAmountToPaiseHandlesRupeesDecimalsAndRejectsInvalid() {
        assertEquals(50000L, HisabLedgerCalculator.parseAmountToPaise("500"))
        assertEquals(125050L, HisabLedgerCalculator.parseAmountToPaise("₹1,250.50"))
        assertEquals(9975L, HisabLedgerCalculator.parseAmountToPaise(" 99.75 "))
        assertNull(HisabLedgerCalculator.parseAmountToPaise("0"))
        assertNull(HisabLedgerCalculator.parseAmountToPaise("-100"))
        assertNull(HisabLedgerCalculator.parseAmountToPaise("abc"))
        assertNull(HisabLedgerCalculator.parseAmountToPaise(""))
    }

    @Test
    fun formatRupeesUsesStandardIndianGrouping() {
        assertEquals("₹0", HisabLedgerCalculator.formatRupees(0L))
        assertEquals("₹500", HisabLedgerCalculator.formatRupees(50000L))
        assertEquals("₹500.50", HisabLedgerCalculator.formatRupees(50050L))
        assertEquals("₹1,25,000", HisabLedgerCalculator.formatRupees(12500000L))
        assertEquals("₹12,34,567.89", HisabLedgerCalculator.formatRupees(123456789L))
        assertEquals("-₹250", HisabLedgerCalculator.formatRupees(-25000L, includeSign = true))
        assertEquals("+₹250", HisabLedgerCalculator.formatRupees(25000L, includeSign = true))
    }

    @Test
    fun phoneNormalizationDetectsDuplicatesAcrossFormats() {
        assertEquals("9876543210", HisabLedgerCalculator.normalizePhone("+91 98765-43210"))
        assertEquals("9876543210", HisabLedgerCalculator.normalizePhone("09876543210"))
        assertEquals("9876543210", HisabLedgerCalculator.normalizePhone("9876543210"))
        assertTrue(HisabLedgerCalculator.isValidPhone("+91 98765 43210"))
        assertFalse(HisabLedgerCalculator.isValidPhone("12345"))
        assertEquals("919876543210", HisabLedgerCalculator.formatWhatsAppDigits("9876543210"))
        assertEquals("919876543210", HisabLedgerCalculator.formatWhatsAppDigits("09876543210"))
    }

    @Test
    fun customerLedgerSeparatesGivenAndReceivedWithoutMixing() {
        val customer = HisabCustomerEntity(
            id = "c1",
            name = "Ramesh Traders",
            phone = "9876543210",
            normalizedPhone = "9876543210",
            openingBalancePaise = 100000L // ₹1,000 receivable opening
        )
        val txs = listOf(
            HisabTransactionEntity(
                id = "t1",
                customerId = "c1",
                type = HisabTransactionEntity.TYPE_GIVEN,
                amountPaise = 50000L, // ₹500 given (increases receivable)
                description = "Goods",
                timestamp = 1000L
            ),
            HisabTransactionEntity(
                id = "t2",
                customerId = "c1",
                type = HisabTransactionEntity.TYPE_RECEIVED,
                amountPaise = 70000L, // ₹700 received (reduces receivable)
                description = "UPI",
                timestamp = 2000L
            ),
            // Unrelated customer tx must be ignored
            HisabTransactionEntity(
                id = "t3",
                customerId = "other",
                type = HisabTransactionEntity.TYPE_GIVEN,
                amountPaise = 999900L,
                timestamp = 3000L
            )
        )

        val summary = HisabLedgerCalculator.computeCustomerSummary(customer, txs)
        assertEquals(150000L, summary.totalGivenPaise)
        assertEquals(70000L, summary.totalReceivedPaise)
        assertEquals(80000L, summary.netBalancePaise) // ₹800 receivable
        assertEquals(2, summary.transactionCount)
        assertEquals(2000L, summary.lastTransactionAt)

        // Simulating deleting t1 recalculates cleanly
        val afterDelete = HisabLedgerCalculator.computeCustomerSummary(customer, listOf(txs[1]))
        assertEquals(30000L, afterDelete.netBalancePaise) // ₹1000 - ₹700 = ₹300
    }

    @Test
    fun dashboardSummaryComputesReceivablePayablePendingAndTodayTotals() {
        val nowMs = 1_700_000_000_000L
        val c1 = HisabCustomerEntity(id = "c1", name = "A", phone = "9000000001", normalizedPhone = "9000000001")
        val c2 = HisabCustomerEntity(id = "c2", name = "B", phone = "9000000002", normalizedPhone = "9000000002")
        val c3 = HisabCustomerEntity(id = "c3", name = "C", phone = "9000000003", normalizedPhone = "9000000003")

        val txs = listOf(
            // c1 owes ₹1,200 (receivable)
            HisabTransactionEntity(id = "t1", customerId = "c1", type = HisabTransactionEntity.TYPE_GIVEN, amountPaise = 120000L, timestamp = nowMs),
            // c2 is owed ₹450 (payable)
            HisabTransactionEntity(id = "t2", customerId = "c2", type = HisabTransactionEntity.TYPE_RECEIVED, amountPaise = 45000L, timestamp = nowMs),
            // c3 is settled (₹300 given, ₹300 received yesterday)
            HisabTransactionEntity(id = "t3", customerId = "c3", type = HisabTransactionEntity.TYPE_GIVEN, amountPaise = 30000L, timestamp = nowMs - 86_400_000L * 2),
            HisabTransactionEntity(id = "t4", customerId = "c3", type = HisabTransactionEntity.TYPE_RECEIVED, amountPaise = 30000L, timestamp = nowMs - 86_400_000L * 2)
        )

        val dash = HisabLedgerCalculator.computeDashboardSummary(listOf(c1, c2, c3), txs, nowMs = nowMs)
        assertEquals(120000L, dash.totalReceivablePaise)
        assertEquals(45000L, dash.totalPayablePaise)
        assertEquals(3, dash.totalCustomers)
        assertEquals(2, dash.pendingCustomersCount)
        assertEquals(2, dash.todayTransactionsCount)
        assertEquals(120000L, dash.todayGivenPaise)
        assertEquals(45000L, dash.todayReceivedPaise)
    }

    @Test
    fun reminderTemplatesRenderBothHindiAndEnglishCleanly() {
        val hi = HisabLedgerCalculator.buildReminderMessage("Suresh", 50000L, language = "hi")
        assertTrue(hi.contains("नमस्ते Suresh"))
        assertTrue(hi.contains("₹500"))

        val en = HisabLedgerCalculator.buildReminderMessage("Suresh", 50000L, language = "en")
        assertTrue(en.contains("Hello Suresh"))
        assertTrue(en.contains("₹500"))
    }

    // -------------------------------------------------------------------------
    // 2. Jarvis Offline Voice Assistant (Bilingual + Navigation + Fuzzy Song)
    // -------------------------------------------------------------------------

    @Test
    fun voiceKeywordParserSupportsEnglishAndHindiCommands() {
        assertEquals(VoiceCommand.PLAY_SONG, VoiceKeywordParser.parseCommand("Gaana Chalao"))
        assertEquals(VoiceCommand.PAUSE_SONG, VoiceKeywordParser.parseCommand("gaana band"))
        assertEquals(VoiceCommand.NEXT, VoiceKeywordParser.parseCommand("Agla Gaana"))
        assertEquals(VoiceCommand.PREVIOUS, VoiceKeywordParser.parseCommand("Pichla Gaana"))
        assertEquals(VoiceCommand.VOLUME_UP, VoiceKeywordParser.parseCommand("Awaaz Badhao"))
        assertEquals(VoiceCommand.VOLUME_DOWN, VoiceKeywordParser.parseCommand("Awaaz Kam"))
        assertEquals(VoiceCommand.ADD_CURRENT_FAVORITE, VoiceKeywordParser.parseCommand("Add to Favorites"))
        assertEquals(VoiceCommand.ADD_CURRENT_FAVORITE, VoiceKeywordParser.parseCommand("Like This Song"))
        assertEquals(VoiceCommand.OPEN_NOTEBOOK, VoiceKeywordParser.parseCommand("Notebook Kholo"))
        assertEquals(VoiceCommand.OPEN_MY_HISAB, VoiceKeywordParser.parseCommand("Hisab Kholo"))
        assertEquals(VoiceCommand.OPEN_MY_HISAB, VoiceKeywordParser.parseCommand("Open My Hisab"))
    }

    @Test
    fun wakeGateAllowsNewNavigationCommandsOnlyAfterHeyJarvis() {
        val gate = VoiceCommandGateStateMachine()
        assertEquals(GateDecision.Ignored, gate.onKeywordSpotted("OPEN_MY_HISAB", nowMs = 1000L))
        assertTrue(gate.onKeywordSpotted("HEY_JARVIS", nowMs = 2000L) is GateDecision.WakeWordActivated)
        val exec = gate.onKeywordSpotted("OPEN_MY_HISAB", nowMs = 3000L)
        assertTrue(exec is GateDecision.ExecuteCommand && exec.command == VoiceCommand.OPEN_MY_HISAB)
    }

    @Test
    fun songTitleFuzzyMatcherFindsExactPartialAndTokenMatches() {
        val tracks = listOf(
            MediaItem(id = "1", name = "Kesariya Tera Ishq Hai Piya", artist = "Arijit Singh", type = "AUDIO", uri = "content://1", size = 1024L),
            MediaItem(id = "2", name = "Blinding Lights", artist = "The Weeknd", type = "AUDIO", uri = "content://2", size = 1024L),
            MediaItem(id = "3", name = "Tum Hi Ho", artist = "Arijit Singh", type = "AUDIO", uri = "content://3", size = 1024L)
        )

        val exact = SongTitleFuzzyMatcher.findBestTrack("Play Tum Hi Ho", tracks)
        assertNotNull(exact)
        assertEquals("3", exact?.id)

        val partial = SongTitleFuzzyMatcher.findBestTrack("Hey Jarvis play kesariya", tracks)
        assertNotNull(partial)
        assertEquals("1", partial?.id)

        val artistMatch = SongTitleFuzzyMatcher.findBestTrack("play weeknd lights", tracks)
        assertNotNull(artistMatch)
        assertEquals("2", artistMatch?.id)

        assertNull(SongTitleFuzzyMatcher.findBestTrack("play nonexistent xyz123", tracks))
    }

    // -------------------------------------------------------------------------
    // 3. Adaptive 90 FPS Display Refresh Rate Selector Tests
    // -------------------------------------------------------------------------

    @Test
    fun displayRefreshRateSelectorRespectsHardwareCapabilitiesAndTarget90Hz() {
        val modes60Only = listOf(
            DisplayModeInfo(modeId = 1, physicalWidth = 1080, physicalHeight = 2400, refreshRateHz = 60f)
        )
        val pick60 = DisplayRefreshRateHelper.selectBestMode(modes60Only, 1080, 2400, enableHighRefreshRate = true)
        assertEquals(60f, pick60?.refreshRateHz ?: 0f, 0.01f)

        val modes60And90And120 = listOf(
            DisplayModeInfo(modeId = 1, physicalWidth = 1080, physicalHeight = 2400, refreshRateHz = 60f),
            DisplayModeInfo(modeId = 2, physicalWidth = 1080, physicalHeight = 2400, refreshRateHz = 90f),
            DisplayModeInfo(modeId = 3, physicalWidth = 1080, physicalHeight = 2400, refreshRateHz = 120f)
        )
        val pick90 = DisplayRefreshRateHelper.selectBestMode(modes60And90And120, 1080, 2400, enableHighRefreshRate = true)
        assertEquals(2, pick90?.modeId)
        assertEquals(90f, pick90?.refreshRateHz ?: 0f, 0.01f)

        val pickPowerSaver = DisplayRefreshRateHelper.selectBestMode(modes60And90And120, 1080, 2400, enableHighRefreshRate = false)
        assertEquals(1, pickPowerSaver?.modeId)
        assertEquals(60f, pickPowerSaver?.refreshRateHz ?: 0f, 0.01f)
    }

    // -------------------------------------------------------------------------
    // 4. Extended My Hisaab Transaction Types (Credit, Debit, Payment, Adjustments)
    // -------------------------------------------------------------------------

    @Test
    fun ledgerSupportsAllExtendedTransactionTypesAccurately() {
        val customer = HisabCustomerEntity(
            id = "c_ext",
            name = "Mahesh Store",
            phone = "9811122233",
            normalizedPhone = "9811122233",
            openingBalancePaise = 0L
        )
        val txs = listOf(
            // Credit (+₹1,000 receivable)
            HisabTransactionEntity(id = "e1", customerId = "c_ext", type = HisabTransactionEntity.TYPE_CREDIT, amountPaise = 100000L, timestamp = 1000L),
            // Adjustment Add (+₹200 receivable)
            HisabTransactionEntity(id = "e2", customerId = "c_ext", type = HisabTransactionEntity.TYPE_ADJUSTMENT_ADD, amountPaise = 20000L, timestamp = 2000L),
            // Payment (-₹400 receivable)
            HisabTransactionEntity(id = "e3", customerId = "c_ext", type = HisabTransactionEntity.TYPE_PAYMENT, amountPaise = 40000L, timestamp = 3000L),
            // Debit (-₹150 receivable)
            HisabTransactionEntity(id = "e4", customerId = "c_ext", type = HisabTransactionEntity.TYPE_DEBIT, amountPaise = 15000L, timestamp = 4000L),
            // Adjustment Sub (-₹50 receivable)
            HisabTransactionEntity(id = "e5", customerId = "c_ext", type = HisabTransactionEntity.TYPE_ADJUSTMENT_SUB, amountPaise = 5000L, timestamp = 5000L)
        )
        val summary = HisabLedgerCalculator.computeCustomerSummary(customer, txs)
        assertEquals(120000L, summary.totalGivenPaise)
        assertEquals(60000L, summary.totalReceivedPaise)
        assertEquals(60000L, summary.netBalancePaise) // ₹600 remaining receivable
        assertEquals("Credit", HisabTransactionEntity.displayLabel(HisabTransactionEntity.TYPE_CREDIT))
        assertEquals("Balance Adjustment (+)", HisabTransactionEntity.displayLabel(HisabTransactionEntity.TYPE_ADJUSTMENT_ADD))
    }

    // -------------------------------------------------------------------------
    // 5. QR Code Payload Builder Tests
    // -------------------------------------------------------------------------

    @Test
    fun qrCodeEngineBuildsValidPayloadsForAllSupportedTypes() {
        assertEquals("Hello Aura", QrCodeEngine.buildTextPayload("  Hello Aura  "))
        assertEquals("https://example.com", QrCodeEngine.buildUrlPayload("example.com"))
        assertEquals("http://local.dev", QrCodeEngine.buildUrlPayload("http://local.dev"))
        assertEquals("tel:+919876543210", QrCodeEngine.buildPhonePayload("+91 98765 43210"))
        assertEquals(
            "WIFI:T:WPA;S:Home\\;Net;P:pass\\:123;;",
            QrCodeEngine.buildWifiPayload(ssid = "Home;Net", password = "pass:123", encryption = "WPA", hidden = false)
        )
        assertEquals(
            "WIFI:T:nopass;S:GuestNet;P:;H:true;;",
            QrCodeEngine.buildWifiPayload(ssid = "GuestNet", password = "ignored", encryption = "NONE", hidden = true)
        )
        val vcard = QrCodeEngine.buildContactPayload(
            fullName = "Aarav Sharma",
            phone = "+919876543210",
            email = "aarav@example.com",
            organization = "Aura Works"
        )
        assertTrue(vcard.startsWith("BEGIN:VCARD"))
        assertTrue(vcard.contains("FN:Aarav Sharma"))
        assertTrue(vcard.contains("TEL;TYPE=CELL:+919876543210"))
        assertTrue(vcard.endsWith("END:VCARD"))
    }

    // -------------------------------------------------------------------------
    // 6. Gemini / Local Offline Assistant Command Parser & Financial Safety Tests
    // -------------------------------------------------------------------------

    @Test
    fun assistantLocalParserHandlesMusicNotesAccountingAndSafetyChecks() {
        assertEquals(AssistantIntent.PauseMusic, GeminiAssistantEngine.parseLocally("pause music"))
        assertEquals(AssistantIntent.NextSong, GeminiAssistantEngine.parseLocally("next song"))
        assertEquals(AssistantIntent.AddCurrentToFavorites, GeminiAssistantEngine.parseLocally("Add song to favorites"))
        assertEquals(AssistantIntent.OpenNotebook, GeminiAssistantEngine.parseLocally("Open Notebook"))
        assertEquals(AssistantIntent.OpenMyHisab, GeminiAssistantEngine.parseLocally("Open My Hisab"))
        assertEquals(AssistantIntent.QueryTotalReceivable, GeminiAssistantEngine.parseLocally("How much money do I have to receive?"))
        assertEquals(AssistantIntent.QueryTotalPayable, GeminiAssistantEngine.parseLocally("How much do I have to pay?"))

        val playIntent = GeminiAssistantEngine.parseLocally("Play Kesariya")
        assertTrue(playIntent is AssistantIntent.PlaySong && playIntent.query == "Kesariya")

        val noteIntent = GeminiAssistantEngine.parseLocally("Create note Groceries: Milk and Bread")
        assertTrue(noteIntent is AssistantIntent.CreateNote && noteIntent.title == "Groceries" && noteIntent.content == "Milk and Bread")

        val balIntent = GeminiAssistantEngine.parseLocally("Show Ramesh balance")
        assertTrue(balIntent is AssistantIntent.QueryCustomerBalance && balIntent.customerName == "Ramesh")

        val receivedIntent = GeminiAssistantEngine.parseLocally("Received 500 from Ramesh for milk")
        assertTrue(
            receivedIntent is AssistantIntent.RecordTransactionRequest &&
                receivedIntent.customerName == "Ramesh" &&
                receivedIntent.amountPaise == 50000L &&
                receivedIntent.type == HisabTransactionEntity.TYPE_RECEIVED &&
                receivedIntent.description == "milk"
        )

        val givenIntent = GeminiAssistantEngine.parseLocally("Given 1250.50 to Suresh")
        assertTrue(
            givenIntent is AssistantIntent.RecordTransactionRequest &&
                givenIntent.customerName == "Suresh" &&
                givenIntent.amountPaise == 125050L &&
                givenIntent.type == HisabTransactionEntity.TYPE_GIVEN
        )

        // Ambiguous financial commands MUST ask for clarification instead of guessing
        val ambiguous = GeminiAssistantEngine.parseLocally("received some money from Ramesh")
        assertTrue(ambiguous is AssistantIntent.ClarificationNeeded)
    }

    @Test
    fun assistantCustomerMatcherRejectsAmbiguousPartialNames() {
        val customers = listOf(
            HisabCustomerEntity(id = "1", name = "Ramesh Kumar", phone = "9000000001", normalizedPhone = "9000000001"),
            HisabCustomerEntity(id = "2", name = "Ramesh Patel", phone = "9000000002", normalizedPhone = "9000000002"),
            HisabCustomerEntity(id = "3", name = "Suresh Traders", phone = "9000000003", normalizedPhone = "9000000003")
        )
        assertEquals("3", GeminiAssistantEngine.findMatchingCustomer("Suresh", customers)?.id)
        assertEquals("1", GeminiAssistantEngine.findMatchingCustomer("ramesh kumar", customers)?.id)
        // Ambiguous partial match ("Ramesh" matches two customers) must return null
        assertNull(GeminiAssistantEngine.findMatchingCustomer("Ramesh", customers))
    }

    // -------------------------------------------------------------------------
    // 7. Music Queue Navigation & Video Player Playback Math Tests
    // -------------------------------------------------------------------------

    @Test
    fun musicQueueNavigatorHandlesPrevNextRepeatAndShuffle() {
        // Sequential Next
        assertEquals(1, PlaybackQueueNavigator.nextIndex(3, 0, RepeatMode.ALL, isShuffle = false))
        assertEquals(2, PlaybackQueueNavigator.nextIndex(3, 1, RepeatMode.ALL, isShuffle = false))
        assertEquals(0, PlaybackQueueNavigator.nextIndex(3, 2, RepeatMode.ALL, isShuffle = false))
        assertNull(PlaybackQueueNavigator.nextIndex(3, 2, RepeatMode.OFF, isShuffle = false))

        // Sequential Previous
        assertEquals(1, PlaybackQueueNavigator.previousIndex(3, 2, RepeatMode.ALL, isShuffle = false))
        assertEquals(0, PlaybackQueueNavigator.previousIndex(3, 1, RepeatMode.ALL, isShuffle = false))
        assertEquals(2, PlaybackQueueNavigator.previousIndex(3, 0, RepeatMode.ALL, isShuffle = false))
        assertEquals(0, PlaybackQueueNavigator.previousIndex(3, 0, RepeatMode.OFF, isShuffle = false))
        assertEquals(0, PlaybackQueueNavigator.previousIndex(1, 0, RepeatMode.ALL, isShuffle = false))

        // Shuffle never stalls on currentIndex when queueSize > 1
        assertEquals(2, PlaybackQueueNavigator.nextIndex(3, 1, RepeatMode.ALL, isShuffle = true) { 1 })
        assertEquals(0, PlaybackQueueNavigator.previousIndex(3, 1, RepeatMode.ALL, isShuffle = true) { 1 })
    }

    @Test
    fun videoPlaybackMathFormatsTimeAndNavigatesVideoQueue() {
        assertEquals("00:00", VideoPlaybackMath.formatDurationMs(0L))
        assertEquals("04:05", VideoPlaybackMath.formatDurationMs(245_000L))
        assertEquals("1:01:05", VideoPlaybackMath.formatDurationMs(3_665_000L))
        assertEquals("-01:30", VideoPlaybackMath.formatRemainingMs(60_000L, 150_000L))
        assertEquals("1X", VideoPlaybackMath.formatSpeedChip(1.0f))
        assertEquals("1.5X", VideoPlaybackMath.formatSpeedChip(1.5f))

        val videos = listOf(
            MediaItem(id = "v1", name = "Clip 1.mp4", type = "VIDEO", uri = "content://v1", size = 100L),
            MediaItem(id = "v2", name = "Clip 2.mp4", type = "VIDEO", uri = "content://v2", size = 100L),
            MediaItem(id = "v3", name = "Clip 3.mp4", type = "VIDEO", uri = "content://v3", size = 100L)
        )
        assertNull(VideoPlaybackMath.previousVideo(videos, "v1"))
        assertEquals("v2", VideoPlaybackMath.nextVideo(videos, "v1")?.id)
        assertEquals("v1", VideoPlaybackMath.previousVideo(videos, "v2")?.id)
        assertEquals("v3", VideoPlaybackMath.nextVideo(videos, "v2")?.id)
        assertNull(VideoPlaybackMath.nextVideo(videos, "v3"))

        // Crop scale factor fills a tall 9:20 container for a 16:9 video without shrinking below 1f
        val cropScale = VideoPlaybackMath.computeCropScale(1080f, 2400f, 1920, 1080)
        assertTrue(cropScale > 1.5f && cropScale <= 3.0f)
    }

    // -------------------------------------------------------------------------
    // 8. QR Studio Pro (SMS, WhatsApp, UPI, HEX Colors, 11 Templates, Logo EC)
    // -------------------------------------------------------------------------

    @Test
    fun qrCodeStudioSupportsExtendedFormatsHexColorsAndProfessionalTemplates() {
        assertEquals("SMSTO:+919876543210:Hello", QrCodeEngine.buildSmsPayload("+91 98765 43210", "Hello"))
        assertEquals("SMSTO:9876543210", QrCodeEngine.buildSmsPayload("9876543210", ""))
        assertEquals("https://wa.me/919876543210?text=Hi%20Aura", QrCodeEngine.buildWhatsAppPayload("+91 98765-43210", "Hi Aura"))
        assertEquals("https://wa.me/919876543210", QrCodeEngine.buildWhatsAppPayload("+91 9876543210"))

        val upi = QrCodeEngine.buildUpiPaymentPayload(
            upiId = "aura@upi",
            payeeName = "Aura Store",
            amount = "250.50",
            note = "Order 12"
        )
        assertTrue(upi.startsWith("upi://pay?pa=aura%40upi"))
        assertTrue(upi.contains("am=250.50"))
        assertTrue(upi.contains("cu=INR"))

        // HEX color parsing & formatting
        assertEquals(0xFFEA580C.toInt(), QrCodeEngine.parseHexColor("#EA580C"))
        assertEquals(0xFF06B6D4.toInt(), QrCodeEngine.parseHexColor("06b6d4"))
        assertNull(QrCodeEngine.parseHexColor("#GGGGGG"))
        assertNull(QrCodeEngine.parseHexColor("123"))
        assertEquals("#EA580C", QrCodeEngine.toHexColor(0xFFEA580C.toInt()))

        // All 11 professional templates are present and never auto-attach random bitmaps
        assertEquals(11, QrCodeEngine.PROFESSIONAL_TEMPLATES.size)
        assertTrue(QrCodeEngine.PROFESSIONAL_TEMPLATES.all { it.style.logoBitmap == null })
    }

    // -------------------------------------------------------------------------
    // 9. 7 Simple Professional Themes & Light/Dark Contrast Verification
    // -------------------------------------------------------------------------

    @Test
    fun simpleProfessionalThemesIncludeAllSevenPresetsWithProperLightDarkFlags() {
        val simple = com.example.data.model.AppTheme.simplePresets
        assertEquals(7, simple.size)
        val required = setOf(
            com.example.data.model.AppTheme.AMOLED_BLACK_CYAN,
            com.example.data.model.AppTheme.BLACK_WHITE,
            com.example.data.model.AppTheme.WHITE_BLACK,
            com.example.data.model.AppTheme.ORANGE_WHITE,
            com.example.data.model.AppTheme.NAVY_BLUE_WHITE,
            com.example.data.model.AppTheme.DARK_GREY_ORANGE,
            com.example.data.model.AppTheme.PURPLE_WHITE
        )
        assertEquals(required, simple.toSet())

        val orangeWhite = com.example.ui.theme.AuraThemePalettes.paletteFor(com.example.data.model.AppTheme.ORANGE_WHITE)
        assertTrue(orangeWhite.isLight)
        val whiteBlack = com.example.ui.theme.AuraThemePalettes.paletteFor(com.example.data.model.AppTheme.WHITE_BLACK)
        assertTrue(whiteBlack.isLight)
        val amoledCyan = com.example.ui.theme.AuraThemePalettes.paletteFor(com.example.data.model.AppTheme.AMOLED_BLACK_CYAN)
        assertFalse(amoledCyan.isLight)
        val darkGreyOrange = com.example.ui.theme.AuraThemePalettes.paletteFor(com.example.data.model.AppTheme.DARK_GREY_ORANGE)
        assertFalse(darkGreyOrange.isLight)

        // Default theme remains dark Cyberpunk Neon on blank storage
        assertEquals(com.example.data.model.AppTheme.CYBERPUNK_NEON, com.example.data.model.AppTheme.fromStoredName(null))
        assertEquals(com.example.data.model.AppTheme.ORANGE_WHITE, com.example.data.model.AppTheme.fromStoredName("ORANGE_WHITE"))
    }

    // -------------------------------------------------------------------------
    // 10. Floating Music Bubble Drag-to-Dismiss Target Detection
    // -------------------------------------------------------------------------

    @Test
    fun floatingBubbleDismissZoneDetectsCenterDropAndIgnoresOutsidePositions() {
        val w = 1080f
        val h = 2400f
        val fromBottom = 180f
        val radius = 160f

        // Directly over bottom-center dismiss circle
        assertTrue(
            com.example.ui.components.FloatingBubbleBoundsHelper.isInsideDismissZone(
                bubbleCenterX = 540f,
                bubbleCenterY = h - fromBottom,
                containerWidth = w,
                containerHeight = h,
                dismissCenterFromBottomPx = fromBottom,
                dismissCaptureRadiusPx = radius
            )
        )
        // Near edge inside capture radius
        assertTrue(
            com.example.ui.components.FloatingBubbleBoundsHelper.isInsideDismissZone(
                bubbleCenterX = 620f,
                bubbleCenterY = h - fromBottom - 80f,
                containerWidth = w,
                containerHeight = h,
                dismissCenterFromBottomPx = fromBottom,
                dismissCaptureRadiusPx = radius
            )
        )
        // Top-right corner is clearly outside dismiss zone
        assertFalse(
            com.example.ui.components.FloatingBubbleBoundsHelper.isInsideDismissZone(
                bubbleCenterX = 960f,
                bubbleCenterY = 400f,
                containerWidth = w,
                containerHeight = h,
                dismissCenterFromBottomPx = fromBottom,
                dismissCaptureRadiusPx = radius
            )
        )
        // Bottom-left far from center is outside dismiss zone
        assertFalse(
            com.example.ui.components.FloatingBubbleBoundsHelper.isInsideDismissZone(
                bubbleCenterX = 120f,
                bubbleCenterY = h - fromBottom,
                containerWidth = w,
                containerHeight = h,
                dismissCenterFromBottomPx = fromBottom,
                dismissCaptureRadiusPx = radius
            )
        )
    }
}
