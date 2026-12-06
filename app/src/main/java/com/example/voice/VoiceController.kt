package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

private const val TAG = "VoiceController"

class VoiceController(context: Context) {
    private val appContext = context.applicationContext

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _speakingMessageId = MutableStateFlow<Long?>(null)
    val speakingMessageId: StateFlow<Long?> = _speakingMessageId.asStateFlow()

    private val _voiceError = MutableStateFlow<String?>(null)
    val voiceError: StateFlow<String?> = _voiceError.asStateFlow()

    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var isTtsReady = false
    private var pendingSpeak: Pair<Long, String>? = null

    init {
        textToSpeech = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val tts = textToSpeech
                val germanResult = tts?.setLanguage(Locale.GERMAN)
                if (germanResult == TextToSpeech.LANG_MISSING_DATA ||
                    germanResult == TextToSpeech.LANG_NOT_SUPPORTED
                ) {
                    tts?.setLanguage(Locale.getDefault())
                }
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) {
                        _speakingMessageId.value = null
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _speakingMessageId.value = null
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        _speakingMessageId.value = null
                    }
                })
                isTtsReady = true
                pendingSpeak?.let { (id, text) ->
                    pendingSpeak = null
                    speak(id, text)
                }
            } else {
                Log.w(TAG, "TextToSpeech initialization failed with status $status")
            }
        }
    }

    fun startListening(
        onPartialText: (String) -> Unit,
        onFinalText: (String) -> Unit
    ) {
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            _voiceError.value = "Auf diesem Gerät ist kein Spracherkennungsdienst verfügbar."
            return
        }
        _voiceError.value = null
        stopListening()

        val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
        speechRecognizer = recognizer

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _isListening.value = true
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                _isListening.value = false
            }

            override fun onError(error: Int) {
                _isListening.value = false
                if (error != SpeechRecognizer.ERROR_CLIENT &&
                    error != SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                ) {
                    _voiceError.value = when (error) {
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            "Mikrofon-Berechtigung erforderlich."
                        SpeechRecognizer.ERROR_NO_MATCH ->
                            "Keine Sprache erkannt. Bitte erneut versuchen."
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Netzwerkfehler bei der Spracherkennung."
                        else -> "Spracherkennung konnte nicht abgeschlossen werden."
                    }
                }
            }

            override fun onResults(results: Bundle?) {
                _isListening.value = false
                val spoken = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                if (!spoken.isNullOrEmpty()) {
                    onFinalText(spoken)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                if (!partial.isNullOrEmpty()) {
                    onPartialText(partial)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.GERMAN.toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        _isListening.value = true
        recognizer.startListening(intent)
    }

    fun stopListening() {
        runCatching {
            speechRecognizer?.stopListening()
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
        _isListening.value = false
    }

    fun speak(messageId: Long, rawText: String) {
        if (_speakingMessageId.value == messageId) {
            stopSpeaking()
            return
        }
        val cleanText = rawText
            .replace(Regex("```[\\s\\S]*?```"), " Codeblock ")
            .replace(Regex("[#*_`>]"), "")
            .trim()
        if (cleanText.isEmpty()) return

        if (!isTtsReady) {
            pendingSpeak = messageId to cleanText
            return
        }

        _speakingMessageId.value = messageId
        textToSpeech?.speak(
            cleanText.take(3800),
            TextToSpeech.QUEUE_FLUSH,
            null,
            "msg_$messageId"
        )
    }

    fun stopSpeaking() {
        runCatching { textToSpeech?.stop() }
        _speakingMessageId.value = null
    }

    fun clearVoiceError() {
        _voiceError.value = null
    }

    fun release() {
        stopListening()
        runCatching {
            textToSpeech?.stop()
            textToSpeech?.shutdown()
        }
        textToSpeech = null
    }
}
