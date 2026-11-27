package com.example.oliver.character.runtime

enum class CharacterState {
    IDLE,
    SLEEPING,
    LISTENING,
    THINKING,
    SPEAKING,
    GREETING,
    REACTING,
    INTERACTING,
    CONCENTRATING
}

enum class EmotionCategory {
    NEUTRAL,
    HAPPY,
    CURIOUS,
    CONFUSED,
    SURPRISED,
    EMPATHETIC,
    SAD,
    CALM,
    EXCITED,
    SHY;

    companion object {
        fun fromRaw(raw: String): EmotionCategory =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: NEUTRAL
    }
}

enum class CharacterInteractionState {
    NONE,
    SHY,
    HAPPY,
    CURIOUS,
    EXCITED,
    ATTENTIVE,
    GREETING,
    RESTING
}

enum class CharacterOutfitPreset(
    val displayName: String,
    val assetKey: String,
    val primaryColorRgb: Triple<Float, Float, Float>,
    val secondaryColorRgb: Triple<Float, Float, Float>,
    val trimColorRgb: Triple<Float, Float, Float>
) {
    STUDIO_CASUAL(
        displayName = "Studio Casual",
        assetKey = "outfit_studio_casual_v1",
        primaryColorRgb = Triple(0.18f, 0.24f, 0.34f),
        secondaryColorRgb = Triple(0.11f, 0.14f, 0.21f),
        trimColorRgb = Triple(0.22f, 0.74f, 0.97f)
    ),
    CYBER_JACKET(
        displayName = "Cyber Jacket",
        assetKey = "outfit_cyber_jacket_v1",
        primaryColorRgb = Triple(0.09f, 0.11f, 0.16f),
        secondaryColorRgb = Triple(0.16f, 0.19f, 0.26f),
        trimColorRgb = Triple(0.08f, 0.90f, 0.85f)
    ),
    ACADEMIC_COAT(
        displayName = "Academic Coat",
        assetKey = "outfit_academic_coat_v1",
        primaryColorRgb = Triple(0.13f, 0.18f, 0.30f),
        secondaryColorRgb = Triple(0.86f, 0.89f, 0.95f),
        trimColorRgb = Triple(0.95f, 0.76f, 0.38f)
    ),
    LOUNGE_KNIT(
        displayName = "Lounge Knit",
        assetKey = "outfit_lounge_knit_v1",
        primaryColorRgb = Triple(0.76f, 0.73f, 0.78f),
        secondaryColorRgb = Triple(0.22f, 0.23f, 0.30f),
        trimColorRgb = Triple(0.65f, 0.56f, 0.95f)
    );

    companion object {
        fun fromRaw(raw: String): CharacterOutfitPreset =
            entries.firstOrNull { it.name == raw } ?: STUDIO_CASUAL
    }
}

enum class CharacterHitZone {
    HEAD,
    TORSO,
    LOWER_BODY
}

enum class AnimationPriority(val level: Int) {
    IDLE(0),
    CONVERSATIONAL(1),
    GESTURE_INTERACTION(2)
}

data class AnimationAssetRequest(
    val requestId: String,
    val assetKey: String,
    val interactionState: CharacterInteractionState,
    val targetState: CharacterState,
    val targetEmotion: EmotionCategory,
    val priority: AnimationPriority,
    val blendInMs: Int = 180,
    val durationMs: Long = 1600L,
    val loop: Boolean = false,
    val queuedAtMs: Long = System.currentTimeMillis()
)

data class CharacterRuntimeState(
    val state: CharacterState = CharacterState.IDLE,
    val emotion: EmotionCategory = EmotionCategory.NEUTRAL,
    val interactionState: CharacterInteractionState = CharacterInteractionState.NONE,
    val outfit: CharacterOutfitPreset = CharacterOutfitPreset.STUDIO_CASUAL,
    val activeClipKey: String = "anim_idle_breath_loop",
    val mouthOpen: Float = 0f,
    val smile: Float = 0.22f,
    val cheekBlush: Float = 0f,
    val queueDepth: Int = 0
)

object CharacterRigSpec {
    const val NORMALIZED_HEIGHT_METERS = 1.70f
    const val BONE_COUNT = 68
    const val BLENDSHAPE_COUNT = 52
    val hairChains = listOf(
        "hair_front_L",
        "hair_front_R",
        "hair_ahoge",
        "hair_side_L",
        "hair_side_R",
        "hair_back"
    )
}
