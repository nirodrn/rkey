package dev.patrickgold.florisboard.app.rkey

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object RkeyGeminiClient {
    suspend fun generate(apiKey: String, instruction: String, draft: String): String = withContext(Dispatchers.IO) {
        require(apiKey.isNotBlank()) { "Add a Gemini API key in Rkey AI settings first." }
        require(draft.isNotBlank()) { "Enter text to work on." }
        val prompt = "$instruction\n\nText supplied by the user:\n$draft"
        val body = JSONObject()
            .put("model", "gemini-3.8-flash")
            .put("input", prompt)
            .put("store", false)
        val connection = URL("https://generativelanguage.googleapis.com/v1beta/interactions")
            .openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.setRequestProperty("x-goog-api-key", apiKey)
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val response = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            if (status !in 200..299) error("Gemini request failed (HTTP $status). Check the key and try again.")
            val steps = JSONObject(response).getJSONArray("steps")
            buildString {
                for (index in 0 until steps.length()) {
                    val step = steps.getJSONObject(index)
                    if (step.optString("type") != "model_output") continue
                    val content = step.optJSONArray("content") ?: continue
                    for (contentIndex in 0 until content.length()) {
                        val item = content.getJSONObject(contentIndex)
                        if (item.optString("type") == "text") append(item.optString("text"))
                    }
                }
            }.trim().also { if (it.isBlank()) error("Gemini returned no text. Try again.") }
        } finally {
            connection.disconnect()
        }
    }
}
