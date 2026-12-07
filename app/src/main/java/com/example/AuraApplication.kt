package com.example

import android.app.Application
import com.example.data.preferences.AuraPreferencesManager
import com.example.data.repository.AuraRepository
import com.example.player.AuraAudioPlayer
import com.example.voice.VoiceControlManager

class AuraApplication : Application() {
    val preferences: AuraPreferencesManager by lazy {
        AuraPreferencesManager(applicationContext)
    }

    val repository: AuraRepository by lazy {
        AuraRepository(applicationContext)
    }

    val audioPlayer: AuraAudioPlayer by lazy {
        AuraAudioPlayer(applicationContext)
    }

    val voiceControlManager: VoiceControlManager by lazy {
        VoiceControlManager(
            context = applicationContext,
            repository = repository,
            audioPlayer = audioPlayer
        )
    }
}
