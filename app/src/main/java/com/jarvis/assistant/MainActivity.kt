package com.jarvis.assistant

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.ActivityCompat
import java.text.SimpleDateFormat
import java.util.Date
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
            setBackgroundColor(0xFF101827.toInt())
        }
        val title = TextView(this).apply {
            text = "J.A.R.V.I.S"
            textSize = 32f
            setTextColor(0xFF53D8FB.toInt())
            gravity = Gravity.CENTER
        }
        status = TextView(this).apply {
            text = "Namaste! Main Jarvis hoon."
            textSize = 18f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 18)
        }
        heard = TextView(this).apply {
            text = "Aapka hukm?"
            textSize = 16f
            setTextColor(0xFFB8C7D9.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 28)
        }
        val listen = Button(this).apply {
            text = "🎙  Bolo Jarvis"
            textSize = 18f
            setOnClickListener { listenNow() }
        }
        root.addView(title); root.addView(status); root.addView(heard); root.addView(listen)
        setContentView(root)
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 10)
        }
        say("Namaste! Main Jarvis hoon. Boliye, kya karna hai?")
    }

    override fun onInit(result: Int) {
        if (result == TextToSpeech.SUCCESS) tts.language = Locale("hi", "IN")
    }

    private fun say(message: String) {
        status.text = message
        if (::tts.isInitialized) tts.speak(message, TextToSpeech.QUEUE_FLUSH, null, "jarvis")
    }

    private fun listenNow() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            say("Is phone mein speech recognition available nahi hai."); return
        }
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 10); return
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
            override fun onEndOfSpeech() { status.text = "Samajh raha hoon..." }
            override fun onError(error: Int) { say("Awaaz samajh nahi aayi. Dobara boliye.") }
            override fun onResults(results: Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                heard.text = "Aapne kaha: $text"
                handleCommand(text.lowercase(Locale.ROOT))
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        recognizer?.startListening(intent)
    }

    private fun handleCommand(command: String) {
        when {
            command.contains("youtube") || command.contains("यूट्यूब") -> openApp("com.google.android.youtube", "YouTube")
            command.contains("whatsapp") || command.contains("व्हाट्सएप") -> openApp("com.whatsapp", "WhatsApp")
            command.contains("chrome") || command.contains("क्रोम") -> openApp("com.android.chrome", "Chrome")
            command.contains("settings") || command.contains("सेटिंग") -> {
                startActivity(Intent(android.provider.Settings.ACTION_SETTINGS)); say("Settings khol raha hoon.")
            }
            command.contains("time") || command.contains("समय") || command.contains("बजे") -> {
                val time = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
                say("Abhi $time baj rahe hain.")
            }
            command.contains("call") || command.contains("कॉल") || command.contains("फोन लगाओ") -> {
                val number = command.filter { it.isDigit() || it == '+' }
                if (number.length >= 10) {
                    val callIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number"))
                    startActivity(callIntent); say("Dialer khol raha hoon. Call aap khud confirm karein.")
                } else say("Call karne ke liye number bhi boliye, ya contact manually chuniye.")
            }
            command.contains("message") || command.contains("मैसेज") || command.contains("व्हाट्सएप पर") -> {
                val text = command.substringAfter("message", "").ifBlank { "Namaste" }
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"; setPackage("com.whatsapp"); putExtra(Intent.EXTRA_TEXT, text)
                }
                try { startActivity(send); say("WhatsApp message tayyar hai. Bhejne se pehle check kar lein.") }
                catch (_: Exception) { say("WhatsApp install nahi hai.") }
            }
            command.contains("band") || command.contains("exit") || command.contains("बंद") -> say("Theek hai. Main yahin hoon.")
            else -> say("Ye command abhi nahi aati. YouTube, WhatsApp, Chrome, settings ya time bolkar dekhiye.")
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
