package com.example.oliver.character.runtime

data class LoadedCharacterAsset(
    val assetId: String,
    val outfit: CharacterOutfitPreset,
    val isProxyRig: Boolean
)

interface CharacterAssetLoader {
    suspend fun loadCharacter(outfit: CharacterOutfitPreset): LoadedCharacterAsset
}

class Phase1CharacterAssetLoader : CharacterAssetLoader {
    override suspend fun loadCharacter(outfit: CharacterOutfitPreset): LoadedCharacterAsset {
        return LoadedCharacterAsset(
            assetId = "oliver_opengl_rig_v1",
            outfit = outfit,
            isProxyRig = true
        )
    }
}
