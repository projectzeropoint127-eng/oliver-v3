package com.example.oliver.environment

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class EnvironmentPreset(
    val displayName: String,
    val skyTopRgb: Triple<Float, Float, Float>,
    val skyBottomRgb: Triple<Float, Float, Float>,
    val accentRgb: Triple<Float, Float, Float>,
    val floorRgb: Triple<Float, Float, Float>
) {
    ADAPTIVE_STUDIO(
        displayName = "Adaptive Studio",
        skyTopRgb = Triple(0.04f, 0.08f, 0.14f),
        skyBottomRgb = Triple(0.07f, 0.13f, 0.22f),
        accentRgb = Triple(0.22f, 0.74f, 0.97f),
        floorRgb = Triple(0.06f, 0.10f, 0.16f)
    ),
    SUNLIT_LOFT(
        displayName = "Sunlit Loft",
        skyTopRgb = Triple(0.16f, 0.13f, 0.15f),
        skyBottomRgb = Triple(0.28f, 0.21f, 0.17f),
        accentRgb = Triple(0.98f, 0.75f, 0.36f),
        floorRgb = Triple(0.15f, 0.12f, 0.11f)
    ),
    MIDNIGHT_OBSERVATORY(
        displayName = "Midnight Observatory",
        skyTopRgb = Triple(0.02f, 0.03f, 0.09f),
        skyBottomRgb = Triple(0.06f, 0.07f, 0.18f),
        accentRgb = Triple(0.51f, 0.55f, 0.97f),
        floorRgb = Triple(0.04f, 0.05f, 0.12f)
    ),
    ZEN_GARDEN(
        displayName = "Zen Garden",
        skyTopRgb = Triple(0.04f, 0.11f, 0.10f),
        skyBottomRgb = Triple(0.07f, 0.18f, 0.15f),
        accentRgb = Triple(0.29f, 0.87f, 0.65f),
        floorRgb = Triple(0.05f, 0.12f, 0.10f)
    );

    companion object {
        fun fromRaw(raw: String): EnvironmentPreset =
            entries.firstOrNull { it.name == raw } ?: ADAPTIVE_STUDIO
    }
}

enum class PerformanceQuality(val displayName: String, val targetFps: Int) {
    ULTRA("Ultra (60 FPS)", 60),
    BALANCED("Balanced (45 FPS)", 45),
    BATTERY_SAVER("Battery Saver (30 FPS)", 30);

    companion object {
        fun fromRaw(raw: String): PerformanceQuality =
            entries.firstOrNull { it.name == raw } ?: BALANCED
    }
}

data class CameraState(
    val yawDegrees: Float = 0f,
    val pitchDegrees: Float = 8f,
    val zoomDistance: Float = 3.1f,
    val framingPreset: String = "Full Studio"
)

data class VirtualEnvironmentState(
    val preset: EnvironmentPreset = EnvironmentPreset.ADAPTIVE_STUDIO,
    val quality: PerformanceQuality = PerformanceQuality.BALANCED,
    val camera: CameraState = CameraState(),
    val studioOrbActive: Boolean = true
)

class VirtualEnvironmentController {
    private val _state = MutableStateFlow(VirtualEnvironmentState())
    val state: StateFlow<VirtualEnvironmentState> = _state.asStateFlow()

    fun setEnvironmentPreset(preset: EnvironmentPreset) {
        _state.update { it.copy(preset = preset) }
    }

    fun setPerformanceQuality(quality: PerformanceQuality) {
        _state.update { it.copy(quality = quality) }
    }

    fun orbitCamera(yawDelta: Float, pitchDelta: Float) {
        _state.update { current ->
            val nextYaw = ((current.camera.yawDegrees + yawDelta + 180f) % 360f + 360f) % 360f - 180f
            val nextPitch = (current.camera.pitchDegrees + pitchDelta).coerceIn(-15f, 35f)
            current.copy(
                camera = current.camera.copy(
                    yawDegrees = nextYaw,
                    pitchDegrees = nextPitch
                )
            )
        }
    }

    fun zoomCamera(distanceDelta: Float) {
        _state.update { current ->
            val nextZoom = (current.camera.zoomDistance + distanceDelta).coerceIn(1.8f, 4.6f)
            current.copy(camera = current.camera.copy(zoomDistance = nextZoom))
        }
    }

    fun focusCloseUp() {
        _state.update {
            it.copy(
                camera = CameraState(
                    yawDegrees = 6f,
                    pitchDegrees = 4f,
                    zoomDistance = 2.15f,
                    framingPreset = "Portrait"
                )
            )
        }
    }

    fun resetCamera() {
        _state.update {
            it.copy(camera = CameraState())
        }
    }

    fun toggleStudioOrb() {
        _state.update { it.copy(studioOrbActive = !it.studioOrbActive) }
    }
}
