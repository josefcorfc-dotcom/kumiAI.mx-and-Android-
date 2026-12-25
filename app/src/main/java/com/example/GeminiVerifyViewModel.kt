package com.example

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private const val VM_TAG = "GeminiVerifyViewModel"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Streaming(val text: String, val modelUsed: String) : AiUiState
    data class Success(val text: String, val modelUsed: String) : AiUiState
    data class Error(val message: String) : AiUiState
}

data class GeminiChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val timestamp: String = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date()),
    val modelTag: String? = null,
    val isError: Boolean = false
)

data class OppoCiUiState(
    val lastProperties: NodeDeviceProperties? = null,
    val isVerifyingBroadcast: Boolean = false,
    val chatState: AiUiState = AiUiState.Idle,
    val messages: List<GeminiChatMessage> = emptyList(),
    val activeModelName: String = PRIMARY_MODEL
)

class GeminiVerifyViewModel : ViewModel() {

    private val sharedSystemInstruction = content {
        text(
            "Eres un asistente técnico de verificación para Android y el nodo MX-SQ-3000_G6. " +
                "Responde siempre en español de forma clara, concisa y honesta. " +
                "Analiza únicamente los valores reales del dispositivo que el usuario te envíe " +
                "(ro.product.model, ro.build.version.release, ro.product.cpu.abi, result_code y logcat_tag). " +
                "Nunca inventes certificaciones de hardware, atestaciones TPM ni pruebas de seguridad que no estén en los datos reales recibidos."
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = sharedSystemInstruction
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen rejects ThinkingLevel.MINIMAL with HTTP 400; LOW minimizes latency safely.
        createModel(modelName = PRIMARY_MODEL, level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = FALLBACK_MODEL, level = ThinkingLevel.MINIMAL)
    }

    private val chatHistory = mutableListOf<Content>()

    private val _uiState = MutableStateFlow(OppoCiUiState())
    val uiState: StateFlow<OppoCiUiState> = _uiState.asStateFlow()

    private val _logSummaryState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val logSummaryState: StateFlow<AiUiState> = _logSummaryState.asStateFlow()

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (model: GenerativeModel, modelName: String) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel, PRIMARY_MODEL) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(VM_TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(VM_TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel, FALLBACK_MODEL) }
    }

    fun verifyNodeAndSendToGemini(
        context: Context,
        onLogEvent: (LogSeverity, String) -> Unit
    ) {
        if (_uiState.value.isVerifyingBroadcast || _uiState.value.chatState is AiUiState.Loading ||
            _uiState.value.chatState is AiUiState.Streaming
        ) {
            return
        }

        _uiState.update { it.copy(isVerifyingBroadcast = true, chatState = AiUiState.Loading) }
        onLogEvent(
            LogSeverity.INFO,
            "Dispatching ordered broadcast ${VerifyNodeReceiver.ACTION_VERIFY_NODE}..."
        )

        VerifyNodeReceiver.sendOrderedVerifyBroadcast(context.applicationContext) { props ->
            _uiState.update {
                it.copy(
                    lastProperties = props,
                    isVerifyingBroadcast = false
                )
            }
            onLogEvent(
                LogSeverity.INFO,
                "[${VerifyNodeReceiver.LOG_TAG}] resultCode=${props.resultCode} | " +
                    "ro.product.model=${props.model} | " +
                    "ro.build.version.release=${props.androidRelease} | " +
                    "ro.product.cpu.abi=${props.cpuAbi}"
            )

            val verificationPrompt = buildString {
                appendLine(props.toPromptSummary())
                appendLine()
                append(
                    "Confirma de forma breve y técnica qué dispositivo y arquitectura Android " +
                        "se detectaron realmente a partir de estas propiedades, y qué pasos " +
                        "de validación siguen siendo necesarios para el nodo ${props.nodeId}."
                )
            }
            sendChatMessageInternal(verificationPrompt, onLogEvent)
        }
    }

    fun sendChatMessage(
        text: String,
        onLogEvent: (LogSeverity, String) -> Unit
    ) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        if (_uiState.value.chatState is AiUiState.Loading || _uiState.value.chatState is AiUiState.Streaming) {
            return
        }
        sendChatMessageInternal(trimmed, onLogEvent)
    }

    private fun sendChatMessageInternal(
        userMessage: String,
        onLogEvent: (LogSeverity, String) -> Unit
    ) {
        val userBubble = GeminiChatMessage(isUser = true, text = userMessage)
        val assistantPlaceholderId = UUID.randomUUID().toString()

        _uiState.update { state ->
            state.copy(
                messages = state.messages + userBubble,
                chatState = AiUiState.Loading
            )
        }

        viewModelScope.launch {
            try {
                val (replyText, modelUsed) = runWithFallback { model, modelName ->
                    val chat = model.startChat(history = chatHistory.toList())
                    val buffer = StringBuilder()
                    chat.sendMessageStream(userMessage).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                            val partial = buffer.toString()
                            _uiState.update { state ->
                                val existingIndex = state.messages.indexOfFirst { it.id == assistantPlaceholderId }
                                val updatedBubble = GeminiChatMessage(
                                    id = assistantPlaceholderId,
                                    isUser = false,
                                    text = partial,
                                    modelTag = modelName
                                )
                                val updatedList = if (existingIndex >= 0) {
                                    state.messages.toMutableList().apply { set(existingIndex, updatedBubble) }
                                } else {
                                    state.messages + updatedBubble
                                }
                                state.copy(
                                    messages = updatedList,
                                    chatState = AiUiState.Streaming(partial, modelName),
                                    activeModelName = modelName
                                )
                            }
                        }
                    }
                    buffer.toString() to modelName
                }

                if (replyText.isNotBlank()) {
                    chatHistory.add(content("user") { text(userMessage) })
                    chatHistory.add(content("model") { text(replyText) })
                    _uiState.update { state ->
                        val existingIndex = state.messages.indexOfFirst { it.id == assistantPlaceholderId }
                        val finalBubble = GeminiChatMessage(
                            id = assistantPlaceholderId,
                            isUser = false,
                            text = replyText,
                            modelTag = modelUsed
                        )
                        val updatedList = if (existingIndex >= 0) {
                            state.messages.toMutableList().apply { set(existingIndex, finalBubble) }
                        } else {
                            state.messages + finalBubble
                        }
                        state.copy(
                            messages = updatedList,
                            chatState = AiUiState.Success(replyText, modelUsed),
                            activeModelName = modelUsed
                        )
                    }
                    onLogEvent(LogSeverity.INFO, "Gemini live reply received via $modelUsed (${replyText.length} chars)")
                } else {
                    val emptyMsg = "El modelo devolvió una respuesta vacía."
                    appendErrorBubble(assistantPlaceholderId, emptyMsg)
                    onLogEvent(LogSeverity.WARNING, emptyMsg)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(VM_TAG, "Gemini live chat timed out", e)
                val msg = "Tiempo de espera agotado al contactar a Google Gemini. Intenta de nuevo."
                appendErrorBubble(assistantPlaceholderId, msg)
                onLogEvent(LogSeverity.WARNING, msg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Gemini live chat failed", e)
                val msg = e.localizedMessage ?: "No se pudo conectar con Google Gemini."
                appendErrorBubble(assistantPlaceholderId, msg)
                onLogEvent(LogSeverity.CRITICAL, "Error Gemini live chat: $msg")
            }
        }
    }

    private fun appendErrorBubble(bubbleId: String, errorMessage: String) {
        _uiState.update { state ->
            val cleaned = state.messages.filterNot { it.id == bubbleId }
            val errorBubble = GeminiChatMessage(
                id = bubbleId,
                isUser = false,
                text = "Error: $errorMessage",
                isError = true
            )
            state.copy(
                messages = cleaned + errorBubble,
                chatState = AiUiState.Error(errorMessage)
            )
        }
    }

    fun summarizeLogs(logs: List<EngineLog>) {
        if (logs.isEmpty()) {
            _logSummaryState.value = AiUiState.Error("No hay registros disponibles para resumir.")
            return
        }
        _logSummaryState.value = AiUiState.Loading
        viewModelScope.launch {
            try {
                val (summary, modelUsed) = runWithFallback { model, modelName ->
                    val logText = logs.take(20).joinToString("\n") { "[${it.severity}] ${it.timestamp} ${it.message}" }
                    val prompt = "Resume estos registros del sistema en español en 3-5 líneas concretas, " +
                        "señalando tendencias reales de latencia, verificaciones de dispositivo y errores:\n$logText"
                    val buffer = StringBuilder()
                    model.generateContentStream(prompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                            _logSummaryState.value = AiUiState.Streaming(buffer.toString(), modelName)
                        }
                    }
                    buffer.toString() to modelName
                }
                if (summary.isNotBlank()) {
                    _logSummaryState.value = AiUiState.Success(summary, modelUsed)
                } else {
                    _logSummaryState.value = AiUiState.Error("El modelo devolvió un resumen vacío.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(VM_TAG, "Log summary timed out", e)
                _logSummaryState.value = AiUiState.Error("Tiempo de espera agotado al resumir registros.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Log summary failed", e)
                _logSummaryState.value = AiUiState.Error(e.localizedMessage ?: "Error al resumir registros.")
            }
        }
    }

    fun clearLogSummary() {
        _logSummaryState.value = AiUiState.Idle
    }

    fun clearChat() {
        chatHistory.clear()
        _uiState.update { it.copy(messages = emptyList(), chatState = AiUiState.Idle) }
    }
}
