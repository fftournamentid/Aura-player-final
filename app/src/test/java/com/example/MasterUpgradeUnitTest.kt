package com.example

import com.example.data.model.HisabCustomerEntity
import com.example.data.model.HisabTransactionEntity
import com.example.data.model.MediaItem
import com.example.hisab.HisabLedgerCalculator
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
}
