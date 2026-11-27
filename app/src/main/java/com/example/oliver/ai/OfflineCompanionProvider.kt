package com.example.oliver.ai

import android.graphics.Bitmap
import com.example.oliver.character.runtime.EmotionCategory
import com.example.oliver.core.android.DeviceContextSnapshot
import com.example.oliver.core.foundation.OliverLocale
import com.example.oliver.memory.ConversationContextWindow
import com.example.oliver.memory.local.LocalMemoryEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class OfflineCompanionProvider : AiModelProvider {
    override fun streamConversation(
        prompt: String,
        tier: AiModelTier,
        contextWindow: ConversationContextWindow,
        memories: List<LocalMemoryEntity>,
        deviceContext: DeviceContextSnapshot,
        locale: OliverLocale,
        imageBitmap: Bitmap?
    ): Flow<AiStreamEvent> = flow {
        val memorySnippet = if (memories.isNotEmpty()) {
            " I still remember ${memories.first().title.lowercase()} (${memories.first().content})."
        } else {
            ""
        }
        val reply = buildString {
            append("[Offline Mode] Network connectivity is currently unavailable, so cloud Gemini reasoning is paused.")
            append(" Your battery is at ${deviceContext.batteryPercent}% (${deviceContext.timeOfDayLabel}).")
            append(memorySnippet)
            append(" Your message has been saved locally in Room and will stay available in this session.")
        }
        emit(AiStreamEvent.TokenChunk(reply))
        emit(
            AiStreamEvent.Completed(
                fullText = reply,
                emotion = EmotionCategory.EMPATHETIC,
                modelId = "offline-local-fallback"
            )
        )
    }
}
