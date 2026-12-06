package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.ChatHistoryTurn
import com.example.ai.GeminiAiService
import com.example.data.UnlimitRepository
import com.example.data.local.AiPersonaEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatSessionEntity
import com.example.data.local.ClipboardEntryEntity
import com.example.data.local.UnlimitDatabase
import com.example.voice.VoiceController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "ChatViewModel"

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(
    private val repository: UnlimitRepository,
    private val aiService: GeminiAiService,
    private val voiceController: VoiceController
) : ViewModel() {

    val personas: StateFlow<List<AiPersonaEntity>> = repository.personas
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sessions: StateFlow<List<ChatSessionEntity>> = repository.sessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _activeSessionId = MutableStateFlow<Long?>(null)
    val activeSessionId: StateFlow<Long?> = _activeSessionId.asStateFlow()

    private val _selectedPersonaId = MutableStateFlow<Long?>(null)

    val activePersona: StateFlow<AiPersonaEntity?> = combine(
        personas,
        sessions,
        _activeSessionId,
        _selectedPersonaId
    ) { personaList, sessionList, sessionId, manualPersonaId ->
        val sessionPersonaId = sessionId?.let { id ->
            sessionList.firstOrNull { it.id == id }?.personaId
        }
        val targetId = sessionPersonaId ?: manualPersonaId
        personaList.firstOrNull { it.id == targetId } ?: personaList.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val messages: StateFlow<List<ChatMessageEntity>> = _activeSessionId
        .flatMapLatest { sessionId ->
            if (sessionId == null) flowOf(emptyList())
            else repository.observeMessages(sessionId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _composerText = MutableStateFlow("")
    val composerText: StateFlow<String> = _composerText.asStateFlow()

    private val _selectedAttachmentPath = MutableStateFlow<String?>(null)
    val selectedAttachmentPath: StateFlow<String?> = _selectedAttachmentPath.asStateFlow()

    private val _isImageGenMode = MutableStateFlow(false)
    val isImageGenMode: StateFlow<Boolean> = _isImageGenMode.asStateFlow()

    private val _isGeneratingText = MutableStateFlow(false)
    val isGeneratingText: StateFlow<Boolean> = _isGeneratingText.asStateFlow()

    private val _streamingReply = MutableStateFlow("")
    val streamingReply: StateFlow<String> = _streamingReply.asStateFlow()

    private val _isGeneratingImage = MutableStateFlow(false)
    val isGeneratingImage: StateFlow<Boolean> = _isGeneratingImage.asStateFlow()

    private val _autoSpeakReplies = MutableStateFlow(false)
    val autoSpeakReplies: StateFlow<Boolean> = _autoSpeakReplies.asStateFlow()

    private val _errorBanner = MutableStateFlow<String?>(null)
    val errorBanner: StateFlow<String?> = _errorBanner.asStateFlow()

    val isListeningVoice: StateFlow<Boolean> = voiceController.isListening
    val speakingMessageId: StateFlow<Long?> = voiceController.speakingMessageId
    val voiceError: StateFlow<String?> = voiceController.voiceError

    val clipboardEntries: StateFlow<List<ClipboardEntryEntity>> = repository.clipboardEntries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val autoClipboardEnabled: StateFlow<Boolean> = repository.autoClipboardEnabled

    private val _clipboardNotice = MutableStateFlow<String?>(null)
    val clipboardNotice: StateFlow<String?> = _clipboardNotice.asStateFlow()

    private var clipboardNoticeJob: Job? = null

    init {
        viewModelScope.launch {
            repository.ensureDefaultPersonasSeeded()
            val firstPersona = repository.getFirstPersona()
            if (_selectedPersonaId.value == null && firstPersona != null) {
                _selectedPersonaId.value = firstPersona.id
            }
        }
    }

    fun onComposerTextChange(text: String) {
        _composerText.value = text
    }

    fun toggleImageGenMode() {
        _isImageGenMode.value = !_isImageGenMode.value
    }

    fun setImageGenMode(enabled: Boolean) {
        _isImageGenMode.value = enabled
    }

    fun toggleAutoSpeak() {
        val next = !_autoSpeakReplies.value
        _autoSpeakReplies.value = next
        if (!next) {
            voiceController.stopSpeaking()
        }
    }

    fun startNewChat() {
        voiceController.stopSpeaking()
        _activeSessionId.value = null
        _streamingReply.value = ""
        _errorBanner.value = null
    }

    fun selectSession(sessionId: Long) {
        voiceController.stopSpeaking()
        _activeSessionId.value = sessionId
        _streamingReply.value = ""
        _errorBanner.value = null
    }

    fun deleteSession(sessionId: Long) {
        viewModelScope.launch {
            if (_activeSessionId.value == sessionId) {
                _activeSessionId.value = null
            }
            repository.deleteSession(sessionId)
        }
    }

    fun selectPersona(personaId: Long) {
        _selectedPersonaId.value = personaId
        val currentSessionId = _activeSessionId.value
        if (currentSessionId != null) {
            viewModelScope.launch {
                repository.updateSessionPersona(currentSessionId, personaId)
            }
        }
    }

    fun savePersona(
        id: Long = 0L,
        name: String,
        tagline: String,
        systemPrompt: String,
        iconKey: String,
        temperature: Float
    ) {
        viewModelScope.launch {
            val savedId = repository.savePersona(
                AiPersonaEntity(
                    id = id,
                    name = name.trim(),
                    tagline = tagline.trim().ifEmpty { "Benutzerdefinierte KI-Persönlichkeit" },
                    systemPrompt = systemPrompt.trim(),
                    iconKey = iconKey,
                    temperature = temperature.coerceIn(0f, 1.5f),
                    isDefault = false
                )
            )
            selectPersona(savedId)
        }
    }

    fun deletePersona(personaId: Long) {
        viewModelScope.launch {
            if (personas.value.size <= 1) {
                _errorBanner.value = "Mindestens eine KI-Persönlichkeit muss erhalten bleiben."
                return@launch
            }
            repository.deletePersona(personaId)
            val fallback = repository.getFirstPersona()
            if (_selectedPersonaId.value == personaId && fallback != null) {
                _selectedPersonaId.value = fallback.id
            }
        }
    }

    fun attachImageFromUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val (localPath, _) = repository.importUriToAppStorage(uri)
                _selectedAttachmentPath.value = localPath
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to import image", e)
                _errorBanner.value = "Bild konnte nicht geladen werden: ${e.localizedMessage}"
            }
        }
    }

    fun useImageForEdit(imagePath: String) {
        _selectedAttachmentPath.value = imagePath
        _isImageGenMode.value = true
    }

    fun clearAttachment() {
        _selectedAttachmentPath.value = null
    }

    fun applyStarterPrompt(prompt: String, enableImageMode: Boolean = false) {
        _isImageGenMode.value = enableImageMode
        _composerText.value = prompt
    }

    fun sendPrompt(overridePrompt: String? = null) {
        if (_isGeneratingText.value || _isGeneratingImage.value) return

        val prompt = (overridePrompt ?: _composerText.value).trim()
        val attachmentPath = if (overridePrompt == null) _selectedAttachmentPath.value else null
        if (prompt.isEmpty() && attachmentPath == null) return

        if (isListeningVoice.value) {
            voiceController.stopListening()
        }
        _errorBanner.value = null

        val imageMode = _isImageGenMode.value
        if (overridePrompt == null) {
            _composerText.value = ""
            _selectedAttachmentPath.value = null
        }

        viewModelScope.launch {
            repository.ensureDefaultPersonasSeeded()
            val persona = activePersona.value ?: repository.getFirstPersona()
            val personaId = persona?.id ?: 1L
            val systemPrompt = persona?.systemPrompt.orEmpty()
            val temperature = persona?.temperature ?: 0.7f

            var sessionId = _activeSessionId.value
            val isNewSession = sessionId == null
            if (sessionId == null) {
                val initialTitle = if (prompt.isNotEmpty()) {
                    prompt.take(36).trimEnd()
                } else {
                    "Bildanalyse"
                }
                sessionId = repository.createSession(initialTitle, personaId)
                _activeSessionId.value = sessionId
            }

            val priorMessages = if (isNewSession) {
                emptyList()
            } else {
                repository.getMessagesSnapshot(sessionId)
            }

            repository.addMessage(
                sessionId = sessionId,
                role = "USER",
                text = prompt.ifEmpty {
                    if (imageMode) "Bild bearbeiten" else "Analysiere dieses Bild."
                },
                imagePath = attachmentPath
            )

            if (prompt.isNotBlank()) {
                repository.saveToClipboard(
                    label = if (imageMode) {
                        "Bild-Prompt: ${prompt.take(26)}"
                    } else {
                        "Eingabe: ${prompt.take(30)}"
                    },
                    content = prompt,
                    source = "CHAT"
                )
            }

            if (imageMode) {
                runImageGeneration(
                    sessionId = sessionId,
                    prompt = prompt,
                    referenceImagePath = attachmentPath
                )
            } else {
                runTextChatStream(
                    sessionId = sessionId,
                    priorMessages = priorMessages,
                    prompt = prompt,
                    attachmentPath = attachmentPath,
                    systemPrompt = systemPrompt,
                    temperature = temperature,
                    shouldSuggestTitle = isNewSession && prompt.length > 16
                )
            }
        }
    }

    private suspend fun runTextChatStream(
        sessionId: Long,
        priorMessages: List<ChatMessageEntity>,
        prompt: String,
        attachmentPath: String?,
        systemPrompt: String,
        temperature: Float,
        shouldSuggestTitle: Boolean
    ) {
        _isGeneratingText.value = true
        _streamingReply.value = ""
        try {
            val historyTurns = priorMessages
                .filter { it.errorMessage == null && !it.isGeneratedImage }
                .takeLast(16)
                .map { msg ->
                    val bmp = if (msg.imagePath != null) {
                        repository.loadBitmapFromPath(msg.imagePath)
                    } else null
                    ChatHistoryTurn(
                        isUser = msg.role == "USER",
                        text = msg.text,
                        bitmap = bmp
                    )
                }

            val attachedBitmap = repository.loadBitmapFromPath(attachmentPath)
            var latestReply = ""
            var lastUiEmitMs = 0L

            aiService.streamChatReply(
                historyTurns = historyTurns,
                userPrompt = prompt,
                attachedBitmap = attachedBitmap,
                systemPrompt = systemPrompt,
                temperature = temperature
            ).collect { partial ->
                latestReply = partial
                val now = System.currentTimeMillis()
                if (now - lastUiEmitMs >= 70L) {
                    _streamingReply.value = partial
                    lastUiEmitMs = now
                }
            }
            _streamingReply.value = latestReply

            _streamingReply.value = ""
            if (latestReply.isNotBlank()) {
                val savedMsgId = repository.addMessage(
                    sessionId = sessionId,
                    role = "MODEL",
                    text = latestReply
                )
                repository.saveToClipboard(
                    label = prompt.ifBlank { "UnlimitAI Antwort" }.take(40),
                    content = latestReply,
                    source = "CHAT"
                )
                if (autoClipboardEnabled.value) {
                    showClipboardNotice("Antwort in Zwischenablage gespeichert")
                }
                if (_autoSpeakReplies.value) {
                    voiceController.speak(savedMsgId, latestReply)
                }
                if (shouldSuggestTitle) {
                    launchTitleSuggestion(sessionId, prompt)
                }
            } else {
                val msg = "Das Modell hat eine leere Antwort zurückgegeben."
                _errorBanner.value = msg
                repository.addMessage(
                    sessionId = sessionId,
                    role = "MODEL",
                    text = "",
                    errorMessage = msg
                )
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Chat generation timed out", e)
            val msg = "Zeitüberschreitung bei der KI-Antwort. Bitte versuche es erneut."
            _errorBanner.value = msg
            repository.addMessage(sessionId = sessionId, role = "MODEL", text = "", errorMessage = msg)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Chat generation failed", e)
            val msg = e.localizedMessage ?: "KI-Anfrage fehlgeschlagen."
            _errorBanner.value = msg
            repository.addMessage(sessionId = sessionId, role = "MODEL", text = "", errorMessage = msg)
        } finally {
            _streamingReply.value = ""
            _isGeneratingText.value = false
        }
    }

    private suspend fun runImageGeneration(
        sessionId: Long,
        prompt: String,
        referenceImagePath: String?
    ) {
        _isGeneratingImage.value = true
        try {
            val sourceBitmap = repository.loadBitmapFromPath(referenceImagePath)
            val generatedBitmap = aiService.generateOrEditImage(
                prompt = prompt,
                sourceBitmap = sourceBitmap
            )
            val savedPath = repository.persistBitmapToAppStorage(generatedBitmap, prefix = "gen")
            repository.addMessage(
                sessionId = sessionId,
                role = "MODEL",
                text = if (sourceBitmap != null) {
                    "Bearbeitetes KI-Bild: ${prompt.ifBlank { "Verfeinerung" }}"
                } else {
                    "Generiertes KI-Bild: $prompt"
                },
                imagePath = savedPath,
                isGeneratedImage = true
            )
            if (prompt.isNotBlank()) {
                repository.saveToClipboard(
                    label = "Bild-Prompt: ${prompt.take(28)}",
                    content = prompt,
                    source = "CHAT"
                )
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Image generation timed out", e)
            val msg = "Bildgenerierung hat das 60-Sekunden-Limit überschritten. Bitte erneut versuchen."
            _errorBanner.value = msg
            repository.addMessage(sessionId = sessionId, role = "MODEL", text = "", errorMessage = msg)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Image generation failed", e)
            val msg = e.localizedMessage ?: "Bildgenerierung fehlgeschlagen."
            _errorBanner.value = msg
            repository.addMessage(sessionId = sessionId, role = "MODEL", text = "", errorMessage = msg)
        } finally {
            _isGeneratingImage.value = false
        }
    }

    private fun launchTitleSuggestion(sessionId: Long, firstPrompt: String) {
        viewModelScope.launch {
            val title = aiService.suggestTitle(firstPrompt)
            repository.updateSessionTitle(sessionId, title)
        }
    }

    fun retryFromError(errorMsg: ChatMessageEntity) {
        viewModelScope.launch {
            val sessionId = errorMsg.sessionId
            val allMsgs = repository.getMessagesSnapshot(sessionId)
            val errorIdx = allMsgs.indexOfFirst { it.id == errorMsg.id }
            val prevUserMsg = if (errorIdx > 0) {
                allMsgs.subList(0, errorIdx).lastOrNull { it.role == "USER" }
            } else null
            repository.deleteMessage(errorMsg.id)
            if (prevUserMsg != null) {
                _errorBanner.value = null
                val persona = activePersona.value ?: repository.getFirstPersona()
                val prior = allMsgs.takeWhile { it.id != prevUserMsg.id }
                if (_isImageGenMode.value) {
                    runImageGeneration(sessionId, prevUserMsg.text, prevUserMsg.imagePath)
                } else {
                    runTextChatStream(
                        sessionId = sessionId,
                        priorMessages = prior,
                        prompt = prevUserMsg.text,
                        attachmentPath = prevUserMsg.imagePath,
                        systemPrompt = persona?.systemPrompt.orEmpty(),
                        temperature = persona?.temperature ?: 0.7f,
                        shouldSuggestTitle = false
                    )
                }
            }
        }
    }

    fun toggleVoiceInput() {
        if (voiceController.isListening.value) {
            voiceController.stopListening()
        } else {
            val baseText = _composerText.value.trimEnd()
            voiceController.startListening(
                onPartialText = { partial ->
                    _composerText.value = if (baseText.isEmpty()) partial else "$baseText $partial"
                },
                onFinalText = { finalText ->
                    _composerText.value = if (baseText.isEmpty()) finalText else "$baseText $finalText"
                }
            )
        }
    }

    fun toggleSpeakMessage(messageId: Long, text: String) {
        voiceController.speak(messageId, text)
    }

    fun dismissError() {
        _errorBanner.value = null
        voiceController.clearVoiceError()
    }

    fun setAutoClipboardEnabled(enabled: Boolean) {
        repository.setAutoClipboardEnabled(enabled)
        showClipboardNotice(
            if (enabled) "Auto-Zwischenablage aktiv" else "Auto-Zwischenablage pausiert"
        )
    }

    fun syncFromSystemClipboard(onlyIfAuto: Boolean = false) {
        viewModelScope.launch {
            val captured = repository.captureSystemClipboardIfNew(onlyIfAuto = onlyIfAuto)
            if (!captured.isNullOrBlank()) {
                showClipboardNotice("Vom Gerät übernommen")
            }
        }
    }

    fun saveCopiedText(label: String, content: String, source: String = "CHAT") {
        viewModelScope.launch {
            repository.saveToClipboard(
                label = label,
                content = content,
                source = source,
                forceSystemCopy = true
            )
            showClipboardNotice("In Zwischenablage gespeichert")
        }
    }

    fun copyClipboardEntry(entry: ClipboardEntryEntity) {
        viewModelScope.launch {
            repository.saveToClipboard(entry.label, entry.content, entry.source, forceSystemCopy = true)
            showClipboardNotice("In Geräte-Zwischenablage kopiert")
        }
    }

    private fun showClipboardNotice(message: String) {
        _clipboardNotice.value = message
        clipboardNoticeJob?.cancel()
        clipboardNoticeJob = viewModelScope.launch {
            delay(2200)
            _clipboardNotice.value = null
        }
    }

    fun insertIntoComposer(text: String) {
        val current = _composerText.value
        _composerText.value = if (current.isBlank()) text else "$current\n$text"
    }

    fun deleteClipboardEntry(id: Long) {
        viewModelScope.launch {
            repository.deleteClipboardEntry(id)
        }
    }

    fun clearClipboardEntries() {
        viewModelScope.launch {
            repository.clearClipboardEntries()
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceController.release()
    }

    companion object {
        fun provideFactory(appContext: Context): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val db = UnlimitDatabase.getInstance(appContext)
                val repo = UnlimitRepository(appContext, db.unlimitDao())
                val aiService = GeminiAiService()
                val voice = VoiceController(appContext)
                ChatViewModel(repo, aiService, voice)
            }
        }
    }
}
