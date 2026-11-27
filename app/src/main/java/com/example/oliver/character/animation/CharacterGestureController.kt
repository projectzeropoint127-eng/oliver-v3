package com.example.oliver.character.animation

import android.content.Context
import android.view.GestureDetector
import android.view.MotionEvent
import com.example.oliver.character.runtime.AnimationAssetRequest
import com.example.oliver.character.runtime.AnimationPriority
import com.example.oliver.character.runtime.CharacterHitZone
import com.example.oliver.character.runtime.CharacterInteractionState
import com.example.oliver.character.runtime.CharacterState
import com.example.oliver.character.runtime.EmotionCategory
import com.example.oliver.environment.VirtualEnvironmentController
import java.util.UUID
import kotlin.math.abs

class CharacterGestureController(
    private val animationController: AnimationController,
    private val environmentController: VirtualEnvironmentController,
    private val onInteractionFeedback: (String) -> Unit = {}
) {
    fun resolveHitZone(normalizedY: Float): CharacterHitZone {
        return when {
            normalizedY < 0.36f -> CharacterHitZone.HEAD
            normalizedY <= 0.72f -> CharacterHitZone.TORSO
            else -> CharacterHitZone.LOWER_BODY
        }
    }

    fun onSingleTap(normalizedY: Float): CharacterInteractionState {
        val zone = resolveHitZone(normalizedY)
        return when (zone) {
            CharacterHitZone.HEAD -> {
                enqueueGesture(
                    assetKey = "anim_headpat_shy_01",
                    interaction = CharacterInteractionState.SHY,
                    state = CharacterState.REACTING,
                    emotion = EmotionCategory.SHY,
                    feedback = "Oliver blushes softly at the headpat."
                )
                CharacterInteractionState.SHY
            }
            CharacterHitZone.TORSO -> {
                enqueueGesture(
                    assetKey = "anim_warm_happy_01",
                    interaction = CharacterInteractionState.HAPPY,
                    state = CharacterState.REACTING,
                    emotion = EmotionCategory.HAPPY,
                    feedback = "Oliver smiles warmly."
                )
                CharacterInteractionState.HAPPY
            }
            CharacterHitZone.LOWER_BODY -> {
                enqueueGesture(
                    assetKey = "anim_curious_glance_01",
                    interaction = CharacterInteractionState.CURIOUS,
                    state = CharacterState.REACTING,
                    emotion = EmotionCategory.CURIOUS,
                    feedback = "Oliver tilts his head curiously."
                )
                CharacterInteractionState.CURIOUS
            }
        }
    }

    fun onDoubleTap() {
        enqueueGesture(
            assetKey = "anim_excited_wave_01",
            interaction = CharacterInteractionState.EXCITED,
            state = CharacterState.REACTING,
            emotion = EmotionCategory.EXCITED,
            feedback = "Oliver waves with excitement!"
        )
    }

    fun onLongPress() {
        enqueueGesture(
            assetKey = "anim_attentive_tilt_01",
            interaction = CharacterInteractionState.ATTENTIVE,
            state = CharacterState.LISTENING,
            emotion = EmotionCategory.EMPATHETIC,
            feedback = "Oliver leans in attentively."
        )
    }

    fun onFling(velocityX: Float, velocityY: Float) {
        when {
            velocityY < -350f -> enqueueGesture(
                assetKey = "anim_energetic_greet_01",
                interaction = CharacterInteractionState.GREETING,
                state = CharacterState.GREETING,
                emotion = EmotionCategory.HAPPY,
                feedback = "Oliver greets you energetically!"
            )
            velocityY > 350f -> enqueueGesture(
                assetKey = "anim_calm_rest_01",
                interaction = CharacterInteractionState.RESTING,
                state = CharacterState.SLEEPING,
                emotion = EmotionCategory.CALM,
                feedback = "Oliver settles into a calm resting pose."
            )
            abs(velocityX) >= 350f -> enqueueGesture(
                assetKey = "anim_curious_glance_01",
                interaction = CharacterInteractionState.CURIOUS,
                state = CharacterState.REACTING,
                emotion = EmotionCategory.CURIOUS,
                feedback = "Oliver glances over curiously."
            )
        }
    }

    fun onOrbitScroll(distanceX: Float, distanceY: Float) {
        environmentController.orbitCamera(
            yawDelta = -distanceX * 0.22f,
            pitchDelta = -distanceY * 0.14f
        )
    }

    fun createGestureDetector(
        context: Context,
        viewportHeightProvider: () -> Float
    ): GestureDetector {
        return GestureDetector(
            context,
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onDown(e: MotionEvent): Boolean = true

                override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                    val h = viewportHeightProvider().coerceAtLeast(1f)
                    onSingleTap((e.y / h).coerceIn(0f, 1f))
                    return true
                }

                override fun onDoubleTap(e: MotionEvent): Boolean {
                    this@CharacterGestureController.onDoubleTap()
                    return true
                }

                override fun onLongPress(e: MotionEvent) {
                    this@CharacterGestureController.onLongPress()
                }

                override fun onScroll(
                    e1: MotionEvent?,
                    e2: MotionEvent,
                    distanceX: Float,
                    distanceY: Float
                ): Boolean {
                    onOrbitScroll(distanceX, distanceY)
                    return true
                }

                override fun onFling(
                    e1: MotionEvent?,
                    e2: MotionEvent,
                    velocityX: Float,
                    velocityY: Float
                ): Boolean {
                    this@CharacterGestureController.onFling(velocityX, velocityY)
                    return true
                }
            }
        )
    }

    private fun enqueueGesture(
        assetKey: String,
        interaction: CharacterInteractionState,
        state: CharacterState,
        emotion: EmotionCategory,
        feedback: String
    ) {
        animationController.enqueue(
            AnimationAssetRequest(
                requestId = UUID.randomUUID().toString(),
                assetKey = assetKey,
                interactionState = interaction,
                targetState = state,
                targetEmotion = emotion,
                priority = AnimationPriority.GESTURE_INTERACTION,
                loop = false
            )
        )
        onInteractionFeedback(feedback)
    }
}
