package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.MissingApiKeyException
import com.example.ai.RoleplayAiService
import com.example.data.ApiKeyManager
import com.example.data.CharacterEntity
import com.example.data.ChatMessageEntity
import com.example.data.UserPersonaEntity
import com.example.data.VentureRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "ChatViewModel"

sealed interface GenerationState {
    data object Idle : GenerationState
    data object Loading : GenerationState
    data class Streaming(val text: String, val replacingMessageId: Long? = null, val isContinuing: Boolean = false) : GenerationState
    data class Error(val message: String) : GenerationState
}

private sealed interface PendingChatAction {
    data class Send(val text: String) : PendingChatAction
    data class Regenerate(val messageId: Long) : PendingChatAction
    data class Continue(val messageId: Long) : PendingChatAction
}

data class ChatUiState(
    val character: CharacterEntity? = null,
    val activePersona: UserPersonaEntity? = null,
    val messages: List<ChatMessageEntity> = emptyList(),
    val generationState: GenerationState = GenerationState.Idle,
    val apiKey: String = "",
    val needsApiKeyPrompt: Boolean = false
)

class ChatViewModel(
    private val sessionId: Long,
    private val repository: VentureRepository,
    private val apiKeyManager: ApiKeyManager,
    private val aiService: RoleplayAiService = RoleplayAiService(apiKeyManager)
) : ViewModel() {

    private val _character = MutableStateFlow<CharacterEntity?>(null)
    private val _generationState = MutableStateFlow<GenerationState>(GenerationState.Idle)
    private val _needsApiKeyPrompt = MutableStateFlow(false)
    private var activeJob: Job? = null
    private var pendingAction: PendingChatAction? = null

    init {
        viewModelScope.launch {
            val session = repository.getSessionById(sessionId)
            if (session != null) {
                repository.observeCharacter(session.characterId).collect { char ->
                    _character.value = char
                }
            }
        }
    }

    val uiState: StateFlow<ChatUiState> = combine(
        _character,
        repository.observeActivePersona(),
        repository.observeMessages(sessionId),
        _generationState,
        apiKeyManager.apiKey,
        _needsApiKeyPrompt
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val character = values[0] as CharacterEntity?
        val persona = values[1] as UserPersonaEntity?
        @Suppress("UNCHECKED_CAST")
        val messages = values[2] as List<ChatMessageEntity>
        val genState = values[3] as GenerationState
        val key = values[4] as String
        val needsPrompt = values[5] as Boolean
        ChatUiState(
            character = character,
            activePersona = persona,
            messages = messages,
            generationState = genState,
            apiKey = key,
            needsApiKeyPrompt = needsPrompt
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = ChatUiState(apiKey = apiKeyManager.getApiKey())
    )

    fun dismissError() {
        if (_generationState.value is GenerationState.Error) {
            _generationState.value = GenerationState.Idle
        }
    }

    fun retryLastTurn() {
        if (isBusy()) return
        val character = _character.value ?: return
        val messages = uiState.value.messages
        val lastMessage = messages.lastOrNull() ?: return

        if (lastMessage.role == "model") {
            regenerateResponse(lastMessage.id)
            return
        }

        if (requiresApiKeyFirst()) {
            _needsApiKeyPrompt.value = true
            return
        }

        activeJob = viewModelScope.launch {
            _generationState.value = GenerationState.Loading
            try {
                val priorMessages = messages.dropLast(1)
                val replyText = aiService.streamChatReply(
                    character = character,
                    userPersona = uiState.value.activePersona,
                    historyMessages = priorMessages,
                    promptText = lastMessage.content,
                    onChunk = { partial ->
                        _generationState.value = GenerationState.Streaming(partial)
                    }
                )

                if (replyText.isNotBlank()) {
                    repository.addMessage(sessionId, "model", replyText.trim())
                    _generationState.value = GenerationState.Idle
                } else {
                    _generationState.value = GenerationState.Error("Model bo'sh javob qaytardi.")
                }
            } catch (_: MissingApiKeyException) {
                _generationState.value = GenerationState.Idle
                _needsApiKeyPrompt.value = true
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Retry generation timed out", e)
                _generationState.value = GenerationState.Error("Javob berish vaqti tugadi. Qayta urinib ko'ring.")
            } catch (e: CancellationException) {
                _generationState.value = GenerationState.Idle
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Retry generation failed", e)
                _generationState.value = GenerationState.Error(
                    e.localizedMessage ?: "AI javobini olishda xatolik yuz berdi."
                )
            }
        }
    }

    fun openApiKeyPrompt() {
        _needsApiKeyPrompt.value = true
    }

    fun dismissApiKeyPrompt() {
        _needsApiKeyPrompt.value = false
    }

    fun saveApiKey(rawKey: String) {
        val cleaned = rawKey.trim()
        if (cleaned.isEmpty()) return
        apiKeyManager.saveApiKey(cleaned)
        _needsApiKeyPrompt.value = false
        if (_generationState.value is GenerationState.Error) {
            _generationState.value = GenerationState.Idle
        }
        val pending = pendingAction
        pendingAction = null
        when (pending) {
            is PendingChatAction.Send -> sendMessage(pending.text)
            is PendingChatAction.Regenerate -> regenerateResponse(pending.messageId)
            is PendingChatAction.Continue -> continueResponse(pending.messageId)
            null -> Unit
        }
    }

    fun toggleFastMode() {
        val current = _character.value ?: return
        viewModelScope.launch {
            repository.saveCharacter(current.copy(fastMode = !current.fastMode))
        }
    }

    private fun requiresApiKeyFirst(): Boolean {
        return !apiKeyManager.hasApiKey() && !apiKeyManager.isEmulatorAppCheckActive()
    }

    fun sendMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty() || isBusy()) return
        val character = _character.value ?: return

        if (requiresApiKeyFirst()) {
            pendingAction = PendingChatAction.Send(text)
            _needsApiKeyPrompt.value = true
            return
        }

        activeJob = viewModelScope.launch {
            _generationState.value = GenerationState.Loading
            try {
                val priorMessages = repository.getMessagesOnce(sessionId)
                repository.addMessage(sessionId, "user", text)

                val replyText = aiService.streamChatReply(
                    character = character,
                    userPersona = uiState.value.activePersona,
                    historyMessages = priorMessages,
                    promptText = text,
                    onChunk = { partial ->
                        _generationState.value = GenerationState.Streaming(partial)
                    }
                )

                if (replyText.isNotBlank()) {
                    repository.addMessage(sessionId, "model", replyText.trim())
                    _generationState.value = GenerationState.Idle
                } else {
                    _generationState.value = GenerationState.Error("Model bo'sh javob qaytardi.")
                }
            } catch (_: MissingApiKeyException) {
                _generationState.value = GenerationState.Idle
                _needsApiKeyPrompt.value = true
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat generation timed out", e)
                _generationState.value = GenerationState.Error("Javob berish vaqti tugadi. Qayta urinib ko'ring.")
            } catch (e: CancellationException) {
                _generationState.value = GenerationState.Idle
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat generation failed", e)
                _generationState.value = GenerationState.Error(
                    e.localizedMessage ?: "AI javobini olishda xatolik yuz berdi."
                )
            }
        }
    }

    fun regenerateResponse(targetMessageId: Long) {
        if (isBusy()) return
        val character = _character.value ?: return

        if (requiresApiKeyFirst()) {
            pendingAction = PendingChatAction.Regenerate(targetMessageId)
            _needsApiKeyPrompt.value = true
            return
        }

        val messages = uiState.value.messages
        val targetIdx = messages.indexOfFirst { it.id == targetMessageId && it.role == "model" }
        if (targetIdx == -1) return
        val targetMessage = messages[targetIdx]

        activeJob = viewModelScope.launch {
            _generationState.value = GenerationState.Loading
            try {
                val beforeModel = if (targetIdx > 0) messages.subList(0, targetIdx) else emptyList()
                val lastBefore = beforeModel.lastOrNull()
                val (historyForApi, promptText) = if (lastBefore != null && lastBefore.role == "user") {
                    beforeModel.dropLast(1) to lastBefore.content
                } else {
                    beforeModel to "Suhbatni ${character.name} sifatida, *jismoniy harakatlar va hissiyotlarni* yulduzchalar ichida tasvirlab, romantik roleplay uslubida yangicha javob bilan boshla."
                }

                val regeneratedText = aiService.streamChatReply(
                    character = character,
                    userPersona = uiState.value.activePersona,
                    historyMessages = historyForApi,
                    promptText = promptText,
                    onChunk = { partial ->
                        _generationState.value = GenerationState.Streaming(
                            text = partial,
                            replacingMessageId = targetMessage.id
                        )
                    }
                )

                if (regeneratedText.isNotBlank()) {
                    repository.updateMessageContent(sessionId, targetMessage.id, regeneratedText.trim())
                    _generationState.value = GenerationState.Idle
                } else {
                    _generationState.value = GenerationState.Error("Qayta yaratishda bo'sh javob keldi.")
                }
            } catch (_: MissingApiKeyException) {
                pendingAction = PendingChatAction.Regenerate(targetMessageId)
                _generationState.value = GenerationState.Idle
                _needsApiKeyPrompt.value = true
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Regenerate timed out", e)
                _generationState.value = GenerationState.Error("Qayta yaratish vaqti tugadi. Qayta urinib ko'ring.")
            } catch (e: CancellationException) {
                _generationState.value = GenerationState.Idle
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Regenerate failed", e)
                _generationState.value = GenerationState.Error(
                    e.localizedMessage ?: "Javobni qayta yaratib bo'lmadi."
                )
            }
        }
    }

    fun continueResponse(targetMessageId: Long) {
        if (isBusy()) return
        val character = _character.value ?: return

        if (requiresApiKeyFirst()) {
            pendingAction = PendingChatAction.Continue(targetMessageId)
            _needsApiKeyPrompt.value = true
            return
        }

        val messages = uiState.value.messages
        val targetIdx = messages.indexOfFirst { it.id == targetMessageId && it.role == "model" }
        if (targetIdx == -1) return
        val targetMessage = messages[targetIdx]

        activeJob = viewModelScope.launch {
            _generationState.value = GenerationState.Loading
            try {
                val baseText = targetMessage.content.trimEnd()
                val historyUpToTarget = messages.subList(0, targetIdx + 1)
                val continuationPrompt =
                    "Yuqoridagi oxirgi javobingni ${character.name} nomidan, *jismoniy harakatlar va his-tuyg'ularni* saqlagan holda to'xtagan joyidan uzluksiz davom ettir. Oldingi gaplarni takrorlama, to'g'ridan-to'g'ri davomini yoz."

                val addedText = aiService.streamChatReply(
                    character = character,
                    userPersona = uiState.value.activePersona,
                    historyMessages = historyUpToTarget,
                    promptText = continuationPrompt,
                    onChunk = { partial ->
                        val combined = joinContinuation(baseText, partial)
                        _generationState.value = GenerationState.Streaming(
                            text = combined,
                            replacingMessageId = targetMessage.id,
                            isContinuing = true
                        )
                    }
                )

                if (addedText.isNotBlank()) {
                    val finalCombined = joinContinuation(baseText, addedText.trim())
                    repository.updateMessageContent(sessionId, targetMessage.id, finalCombined)
                    _generationState.value = GenerationState.Idle
                } else {
                    _generationState.value = GenerationState.Error("Davom ettirishda bo'sh javob keldi.")
                }
            } catch (_: MissingApiKeyException) {
                pendingAction = PendingChatAction.Continue(targetMessageId)
                _generationState.value = GenerationState.Idle
                _needsApiKeyPrompt.value = true
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Continue timed out", e)
                _generationState.value = GenerationState.Error("Davom ettirish vaqti tugadi. Qayta urinib ko'ring.")
            } catch (e: CancellationException) {
                _generationState.value = GenerationState.Idle
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Continue failed", e)
                _generationState.value = GenerationState.Error(
                    e.localizedMessage ?: "Javobni davom ettirib bo'lmadi."
                )
            }
        }
    }

    fun resetChat() {
        activeJob?.cancel()
        pendingAction = null
        _generationState.value = GenerationState.Idle
        val greeting = _character.value?.greeting.orEmpty()
        viewModelScope.launch {
            repository.resetSessionWithGreeting(sessionId, greeting)
        }
    }

    fun deleteMessage(messageId: Long) {
        if (isBusy()) return
        viewModelScope.launch {
            repository.deleteMessage(messageId)
        }
    }

    private fun joinContinuation(base: String, addition: String): String {
        if (base.isEmpty()) return addition
        if (addition.isEmpty()) return base
        val endsWithBoundary = base.last() in listOf('.', '!', '?', '…', '"', '*', '\n')
        val separator = if (endsWithBoundary) "\n\n" else " "
        return "$base$separator$addition"
    }

    private fun isBusy(): Boolean {
        val state = _generationState.value
        return state is GenerationState.Loading || state is GenerationState.Streaming
    }
}

class ChatViewModelFactory(
    private val sessionId: Long,
    private val repository: VentureRepository,
    private val apiKeyManager: ApiKeyManager
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ChatViewModel::class.java)) {
            return ChatViewModel(sessionId, repository, apiKeyManager) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
