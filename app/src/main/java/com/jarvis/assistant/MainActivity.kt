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
import android.view.ViewGroup
import android.view.accessibility.AccessibilityManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.graphics.Color
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.concurrent.thread

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var tts: TextToSpeech
    private lateinit var status: TextView
    private lateinit var transcript: TextView
    private lateinit var apiKey: EditText
    private lateinit var message: EditText
    private var recognizer: SpeechRecognizer? = null
    private val history = StringBuilder()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 24, 22, 20)
            setBackgroundColor(Color.rgb(5, 13, 27))
        }
        val title = TextView(this).apply {
            text = "J.A.R.V.I.S"
            textSize = 30f
            setTextColor(Color.rgb(83, 216, 251))
            gravity = Gravity.CENTER
            setPadding(0, 10, 0, 4)
        }
        val subtitle = TextView(this).apply {
            text = "PERSONAL AI • VOICE • MOBILE CONTROL"
            textSize = 10f
            letterSpacing = 1.2f
            setTextColor(Color.rgb(139, 163, 190))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 14)
        }
        status = TextView(this).apply {
            text = "Online hone ke liye API key add karein"
            textSize = 14f
            setTextColor(Color.rgb(108, 230, 190))
            gravity = Gravity.CENTER
            setPadding(8, 10, 8, 10)
        }
        apiKey = EditText(this).apply {
            hint = "Gemini API key (Google AI Studio)"
            setSingleLine(true)
            inputType = 129
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            setPadding(14, 8, 14, 8)
            setBackgroundColor(Color.rgb(20, 33, 52))
        }
        val chatScroll = ScrollView(this)
        transcript = TextView(this).apply {
            text = "Jarvis: Namaste! Main aapka personal AI assistant hoon. API key add karke mujhse baat shuru karein.\n"
            textSize = 15f
            setTextColor(Color.rgb(225, 235, 247))
            setPadding(12, 12, 12, 12)
        }
        chatScroll.addView(transcript)
        val chatParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        chatParams.setMargins(0, 10, 0, 10)
        message = EditText(this).apply {
            hint = "Jarvis se kuch bhi poochho..."
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            setPadding(14, 8, 14, 8)
            setBackgroundColor(Color.rgb(20, 33, 52))
        }
        val send = Button(this).apply {
            text = "SEND TO JARVIS"
            setOnClickListener {
                val q = message.text.toString().trim()
                if (q.isNotEmpty()) { message.setText(""); handleCommandOrAsk(q) }
            }
        }
        val listen = Button(this).apply {
            text = "🎙  BOLO JARVIS"
            textSize = 16f
            setOnClickListener { listenNow() }
        }
        val enable = Button(this).apply {
            text = "Enable Mobile Control"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
        val backgroundOn = Button(this).apply {
            text = "Start Background Voice (Hey Jarvis)"
            setOnClickListener {
                if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                    val service = Intent(this@MainActivity, JarvisListeningService::class.java)
                    if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(service) else startService(service)
                    say("Background voice mode shuru. Hey Jarvis boliye.")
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
        root.addView(title); root.addView(subtitle); root.addView(status); root.addView(apiKey)
        root.addView(chatScroll, chatParams); root.addView(message); root.addView(send)
        root.addView(listen); root.addView(enable); root.addView(backgroundOn); root.addView(backgroundOff)
        setContentView(root)
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 10)
        }
    }

    override fun onInit(result: Int) {
        if (result == TextToSpeech.SUCCESS) tts.language = Locale("hi", "IN")
    }

    private fun say(text: String) {
        status.text = text
        if (::tts.isInitialized) tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis")
    }

    private fun addChat(who: String, text: String) {
        transcript.append("\n$who: $text\n")
    }

    private fun mobileControlEnabled(): Boolean {
        val manager = getSystemService(ACCESSIBILITY_SERVICE) as AccessibilityManager
        return manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .any { it.resolveInfo.serviceInfo.packageName == packageName &&
                it.resolveInfo.serviceInfo.name.endsWith("JarvisAccessibilityService") }
    }

    private fun listenNow() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { say("Speech recognition is not available."); return }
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
            override fun onEndOfSpeech() { status.text = "Samajh raha hoon..." }
            override fun onError(error: Int) { say("Awaaz samajh nahi aayi. Dobara boliye.") }
            override fun onResults(results: Bundle?) {
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (spoken.isNotBlank()) { addChat("Aap", spoken); handleCommandOrAsk(spoken) }
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        recognizer?.startListening(intent)
    }

    private fun handleCommandOrAsk(raw: String) {
        val command = raw.lowercase(Locale.ROOT)
        when {
            command.contains("youtube") || command.contains("यूट्यूब") -> openApp("com.google.android.youtube", "YouTube")
            command.contains("whatsapp") || command.contains("व्हाट्सएप") -> openApp("com.whatsapp", "WhatsApp")
            command.contains("chrome") || command.contains("क्रोम") -> openApp("com.android.chrome", "Chrome")
            command.contains("settings") || command.contains("सेटिंग") -> {
                startActivity(Intent(Settings.ACTION_SETTINGS)); say("Settings khol raha hoon.")
            }
            command.contains("home screen") || command == "home" || command.contains("होम स्क्रीन") -> {
                sendAccessibilityTask("home")
                say("Home screen khol raha hoon.")
            }
            command == "back" || command.contains("go back") || command.contains("पीछे जाओ") -> {
                sendAccessibilityTask("back"); say("Back.")
            }
            command.contains("scroll down") || command.contains("neeche scroll") || command.contains("नीचे स्क्रॉल") -> {
                sendAccessibilityTask("scroll_down"); say("Neeche scroll kar raha hoon.")
            }
            command.contains("scroll up") || command.contains("upar scroll") || command.contains("ऊपर स्क्रॉल") -> {
                sendAccessibilityTask("scroll_up"); say("Upar scroll kar raha hoon.")
            }
            command.startsWith("tap ") || command.startsWith("click ") || command.startsWith("खोलो ") -> {
                val target = raw.substringAfter(" ").trim()
                sendAccessibilityTask("tap", target); say("$target par tap karne ki koshish kar raha hoon.")
            }
            command.startsWith("type ") || command.startsWith("लिखो ") -> {
                val value = raw.substringAfter(" ").trim()
                sendAccessibilityTask("type", value); say("Text type kar raha hoon.")
            }
            command.contains("mrbeast") || command.contains("mr beast") || command.contains("मिस्टर बीस्ट") -> {
                if (!mobileControlEnabled()) { say("Pehle Enable Mobile Control dabakar Jarvis service on karein."); return }
                val launch = packageManager.getLaunchIntentForPackage("com.google.android.youtube")
                if (launch == null) { say("YouTube phone mein install nahi hai."); return }
                say("YouTube khol raha hoon. Subscribe karne ki koshish karunga.")
                startActivity(launch)
                window.decorView.postDelayed({
                    sendBroadcast(Intent(JarvisAccessibilityService.ACTION_RUN_TASK).setPackage(packageName)
                        .putExtra(JarvisAccessibilityService.EXTRA_TASK, "subscribe_mrbeast"))
                }, 1800)
            }
            else -> askAi(raw)
        }
    }

    private fun askAi(question: String) {
        val key = apiKey.text.toString().trim()
        if (key.isEmpty()) {
            val msg = "Pehle Google AI Studio ki Gemini API key upar add karein. Free tier available ho sakta hai."
            addChat("Jarvis", msg); say(msg); return
        }
        addChat("Aap", question)
        status.text = "Jarvis soch raha hai..."
        history.append("User: ").append(question).append("\n")
        val prompt = history.toString()
        thread {
            var answer = ""
            var error = ""
            try {
                val connection = (URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash:generateContent").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 20000
                    readTimeout = 60000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("x-goog-api-key", key)
                }
                val body = JSONObject().apply {
                    put("system_instruction", JSONObject().put("parts", org.json.JSONArray().put(
                        "You are Jarvis, a helpful personal AI assistant. Speak naturally in Hindi or Hinglish matching the user's language. Be practical, concise, friendly, and honest. You are running on an Android phone. Never claim you performed a phone action unless the app actually did it."
                    )))
                    put("contents", org.json.JSONArray().put(
                        JSONObject().put("role", "user").put("parts", org.json.JSONArray().put(JSONObject().put("text", prompt)))
                    ))
                }
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val responseText = stream.bufferedReader().use { it.readText() }
                if (code !in 200..299) {
                    val detail = JSONObject(responseText).optJSONObject("error")?.optString("message").orEmpty()
                    error = "API error $code: $detail"
                } else {
                    val json = JSONObject(responseText)
                    val candidates = json.optJSONArray("candidates")
                    val content = candidates?.optJSONObject(0)?.optJSONObject("content")
                    val parts = content?.optJSONArray("parts")
                    if (parts != null) {
                        for (i in 0 until parts.length()) {
                            answer += parts.optJSONObject(i)?.optString("text").orEmpty()
                        }
                    }
                    if (answer.isBlank()) error = "AI ka jawab nahi mila. Dobara try karein."
                }
                connection.disconnect()
            } catch (e: Exception) {
                error = e.message ?: "Internet connection check karein."
            }
            runOnUiThread {
                if (answer.isNotBlank()) {
                    history.append("Jarvis: ").append(answer).append("\n")
                    addChat("Jarvis", answer)
                    status.text = "Jarvis online"
                    tts.speak(answer, TextToSpeech.QUEUE_FLUSH, null, "jarvis")
                } else {
                    addChat("Jarvis", error)
                    say(error)
                }
            }
        }
    }

    private fun sendAccessibilityTask(action: String, value: String = "") {
        if (!mobileControlEnabled()) {
            say("Pehle Enable Mobile Control dabakar Accessibility permission on karein.")
            return
        }
        sendBroadcast(Intent(JarvisAccessibilityService.ACTION_RUN_TASK).setPackage(packageName)
            .putExtra(JarvisAccessibilityService.EXTRA_TASK, if (value.isBlank()) action else "$action|$value"))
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
