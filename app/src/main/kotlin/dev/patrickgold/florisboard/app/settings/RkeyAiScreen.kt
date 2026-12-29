package dev.patrickgold.florisboard.app.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import android.content.ClipData
import android.content.ClipboardManager
import dev.patrickgold.florisboard.FlorisImeService
import dev.patrickgold.florisboard.app.components.FlorisScreenNg
import dev.patrickgold.florisboard.app.rkey.ReplyMemoryStore
import dev.patrickgold.florisboard.app.rkey.RkeyGeminiClient
import dev.patrickgold.florisboard.app.rkey.RkeySecureSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun RkeyAiScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("rkey_ai", android.content.Context.MODE_PRIVATE) }
    val launchContext = remember {
        val pendingDraft = prefs.getString("pending_ai_draft", "").orEmpty()
        val hasEditorTarget = prefs.getBoolean("pending_ai_target", false)
        prefs.edit().remove("pending_ai_draft").remove("pending_ai_target").apply()
        pendingDraft to hasEditorTarget
    }
    val memory = remember { ReplyMemoryStore(context.applicationContext) }
    DisposableEffect(memory) {
        onDispose { memory.close() }
    }
    var apiKey by remember { mutableStateOf(RkeySecureSettings.readGeminiKey(context).orEmpty()) }
    var learningEnabled by remember { mutableStateOf(prefs.getBoolean("local_learning_enabled", false)) }
    var draft by remember { mutableStateOf(launchContext.first) }
    val originDraft = launchContext.first
    var editorTargetAvailable by remember { mutableStateOf(launchContext.second) }
    var memoryDraft by remember { mutableStateOf("") }
    var searchText by remember { mutableStateOf("") }
    var matches by remember { mutableStateOf(emptyList<String>()) }
    var result by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    FlorisScreenNg(title = "Rkey AI & Memory", previewFieldVisible = false) { padding ->
        Column(
            Modifier.padding(padding).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Gemini writing help", style = MaterialTheme.typography.titleMedium)
            Text(
                "Your API key is encrypted with Android Keystore. Text is sent to Google only when you tap an AI action.",
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Gemini API key") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
            )
            Button(onClick = {
                runCatching { RkeySecureSettings.saveGeminiKey(context, apiKey) }
                    .onSuccess { status = if (apiKey.isBlank()) "Gemini key removed." else "Gemini key saved securely." }
                    .onFailure { status = "Could not save the key: ${it.message}" }
            }) { Text("Save key") }

            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Text to edit or reply to") },
                minLines = 3,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = !busy && draft.isNotBlank(), onClick = {
                    busy = true
                    result = ""
                    scope.launch {
                        try {
                            result = RkeyGeminiClient.generate(apiKey, "Correct grammar and improve clarity while preserving the author's meaning and tone. Return only the edited text.", draft)
                            status = "Review the suggestion before using it."
                        } catch (e: Exception) { status = e.message ?: "Gemini request failed." }
                        finally { busy = false }
                    }
                }) { Text(if (busy) "Working…" else "Fix writing") }
                Button(enabled = !busy && draft.isNotBlank(), onClick = {
                    busy = true
                    result = ""
                    scope.launch {
                        try {
                            result = RkeyGeminiClient.generate(apiKey, "Draft a concise, natural reply to the message. Return only the reply.", draft)
                            status = "Review the suggestion before using it."
                        } catch (e: Exception) { status = e.message ?: "Gemini request failed." }
                        finally { busy = false }
                    }
                }) { Text("Draft reply") }
            }
            if (result.isNotBlank()) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.medium) {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Text(result)
                        if (editorTargetAvailable && draft == originDraft) {
                            TextButton(onClick = {
                                editorTargetAvailable = false
                                status = if (FlorisImeService.applyRkeyAiSuggestion(originDraft, result)) {
                                    "Suggestion applied to the original field."
                                } else {
                                    "The original field changed or is no longer available. Copy the suggestion instead."
                                }
                            }) { Text("Apply to field") }
                        }
                        TextButton(onClick = {
                            val clipboard = context.getSystemService(ClipboardManager::class.java)
                            clipboard?.setPrimaryClip(ClipData.newPlainText("Rkey AI suggestion", result))
                            status = "Suggestion copied. Review it before sending."
                        }) { Text("Copy suggestion") }
                    }
                }
            }
            if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall)

            Spacer(Modifier.height(8.dp))
            Text("Local reply memory", style = MaterialTheme.typography.titleMedium)
            Text("Learning starts off. When enabled, Rkey saves text from supported fields on this device when you send a message or an input session ends. It skips password, email, and fields that opt out. You can also save and search text manually.")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Enable local learning", Modifier.padding(top = 12.dp))
                Switch(checked = learningEnabled, onCheckedChange = {
                    learningEnabled = it
                    prefs.edit().putBoolean("local_learning_enabled", it).apply()
                })
            }
            OutlinedTextField(
                value = memoryDraft,
                onValueChange = { memoryDraft = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Text to save locally") },
                minLines = 2,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = learningEnabled && memoryDraft.isNotBlank(), onClick = {
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) { memory.save(memoryDraft) }
                            status = "Saved on this device."
                        } catch (e: Exception) { status = e.message ?: "Could not save memory." }
                    }
                }) { Text("Save to memory") }
                Button(onClick = {
                    scope.launch {
                        withContext(Dispatchers.IO) { memory.clear() }
                        matches = emptyList()
                        status = "Local reply memory cleared."
                    }
                }) { Text("Clear memory") }
            }
            OutlinedTextField(
                value = searchText,
                onValueChange = { searchText = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Search saved replies") },
                singleLine = true,
            )
            Button(enabled = learningEnabled && searchText.isNotBlank(), onClick = {
                scope.launch {
                    matches = withContext(Dispatchers.IO) { memory.search(searchText) }
                    status = "Found ${matches.size} local match(es)."
                }
            }) { Text("Search memory") }
            matches.forEach { match ->
                Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.medium) {
                    Text(match, Modifier.fillMaxWidth().padding(12.dp))
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
