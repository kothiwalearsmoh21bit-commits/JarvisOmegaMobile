package com.brahma.omega.data

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.brahma.omega.security.KeyVault
import com.brahma.omega.evolution.BehaviorPolicy
import com.brahma.omega.evolution.EncryptedBehaviorStore
import com.brahma.omega.evolution.EncryptedAgentHarnessStore
import com.brahma.omega.evolution.AgentArtifactType
import com.brahma.omega.evolution.AgentEventType
import com.brahma.omega.evolution.AgentHarnessPolicy
import com.brahma.omega.actions.AppLaunchCandidate
import com.brahma.omega.actions.InstalledAppLauncher
import com.brahma.omega.actions.LocalCommandParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

 data class ChatMessage(val role: String, val text: String)
 data class ChatUiState(
    val messages: List<ChatMessage> = listOf(ChatMessage("assistant", "I’m JARVIS Ω. I’m ready. I will ask before sensitive actions.")),
    val busy: Boolean = false,
    val error: String? = null,
    val provider: String = "Gemini",
    val model: String = "gemini-3.5-flash-lite",
    val hasKey: Boolean = false,
    val historyClearing: Boolean = false,
    val pendingAppChoices: List<AppLaunchCandidate> = emptyList(),
    val providerTestBusy: Boolean = false,
    val providerTestResult: String? = null
)

class ChatViewModel(app: Application) : AndroidViewModel(app) {
    private companion object {
        const val DEFAULT_GEMINI_MODEL = "gemini-3.5-flash-lite"
        const val LEGACY_GEMINI_MODEL = "gemini-2.5-flash"
    }
    private val vault = KeyVault()
    private val repository = ChatRepository()
    private val historyStore = EncryptedChatHistoryStore(app)
    private val behaviorStore = EncryptedBehaviorStore(app)
    private val harnessStore = EncryptedAgentHarnessStore(app)
    private val appLauncher = InstalledAppLauncher(app)
    private val historyLoad = runCatching { historyStore.load() }
    @Volatile private var historyWritable = historyLoad.isSuccess
    @Volatile private var historyGeneration = 0L
    private val historyMutex = Mutex()
    private val welcomeMessage = ChatMessage("assistant", "I’m JARVIS Ω. I’m ready. I will ask before sensitive actions.")
    private val prefs = app.getSharedPreferences("brahma_preferences", 0)
    private val savedProvider = prefs.getString("provider", "Gemini") ?: "Gemini"
    private val savedModel = prefs.getString("model", DEFAULT_GEMINI_MODEL) ?: DEFAULT_GEMINI_MODEL
    private val initialModel = if (savedProvider == "Gemini" && savedModel == LEGACY_GEMINI_MODEL) DEFAULT_GEMINI_MODEL else savedModel
    private var requestJob: Job? = null
    private var requestGeneration: Long = 0
    private val _state = MutableStateFlow(ChatUiState(
        messages = historyLoad.getOrNull()?.ifEmpty { listOf(welcomeMessage) } ?: listOf(welcomeMessage),
        error = historyLoad.exceptionOrNull()?.message,
        provider = savedProvider,
        model = initialModel,
        hasKey = vault.read(app, "provider_key") != null
    ))
    val state: StateFlow<ChatUiState> = _state

    init {
        if (initialModel != savedModel) prefs.edit().putString("model", initialModel).apply()
        runCatching { harnessStore.ensureDefaults() }
    }

    fun configure(provider: String, model: String, key: String) {
        stop()
        require(provider == "Gemini" || provider == "OpenRouter") { "Unsupported provider." }
        require(model.isNotBlank() && model.length <= 160) { "Enter a valid model ID." }
        if (key.isNotBlank()) vault.save(getApplication(), "provider_key", key.trim())
        prefs.edit().putString("provider", provider).putString("model", model.trim()).apply()
        _state.value = _state.value.copy(provider = provider, model = model.trim(), hasKey = vault.read(getApplication(), "provider_key") != null, error = null, providerTestResult = null)
    }

    fun testGeminiConnection(model: String, enteredKey: String) {
        if (_state.value.providerTestBusy) return
        val candidateKey = enteredKey.trim().ifBlank {
            vault.read(getApplication(), "provider_key").orEmpty()
        }
        _state.value = _state.value.copy(providerTestBusy = true, providerTestResult = null)
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    repository.testGeminiConnection(model.trim(), candidateKey)
                }
                _state.value = _state.value.copy(
                    providerTestBusy = false,
                    providerTestResult = "Connection successful. $model generated a response."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    providerTestBusy = false,
                    providerTestResult = e.message ?: "Gemini connection test failed."
                )
            }
        }
    }

    fun clearKey() {
        stop()
        vault.delete(getApplication(), "provider_key")
        _state.value = _state.value.copy(hasKey = false)
    }

    fun send(text: String) = sendInternal(text, null)

    fun sendImage(text: String, image: ProviderImage) = sendInternal(text, image)

    private fun sendInternal(text: String, image: ProviderImage?) {
        val prompt = text.trim()
        if (prompt.isEmpty() || _state.value.busy) return
        val appQuery = if (image == null) LocalCommandParser.parseOpenApp(prompt) else null
        if (appQuery != null) {
            val current = _state.value
            val updated = current.messages + ChatMessage("user", prompt)
            _state.value = current.copy(messages = updated, busy = true, error = null, pendingAppChoices = emptyList())
            persistHistory(updated)
            viewModelScope.launch {
                try {
                    val candidates = withContext(Dispatchers.IO) { appLauncher.findExactLabel(appQuery) }
                    val reply = when (candidates.size) {
                        0 -> "I couldn't find an installed app with the exact name ‘$appQuery’. Try: open app YouTube."
                        1 -> null
                        else -> "I found multiple matching launcher entries. Choose the exact app below."
                    }
                    _state.value = _state.value.copy(
                        messages = if (reply == null) _state.value.messages else _state.value.messages + ChatMessage("assistant", reply),
                        pendingAppChoices = candidates, busy = false
                    )
                    if (reply != null) persistHistory(_state.value.messages)
                } catch (e: Exception) {
                    _state.value = _state.value.copy(busy = false, error = e.message ?: "Could not inspect installed apps.")
                }
            }
            return
        }
        val traceId = java.util.UUID.randomUUID().toString()
        logHarnessEvent(AgentHarnessPolicy.event(AgentEventType.PROMPT, "chat", "submitted", "User message submitted (${prompt.length} characters).", traceId = traceId))
        val current = _state.value
        val displayPrompt = if (image == null) prompt else "$prompt [image attached: ${image.mimeType}]"
        val updated = current.messages + ChatMessage("user", displayPrompt)
        _state.value = current.copy(
            messages = updated,
            busy = true,
            pendingAppChoices = emptyList(),
            error = if (historyWritable) null else historyLoad.exceptionOrNull()?.message
        )
        persistHistory(updated)
        requestGeneration += 1
        val generation = requestGeneration
        requestJob = viewModelScope.launch {
            try {
                val key = vault.read(getApplication(), "provider_key") ?: error("Add your API key in Settings first.")
                val history = updated.dropLast(1).takeLast(12).map { it.role to it.text }
                val behaviorInstructions = runCatching { behaviorStore.load().activeInstructions() }.getOrDefault(BehaviorPolicy.DEFAULT_INSTRUCTIONS)
                val harnessInstructions = runCatching { harnessStore.load().active(AgentArtifactType.SYSTEM_PROMPT, "assistant_system_prompt")?.content }.getOrNull()
                val combinedInstructions = listOf(behaviorInstructions, harnessInstructions.orEmpty())
                    .filter { it.isNotBlank() }.distinct().joinToString("\n\n")
                    .take(8000)
                val startedAt = System.currentTimeMillis()
                val providerResult = withContext(Dispatchers.IO) {
                    repository.sendDetailed(current.provider, current.model, key, history, prompt, combinedInstructions, image = image)
                }
                val elapsed = System.currentTimeMillis() - startedAt
                val usageSummary = "Provider response received; promptTokens=${providerResult.promptTokens ?: "unknown"}; completionTokens=${providerResult.completionTokens ?: "unknown"}."
                logHarnessEvent(AgentHarnessPolicy.event(AgentEventType.TOOL_CALL, "${current.provider}/${current.model}", "success", usageSummary, elapsed, traceId = traceId))
                logHarnessEvent(AgentHarnessPolicy.event(AgentEventType.COST, "${current.provider}/${current.model}", if (providerResult.costMicros == null) "not_reported" else "reported",
                    if (providerResult.costMicros == null) "Provider did not report monetary cost; no estimate recorded." else "Provider-reported cost in micro-USD.", costMicros = providerResult.costMicros, traceId = traceId))
                if (generation == requestGeneration) {
                    val completed = _state.value.messages + ChatMessage("assistant", providerResult.text)
                    _state.value = _state.value.copy(messages = completed, busy = false)
                    persistHistory(completed)
                }
            } catch (e: CancellationException) {
                // User-requested cancellation is not reported as a provider failure.
                throw e
            } catch (e: Exception) {
                logHarnessEvent(AgentHarnessPolicy.event(AgentEventType.ERROR, "chat_provider", "failed", e.javaClass.simpleName, traceId = traceId))
                if (generation == requestGeneration) {
                    _state.value = _state.value.copy(busy = false, error = e.message ?: "Something went wrong.")
                }
            } finally {
                if (generation == requestGeneration) {
                    _state.value = _state.value.copy(busy = false)
                    requestJob = null
                }
            }
        }
    }

    fun cancelPendingAppLaunch() {
        _state.value = _state.value.copy(pendingAppChoices = emptyList())
    }

    fun launchInstalledApp(packageName: String) {
        val candidate = _state.value.pendingAppChoices.firstOrNull { it.packageName == packageName } ?: return
        _state.value = _state.value.copy(pendingAppChoices = emptyList(), busy = true, error = null)
        viewModelScope.launch {
            try {
                appLauncher.launch(candidate.packageName)
                logHarnessEvent(AgentHarnessPolicy.event(AgentEventType.TOOL_CALL, "open_app", "intent_accepted", "Owner-approved app launch: ${candidate.label}"))
                val updated = _state.value.messages + ChatMessage("assistant", "Android accepted the request to open ${candidate.label}.")
                _state.value = _state.value.copy(messages = updated, busy = false)
                persistHistory(updated)
            } catch (e: Exception) {
                logHarnessEvent(AgentHarnessPolicy.event(AgentEventType.ERROR, "open_app", "failed", e.javaClass.simpleName))
                _state.value = _state.value.copy(busy = false, error = e.message ?: "Android could not launch that app.")
            }
        }
    }

    fun stop() {
        val wasBusy = _state.value.busy
        if (wasBusy) logHarnessEvent(AgentHarnessPolicy.event(AgentEventType.USER_CORRECTION, "chat", "cancelled", "Owner stopped the active request."))
        requestGeneration += 1
        repository.cancelCurrent()
        requestJob?.cancel()
        requestJob = null
        _state.value = _state.value.copy(
            pendingAppChoices = emptyList(),
            messages = if (wasBusy) _state.value.messages + ChatMessage("assistant", "Request stopped.") else _state.value.messages,
            busy = false
        )
        persistHistory(_state.value.messages)
    }

    fun clearHistory() {
        stop()
        _state.value = _state.value.copy(busy = true, historyClearing = true, error = null)
        historyWritable = false
        val generation = ++historyGeneration
        viewModelScope.launch(Dispatchers.IO) {
            historyMutex.withLock {
                try {
                    historyStore.clear()
                    historyWritable = true
                    withContext(Dispatchers.Main) {
                        if (generation == historyGeneration) {
                            _state.value = _state.value.copy(messages = listOf(welcomeMessage), error = null, busy = false, historyClearing = false)
                        }
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        if (generation == historyGeneration) _state.value = _state.value.copy(error = e.message ?: "Could not clear chat history.", busy = false, historyClearing = false)
                    }
                }
            }
        }
    }

    private fun logHarnessEvent(event: com.brahma.omega.evolution.AgentTelemetryEvent) {
        viewModelScope.launch(Dispatchers.IO) { runCatching { harnessStore.appendEvent(event) } }
    }

    private fun persistHistory(messages: List<ChatMessage>) {
        if (!historyWritable) return
        val generation = ++historyGeneration
        val snapshot = messages.toList()
        viewModelScope.launch(Dispatchers.IO) {
            historyMutex.withLock {
                if (generation != historyGeneration || !historyWritable) return@withLock
                try {
                    historyStore.save(snapshot)
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        if (generation == historyGeneration) _state.value = _state.value.copy(error = e.message ?: "Could not save encrypted chat history.")
                    }
                }
            }
        }
    }

    override fun onCleared() {
        requestGeneration += 1
        repository.cancelCurrent()
        requestJob?.cancel()
        super.onCleared()
    }
}
