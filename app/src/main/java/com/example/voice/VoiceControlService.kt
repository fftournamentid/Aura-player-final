package com.example.voice

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.AuraApplication
import com.example.MainActivity
import com.example.R

/**
 * Android 14+ compliant Foreground Service (microphone | mediaPlayback) for offline
 * "Hey Jarvis" wake-word & voice command listening.
 *
 * - Started strictly from explicit user-initiated UI action while Aura Player is in foreground.
 * - Displays an ongoing persistent notification with a clear "Stop Voice Control" action.
 * - Uses START_NOT_STICKY so Android never attempts an illegal background microphone restart after kill.
 * - Immediately releases AudioRecord & sherpa-onnx native resources when stopped or destroyed.
 */
class VoiceControlService : Service() {

    private val voiceManager: VoiceControlManager
        get() = (application as AuraApplication).voiceControlManager

    private var notificationManager: NotificationManager? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (action == ACTION_STOP_VOICE_CONTROL) {
            stopAndCleanup()
            return START_NOT_STICKY
        }

        val testMode = intent?.getBooleanExtra(EXTRA_TEST_MODE, false) ?: false
        val initialTitle = "Hey Jarvis Voice Control"
        val initialSubtitle = if (testMode) {
            "Test mode: Say \"Hey Jarvis\""
        } else {
            "Listening offline for \"Hey Jarvis\""
        }

        val notification = buildNotification(initialTitle, initialSubtitle)
        val startedForeground = try {
            val fgType = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ->
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE or ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                else -> 0
            }
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgType)
            true
        } catch (se: SecurityException) {
            Log.e(TAG, "Foreground service SecurityException (Android 14+ restriction or missing mic permission)", se)
            false
        } catch (e: Exception) {
            Log.e(TAG, "Foreground service start failed: ${e.message}", e)
            false
        }

        if (!startedForeground) {
            voiceManager.onServiceDestroyed()
            stopSelf()
            return START_NOT_STICKY
        }

        val engineStarted = voiceManager.onServiceStarted(
            testMode = testMode,
            onNotificationUpdate = { title, subtitle ->
                try {
                    notificationManager?.notify(NOTIFICATION_ID, buildNotification(title, subtitle))
                } catch (_: Exception) {}
            }
        )

        if (!engineStarted) {
            stopAndCleanup()
        } else {
            acquireWakeLockSafely()
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        releaseWakeLockSafely()
        voiceManager.onServiceDestroyed()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun stopAndCleanup() {
        releaseWakeLockSafely()
        voiceManager.onServiceDestroyed()
        try {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {}
        stopSelf()
    }

    private fun acquireWakeLockSafely() {
        try {
            if (wakeLock?.isHeld == true) return
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "AuraPlayer:JarvisOfflineKws").apply {
                setReferenceCounted(false)
                // Re-acquired per session with 6-hour safety ceiling
                acquire(6L * 60L * 60L * 1000L)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Partial WakeLock unavailable: ${e.message}")
        }
    }

    private fun releaseWakeLockSafely() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (_: Exception) {}
        wakeLock = null
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Hey Jarvis Voice Control",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Active while Aura Player is listening locally for \"Hey Jarvis\" voice commands."
                setShowBadge(false)
            }
            notificationManager?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(title: String, subtitle: String): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            this,
            REQ_OPEN_APP,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, VoiceControlService::class.java).apply {
            action = ACTION_STOP_VOICE_CONTROL
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            REQ_STOP_SERVICE,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openAppPendingIntent)
            .addAction(
                android.R.drawable.ic_media_pause,
                "Stop Voice Control",
                stopPendingIntent
            )
            .build()
    }

    companion object {
        private const val TAG = "VoiceControlService"
        const val CHANNEL_ID = "aura_voice_control_channel"
        const val NOTIFICATION_ID = 4201
        const val ACTION_START_VOICE_CONTROL = "com.example.voice.ACTION_START_VOICE_CONTROL"
        const val ACTION_STOP_VOICE_CONTROL = "com.example.voice.ACTION_STOP_VOICE_CONTROL"
        const val EXTRA_TEST_MODE = "extra_test_mode"

        private const val REQ_OPEN_APP = 1001
        private const val REQ_STOP_SERVICE = 1002
    }
}
