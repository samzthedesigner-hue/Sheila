package com.kai.assistant

import android.content.Context
import java.io.File

enum class KaiTask {
    TEXT_CHAT_OR_CODE,
    VISION_CLASSIFY,
    YOLO_OBJECT_FACE,
    VOICE_VAD,
    MEXICAN_VOICE_SPEAK,
    WEB_SEARCH_AND_TOOLS,
    AUDIO_VIDEO_LAB
}

data class ModelFileStatus(val exists: Boolean, val path: String)

class KaiModelRouter(context: Context) {
    companion object {
        const val TEXT_MODEL_PATH = "smollm2-135m.gguf"
        const val VISION_MODEL_PATH = "mobilenet_v3_small.tflite"
        const val YOLO_MODEL_PATH = "tiny_yolo_quant.tflite"
        const val VAD_MODEL_PATH = "silero_vad.onnx"
    }

    private val externalModels = context.getExternalFilesDir("models")
    private val internalModels = File(context.filesDir, "models")
    private var activeRoute: KaiTask? = null

    fun inspectModel(task: KaiTask): ModelFileStatus {
        val filename = when (task) {
            KaiTask.TEXT_CHAT_OR_CODE -> TEXT_MODEL_PATH
            KaiTask.VISION_CLASSIFY -> VISION_MODEL_PATH
            KaiTask.YOLO_OBJECT_FACE -> YOLO_MODEL_PATH
            KaiTask.VOICE_VAD -> VAD_MODEL_PATH
            KaiTask.MEXICAN_VOICE_SPEAK -> return ModelFileStatus(true, "Android TextToSpeech (es-MX)")
            KaiTask.WEB_SEARCH_AND_TOOLS -> return ModelFileStatus(true, "Built-in Android tools")
            KaiTask.AUDIO_VIDEO_LAB -> return ModelFileStatus(false, "Audio/video processing engine not configured")
        }
        val candidates = listOfNotNull(externalModels?.let { File(it, filename) }, File(internalModels, filename))
        val found = candidates.firstOrNull { it.isFile && it.canRead() }
        return ModelFileStatus(found != null, found?.absolutePath ?: candidates.first().absolutePath)
    }

    fun route(task: KaiTask): ModelFileStatus {
        activeRoute = task
        return inspectModel(task)
    }

    fun getModelsDirectories(): List<File> = listOfNotNull(externalModels, internalModels)
}
