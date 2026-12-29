package dev.patrickgold.florisboard.app.rkey

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object RkeyGeminiClient {
    suspend fun generate(apiKey: String, instruction: String, draft: String): String = withContext(Dispatchers.IO) {
        require(apiKey.isNotBlank()) { "Add a Gemini API key in Rkey AI settings first." }
        require(draft.isNotBlank()) { "Enter text to work on." }
        try {
            request(apiKey, instruction, draft)
        } catch (e: GeminiHttpException) {
            if (e.statusCode != 503) throw IllegalStateException(e.userMessage(), e)
            delay(e.retryAfterMillis ?: 1_200L)
            try {
                request(apiKey, instruction, draft)
            } catch (retryError: GeminiHttpException) {
                throw IllegalStateException(retryError.userMessage(), retryError)
            }
        }
    }

    private fun request(apiKey: String, instruction: String, draft: String): String {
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
            val response = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                val retryAfterMillis = connection.getHeaderField("Retry-After")
                    ?.toLongOrNull()
                    ?.takeIf { it > 0 }
                    ?.times(1_000L)
                    ?.coerceAtMost(8_000L)
                throw GeminiHttpException(status, response, retryAfterMillis)
            }
            val steps = JSONObject(response).getJSONArray("steps")
            return buildString {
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

    private class GeminiHttpException(
        val statusCode: Int,
        private val responseBody: String,
        val retryAfterMillis: Long?,
    ) : Exception() {
        fun userMessage(): String {
            if (statusCode == 503) {
                return "Gemini is temporarily busy (HTTP 503). Rkey retried once; try again shortly."
            }
            val detail = runCatching {
                JSONObject(responseBody).optJSONObject("error")?.optString("message")
            }.getOrNull()?.takeIf { !it.isNullOrBlank() }?.take(180)
            return buildString {
                append("Gemini request failed (HTTP ").append(statusCode).append(").")
                if (detail != null) append(' ').append(detail)
            }
        }
    }
}
