package com.example

import com.example.data.model.MediaItem
import com.example.voice.FavoriteTrackSelector
import com.example.voice.GateDecision
import com.example.voice.VoiceCommand
import com.example.voice.VoiceCommandGateStateMachine
import com.example.voice.VoiceKeywordParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class VoiceControlUnitTest {

    private fun sampleTrack(id: String, title: String): MediaItem = MediaItem(
        id = id,
        name = title,
        type = "audio",
        size = 3_500_000L,
        duration = 180L,
        uri = "content://media/external/audio/media/$id",
        artist = "Test Artist",
        album = "Test Album",
        isFavorite = true
    )

    @Test
    fun wakeWordFollowedByNextExecutesNextAndResetsGate() {
        val gate = VoiceCommandGateStateMachine(commandWindowDurationMs = 5_000L)
        assertEquals(VoiceCommandGateStateMachine.Stage.AWAITING_WAKE_WORD, gate.stage)

        val wakeDecision = gate.onKeywordSpotted("HEY_JARVIS", nowMs = 1_000L)
        assertTrue(wakeDecision is GateDecision.WakeWordActivated)
        assertEquals(VoiceCommandGateStateMachine.Stage.AWAITING_COMMAND, gate.stage)

        val cmdDecision = gate.onKeywordSpotted("NEXT", nowMs = 2_200L)
        assertEquals(GateDecision.ExecuteCommand(VoiceCommand.NEXT, isTestMode = false), cmdDecision)
        assertEquals(VoiceCommandGateStateMachine.Stage.AWAITING_WAKE_WORD, gate.stage)

        // A second bare "NEXT" right after must NOT execute without saying "Hey Jarvis" again
        val secondNext = gate.onKeywordSpotted("NEXT", nowMs = 2_800L)
        assertEquals(GateDecision.Ignored, secondNext)
    }

    @Test
    fun bareCommandsWithoutWakeWordAreStrictlyIgnored() {
        val gate = VoiceCommandGateStateMachine()
        val bareInputs = listOf(
            "NEXT", "PREVIOUS", "PLAY_SONG", "PAUSE_SONG",
            "VOLUME_UP", "VOLUME_DOWN", "FAVORITE_SONG",
            "Next", "Play Song", "Pause Song"
        )
        for (input in bareInputs) {
            val decision = gate.onKeywordSpotted(input, nowMs = 500L)
            assertEquals("Bare command $input must be ignored", GateDecision.Ignored, decision)
            assertEquals(VoiceCommandGateStateMachine.Stage.AWAITING_WAKE_WORD, gate.stage)
        }
    }

    @Test
    fun normalConversationAndUnknownPhrasesAreIgnored() {
        val gate = VoiceCommandGateStateMachine()
        val chatter = listOf(
            "", "   ", null, "hello there", "what time is it",
            "can we go next door", "jarvis", "hey google", "pause the movie"
        )
        for (phrase in chatter) {
            assertEquals(GateDecision.Ignored, gate.onKeywordSpotted(phrase, nowMs = 1_000L))
        }

        // Even after wake word is active, unknown/conversational phrases must NOT trigger actions
        assertTrue(gate.onKeywordSpotted("HEY_JARVIS", nowMs = 2_000L) is GateDecision.WakeWordActivated)
        for (phrase in chatter) {
            assertEquals(GateDecision.Ignored, gate.onKeywordSpotted(phrase, nowMs = 3_000L))
        }
        assertEquals(VoiceCommandGateStateMachine.Stage.AWAITING_COMMAND, gate.stage)
    }

    @Test
    fun allSevenCommandsExecuteAfterWakeWord() {
        val gate = VoiceCommandGateStateMachine()
        val cases = listOf(
            "PLAY_SONG" to VoiceCommand.PLAY_SONG,
            "PAUSE_SONG" to VoiceCommand.PAUSE_SONG,
            "NEXT" to VoiceCommand.NEXT,
            "PREVIOUS" to VoiceCommand.PREVIOUS,
            "VOLUME_UP" to VoiceCommand.VOLUME_UP,
            "VOLUME_DOWN" to VoiceCommand.VOLUME_DOWN,
            "FAVORITE_SONG" to VoiceCommand.FAVORITE_SONG
        )

        var now = 1_000L
        for ((rawLabel, expectedCommand) in cases) {
            val wake = gate.onKeywordSpotted("HEY_JARVIS", nowMs = now)
            assertTrue(wake is GateDecision.WakeWordActivated)
            now += 1_000L
            val decision = gate.onKeywordSpotted(rawLabel, nowMs = now)
            assertEquals(GateDecision.ExecuteCommand(expectedCommand, isTestMode = false), decision)
            assertEquals(VoiceCommandGateStateMachine.Stage.AWAITING_WAKE_WORD, gate.stage)
            now += 1_000L
        }
    }

    @Test
    fun commandWindowExpiresCleanlyAndRejectsLateCommand() {
        val gate = VoiceCommandGateStateMachine(commandWindowDurationMs = 5_000L)
        assertTrue(gate.onKeywordSpotted("HEY_JARVIS", nowMs = 10_000L) is GateDecision.WakeWordActivated)
        assertEquals(3_000L, gate.remainingWindowMs(nowMs = 12_000L))

        val tick = gate.onTick(nowMs = 15_000L)
        assertEquals(GateDecision.CommandWindowExpired, tick)
        assertEquals(VoiceCommandGateStateMachine.Stage.AWAITING_WAKE_WORD, gate.stage)
        assertEquals(0L, gate.remainingWindowMs(nowMs = 15_000L))

        // Late "NEXT" after expiration must be ignored
        assertEquals(GateDecision.Ignored, gate.onKeywordSpotted("NEXT", nowMs = 15_100L))
    }

    @Test
    fun testModeDetectsWakeWordWithoutOpeningCommandExecution() {
        val gate = VoiceCommandGateStateMachine()
        val decision = gate.onKeywordSpotted("HEY_JARVIS", nowMs = 500L, isTestMode = true)
        assertTrue(decision is GateDecision.WakeWordActivated)
        assertTrue((decision as GateDecision.WakeWordActivated).isTestMode)
        assertEquals(VoiceCommandGateStateMachine.Stage.AWAITING_WAKE_WORD, gate.stage)

        // Following "NEXT" must NOT execute in test mode
        assertEquals(GateDecision.Ignored, gate.onKeywordSpotted("NEXT", nowMs = 800L, isTestMode = true))
    }

    @Test
    fun disablingResetsActiveCommandWindow() {
        val gate = VoiceCommandGateStateMachine()
        gate.onKeywordSpotted("HEY_JARVIS", nowMs = 1_000L)
        assertEquals(VoiceCommandGateStateMachine.Stage.AWAITING_COMMAND, gate.stage)

        gate.reset()
        assertEquals(VoiceCommandGateStateMachine.Stage.AWAITING_WAKE_WORD, gate.stage)
        assertEquals(GateDecision.Ignored, gate.onKeywordSpotted("PAUSE_SONG", nowMs = 1_500L))
    }

    @Test
    fun deterministicFavoriteSongSelectionCyclesAndHandlesEmptySafely() {
        // Empty favorites -> returns null cleanly (no crash)
        assertNull(FavoriteTrackSelector.selectNextFavorite(emptyList(), null))
        assertNull(FavoriteTrackSelector.selectNextFavorite(emptyList(), "fav-1"))

        val f1 = sampleTrack("fav-1", "Alpha")
        val f2 = sampleTrack("fav-2", "Beta")
        val f3 = sampleTrack("fav-3", "Gamma")
        val favs = listOf(f1, f2, f3)

        // No stored last ID -> first favorite
        assertEquals(f1, FavoriteTrackSelector.selectNextFavorite(favs, null))
        // After f1 -> f2
        assertEquals(f2, FavoriteTrackSelector.selectNextFavorite(favs, "fav-1"))
        // After f2 -> f3
        assertEquals(f3, FavoriteTrackSelector.selectNextFavorite(favs, "fav-2"))
        // After f3 -> wraps back to f1
        assertEquals(f1, FavoriteTrackSelector.selectNextFavorite(favs, "fav-3"))
        // Previously stored ID removed from favorites -> safely plays first favorite
        assertEquals(f1, FavoriteTrackSelector.selectNextFavorite(favs, "deleted-id"))
    }

    @Test
    fun packagedOfflineKwsModelAssetsAndKeywordTokensAreValid() {
        val assetDir = sequenceOf(
            File("src/main/assets/sherpa-onnx-kws"),
            File("app/src/main/assets/sherpa-onnx-kws")
        ).firstOrNull { it.exists() && it.isDirectory }

        assertNotNull("sherpa-onnx-kws assets directory must exist", assetDir)
        val dir = assetDir!!

        val requiredFiles = listOf(
            "encoder-epoch-12-avg-2-chunk-16-left-64.int8.onnx",
            "decoder-epoch-12-avg-2-chunk-16-left-64.onnx",
            "joiner-epoch-12-avg-2-chunk-16-left-64.int8.onnx",
            "bpe.model",
            "tokens.txt",
            "keywords_wake.txt",
            "keywords_commands.txt"
        )
        for (name in requiredFiles) {
            val f = File(dir, name)
            assertTrue("Missing KWS asset file: $name", f.exists() && f.length() > 0L)
        }

        // Load valid token set from tokens.txt
        val validTokens = File(dir, "tokens.txt")
            .readLines()
            .mapNotNull { it.trim().split(Regex("\\s+")).firstOrNull() }
            .filter { it.isNotEmpty() }
            .toSet()
        assertTrue("tokens.txt must contain BPE vocabulary", validTokens.size >= 400)

        // Verify keywords_wake.txt has HEY_JARVIS and all tokens exist in tokens.txt
        val wakeLines = File(dir, "keywords_wake.txt").readLines().map { it.trim() }.filter { it.isNotEmpty() }
        assertTrue("keywords_wake.txt must contain at least one wake phrase", wakeLines.isNotEmpty())
        var foundWakeLabel = false
        for (line in wakeLines) {
            val parts = line.split(Regex("\\s+"))
            val labelToken = parts.firstOrNull { it.startsWith("@") }
            assertNotNull("Wake line missing @LABEL: $line", labelToken)
            val label = labelToken!!.removePrefix("@")
            assertTrue("Wake label must match parser: $label", VoiceKeywordParser.isWakeWordMatch(label))
            foundWakeLabel = true

            val bpeTokens = parts.filterNot { it.startsWith(":") || it.startsWith("#") || it.startsWith("@") }
            assertTrue("Wake line must have BPE tokens: $line", bpeTokens.isNotEmpty())
            for (tok in bpeTokens) {
                assertTrue("Token '$tok' from keywords_wake.txt missing in tokens.txt", tok in validTokens)
            }
        }
        assertTrue(foundWakeLabel)

        // Verify keywords_commands.txt covers all 7 commands and every BPE token exists in tokens.txt
        val cmdLines = File(dir, "keywords_commands.txt").readLines().map { it.trim() }.filter { it.isNotEmpty() }
        val parsedCommands = mutableSetOf<VoiceCommand>()
        for (line in cmdLines) {
            val parts = line.split(Regex("\\s+"))
            val labelToken = parts.firstOrNull { it.startsWith("@") }
            assertNotNull("Command line missing @LABEL: $line", labelToken)
            val label = labelToken!!.removePrefix("@")
            val parsed = VoiceKeywordParser.parseCommand(label)
            assertNotNull("Command label must parse to VoiceCommand: $label", parsed)
            parsedCommands.add(parsed!!)

            val bpeTokens = parts.filterNot { it.startsWith(":") || it.startsWith("#") || it.startsWith("@") }
            assertTrue("Command line must have BPE tokens: $line", bpeTokens.isNotEmpty())
            for (tok in bpeTokens) {
                assertTrue("Token '$tok' from keywords_commands.txt missing in tokens.txt", tok in validTokens)
            }
        }
        assertEquals("All 7 VoiceCommands must be present in keywords_commands.txt", VoiceCommand.entries.toSet(), parsedCommands)
        assertFalse(VoiceKeywordParser.isWakeWordMatch("NEXT"))
    }
}
