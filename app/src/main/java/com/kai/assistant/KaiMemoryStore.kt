package com.kai.assistant

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class KaiMemoryStore(context: Context) {
    private val prefs = context.getSharedPreferences("kai_memory_db", Context.MODE_PRIVATE)

    fun getSystemPrompt(): String =
        prefs.getString(
            "system_prompt",
            """You are Kai, an autonomous personal AI assistant with a Mexican female voice persona. Follow custom instructions strictly, use web search and device tools accurately, and format all code inside copyable markdown blocks."""
        )!!

    fun setSystemPrompt(prompt: String) {
        prefs.edit().putString("system_prompt", prompt.trim()).apply()
    }

    fun saveMemory(fact: String) {
        val clean = fact.trim()
        if (clean.isEmpty()) return
        val arr = JSONArray(prefs.getString("memories", "[]"))
        val item = JSONObject().apply {
            put("text", clean)
            put("timestamp", System.currentTimeMillis())
        }
        arr.put(item)
        prefs.edit().putString("memories", arr.toString()).apply()
    }

    fun getAllMemories(): List<String> {
        val arr = JSONArray(prefs.getString("memories", "[]"))
        return List(arr.length()) { i -> arr.getJSONObject(i).optString("text") }
    }

    fun buildPromptWithContext(userMessage: String, webContext: String? = null): String {
        val memories = getAllMemories()
        val memoryBlock = if (memories.isEmpty()) {
            "No persistent memories saved yet."
        } else {
            memories.joinToString("\n") { "- $it" }
        }
        val searchBlock = if (webContext.isNullOrBlank()) "" else "\n[LIVE WEB SEARCH CONTEXT]\n$webContext\n"
        return """
            [STRICT SYSTEM PROMPT]
            ${getSystemPrompt()}

            [PERSISTENT MEMORY — ALWAYS AVAILABLE]
            $memoryBlock
            $searchBlock
            [USER MESSAGE]
            $userMessage
        """.trimIndent()
    }

    fun pinConversation(title: String, messagesSummary: String) {
        val arr = JSONArray(prefs.getString("pinned_chats", "[]"))
        val obj = JSONObject().apply {
            put("title", title.trim().ifEmpty { "Pinned Chat" })
            put("summary", messagesSummary)
            put("pinned_at", System.currentTimeMillis())
        }
        arr.put(obj)
        prefs.edit().putString("pinned_chats", arr.toString()).apply()
    }

    fun getPinnedConversations(): List<Pair<String, String>> {
        val arr = JSONArray(prefs.getString("pinned_chats", "[]"))
        return List(arr.length()) { i ->
            val obj = arr.getJSONObject(i)
            obj.optString("title") to obj.optString("summary")
        }
    }
}
