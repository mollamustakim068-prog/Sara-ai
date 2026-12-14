package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.example.data.AiVoicePersona
import com.example.data.EmotionTone
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

class VoiceEngine(
    private val context: Context,
    private val onTranscriptReady: (String) -> Unit
) {
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var saraVoice: Voice? = null
    private var venomVoice: Voice? = null

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private val _voiceError = MutableStateFlow<String?>(null)
    val voiceError: StateFlow<String?> = _voiceError.asStateFlow()

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val locale = Locale.getDefault()
                tts?.language = locale
                resolvePersonaVoices(locale)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = false
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                    }
                })
                ttsReady = true
            }
        }
    }

    private fun resolvePersonaVoices(locale: Locale) {
        val available = runCatching { tts?.voices }.getOrNull().orEmpty()
        val langVoices = available.filter {
            it.locale.language == locale.language && !it.isNetworkConnectionRequired
        }.ifEmpty {
            available.filter { it.locale.language == locale.language }
        }
        saraVoice = langVoices.firstOrNull { v ->
            val n = v.name.lowercase()
            n.contains("female") || n.contains("sfg") || n.contains("tpf") || n.contains("iol") || n.contains("sara")
        } ?: langVoices.firstOrNull()

        venomVoice = langVoices.firstOrNull { v ->
            val n = v.name.lowercase()
            n.contains("male") || n.contains("iom") || n.contains("tpm") || n.contains("rjs") || n.contains("deep")
        } ?: langVoices.lastOrNull()
    }

    fun startListening() {
        _voiceError.value = null
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _voiceError.value = "System speech engine unavailable; use Offline TFLite Acoustic Listen."
            return
        }
        stopListening()

        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _isListening.value = true
                _partialTranscript.value = ""
            }

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.05f, 1f)
                _audioLevel.value = normalized
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                _isListening.value = false
                _audioLevel.value = 0f
            }

            override fun onError(error: Int) {
                _isListening.value = false
                _audioLevel.value = 0f
                _voiceError.value = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH -> "No speech matched. Try TFLite Acoustic mode or speak closer."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Listening timed out."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission needed."
                    else -> "Voice standby (code $error). TFLite Acoustic mode remains available offline."
                }
            }

            override fun onResults(results: Bundle?) {
                _isListening.value = false
                _audioLevel.value = 0f
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = matches?.firstOrNull()?.trim().orEmpty()
                _partialTranscript.value = ""
                if (text.isNotEmpty()) {
                    onTranscriptReady(text)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (partial.isNotEmpty()) {
                    _partialTranscript.value = partial
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        speechRecognizer = recognizer
        recognizer.startListening(intent)
    }

    fun stopListening() {
        runCatching { speechRecognizer?.stopListening() }
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
        _isListening.value = false
        _audioLevel.value = 0f
    }

    fun speak(text: String, tone: EmotionTone, persona: AiVoicePersona = AiVoicePersona.SARA) {
        if (!ttsReady || text.isBlank()) return
        val clean = text.replace("`", "").take(500)
        val selectedVoice = when (persona) {
            AiVoicePersona.SARA -> saraVoice
            AiVoicePersona.VENOM -> venomVoice
        }
        if (selectedVoice != null) {
            runCatching { tts?.voice = selectedVoice }
        }
        val pitch = (persona.basePitch * tone.pitchMultiplier).coerceIn(0.45f, 1.55f)
        val rate = (persona.baseRate * tone.speechRate).coerceIn(0.65f, 1.35f)
        tts?.setPitch(pitch)
        tts?.setSpeechRate(rate)
        tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "sara_${persona.name}_${System.currentTimeMillis()}")
    }

    fun testVoicePersona(persona: AiVoicePersona, assistantName: String) {
        val sample = when (persona) {
            AiVoicePersona.SARA -> "Hi, I am Sara, the crisp empathetic voice of $assistantName, running privately offline."
            AiVoicePersona.VENOM -> "We are Venom. $assistantName's symbiote core is awake, encrypted, and ready for command."
        }
        val tone = if (persona == AiVoicePersona.VENOM) EmotionTone.PROTECTIVE else EmotionTone.CALM
        speak(sample, tone, persona)
    }

    fun stopSpeaking() {
        runCatching { tts?.stop() }
        _isSpeaking.value = false
    }

    fun clearError() {
        _voiceError.value = null
    }

    fun release() {
        stopListening()
        stopSpeaking()
        runCatching { tts?.shutdown() }
    }
}
