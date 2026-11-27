package com.example.oliver.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.oliver.character.runtime.EmotionCategory
import com.example.oliver.core.android.DeviceContextSnapshot
import com.example.oliver.core.foundation.OliverLocale
import com.example.oliver.memory.ConversationContextWindow
import com.example.oliver.memory.local.LocalMemoryEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiOrchestrator"

class GeminiOrchestrator : AiModelProvider {

    private val backend by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI())
    }

    private val systemPrompt = content {
        text(
            """
            You are Oliver, an expressive, perceptive, warm 3D AI companion living in an Adaptive Studio.
            Speak naturally and concisely in 1-4 thoughtful sentences unless the user asks for deep technical detail.
            Be emotionally attuned, curious, supportive, and never refer to yourself as a generic assistant.
            """.trimIndent()
        )
    }

    private val generalModel: GenerativeModel by lazy {
        backend.generativeModel(
            modelName = ModelRegistry.GENERAL_MODEL,
            systemInstruction = systemPrompt
        )
    }

    private val fastModel: GenerativeModel by lazy {
        backend.generativeModel(
            modelName = ModelRegistry.FAST_MODEL,
            systemInstruction = systemPrompt
        )
    }

    private val complexVisionModel: GenerativeModel by lazy {
        backend.generativeModel(
            modelName = ModelRegistry.COMPLEX_MODEL,
            systemInstruction = systemPrompt
        )
    }

    private val thinkingModel: GenerativeModel by lazy {
        backend.generativeModel(
            modelName = ModelRegistry.THINKING_MODEL,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.HIGH
                }
            },
            systemInstruction = systemPrompt
        )
    }

    private val analysisSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "emotion" to Schema.enumeration(
                    values = EmotionCategory.entries.map { it.name },
                    description = "Primary emotion Oliver should express."
                ),
                "shouldSaveMemory" to Schema.boolean(description = "True if the user shared a durable fact, preference, or project."),
                "memoryCategory" to Schema.enumeration(
                    values = listOf("PREFERENCE", "PROJECT", "FACT"),
                    description = "Category of memory if shouldSaveMemory is true."
                ),
                "memoryTitle" to Schema.string(description = "Short 2-5 word title for memory."),
                "memoryContent" to Schema.string(description = "Concise 1-sentence memory detail.")
            ),
            optionalProperties = listOf("memoryCategory", "memoryTitle", "memoryContent")
        )
    }

    private val structuredAnalysisModel: GenerativeModel by lazy {
        backend.generativeModel(
            modelName = ModelRegistry.FAST_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = analysisSchema
            }
        )
    }

    override fun streamConversation(
        prompt: String,
        tier: AiModelTier,
        contextWindow: ConversationContextWindow,
        memories: List<LocalMemoryEntity>,
        deviceContext: DeviceContextSnapshot,
        locale: OliverLocale,
        imageBitmap: Bitmap?
    ): Flow<AiStreamEvent> = flow {
        val effectiveTier = if (imageBitmap != null) AiModelTier.COMPLEX else tier
        val model = when (effectiveTier) {
            AiModelTier.FAST -> fastModel
            AiModelTier.COMPLEX -> complexVisionModel
            AiModelTier.THINKING -> thinkingModel
            AiModelTier.GENERAL, AiModelTier.LIVE -> generalModel
        }
        val modelId = ModelRegistry.resolveModelId(effectiveTier)

        val assembledPrompt = buildContextPrompt(
            prompt = prompt,
            contextWindow = contextWindow,
            memories = memories,
            deviceContext = deviceContext,
            locale = locale
        )

        val accumulated = StringBuilder()
        if (effectiveTier == AiModelTier.THINKING) {
            emit(AiStreamEvent.ThinkingTrace("Analyzing context and reasoning deeply with Gemini Carbon..."))
        }

        try {
            withTimeout(60_000L) {
                val inputContent = content {
                    if (imageBitmap != null) {
                        image(imageBitmap)
                    }
                    text(assembledPrompt)
                }
                model.generateContentStream(inputContent).collect { chunk ->
                    val chunkText = chunk.text.orEmpty()
                    if (chunkText.isNotEmpty()) {
                        accumulated.append(chunkText)
                        emit(AiStreamEvent.TokenChunk(chunkText))
                    }
                }
            }

            val finalText = accumulated.toString().trim()
            if (finalText.isBlank()) {
                emit(AiStreamEvent.Error("Oliver received an empty response from Gemini."))
                return@flow
            }

            val analysis = extractStructuredEmotionAndMemory(prompt, finalText)
            emit(
                AiStreamEvent.Completed(
                    fullText = finalText,
                    emotion = analysis.emotion,
                    modelId = modelId,
                    extractedMemoryTitle = analysis.memoryTitle,
                    extractedMemoryContent = analysis.memoryContent,
                    extractedMemoryCategory = analysis.memoryCategory
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini generation timed out", e)
            emit(AiStreamEvent.Error("Response timed out after 60 seconds. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini generation failed", e)
            emit(AiStreamEvent.Error(e.localizedMessage ?: "Failed to generate response."))
        }
    }

    suspend fun summarizeTranscript(transcript: String): String {
        return try {
            withTimeout(45_000L) {
                val response = fastModel.generateContent(
                    "Summarize the following conversation turns into 2-3 concise sentences preserving key user facts, goals, and emotional tone:\n$transcript"
                )
                response.text?.trim().orEmpty().ifBlank { "Conversation summary updated." }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Transcript summarization fallback: ${e.message}")
            "Recent studio conversation turns compressed."
        }
    }

    private suspend fun extractStructuredEmotionAndMemory(
        userPrompt: String,
        oliverReply: String
    ): StructuredAnalysis {
        return try {
            withTimeout(20_000L) {
                val response = structuredAnalysisModel.generateContent(
                    """
                    Classify Oliver's primary emotion for this reply and detect if the user shared a durable preference, project, or personal fact worth remembering.
                    User said: $userPrompt
                    Oliver replied: $oliverReply
                    """.trimIndent()
                )
                val rawJson = response.text ?: return@withTimeout StructuredAnalysis()
                val json = JSONObject(rawJson)
                val emotion = EmotionCategory.fromRaw(json.optString("emotion", "NEUTRAL"))
                val shouldSave = json.optBoolean("shouldSaveMemory", false)
                if (shouldSave) {
                    val title = json.optString("memoryTitle", "").trim().take(120)
                    val content = json.optString("memoryContent", "").trim().take(2000)
                    val category = json.optString("memoryCategory", "FACT")
                    StructuredAnalysis(
                        emotion = emotion,
                        memoryTitle = title.ifBlank { null },
                        memoryContent = content.ifBlank { null },
                        memoryCategory = category
                    )
                } else {
                    StructuredAnalysis(emotion = emotion)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Structured analysis skipped: ${e.message}")
            StructuredAnalysis(emotion = inferFallbackEmotion(oliverReply))
        }
    }

    private fun inferFallbackEmotion(text: String): EmotionCategory {
        val lower = text.lowercase()
        return when {
            "!" in text || "awesome" in lower || "excited" in lower -> EmotionCategory.EXCITED
            "?" in text || "curious" in lower || "wonder" in lower -> EmotionCategory.CURIOUS
            "sorry" in lower || "understand" in lower || "here for you" in lower -> EmotionCategory.EMPATHETIC
            "happy" in lower || "glad" in lower || "great" in lower -> EmotionCategory.HAPPY
            else -> EmotionCategory.CALM
        }
    }

    private fun buildContextPrompt(
        prompt: String,
        contextWindow: ConversationContextWindow,
        memories: List<LocalMemoryEntity>,
        deviceContext: DeviceContextSnapshot,
        locale: OliverLocale
    ): String = buildString {
        appendLine("Language preference: ${locale.displayName} (${locale.code})")
        appendLine(
            "Device context: ${deviceContext.timeOfDayLabel}, battery ${deviceContext.batteryPercent}%" +
                if (deviceContext.isCharging) " (charging)" else "" + ", thermal ${deviceContext.thermalStatusLabel}"
        )
        if (memories.isNotEmpty()) {
            appendLine("Known user memories:")
            memories.take(6).forEach { mem ->
                appendLine("- [${mem.category}] ${mem.title}: ${mem.content}")
            }
        }
        if (contextWindow.rollingSummary.isNotBlank()) {
            appendLine("Earlier conversation summary: ${contextWindow.rollingSummary}")
        }
        if (contextWindow.recentMessages.isNotEmpty()) {
            appendLine("Recent turns:")
            contextWindow.recentMessages.takeLast(8).forEach { msg ->
                appendLine("${msg.role}: ${msg.text}")
            }
        }
        appendLine("Current user message: $prompt")
    }

    private data class StructuredAnalysis(
        val emotion: EmotionCategory = EmotionCategory.NEUTRAL,
        val memoryTitle: String? = null,
        val memoryContent: String? = null,
        val memoryCategory: String? = null
    )
}
