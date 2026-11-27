package com.example.oliver.character.animation

import com.example.oliver.character.runtime.AnimationAssetRequest
import com.example.oliver.character.runtime.AnimationPriority
import com.example.oliver.character.runtime.CharacterInteractionState
import com.example.oliver.character.runtime.CharacterOutfitPreset
import com.example.oliver.character.runtime.CharacterRuntimeState
import com.example.oliver.character.runtime.CharacterState
import com.example.oliver.character.runtime.EmotionCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

class AnimationController(
    private val lipSyncDriver: LipSyncDriver = StudioLipSyncDriver()
) {
    private val _runtimeState = MutableStateFlow(CharacterRuntimeState())
    val runtimeState: StateFlow<CharacterRuntimeState> = _runtimeState.asStateFlow()

    private val queue = ArrayDeque<AnimationAssetRequest>()
    private var activeRequest: AnimationAssetRequest? = null

    fun setOutfit(outfit: CharacterOutfitPreset) {
        _runtimeState.update { it.copy(outfit = outfit) }
    }

    fun setConversationalState(state: CharacterState, emotion: EmotionCategory? = null) {
        val clipKey = when (state) {
            CharacterState.LISTENING -> "anim_listen_attentive_loop"
            CharacterState.THINKING -> "anim_think_ponder_loop"
            CharacterState.SPEAKING -> "anim_speak_expressive_loop"
            CharacterState.GREETING -> "anim_energetic_greet_01"
            CharacterState.SLEEPING -> "anim_calm_rest_01"
            else -> "anim_idle_breath_loop"
        }
        val request = AnimationAssetRequest(
            requestId = UUID.randomUUID().toString(),
            assetKey = clipKey,
            interactionState = CharacterInteractionState.NONE,
            targetState = state,
            targetEmotion = emotion ?: _runtimeState.value.emotion,
            priority = if (state == CharacterState.IDLE) AnimationPriority.IDLE else AnimationPriority.CONVERSATIONAL,
            loop = state != CharacterState.GREETING
        )
        enqueue(request)
    }

    fun setEmotion(emotion: EmotionCategory) {
        _runtimeState.update { current ->
            current.copy(
                emotion = emotion,
                smile = when (emotion) {
                    EmotionCategory.HAPPY, EmotionCategory.EXCITED -> 0.85f
                    EmotionCategory.SHY, EmotionCategory.EMPATHETIC, EmotionCategory.CALM -> 0.52f
                    EmotionCategory.SAD, EmotionCategory.CONFUSED -> 0.05f
                    else -> 0.22f
                },
                cheekBlush = if (emotion == EmotionCategory.SHY) 0.85f else 0f
            )
        }
    }

    fun enqueue(request: AnimationAssetRequest) {
        val current = activeRequest
        if (current == null || request.priority.level >= current.priority.level) {
            activeRequest = request
            applyRequest(request)
        } else {
            queue.addLast(request)
            _runtimeState.update { it.copy(queueDepth = queue.size) }
        }
    }

    fun advanceQueue() {
        val next = if (queue.isNotEmpty()) queue.removeFirst() else null
        activeRequest = next
        if (next != null) {
            applyRequest(next)
        } else {
            _runtimeState.update {
                it.copy(
                    state = CharacterState.IDLE,
                    interactionState = CharacterInteractionState.NONE,
                    activeClipKey = "anim_idle_breath_loop",
                    cheekBlush = if (it.emotion == EmotionCategory.SHY) 0.35f else 0f,
                    queueDepth = 0
                )
            }
        }
    }

    fun onAudioAmplitude(normalizedAmplitude: Float) {
        lipSyncDriver.onAudioAmplitude(normalizedAmplitude)
        val w = lipSyncDriver.weights.value
        _runtimeState.update {
            it.copy(mouthOpen = w.mouthOpen)
        }
    }

    fun onVisemeWeights(mouthOpen: Float, smile: Float) {
        lipSyncDriver.onVisemeWeights(mouthOpen, smile)
        _runtimeState.update {
            it.copy(
                mouthOpen = mouthOpen.coerceIn(0f, 1f),
                smile = smile.coerceIn(0f, 1f)
            )
        }
    }

    fun resetLipSync() {
        lipSyncDriver.reset()
        _runtimeState.update { it.copy(mouthOpen = 0f) }
    }

    fun queueSnapshot(): List<AnimationAssetRequest> = queue.toList()

    private fun applyRequest(request: AnimationAssetRequest) {
        _runtimeState.update { current ->
            val targetSmile = when (request.targetEmotion) {
                EmotionCategory.HAPPY, EmotionCategory.EXCITED -> 0.85f
                EmotionCategory.SHY, EmotionCategory.EMPATHETIC, EmotionCategory.CALM -> 0.55f
                EmotionCategory.SAD, EmotionCategory.CONFUSED -> 0.08f
                else -> 0.25f
            }
            current.copy(
                state = request.targetState,
                emotion = request.targetEmotion,
                interactionState = request.interactionState,
                activeClipKey = request.assetKey,
                smile = targetSmile,
                cheekBlush = if (request.targetEmotion == EmotionCategory.SHY) 0.9f else 0f,
                queueDepth = queue.size
            )
        }
    }
}
