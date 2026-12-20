package com.jarvis.assistant

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.content.pm.PackageManager
import android.Manifest
import android.content.Context
import java.util.Locale

class JarvisListeningService : Service() {
    private var recognizer: SpeechRecognizer? = null
    private var listening = false

    override fun onCreate() {
        super.onCreate()
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel("jarvis_voice", "Jarvis voice mode", NotificationManager.IMPORTANCE_LOW))
        }
        val notification = if (Build.VERSION.SDK_INT >= 26)
            Notification.Builder(this, "jarvis_voice")
        else @Suppress("DEPRECATION") Notification.Builder(this)
        notification.setContentTitle("Jarvis is listening")
            .setContentText("Continuous voice mode is active. Tap Stop in Jarvis to turn it off.")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true)
        startForeground(42, notification.build())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP") {
            listening = false
            recognizer?.destroy()
            stopForeground(true)
            stopSelf()
            return START_NOT_STICKY
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            stopSelf()
            return START_NOT_STICKY
        }
        listening = true
        beginListening()
        return START_STICKY
    }

    private fun beginListening() {
        if (!listening || !SpeechRecognizer.isRecognitionAvailable(this)) return
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(this)
        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: android.os.Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) { if (listening) android.os.Handler(mainLooper).postDelayed({ beginListening() }, 1200) }
            override fun onResults(results: android.os.Bundle?) {
                val phrase = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty().lowercase(Locale.ROOT)
                if (phrase.contains("hey jarvis") || phrase.contains("हे जार्विस") || phrase.contains("jarvis")) {
                    val command = phrase.replace("hey jarvis", "").replace("हे जार्विस", "").replace("jarvis", "").trim()
                    runSimpleCommand(command)
                }
                if (listening) android.os.Handler(mainLooper).postDelayed({ beginListening() }, 600)
            }
            override fun onPartialResults(partialResults: android.os.Bundle?) {}
            override fun onEvent(eventType: Int, params: android.os.Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        try { recognizer?.startListening(intent) } catch (_: Exception) {
            if (listening) android.os.Handler(mainLooper).postDelayed({ beginListening() }, 1500)
        }
    }

    private fun runSimpleCommand(command: String) {
        val text = command.trim()
        val packageToOpen = when {
            text.contains("youtube") || text.contains("यूट्यूब") -> "com.google.android.youtube"
            text.contains("whatsapp") || text.contains("व्हाट्सएप") -> "com.whatsapp"
            text.contains("chrome") || text.contains("क्रोम") -> "com.android.chrome"
            text.contains("instagram") || text.contains("इंस्टाग्राम") -> "com.instagram.android"
            text.contains("messages") || text.contains("sms") || text.contains("मैसेज") -> "com.google.android.apps.messaging"
            else -> null
        }
        if (packageToOpen != null) {
            val launch = packageManager.getLaunchIntentForPackage(packageToOpen) ?: return
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try { startActivity(launch) } catch (_: Exception) {}
            return
        }
        val task = when {
            text.contains("scroll down") || text.contains("neeche scroll") || text.contains("नीचे स्क्रॉल") -> "scroll_down"
            text.contains("scroll up") || text.contains("upar scroll") || text.contains("ऊपर स्क्रॉल") -> "scroll_up"
            text == "back" || text.contains("पीछे जाओ") -> "back"
            text == "home" || text.contains("होम स्क्रीन") -> "home"
            text.startsWith("tap ") || text.startsWith("click ") -> "tap|" + text.substringAfter(" ").trim()
            text.startsWith("type ") -> "type|" + text.substringAfter(" ").trim()
            else -> ""
        }
        if (task.isNotBlank()) sendBroadcast(Intent(JarvisAccessibilityService.ACTION_RUN_TASK)
            .setPackage(packageName).putExtra(JarvisAccessibilityService.EXTRA_TASK, task))
    }

    override fun onDestroy() {
        listening = false
        recognizer?.destroy()
        recognizer = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}