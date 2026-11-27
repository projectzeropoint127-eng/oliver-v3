package com.example.oliver.assets

data class AssetEntry(
    val id: String,
    val assetPath: String,
    val category: String
)

object AssetCatalog {
    val entries: List<AssetEntry> = listOf(
        AssetEntry("oliver_base_mesh", "character/oliver_base.glb", "mesh"),
        AssetEntry("outfit_studio_casual_v1", "character/outfits/studio_casual.glb", "outfit"),
        AssetEntry("outfit_cyber_jacket_v1", "character/outfits/cyber_jacket.glb", "outfit"),
        AssetEntry("outfit_academic_coat_v1", "character/outfits/academic_coat.glb", "outfit"),
        AssetEntry("outfit_lounge_knit_v1", "character/outfits/lounge_knit.glb", "outfit"),
        AssetEntry("adaptive_studio_ibl", "environments/adaptive_studio_ibl.ktx", "environment"),
        AssetEntry("sunlit_loft_ibl", "environments/sunlit_loft_ibl.ktx", "environment"),
        AssetEntry("midnight_observatory_ibl", "environments/midnight_observatory_ibl.ktx", "environment"),
        AssetEntry("zen_garden_ibl", "environments/zen_courtyard_ibl.ktx", "environment")
    )
}
