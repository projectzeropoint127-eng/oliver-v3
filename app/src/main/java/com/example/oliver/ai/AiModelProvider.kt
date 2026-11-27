package com.example.oliver.ai

import android.graphics.Bitmap
import com.example.oliver.character.runtime.EmotionCategory
import com.example.oliver.core.android.DeviceContextSnapshot
import com.example.oliver.core.foundation.OliverLocale
import com.example.oliver.memory.ConversationContextWindow
import com.example.oliver.memory.local.LocalMemoryEntity
import kotlinx.coroutines.flow.Flow

sealed interface AiStreamEvent {
    data class ThinkingTrace(val text: String) : AiStreamEvent
    data class TokenChunk(val text: String) : AiStreamEvent
    data class Completed(
        val fullText: String,
        val emotion: EmotionCategory,
        val modelId: String,
        val extractedMemoryTitle: String? = null,
        val extractedMemoryContent: String? = null,
        val extractedMemoryCategory: String? = null
    ) : AiStreamEvent
    data class Error(val message: String) : AiStreamEvent
}

interface AiModelProvider {
    fun streamConversation(
        prompt: String,
        tier: AiModelTier,
        contextWindow: ConversationContextWindow,
        memories: List<LocalMemoryEntity>,
        deviceContext: DeviceContextSnapshot,
        locale: OliverLocale,
        imageBitmap: Bitmap? = null
    ): Flow<AiStreamEvent>
}
