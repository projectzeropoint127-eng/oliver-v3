package com.example.oliver.character.runtime

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.example.oliver.environment.VirtualEnvironmentState
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun OpenGlCharacterStageView(
    runtimeState: CharacterRuntimeState,
    environmentState: VirtualEnvironmentState,
    onFpsSample: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val renderer = remember { OliverStageRenderer(onFpsSample) }

    LaunchedEffect(runtimeState, environmentState) {
        renderer.updateState(runtimeState, environmentState)
    }

    val glSurfaceView = remember {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(3)
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
    }

    DisposableEffect(glSurfaceView) {
        glSurfaceView.onResume()
        onDispose {
            glSurfaceView.onPause()
        }
    }

    AndroidView(
        factory = { glSurfaceView },
        modifier = modifier
    )
}

private class OliverStageRenderer(
    private val onFpsSample: (Int) -> Unit
) : GLSurfaceView.Renderer {

    @Volatile
    private var characterState: CharacterRuntimeState = CharacterRuntimeState()

    @Volatile
    private var envState: VirtualEnvironmentState = VirtualEnvironmentState()

    private var program = 0
    private var aPositionLoc = 0
    private var aNormalLoc = 0
    private var uMvpMatrixLoc = 0
    private var uModelMatrixLoc = 0
    private var uColorLoc = 0
    private var uAccentColorLoc = 0
    private var uEmissiveLoc = 0

    private lateinit var cubeVertexBuffer: FloatBuffer
    private lateinit var cubeNormalBuffer: FloatBuffer
    private lateinit var cubeIndexBuffer: ShortBuffer
    private var cubeIndexCount = 0

    private val viewMatrix = FloatArray(16)
    private val projMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var startTimeNs = System.nanoTime()
    private var fpsFrameCount = 0
    private var fpsLastReportNs = System.nanoTime()
    private var blinkTimer = 0f

    fun updateState(runtime: CharacterRuntimeState, env: VirtualEnvironmentState) {
        characterState = runtime
        envState = env
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)
        buildUnitCubeBuffers()
        program = buildShaderProgram()
        aPositionLoc = GLES30.glGetAttribLocation(program, "aPosition")
        aNormalLoc = GLES30.glGetAttribLocation(program, "aNormal")
        uMvpMatrixLoc = GLES30.glGetUniformLocation(program, "uMvpMatrix")
        uModelMatrixLoc = GLES30.glGetUniformLocation(program, "uModelMatrix")
        uColorLoc = GLES30.glGetUniformLocation(program, "uColor")
        uAccentColorLoc = GLES30.glGetUniformLocation(program, "uAccentColor")
        uEmissiveLoc = GLES30.glGetUniformLocation(program, "uEmissive")
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 42f, aspect, 0.1f, 35f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val nowNs = System.nanoTime()
        val elapsedSec = ((nowNs - startTimeNs) / 1_000_000_000.0).toFloat()
        fpsFrameCount++
        if (nowNs - fpsLastReportNs >= 1_000_000_000L) {
            onFpsSample(fpsFrameCount)
            fpsFrameCount = 0
            fpsLastReportNs = nowNs
        }

        val state = characterState
        val env = envState
        val preset = env.preset
        val outfit = state.outfit

        GLES30.glClearColor(
            preset.skyTopRgb.first,
            preset.skyTopRgb.second,
            preset.skyTopRgb.third,
            1.0f
        )
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        val yawRad = Math.toRadians(env.camera.yawDegrees.toDouble())
        val pitchRad = Math.toRadians(env.camera.pitchDegrees.toDouble())
        val dist = env.camera.zoomDistance
        val camX = (dist * cos(pitchRad) * sin(yawRad)).toFloat()
        val camY = 1.02f + (dist * sin(pitchRad)).toFloat()
        val camZ = (dist * cos(pitchRad) * cos(yawRad)).toFloat()
        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, 0f, 0.92f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        GLES30.glUseProgram(program)
        GLES30.glEnableVertexAttribArray(aPositionLoc)
        GLES30.glEnableVertexAttribArray(aNormalLoc)
        GLES30.glVertexAttribPointer(aPositionLoc, 3, GLES30.GL_FLOAT, false, 0, cubeVertexBuffer)
        GLES30.glVertexAttribPointer(aNormalLoc, 3, GLES30.GL_FLOAT, false, 0, cubeNormalBuffer)

        val accent = preset.accentRgb
        GLES30.glUniform3f(uAccentColorLoc, accent.first, accent.second, accent.third)

        // Studio pedestal & architectural floor rings
        drawBox(0f, -0.05f, 0f, 2.4f, 0.08f, 2.4f, preset.floorRgb, emissive = 0.02f)
        drawBox(0f, 0.01f, 0f, 1.35f, 0.03f, 1.35f, accent, emissive = 0.35f)
        drawBox(0f, 0.03f, 0f, 1.24f, 0.04f, 1.24f, preset.skyBottomRgb, emissive = 0.05f)

        // Subtle studio grid markers
        for (i in -3..3) {
            val offset = i * 0.65f
            drawBox(offset, -0.008f, 0f, 0.015f, 0.005f, 3.6f, accent, emissive = 0.14f)
            drawBox(0f, -0.008f, offset, 3.6f, 0.005f, 0.015f, accent, emissive = 0.14f)
        }

        // Floating studio orb prop
        if (env.studioOrbActive) {
            val orbY = 1.25f + 0.09f * sin(elapsedSec * 2.1f)
            val orbRot = elapsedSec * 48f
            drawBox(0.74f, orbY, -0.22f, 0.12f, 0.12f, 0.12f, accent, rotY = orbRot, rotX = orbRot * 0.5f, emissive = 0.78f)
        }

        // Articulated Oliver 3D Rig Animation Parameters
        val breathSpeed = when (state.state) {
            CharacterState.SLEEPING -> 1.1f
            CharacterState.SPEAKING, CharacterState.GREETING -> 3.4f
            CharacterState.THINKING -> 1.8f
            else -> 2.1f
        }
        val breathBob = 0.018f * sin(elapsedSec * breathSpeed)
        val swayYaw = when (state.state) {
            CharacterState.SPEAKING -> 7f * sin(elapsedSec * 2.6f)
            CharacterState.THINKING -> -10f + 4f * sin(elapsedSec * 1.4f)
            CharacterState.LISTENING -> 5f * sin(elapsedSec * 1.7f)
            CharacterState.SLEEPING -> 0f
            else -> 4f * sin(elapsedSec * 0.9f)
        }
        val headPitch = when (state.emotion) {
            EmotionCategory.SHY -> 14f
            EmotionCategory.SAD -> 16f
            EmotionCategory.CURIOUS -> -6f
            else -> if (state.state == CharacterState.THINKING) -9f else 2f * sin(elapsedSec * 1.5f)
        }
        val headRoll = when (state.emotion) {
            EmotionCategory.CURIOUS, EmotionCategory.CONFUSED -> 11f
            EmotionCategory.SHY -> -9f
            else -> 2.5f * sin(elapsedSec * 1.1f)
        }
        val armWave = when (state.state) {
            CharacterState.GREETING -> 58f + 22f * sin(elapsedSec * 7.5f)
            CharacterState.SPEAKING -> 14f + 12f * sin(elapsedSec * 5.0f)
            CharacterState.REACTING -> if (state.emotion == EmotionCategory.EXCITED) 48f + 24f * sin(elapsedSec * 8f) else 18f
            else -> 5f * sin(elapsedSec * 1.6f)
        }

        val skin = Triple(0.98f, 0.87f, 0.81f)
        val hair = Triple(0.16f, 0.21f, 0.34f)
        val hairHighlight = outfit.trimColorRgb
        val pants = outfit.secondaryColorRgb
        val jacket = outfit.primaryColorRgb
        val trim = outfit.trimColorRgb
        val shoe = Triple(0.90f, 0.93f, 0.97f)

        // Legs & Sneakers
        drawBox(-0.11f, 0.09f, 0.02f, 0.11f, 0.08f, 0.18f, shoe)
        drawBox(0.11f, 0.09f, 0.02f, 0.11f, 0.08f, 0.18f, shoe)
        drawBox(-0.11f, 0.31f, 0f, 0.11f, 0.36f, 0.11f, pants)
        drawBox(0.11f, 0.31f, 0f, 0.11f, 0.36f, 0.11f, pants)
        drawBox(-0.11f, 0.64f, 0f, 0.13f, 0.32f, 0.13f, pants)
        drawBox(0.11f, 0.64f, 0f, 0.13f, 0.32f, 0.13f, pants)

        // Hips & Torso
        drawBox(0f, 0.84f + breathBob * 0.4f, 0f, 0.28f, 0.12f, 0.17f, pants)
        drawBox(0f, 1.07f + breathBob, 0f, 0.32f, 0.36f, 0.20f, jacket, rotY = swayYaw * 0.5f)
        // Outfit trim stripe
        drawBox(0f, 1.07f + breathBob, 0.105f, 0.05f, 0.32f, 0.015f, trim, rotY = swayYaw * 0.5f, emissive = 0.55f)
        drawBox(0f, 1.24f + breathBob, 0f, 0.34f, 0.06f, 0.22f, trim, rotY = swayYaw * 0.5f, emissive = 0.25f)

        // Left & Right Arms (Articulated upper + lower + hand)
        val leftArmAngle = -10f - armWave * 0.35f
        val rightArmAngle = 10f + armWave
        drawBox(-0.22f, 1.11f + breathBob, 0f, 0.095f, 0.24f, 0.095f, jacket, rotZ = leftArmAngle, rotY = swayYaw * 0.4f)
        drawBox(-0.26f - sin(Math.toRadians(leftArmAngle.toDouble())).toFloat() * 0.08f, 0.89f + breathBob, 0.04f, 0.085f, 0.22f, 0.085f, jacket, rotZ = leftArmAngle * 0.5f, rotX = -15f)
        drawBox(-0.27f, 0.76f + breathBob, 0.08f, 0.075f, 0.08f, 0.075f, skin)

        val rRad = Math.toRadians(rightArmAngle.toDouble())
        val rHandX = 0.23f + sin(rRad).toFloat() * 0.22f
        val rHandY = 1.14f - cos(rRad).toFloat() * 0.26f + breathBob
        drawBox(0.22f, 1.12f + breathBob, 0f, 0.095f, 0.24f, 0.095f, jacket, rotZ = rightArmAngle * 0.65f, rotY = swayYaw * 0.4f)
        drawBox(rHandX, rHandY + 0.08f, 0.06f, 0.085f, 0.22f, 0.085f, jacket, rotZ = rightArmAngle * 0.85f, rotX = -20f)
        drawBox(rHandX + sin(rRad).toFloat() * 0.09f, rHandY - 0.02f, 0.11f, 0.075f, 0.08f, 0.075f, skin)

        // Neck & Head
        val headY = 1.44f + breathBob * 1.2f
        drawBox(0f, 1.30f + breathBob, 0f, 0.09f, 0.10f, 0.09f, skin)
        drawBox(0f, headY, 0.01f, 0.25f, 0.25f, 0.23f, skin, rotY = swayYaw, rotX = headPitch, rotZ = headRoll)

        // Hair cap, side bangs & dynamic ahoge strand
        val ahogeSway = 14f * sin(elapsedSec * 3.1f)
        drawBox(0f, headY + 0.11f, -0.01f, 0.27f, 0.09f, 0.25f, hair, rotY = swayYaw, rotX = headPitch, rotZ = headRoll)
        drawBox(0f, headY + 0.02f, -0.12f, 0.27f, 0.23f, 0.06f, hair, rotY = swayYaw, rotX = headPitch, rotZ = headRoll)
        drawBox(-0.135f, headY - 0.01f, 0.02f, 0.04f, 0.21f, 0.17f, hair, rotY = swayYaw, rotX = headPitch, rotZ = headRoll)
        drawBox(0.135f, headY - 0.01f, 0.02f, 0.04f, 0.21f, 0.17f, hair, rotY = swayYaw, rotX = headPitch, rotZ = headRoll)
        drawBox(0.02f, headY + 0.19f, 0.01f, 0.03f, 0.11f, 0.03f, hairHighlight, rotY = swayYaw, rotZ = headRoll + ahogeSway, emissive = 0.4f)

        // Expressive Anime Eyes (blink periodically)
        blinkTimer = (elapsedSec % 4.2f)
        val isBlinking = blinkTimer > 4.05f || state.state == CharacterState.SLEEPING
        val eyeHeight = if (isBlinking) 0.012f else 0.052f
        val yawRadHead = Math.toRadians(swayYaw.toDouble())
        val faceZ = 0.128f
        val eyeLx = -0.058f * cos(yawRadHead).toFloat() + faceZ * sin(yawRadHead).toFloat()
        val eyeLz = -(-0.058f * sin(yawRadHead).toFloat()) + faceZ * cos(yawRadHead).toFloat()
        val eyeRx = 0.058f * cos(yawRadHead).toFloat() + faceZ * sin(yawRadHead).toFloat()
        val eyeRz = -(0.058f * sin(yawRadHead).toFloat()) + faceZ * cos(yawRadHead).toFloat()

        drawBox(eyeLx, headY + 0.01f, eyeLz, 0.048f, eyeHeight, 0.016f, trim, rotY = swayYaw, emissive = 0.85f)
        drawBox(eyeRx, headY + 0.01f, eyeRz, 0.048f, eyeHeight, 0.016f, trim, rotY = swayYaw, emissive = 0.85f)

        // Cheek Blush (when SHY)
        if (state.cheekBlush > 0.05f) {
            val blushColor = Triple(0.98f, 0.45f, 0.56f)
            val bLx = -0.082f * cos(yawRadHead).toFloat() + faceZ * sin(yawRadHead).toFloat()
            val bLz = -(-0.082f * sin(yawRadHead).toFloat()) + faceZ * cos(yawRadHead).toFloat()
            val bRx = 0.082f * cos(yawRadHead).toFloat() + faceZ * sin(yawRadHead).toFloat()
            val bRz = -(0.082f * sin(yawRadHead).toFloat()) + faceZ * cos(yawRadHead).toFloat()
            drawBox(bLx, headY - 0.032f, bLz, 0.045f, 0.018f, 0.01f, blushColor, rotY = swayYaw, emissive = 0.55f * state.cheekBlush)
            drawBox(bRx, headY - 0.032f, bRz, 0.045f, 0.018f, 0.01f, blushColor, rotY = swayYaw, emissive = 0.55f * state.cheekBlush)
        }

        // Lip-sync Animated Mouth
        val mouthOpenH = 0.012f + state.mouthOpen * 0.038f
        val mouthW = 0.05f + state.smile * 0.03f
        val mouthX = faceZ * sin(yawRadHead).toFloat()
        val mouthZ = faceZ * cos(yawRadHead).toFloat()
        drawBox(mouthX, headY - 0.068f, mouthZ, mouthW, mouthOpenH, 0.012f, Triple(0.85f, 0.36f, 0.44f), rotY = swayYaw, emissive = 0.25f)

        GLES30.glDisableVertexAttribArray(aPositionLoc)
        GLES30.glDisableVertexAttribArray(aNormalLoc)
    }

    private fun drawBox(
        x: Float,
        y: Float,
        z: Float,
        sx: Float,
        sy: Float,
        sz: Float,
        color: Triple<Float, Float, Float>,
        rotX: Float = 0f,
        rotY: Float = 0f,
        rotZ: Float = 0f,
        emissive: Float = 0f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (rotY != 0f) Matrix.rotateM(modelMatrix, 0, rotY, 0f, 1f, 0f)
        if (rotX != 0f) Matrix.rotateM(modelMatrix, 0, rotX, 1f, 0f, 0f)
        if (rotZ != 0f) Matrix.rotateM(modelMatrix, 0, rotZ, 0f, 0f, 1f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES30.glUniformMatrix4fv(uMvpMatrixLoc, 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(uModelMatrixLoc, 1, false, modelMatrix, 0)
        GLES30.glUniform3f(uColorLoc, color.first, color.second, color.third)
        GLES30.glUniform1f(uEmissiveLoc, emissive)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, cubeIndexCount, GLES30.GL_UNSIGNED_SHORT, cubeIndexBuffer)
    }

    private fun buildUnitCubeBuffers() {
        val vertices = floatArrayOf(
            // Front
            -0.5f, -0.5f,  0.5f,  0.5f, -0.5f,  0.5f,  0.5f,  0.5f,  0.5f, -0.5f,  0.5f,  0.5f,
            // Back
             0.5f, -0.5f, -0.5f, -0.5f, -0.5f, -0.5f, -0.5f,  0.5f, -0.5f,  0.5f,  0.5f, -0.5f,
            // Left
            -0.5f, -0.5f, -0.5f, -0.5f, -0.5f,  0.5f, -0.5f,  0.5f,  0.5f, -0.5f,  0.5f, -0.5f,
            // Right
             0.5f, -0.5f,  0.5f,  0.5f, -0.5f, -0.5f,  0.5f,  0.5f, -0.5f,  0.5f,  0.5f,  0.5f,
            // Top
            -0.5f,  0.5f,  0.5f,  0.5f,  0.5f,  0.5f,  0.5f,  0.5f, -0.5f, -0.5f,  0.5f, -0.5f,
            // Bottom
            -0.5f, -0.5f, -0.5f,  0.5f, -0.5f, -0.5f,  0.5f, -0.5f,  0.5f, -0.5f, -0.5f,  0.5f
        )
        val normals = floatArrayOf(
            0f, 0f, 1f,  0f, 0f, 1f,  0f, 0f, 1f,  0f, 0f, 1f,
            0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f,
            -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f,
            1f, 0f, 0f,  1f, 0f, 0f,  1f, 0f, 0f,  1f, 0f, 0f,
            0f, 1f, 0f,  0f, 1f, 0f,  0f, 1f, 0f,  0f, 1f, 0f,
            0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f
        )
        val indices = shortArrayOf(
            0, 1, 2, 0, 2, 3,
            4, 5, 6, 4, 6, 7,
            8, 9, 10, 8, 10, 11,
            12, 13, 14, 12, 14, 15,
            16, 17, 18, 16, 18, 19,
            20, 21, 22, 20, 22, 23
        )
        cubeIndexCount = indices.size
        cubeVertexBuffer = ByteBuffer.allocateDirect(vertices.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(vertices); position(0)
        }
        cubeNormalBuffer = ByteBuffer.allocateDirect(normals.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(normals); position(0)
        }
        cubeIndexBuffer = ByteBuffer.allocateDirect(indices.size * 2).order(ByteOrder.nativeOrder()).asShortBuffer().apply {
            put(indices); position(0)
        }
    }

    private fun buildShaderProgram(): Int {
        val vertexSrc = """
            #version 300 es
            uniform mat4 uMvpMatrix;
            uniform mat4 uModelMatrix;
            in vec4 aPosition;
            in vec3 aNormal;
            out vec3 vNormal;
            void main() {
                vNormal = mat3(uModelMatrix) * aNormal;
                gl_Position = uMvpMatrix * aPosition;
            }
        """.trimIndent()
        val fragmentSrc = """
            #version 300 es
            precision mediump float;
            uniform vec3 uColor;
            uniform vec3 uAccentColor;
            uniform float uEmissive;
            in vec3 vNormal;
            out vec4 fragColor;
            void main() {
                vec3 n = normalize(vNormal);
                vec3 keyDir = normalize(vec3(0.45, 0.80, 0.65));
                vec3 rimDir = normalize(vec3(-0.65, 0.35, -0.60));
                float keyDiff = max(dot(n, keyDir), 0.0);
                float rim = pow(max(dot(n, rimDir), 0.0), 2.0) * 0.45;
                vec3 lit = uColor * (0.34 + 0.66 * keyDiff) + uAccentColor * rim + uColor * uEmissive;
                fragColor = vec4(clamp(lit, 0.0, 1.0), 1.0);
            }
        """.trimIndent()
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, vertexSrc)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fragmentSrc)
        return GLES30.glCreateProgram().also { prog ->
            GLES30.glAttachShader(prog, vs)
            GLES30.glAttachShader(prog, fs)
            GLES30.glLinkProgram(prog)
        }
    }

    private fun compileShader(type: Int, src: String): Int {
        return GLES30.glCreateShader(type).also { shader ->
            GLES30.glShaderSource(shader, src)
            GLES30.glCompileShader(shader)
        }
    }
}
