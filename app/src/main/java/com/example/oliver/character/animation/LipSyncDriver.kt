package com.example.oliver.character.animation

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class LipSyncWeights(
    val mouthOpen: Float = 0f,
    val jawOpen: Float = 0f,
    val smile: Float = 0.2f,
    val visemeAA: Float = 0f,
    val visemeEE: Float = 0f,
    val visemeIH: Float = 0f,
    val visemeOH: Float = 0f,
    val visemeOU: Float = 0f
)

interface LipSyncDriver {
    val weights: StateFlow<LipSyncWeights>
    fun onAudioAmplitude(normalizedAmplitude: Float)
    fun onVisemeWeights(mouthOpen: Float, smile: Float)
    fun reset()
}

class StudioLipSyncDriver : LipSyncDriver {
    private val _weights = MutableStateFlow(LipSyncWeights())
    override val weights: StateFlow<LipSyncWeights> = _weights.asStateFlow()

    override fun onAudioAmplitude(normalizedAmplitude: Float) {
        val clamped = normalizedAmplitude.coerceIn(0f, 1f)
        _weights.update { prev ->
            val smoothOpen = prev.mouthOpen * 0.35f + clamped * 0.65f
            prev.copy(
                mouthOpen = smoothOpen,
                jawOpen = (smoothOpen * 0.85f).coerceIn(0f, 1f),
                visemeAA = (smoothOpen * 0.8f).coerceIn(0f, 1f),
                visemeOH = (smoothOpen * 0.4f).coerceIn(0f, 1f)
            )
        }
    }

    override fun onVisemeWeights(mouthOpen: Float, smile: Float) {
        val clampedMouth = mouthOpen.coerceIn(0f, 1f)
        val clampedSmile = smile.coerceIn(0f, 1f)
        _weights.update {
            it.copy(
                mouthOpen = clampedMouth,
                jawOpen = clampedMouth * 0.85f,
                smile = clampedSmile,
                visemeAA = clampedMouth * 0.7f,
                visemeEE = clampedSmile * 0.5f
            )
        }
    }

    override fun reset() {
        _weights.value = LipSyncWeights()
    }
}
