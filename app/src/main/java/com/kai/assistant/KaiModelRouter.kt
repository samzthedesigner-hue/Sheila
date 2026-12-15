package com.kai.assistant

import android.content.Context
import java.io.File
import java.security.MessageDigest

enum class KaiTask {
    TEXT_CHAT_OR_CODE,
    VISION_CLASSIFY,
    YOLO_OBJECT_FACE,
    VOICE_VAD,
    MEXICAN_VOICE_SPEAK,
    WEB_SEARCH_AND_TOOLS,
    AUDIO_VIDEO_LAB
}

data class ModelFileStatus(
    val exists: Boolean,
    val path: String,
    val bundled: Boolean = false,
    val bytes: Long = 0L
)

/**
 * Resolves the one model needed by a task. Model files are shipped in APK assets;
 * they are copied to private app storage on first use because native runtimes need
 * a seekable filesystem path. No network access or model download happens here.
 */
class KaiModelRouter(private val context: Context) {
    companion object {
        const val TEXT_MODEL_PATH = "smollm2-135m.gguf"
        const val VISION_MODEL_PATH = "mobilenet_v3_small.tflite"
        const val YOLO_MODEL_PATH = "tiny_yolo_quant.tflite"
        const val VAD_MODEL_PATH = "silero_vad.onnx"
        const val VOICE_MODEL_PATH = "es_MX-cortana-19669-epoch-high.onnx"
        const val VOICE_CONFIG_PATH = "es_MX-cortana-19669-epoch-high.onnx.json"
        private const val ASSET_DIR = "models"
    }

    private val modelDirectory = File(context.filesDir, "models").apply { mkdirs() }
    @Volatile private var activeRoute: KaiTask? = null

    private fun filename(task: KaiTask): String? = when (task) {
        KaiTask.TEXT_CHAT_OR_CODE -> TEXT_MODEL_PATH
        KaiTask.VISION_CLASSIFY -> VISION_MODEL_PATH
        KaiTask.YOLO_OBJECT_FACE -> YOLO_MODEL_PATH
        KaiTask.VOICE_VAD -> VAD_MODEL_PATH
        KaiTask.MEXICAN_VOICE_SPEAK -> VOICE_MODEL_PATH
        KaiTask.WEB_SEARCH_AND_TOOLS, KaiTask.AUDIO_VIDEO_LAB -> null
    }

    fun inspectModel(task: KaiTask): ModelFileStatus {
        val name = filename(task) ?: return when (task) {
            KaiTask.WEB_SEARCH_AND_TOOLS -> ModelFileStatus(true, "Built-in Android tools")
            KaiTask.AUDIO_VIDEO_LAB -> ModelFileStatus(false, "Audio/video processing engine not configured")
            else -> ModelFileStatus(false, "No model configured")
        }
        val target = File(modelDirectory, name)
        if (target.isFile && target.length() > 0L) {
            return ModelFileStatus(true, target.absolutePath, bundled = false, bytes = target.length())
        }
        return try {
            context.assets.open("$ASSET_DIR/$name").use { stream ->
                val bytes = stream.available().toLong()
                ModelFileStatus(bytes > 0, "APK assets/$ASSET_DIR/$name", bundled = true, bytes = bytes)
            }
        } catch (_: Exception) {
            ModelFileStatus(false, target.absolutePath)
        }
    }

    @Synchronized
    fun route(task: KaiTask): ModelFileStatus {
        // Only one heavy task route is active at a time. Runtime owners should close
        // their interpreter/context before activating a different route.
        if (activeRoute != task) activeRoute = task
        val name = filename(task) ?: return inspectModel(task)
        val target = File(modelDirectory, name)
        if (target.isFile && target.length() > 0L) {
            return ModelFileStatus(true, target.absolutePath, bundled = false, bytes = target.length())
        }
        return try {
            val temporary = File(modelDirectory, "$name.part")
            context.assets.open("$ASSET_DIR/$name").use { input ->
                temporary.outputStream().use { output -> input.copyTo(output) }
            }
            if (!temporary.isFile || temporary.length() == 0L) {
                temporary.delete()
                return ModelFileStatus(false, target.absolutePath)
            }
            if (!temporary.renameTo(target)) {
                temporary.copyTo(target, overwrite = true)
                temporary.delete()
            }
            ModelFileStatus(true, target.absolutePath, bundled = true, bytes = target.length())
        } catch (_: Exception) {
            ModelFileStatus(false, target.absolutePath)
        }
    }

    fun activeTask(): KaiTask? = activeRoute
    fun getModelsDirectories(): List<File> = listOf(modelDirectory)
}
