package com.jarvis.assistant

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.accessibility.AccessibilityManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var tts: TextToSpeech
    private lateinit var status: TextView
    private lateinit var heard: TextView
    private var recognizer: SpeechRecognizer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 36, 28, 36)
            setBackgroundColor(0xFF07111F.toInt())
        }
        val title = TextView(this).apply {
            text = "J.A.R.V.I.S"
            textSize = 34f
            setTextColor(0xFF53D8FB.toInt())
            gravity = Gravity.CENTER
        }
        status = TextView(this).apply {
            text = "Mobile control assistant"
            textSize = 18f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 18)
        }
        heard = TextView(this).apply {
            text = "Pehle Mobile Control enable karein"
            textSize = 15f
            setTextColor(0xFFB8C7D9.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 24)
        }
        val enable = Button(this).apply {
            text = "1. Enable Mobile Control"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
        val backgroundOn = Button(this).apply {
            text = "3. Start Always-On Voice"
            setOnClickListener {
                if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                    val service = Intent(this@MainActivity, JarvisListeningService::class.java)
                    if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(service) else startService(service)
                    say("Continuous voice mode shuru. Hey Jarvis boliye.")
                } else requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 10)
            }
        }
        val backgroundOff = Button(this).apply {
            text = "Stop Background Listening"
            setOnClickListener {
                startService(Intent(this@MainActivity, JarvisListeningService::class.java).setAction("STOP"))
                say("Background listening band kar diya.")
            }
        }
        val listen = Button(this).apply {
            text = "2. Bolo Jarvis"
            textSize = 18f
            setOnClickListener { listenNow() }
        }
        root.addView(title); root.addView(status); root.addView(heard)
        root.addView(enable); root.addView(listen); root.addView(backgroundOn); root.addView(backgroundOff)
        setContentView(root)
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 10)
        }
    }

    override fun onInit(result: Int) {
        if (result == TextToSpeech.SUCCESS) tts.language = Locale("hi", "IN")
    }

    private fun say(message: String) {
        status.text = message
        if (::tts.isInitialized) tts.speak(message, TextToSpeech.QUEUE_FLUSH, null, "jarvis")
    }

    private fun mobileControlEnabled(): Boolean {
        val manager = getSystemService(ACCESSIBILITY_SERVICE) as AccessibilityManager
        return manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .any { it.resolveInfo.serviceInfo.packageName == packageName &&
                it.resolveInfo.serviceInfo.name.endsWith("JarvisAccessibilityService") }
    }

    private fun listenNow() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            say("Speech recognition is not available on this phone."); return
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 10); return
        }
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(this)
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Jarvis ko command dein")
        }
        recognizer?.setRecognitionListener(object : android.speech.RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { status.text = "Sun raha hoon..." }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { status.text = "Command samajh raha hoon..." }
            override fun onError(error: Int) { say("Awaaz samajh nahi aayi. Dobara boliye.") }
            override fun onResults(results: Bundle?) {
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                heard.text = "Aapne kaha: $spoken"
                handleCommand(spoken.lowercase(Locale.ROOT))
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        recognizer?.startListening(intent)
    }

    private fun handleCommand(command: String) {
        if ((command.contains("subscribe") || command.contains("सब्सक्राइब")) &&
            (command.contains("mrbeast") || command.contains("मिस्टर बीस्ट"))) {
            if (!mobileControlEnabled()) {
                say("Pehle Enable Mobile Control dabakar Jarvis Accessibility service on karein.")
                return
            }
            val launch = packageManager.getLaunchIntentForPackage("com.google.android.youtube")
            if (launch == null) { say("YouTube phone mein install nahi hai."); return }
            say("YouTube khol raha hoon. MrBeast ko subscribe karne ki koshish karunga.")
            startActivity(launch)
            window.decorView.postDelayed({
                sendBroadcast(Intent(JarvisAccessibilityService.ACTION_RUN_TASK).setPackage(packageName)
                    .putExtra(JarvisAccessibilityService.EXTRA_TASK, "subscribe_mrbeast"))
            }, 1800)
            return
        }
        when {
            command.contains("youtube") || command.contains("यूट्यूब") -> openApp("com.google.android.youtube", "YouTube")
            command.contains("whatsapp") || command.contains("व्हाट्सएप") -> openApp("com.whatsapp", "WhatsApp")
            command.contains("chrome") || command.contains("क्रोम") -> openApp("com.android.chrome", "Chrome")
            command.contains("settings") || command.contains("सेटिंग") -> {
                startActivity(Intent(Settings.ACTION_SETTINGS)); say("Settings khol raha hoon.")
            }
            command.contains("home") || command.contains("होम") -> {
                val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(i); say("Home screen khol raha hoon.")
            }
            else -> say("Ye task abhi supported nahi hai. YouTube kholo, WhatsApp kholo, ya MrBeast ko subscribe karo boliye.")
        }
    }

    private fun openApp(packageName: String, appName: String) {
        val launch = packageManager.getLaunchIntentForPackage(packageName)
        if (launch != null) { startActivity(launch); say("$appName khol raha hoon.") }
        else say("$appName phone mein nahi mila.")
    }

    override fun onDestroy() {
        recognizer?.destroy()
        if (::tts.isInitialized) tts.shutdown()
        super.onDestroy()
    }
}
