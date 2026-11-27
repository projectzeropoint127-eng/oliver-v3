package com.example.oliver.ai

enum class AiModelTier(val displayName: String, val modelId: String, val summary: String) {
    GENERAL("General (Gemini 4 Hydrogen)", "gemini-4-hydrogen", "Balanced conversational companionship & streaming"),
    FAST("Fast (Gemini 3.1 Flash-Lite)", "gemini-3.1-flash-lite", "Ultra-low latency replies & rolling summaries"),
    COMPLEX("Vision & Complex (Gemini 4 Neon)", "gemini-4-neon", "Multimodal camera/photo analysis & complex tasks"),
    THINKING("Deep Thinking (Gemini 4 Carbon)", "gemini-4-carbon", "High-depth reasoning without token caps"),
    LIVE("Live Voice (Gemini 3.8 Live)", "gemini-3.8-live", "Real-time bidirectional voice studio mode");

    companion object {
        fun fromRaw(raw: String): AiModelTier =
            entries.firstOrNull { it.name == raw } ?: GENERAL
    }
}

object ModelRegistry {
    const val GENERAL_MODEL = "gemini-4-hydrogen"
    const val FAST_MODEL = "gemini-3.1-flash-lite"
    const val COMPLEX_MODEL = "gemini-4-neon"
    const val THINKING_MODEL = "gemini-4-carbon"
    const val LIVE_MODEL = "gemini-3.8-live"

    fun resolveModelId(tier: AiModelTier): String = tier.modelId
}
