package com.kai.assistant

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.telecom.Call
import android.telecom.CallScreeningService

class KaiCallScreener : CallScreeningService() {

    override fun onScreenCall(callDetails: Call.Details) {
        val rawNumber = callDetails.handle?.schemeSpecificPart ?: ""
        val digits = rawNumber.filter { it.isDigit() }
        val silence = shouldSilenceNumber(digits)

        val response = CallResponse.Builder()
            .setSilenceCall(silence)
            .setRejectCall(false)
            .setSkipCallLog(false)
            .setSkipNotification(silence)
            .build()

        respondToCall(callDetails, response)
    }

    private fun shouldSilenceNumber(digits: String): Boolean {
        if (digits.isEmpty()) return false
        // 1. Silence unknown calls starting with 020
        if (digits.startsWith("020")) return true

        // 2. Silence spam numbers sharing the same leading pattern with only slight trailing digit variation
        if (digits.length >= 7) {
            val sharedPrefix = digits.take(digits.length - 2)
            val tail = digits.takeLast(2)
            val samePrefixSpam = sharedPrefix.startsWith("020") ||
                (sharedPrefix.take(4) == "0200" || sharedPrefix.take(4) == "0201") ||
                (sharedPrefix.drop(3).toSet().size <= 2 && tail.all { it.isDigit() })
            if (samePrefixSpam) return true
        }
        return false
    }
}

class KaiNotificationReaderService : NotificationListenerService() {
    companion object {
        val recentNotifications = mutableListOf<String>()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val pkg = sbn.packageName ?: return
        val extras = sbn.notification?.extras ?: return
        val title = extras.getString(Notification.EXTRA_TITLE) ?: ""
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
        if (title.isNotEmpty() || text.isNotEmpty()) {
            synchronized(recentNotifications) {
                recentNotifications.add(0, "[$pkg] $title: $text")
                if (recentNotifications.size > 50) recentNotifications.removeLast()
            }
        }
    }
}

class KaiForegroundService : Service() {
    override fun onCreate() {
        super.onCreate()
        startForegroundNotification()
    }

    private fun startForegroundNotification() {
        val channelId = "kai_assistant_fg"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Kai Active Assistant",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, channelId)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        val notification = builder
            .setContentTitle("Kai Assistant Active")
            .setContentText("Voice router, web search, memory & background jobs running")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .build()
        startForeground(3001, notification)
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

class KaiDeviceController(private val context: Context) {

    fun setFlashlight(enabled: Boolean) {
        val camMgr = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        camMgr.cameraIdList.firstOrNull()?.let { id ->
            camMgr.setTorchMode(id, enabled)
        }
    }

    fun openApp(packageName: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return true
    }

    fun openWhatsApp() = openApp("com.whatsapp")
    fun openYouTube() = openApp("com.google.android.youtube")
    fun openInstagram() = openApp("com.instagram.android")

    fun openWifiControls() {
        val action = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Settings.Panel.ACTION_WIFI
        } else {
            Settings.ACTION_WIFI_SETTINGS
        }
        context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun openBluetoothControls() {
        context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun openMobileDataControls() {
        context.startActivity(Intent(Settings.ACTION_DATA_ROAMING_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

data class AudioVideoLabPipeline(
    var importedMediaUri: Uri? = null,
    var backgroundMusicUri: Uri? = null,
    val tracksToMerge: MutableList<Uri> = mutableListOf(),
    var isolatePrimarySpeakerVoice: Boolean = true,
    var extractAudioFromVideo: Boolean = false,
    var exportFormat: String = "MP3" // MP3, WAV, or MP4
) {
    fun importMedia(uri: Uri) {
        importedMediaUri = uri
    }

    fun importBackgroundMusic(uri: Uri) {
        backgroundMusicUri = uri
    }

    fun addTrackToMerge(uri: Uri) {
        tracksToMerge.add(uri)
    }
}
