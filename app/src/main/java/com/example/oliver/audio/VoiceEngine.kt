package com.example.oliver.audio

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.oliver.character.animation.AnimationController
import com.example.oliver.character.runtime.CharacterState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.sin

private const val TAG = "VoiceEngine"

enum class VoiceSessionState {
    IDLE,
    LISTENING,
    SPEAKING
}

class VoiceEngine(
    context: Context,
    private val animationController: AnimationController,
    private val scope: CoroutineScope
) {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var speechRecognizer: SpeechRecognizer? = null
    private var lipSyncJob: Job? = null

    private val _voiceState = MutableStateFlow(VoiceSessionState.IDLE)
    val voiceState: StateFlow<VoiceSessionState> = _voiceState.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private var pitch: Float = 1.0f
    private var speed: Float = 1.0f

    init {
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.US
                ttsReady = true
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _voiceState.value = VoiceSessionState.SPEAKING
                        animationController.setConversationalState(CharacterState.SPEAKING)
                        startSpeechCadenceLipSync()
                    }

                    override fun onDone(utteranceId: String?) {
                        stopSpeechCadenceLipSync()
                        _voiceState.value = VoiceSessionState.IDLE
                        animationController.setConversationalState(CharacterState.IDLE)
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        stopSpeechCadenceLipSync()
                        _voiceState.value = VoiceSessionState.IDLE
                        animationController.setConversationalState(CharacterState.IDLE)
                    }
                })
            } else {
                Log.w(TAG, "TTS initialization returned status $status")
            }
        }
    }

    fun updateVoiceParameters(pitchMultiplier: Float, speedMultiplier: Float) {
        pitch = pitchMultiplier.coerceIn(0.5f, 2.0f)
        speed = speedMultiplier.coerceIn(0.5f, 2.0f)
        tts?.setPitch(pitch)
        tts?.setSpeechRate(speed)
    }

    fun speak(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        if (!ttsReady) {
            // Animate subtle lip-sync even if TTS engine isn't initialized in headless test environments
            scope.launch {
                _voiceState.value = VoiceSessionState.SPEAKING
                startSpeechCadenceLipSync()
                delay((clean.length * 28L).coerceIn(900L, 3800L))
                stopSpeechCadenceLipSync()
                _voiceState.value = VoiceSessionState.IDLE
                animationController.setConversationalState(CharacterState.IDLE)
            }
            return
        }
        tts?.setPitch(pitch)
        tts?.setSpeechRate(speed)
        tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
    }

    fun stopSpeaking() {
        tts?.stop()
        stopSpeechCadenceLipSync()
        if (_voiceState.value == VoiceSessionState.SPEAKING) {
            _voiceState.value = VoiceSessionState.IDLE
            animationController.setConversationalState(CharacterState.IDLE)
        }
    }

    fun startListening(
        onFinalResult: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            onError("Speech recognition service is unavailable on this device.")
            return
        }
        stopSpeaking()
        _partialTranscript.value = ""
        _voiceState.value = VoiceSessionState.LISTENING
        animationController.setConversationalState(CharacterState.LISTENING)

        val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
        speechRecognizer = recognizer
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                animationController.onAudioAmplitude(normalized * 0.2f)
            }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) {
                _voiceState.value = VoiceSessionState.IDLE
                animationController.setConversationalState(CharacterState.IDLE)
                onError("Voice capture ended (code $error). You can type or try again.")
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val transcript = matches?.firstOrNull().orEmpty().trim()
                _partialTranscript.value = transcript
                _voiceState.value = VoiceSessionState.IDLE
                if (transcript.isNotEmpty()) {
                    onFinalResult(transcript)
                } else {
                    animationController.setConversationalState(CharacterState.IDLE)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (partial.isNotBlank()) {
                    _partialTranscript.value = partial
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        recognizer.startListening(intent)
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
        if (_voiceState.value == VoiceSessionState.LISTENING) {
            _voiceState.value = VoiceSessionState.IDLE
            animationController.setConversationalState(CharacterState.IDLE)
        }
    }

    private fun startSpeechCadenceLipSync() {
        lipSyncJob?.cancel()
        lipSyncJob = scope.launch {
            var tick = 0f
            while (isActive) {
                tick += 0.35f
                val env = (0.35f + 0.55f * abs(sin(tick * 1.9f)) * abs(sin(tick * 0.7f))).coerceIn(0f, 1f)
                animationController.onAudioAmplitude(env)
                delay(42L)
            }
        }
    }

    private fun stopSpeechCadenceLipSync() {
        lipSyncJob?.cancel()
        lipSyncJob = null
        animationController.resetLipSync()
    }

    fun release() {
        stopListening()
        stopSpeaking()
        tts?.shutdown()
        tts = null
    }
}
