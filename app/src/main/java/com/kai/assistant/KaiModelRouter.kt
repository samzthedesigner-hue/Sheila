package com.kai.assistant

enum class KaiTask {
    TEXT_CHAT_OR_CODE,
    VISION_CLASSIFY,
    YOLO_OBJECT_FACE,
    VOICE_VAD,
    MEXICAN_VOICE_SPEAK,
    WEB_SEARCH_AND_TOOLS,
    AUDIO_VIDEO_LAB
}

class KaiModelRouter {
    companion object {
        const val TEXT_MODEL_PATH = "models/model.gguf" // ~88.2 MB Q2_K text model
        const val VISION_MODEL_PATH = "models/mobilenet_v3_small.tflite" // ~10.2 MB vision model
        const val VAD_MODEL_PATH = "models/onnx/model_int8.onnx" // ~0.64 MB voice detector
        const val MEXICAN_VOICE_PATH = "models/es_MX-cortana-19669-epoch-high.onnx" // Mexican female voice
        const val YOLO_MODEL_PATH = "models/yolo_tiny_quant.tflite" // Quantized YOLO object & face model
    }

    private var activeRoute: String? = null

    fun route(task: KaiTask): String {
        val target = when (task) {
            KaiTask.TEXT_CHAT_OR_CODE -> TEXT_MODEL_PATH
            KaiTask.VISION_CLASSIFY -> VISION_MODEL_PATH
            KaiTask.YOLO_OBJECT_FACE -> YOLO_MODEL_PATH
            KaiTask.VOICE_VAD -> VAD_MODEL_PATH
            KaiTask.MEXICAN_VOICE_SPEAK -> MEXICAN_VOICE_PATH
            KaiTask.WEB_SEARCH_AND_TOOLS -> "TOOL://MULTI_WEB_SEARCH_AND_UTILITIES"
            KaiTask.AUDIO_VIDEO_LAB -> "TOOL://OFFLINE_AUDIO_VIDEO_LAB"
        }

        if (activeRoute != null && activeRoute != target) {
            unloadHeavyModel(activeRoute!!)
        }
        activeRoute = target
        return target
    }

    private fun unloadHeavyModel(previous: String) {
        if (previous == TEXT_MODEL_PATH || previous == YOLO_MODEL_PATH || previous == VISION_MODEL_PATH) {
            System.gc()
        }
    }
}
