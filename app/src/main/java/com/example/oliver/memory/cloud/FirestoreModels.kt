package com.example.oliver.memory.cloud

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Friend",
    val preferredLanguage: String = "en",
    val aiModelTier: String = "GENERAL",
    val characterOutfit: String = "STUDIO_CASUAL",
    val environmentPreset: String = "ADAPTIVE_STUDIO",
    val performanceQuality: String = "BALANCED",
    val voiceEnabled: Boolean = true,
    val voicePitch: Double = 1.0,
    val voiceSpeed: Double = 1.0,
    val memoryPersistenceEnabled: Boolean = true,
    val cameraPerceptionEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "displayName" to displayName.trim().ifBlank { "Friend" }.take(80),
        "preferredLanguage" to preferredLanguage.ifBlank { "en" }.take(16),
        "aiModelTier" to aiModelTier,
        "characterOutfit" to characterOutfit,
        "environmentPreset" to environmentPreset,
        "performanceQuality" to performanceQuality,
        "voiceEnabled" to voiceEnabled,
        "voicePitch" to voicePitch.coerceIn(0.5, 2.0),
        "voiceSpeed" to voiceSpeed.coerceIn(0.5, 2.0),
        "memoryPersistenceEnabled" to memoryPersistenceEnabled,
        "cameraPerceptionEnabled" to cameraPerceptionEnabled,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class MemoryItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "FACT",
    val title: String = "",
    val content: String = "",
    val importance: Int = 3,
    val source: String = "USER_ADDED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ConversationSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "Studio Session",
    val summary: String = "",
    val lastEmotion: String = "NEUTRAL",
    val messageCount: Int = 0,
    val modelUsed: String = "gemini-4-hydrogen",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ConversationMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "USER",
    val text: String = "",
    val modelId: String = "gemini-4-hydrogen",
    val emotion: String = "NEUTRAL",
    val hasAttachment: Boolean = false,
    val summarized: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)
