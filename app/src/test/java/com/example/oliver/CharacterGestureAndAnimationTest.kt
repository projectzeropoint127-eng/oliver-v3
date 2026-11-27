package com.example.oliver

import com.example.oliver.character.animation.AnimationController
import com.example.oliver.character.animation.CharacterGestureController
import com.example.oliver.character.runtime.AnimationAssetRequest
import com.example.oliver.character.runtime.AnimationPriority
import com.example.oliver.character.runtime.CharacterHitZone
import com.example.oliver.character.runtime.CharacterInteractionState
import com.example.oliver.character.runtime.CharacterState
import com.example.oliver.character.runtime.EmotionCategory
import com.example.oliver.environment.VirtualEnvironmentController
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CharacterGestureAndAnimationTest {

    @Test
    fun hitZoneMapping_resolvesHeadTorsoLowerBody() {
        val anim = AnimationController()
        val env = VirtualEnvironmentController()
        val gesture = CharacterGestureController(anim, env)

        assertEquals(CharacterHitZone.HEAD, gesture.resolveHitZone(0.20f))
        assertEquals(CharacterHitZone.TORSO, gesture.resolveHitZone(0.50f))
        assertEquals(CharacterHitZone.LOWER_BODY, gesture.resolveHitZone(0.85f))
    }

    @Test
    fun headTap_triggersShyReactionAndHeadpatClip() {
        val anim = AnimationController()
        val env = VirtualEnvironmentController()
        val gesture = CharacterGestureController(anim, env)

        val interaction = gesture.onSingleTap(0.20f)
        assertEquals(CharacterInteractionState.SHY, interaction)
        assertEquals(EmotionCategory.SHY, anim.runtimeState.value.emotion)
        assertEquals("anim_headpat_shy_01", anim.runtimeState.value.activeClipKey)
    }

    @Test
    fun animationQueue_preemptsLowerPriorityAndAdvancesToIdle() {
        val anim = AnimationController()
        anim.setConversationalState(CharacterState.SPEAKING, EmotionCategory.CALM)
        assertEquals("anim_speak_expressive_loop", anim.runtimeState.value.activeClipKey)

        anim.enqueue(
            AnimationAssetRequest(
                requestId = "req_1",
                assetKey = "anim_excited_wave_01",
                interactionState = CharacterInteractionState.EXCITED,
                targetState = CharacterState.REACTING,
                targetEmotion = EmotionCategory.EXCITED,
                priority = AnimationPriority.GESTURE_INTERACTION
            )
        )
        assertEquals("anim_excited_wave_01", anim.runtimeState.value.activeClipKey)

        anim.advanceQueue()
        assertEquals(CharacterState.IDLE, anim.runtimeState.value.state)
        assertEquals("anim_idle_breath_loop", anim.runtimeState.value.activeClipKey)
    }

    @Test
    fun cameraOrbit_updatesYawAndClampsPitch() {
        val env = VirtualEnvironmentController()
        env.orbitCamera(yawDelta = 25f, pitchDelta = 100f)
        assertEquals(25f, env.state.value.camera.yawDegrees, 0.01f)
        assertEquals(35f, env.state.value.camera.pitchDegrees, 0.01f)
    }
}
