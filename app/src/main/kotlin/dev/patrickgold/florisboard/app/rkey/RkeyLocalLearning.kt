package dev.patrickgold.florisboard.app.rkey

import android.content.Context
import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import java.util.concurrent.Executors

object RkeyLocalLearning {
    private val writer = Executors.newSingleThreadExecutor { task ->
        Thread(task, "rkey-local-learning").apply { isDaemon = true }
    }

    fun captureFinishedText(context: Context, editorInfo: EditorInfo?, inputConnection: InputConnection?) {
        if (editorInfo == null || inputConnection == null) return
        val enabled = context.getSharedPreferences("rkey_ai", Context.MODE_PRIVATE)
            .getBoolean("local_learning_enabled", false)
        if (!enabled || editorInfo.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0) return

        val inputType = editorInfo.inputType
        if (inputType and InputType.TYPE_MASK_CLASS != InputType.TYPE_CLASS_TEXT) return
        val variation = inputType and InputType.TYPE_MASK_VARIATION
        val excluded = setOf(
            InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_EMAIL_SUBJECT,
            InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_POSTAL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_URI,
        )
        if (variation in excluded) return

        val text = inputConnection.getTextBeforeCursor(4_000, 0)?.toString()?.trim().orEmpty()
        if (text.length < 12) return
        writer.execute {
            runCatching { ReplyMemoryStore(context.applicationContext).use { it.save(text) } }
        }
    }
}
