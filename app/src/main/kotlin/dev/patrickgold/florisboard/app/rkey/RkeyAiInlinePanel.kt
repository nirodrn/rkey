package dev.patrickgold.florisboard.app.rkey

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.patrickgold.florisboard.FlorisImeService
import kotlinx.coroutines.launch

/** Compact Gemini controls and preview embedded above the still-visible QWERTY keyboard. */
@Composable
fun RkeyAiInlinePanel() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sessionVersion = FlorisImeService.rkeyAiSessionVersion
    val originDraft = FlorisImeService.rkeyAiOriginDraft
    val hasEditorTarget = FlorisImeService.rkeyAiHasEditorTarget
    val apiKey = remember(context, sessionVersion) {
        RkeySecureSettings.readGeminiKey(context).orEmpty()
    }
    var result by remember(sessionVersion) { mutableStateOf("") }
    var status by remember(sessionVersion) { mutableStateOf("") }
    var busy by remember(sessionVersion) { mutableStateOf(false) }

    fun generate(instruction: String) {
        if (apiKey.isBlank()) {
            status = "Add a Gemini API key in Rkey settings to use AI."
            return
        }
        if (originDraft.isBlank()) {
            status = "Type a message first, then tap the AI button."
            return
        }
        busy = true
        result = ""
        status = ""
        scope.launch {
            try {
                result = RkeyGeminiClient.generate(apiKey, instruction, originDraft)
                status = "Review the suggestion before applying it."
            } catch (e: Exception) {
                status = e.message ?: "Gemini request failed."
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(sessionVersion) {
        generate("Improve grammar, clarity, and natural phrasing while preserving the author's meaning and tone. Return only the improved text.")
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 3.dp),
    ) {
        Column(
            modifier = Modifier.heightIn(max = 184.dp).verticalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("Rkey AI", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                TextButton(onClick = { FlorisImeService.closeRkeyAiPanel() }) { Text("Close") }
            }
            if (busy) {
                Text("Enhancing…", style = MaterialTheme.typography.bodyMedium)
            } else if (result.isNotBlank()) {
                Text(result, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (hasEditorTarget) {
                        Button(onClick = {
                            val applied = FlorisImeService.applyRkeyAiSuggestion(originDraft, result)
                            status = if (applied) "Suggestion applied." else "Text changed; suggestion was not applied."
                            if (applied) FlorisImeService.closeRkeyAiPanel()
                        }) { Text("Apply") }
                    }
                    TextButton(onClick = {
                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                        clipboard?.setPrimaryClip(ClipData.newPlainText("Rkey AI suggestion", result))
                        status = "Suggestion copied. Review it before sending."
                    }) { Text("Copy") }
                    TextButton(onClick = {
                        generate("Draft a concise, natural reply to the message. Return only the reply.")
                    }) { Text("Draft reply") }
                }
            } else if (status.isBlank()) {
                Text("Preparing suggestion…", style = MaterialTheme.typography.bodyMedium)
            }
            if (status.isNotBlank()) {
                Text(status, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
