package com.kai.assistant

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.*
import java.io.ByteArrayOutputStream
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var memory: KaiMemoryStore
    private lateinit var tools: KaiWebAndUtilityTools
    private lateinit var router: KaiModelRouter
    private lateinit var input: EditText
    private lateinit var log: TextView
    private lateinit var status: TextView
    private lateinit var voiceToggle: Switch
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var mxVoiceEnabled = true
    private var photoBase64: String? = null
    private val worker = Executors.newSingleThreadExecutor()
    private val cameraRequest = 4102

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        memory = KaiMemoryStore(this)
        tools = KaiWebAndUtilityTools(this)
        router = KaiModelRouter(this)
        mxVoiceEnabled = getPreferences(MODE_PRIVATE).getBoolean("mx_voice_enabled", true)
        tts = TextToSpeech(this, this)
        buildHud()
        append("KAI SYSTEM ONLINE")
        append("Local model files are checked on demand. Inference runtime availability is reported honestly.")
        appendModelStatus()
    }

    private fun buildHud() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 18, 18, 12)
            setBackgroundColor(android.graphics.Color.rgb(10, 14, 26))
        }
        val header = TextView(this).apply {
            text = "KAI  //  PERSONAL ASSISTANT"
            textSize = 20f
            typeface = android.graphics.Typeface.MONOSPACE
            setTextColor(0xFF00D4FF.toInt())
        }
        status = TextView(this).apply {
            text = "● SYSTEM INITIALISING"
            textSize = 11f
            typeface = android.graphics.Typeface.MONOSPACE
            setTextColor(0xFF00FF41.toInt())
        }
        log = TextView(this).apply {
            textSize = 14f
            typeface = android.graphics.Typeface.MONOSPACE
            setTextColor(0xFFEAF2FF.toInt())
            setPadding(12, 12, 12, 12)
        }
        val scroll = ScrollView(this).apply { addView(log) }
        val toolsRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val camera = Button(this).apply { text = "SNAP Q&A"; setOnClickListener { requestCameraAndCapture() } }
        val clearPhoto = Button(this).apply { text = "CLEAR PHOTO"; setOnClickListener { photoBase64 = null; append("Photo cleared.") } }
        toolsRow.addView(camera, LinearParams(0, -2, 1f))
        toolsRow.addView(clearPhoto, LinearParams(0, -2, 1f))
        voiceToggle = Switch(this).apply {
            text = "MX VOICE"
            isChecked = mxVoiceEnabled
            setTextColor(0xFF00D4FF.toInt())
            setOnCheckedChangeListener { _, checked ->
                mxVoiceEnabled = checked
                getPreferences(MODE_PRIVATE).edit().putBoolean("mx_voice_enabled", checked).apply()
                if (!checked) tts?.stop()
            }
        }
        input = EditText(this).apply {
            hint = "Ask Kai, calc 12*4, or paste a URL…"
            setSingleLine(true)
            imeOptions = EditorInfo.IME_ACTION_SEND
            setTextColor(0xFFFFFFFF.toInt())
            setHintTextColor(0xFF91A4C2.toInt())
            setBackgroundColor(0xFF12192C.toInt())
            setPadding(12, 12, 12, 12)
            setOnEditorActionListener { _, action, _ ->
                if (action == EditorInfo.IME_ACTION_SEND) { submit(); true } else false
            }
        }
        val send = Button(this).apply { text = "SEND"; setOnClickListener { submit() } }
        val bottom = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        bottom.addView(input, LinearParams(0, -2, 1f))
        bottom.addView(send)
        root.addView(header)
        root.addView(status)
        root.addView(scroll, LinearParams(-1, 0, 1f))
        root.addView(toolsRow)
        root.addView(voiceToggle)
        root.addView(bottom)
        setContentView(root)
    }

    private fun LinearLayout.addView(view: android.view.View, params: LinearParams) {
        addView(view, LinearLayout.LayoutParams(params.width, params.height, params.weight))
    }
    private data class LinearParams(val width: Int, val height: Int, val weight: Float = 0f)

    override fun onInit(result: Int) {
        ttsReady = result == TextToSpeech.SUCCESS
        if (ttsReady) {
            val locale = Locale.forLanguageTag("es-MX")
            val femaleMexicanVoice = tts?.voices?.firstOrNull {
                it.locale.language == "es" && it.locale.country.equals("MX", true) &&
                    it.features.any { feature -> feature.contains("female", true) }
            }
            if (femaleMexicanVoice != null) tts?.voice = femaleMexicanVoice
            val available = tts?.setLanguage(locale) ?: TextToSpeech.LANG_MISSING_DATA
            tts?.setPitch(1.08f)
            tts?.setSpeechRate(0.94f)
            if (available < TextToSpeech.LANG_AVAILABLE) runOnUiThread { append("Mexican Spanish TTS voice unavailable on this device; install/select an es-MX voice in Android settings.") }
        }
    }

    private fun submit() {
        val query = input.text.toString().trim()
        if (query.isEmpty()) return
        input.text.clear()
        append("YOU: $query")
        status.text = "● PROCESSING"
        worker.execute {
            val answer = try {
                when {
                    query.startsWith("calc ", true) -> tools.calculate(query.substringAfter(' '))
                    query.matches(Regex("""[0-9.()+*/ -]+""")) -> tools.calculate(query)
                    query.startsWith("http://", true) || query.startsWith("https://", true) ->
                        tools.fetchWebPageText(query)
                    query.startsWith("search ", true) ->
                        tools.searchWebAllSources(query.substringAfter(' '))
                    else -> {
                        val task = router.route(KaiTask.TEXT_CHAT_OR_CODE)
                        val available = router.inspectModel(KaiTask.TEXT_CHAT_OR_CODE)
                        if (available.exists) "Text model file found at: ${available.path}. This build has no GGUF inference engine bundled, so local text generation is not yet executable. Install a compatible runtime to enable inference." 
                        else "I can run built-in tools, but the local text model is missing. Expected: ${KaiModelRouter.TEXT_MODEL_PATH}. Place it in the app models directory."
                    }
                }
            } catch (e: Exception) { "Operation failed: ${e.message ?: e.javaClass.simpleName}" }
            runOnUiThread {
                append("KAI: $answer")
                status.text = "● READY"
                if (mxVoiceEnabled && ttsReady) tts?.speak(answer.take(1200), TextToSpeech.QUEUE_FLUSH, null, "kai-response")
            }
        }
    }

    private fun append(line: String) {
        log.append(line + "\n\n")
        (log.parent as? ScrollView)?.post { (log.parent as ScrollView).fullScroll(ScrollView.FOCUS_DOWN) }
    }

    private fun appendModelStatus() {
        val checks = listOf(KaiTask.TEXT_CHAT_OR_CODE, KaiTask.VISION_CLASSIFY, KaiTask.YOLO_OBJECT_FACE, KaiTask.VOICE_VAD)
        checks.forEach { task ->
            val result = router.inspectModel(task)
            append("${task.name}: ${if (result.exists) "FILE READY" else "MISSING"} — ${result.path}")
        }
    }

    private fun requestCameraAndCapture() {
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.CAMERA), cameraRequest)
            return
        }
        launchCamera()
    }

    private fun launchCamera() {
        val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
        if (intent.resolveActivity(packageManager) == null) { append("No camera application available."); return }
        startActivityForResult(intent, cameraRequest)
    }

    @Deprecated("Deprecated by Android; retained for broad API compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == cameraRequest && resultCode == Activity.RESULT_OK) {
            val bitmap = data?.extras?.get("data") as? Bitmap ?: run { append("Camera returned no preview image."); return }
            val scaled = scaleBitmap(bitmap, 1024)
            val bytes = ByteArrayOutputStream().use { out -> scaled.compress(Bitmap.CompressFormat.JPEG, 82, out); out.toByteArray() }
            photoBase64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
            append("Photo captured and encoded (${bytes.size} bytes). Preview thumbnail is held in memory.")
            append("Vision inference is unavailable until compatible TFLite/YOLO runtime integration is added.")
        }
    }

    private fun scaleBitmap(source: Bitmap, maxDim: Int): Bitmap {
        val ratio = minOf(1f, maxDim.toFloat() / maxOf(source.width, source.height))
        return if (ratio == 1f) source else Bitmap.createScaledBitmap(source, (source.width * ratio).toInt(), (source.height * ratio).toInt(), true)
    }

    override fun onDestroy() {
        worker.shutdownNow()
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
