# ASSET REQUIREMENTS — PROJECT OLIVER (ANTIGRAVITY HANDOFF)

## 1. Phase 1 Bundled Assets (Already in Repo)
- `app/src/main/res/drawable/img_studio_backdrop.jpg`: Adaptive Studio architectural backdrop (`2:3` cinematic dark obsidian & cyan glass loft).
- `app/src/main/res/drawable/img_oliver_icon_fg.png` + `mipmap-*/ic_launcher*.png`: Custom adaptive launcher icon.
- `app/src/main/res/font/`: Bundled `space_grotesk_*.ttf`, `plus_jakarta_sans_*.ttf`, `jetbrains_mono_*.ttf`.
- Procedural Phase 1 3D Geometry: `OpenGlCharacterStageView.kt` renders a real-time OpenGL ES 3.0 articulated full-body proxy rig (12 articulated segments + studio grid + rim/key lighting) so zero 2D character substitutes exist.

## 2. Phase 2 3D Model & Rig Deliverables (`app/src/main/assets/character/`)
Registry entries are pre-declared in `AssetCatalog.kt` (`AssetEntry.id` -> `assetPath`):
- `oliver_base_mesh`: `character/oliver_base.glb` — Base humanoid mesh + 68-bone rig + 52 blendshapes (glTF 2.0 binary, Draco/meshopt compressed, <= 45,000 triangles mobile LOD0, <= 22,000 LOD1).
- Modular Outfit Meshes (or glTF `KHR_materials_variants` / node toggles):
  - `outfit_studio_casual_v1` -> `character/outfits/studio_casual.glb`
  - `outfit_cyber_jacket_v1` -> `character/outfits/cyber_jacket.glb`
  - `outfit_academic_coat_v1` -> `character/outfits/academic_coat.glb`
  - `outfit_lounge_knit_v1` -> `character/outfits/lounge_knit.glb`
- PBR/NPR Texture Maps (KTX2/Basis Universal 1024x1024–2048x2048):
  - `albedo`, `normal`, `roughnessMetallic`, `ao`, `toonRampLUT`, `subsurfaceMask`, `irisDepthMap`.

## 3. Required Animation Clip Assets (`app/src/main/assets/animations/`)
Every clip ID below is already queued by `AnimationController` and `CharacterGestureController` via `AnimationAssetRequest(requestId, assetKey, interactionState, targetState, targetEmotion, priority, blendInMs, durationMs, loop)`:

| Asset Key | Loop | Blend In (ms) | Priority | Trigger Context |
|---|---|---|---|---|
| `anim_idle_breath_loop` | Yes | 200 | `CONVERSATIONAL` | Default studio idle breathing & micro-shift |
| `anim_headpat_shy_01` | No | 180 | `GESTURE_INTERACTION` | Tap `HEAD` zone -> `SHY` reaction |
| `anim_warm_happy_01` | No | 180 | `GESTURE_INTERACTION` | Tap `TORSO` zone -> `HAPPY` reaction |
| `anim_curious_glance_01` | No | 180 | `GESTURE_INTERACTION` | Tap `LOWER_BODY` / horizontal fling -> `CURIOUS` |
| `anim_excited_wave_01` | No | 180 | `GESTURE_INTERACTION` | Double-tap -> `EXCITED` reaction |
| `anim_energetic_greet_01` | No | 180 | `GESTURE_INTERACTION` | Swipe up / `CharacterState.GREETING` -> `GREETING` |
| `anim_calm_rest_01` | No/Yes | 180 | `GESTURE_INTERACTION` | Swipe down / `CharacterState.SLEEPING` -> `RESTING` |
| `anim_attentive_tilt_01` | No | 180 | `GESTURE_INTERACTION` | Long press -> `ATTENTIVE` |
| `anim_listen_attentive_loop` | Yes | 200 | `CONVERSATIONAL` | `CharacterState.LISTENING` / live mic active |
| `anim_think_ponder_loop` | Yes | 200 | `CONVERSATIONAL` | `CharacterState.THINKING` (Gemini streaming / Carbon thinking) |
| `anim_speak_expressive_loop` | No | 200 | `CONVERSATIONAL` | `CharacterState.SPEAKING` (synced with TTS/Live amplitude) |

## 4. Environment & Lighting Assets (`app/src/main/assets/environments/`)
Mapped to `EnvironmentPreset` in `VirtualEnvironmentController.kt`:
- `ADAPTIVE_STUDIO`: `environments/adaptive_studio_ibl.ktx` + reflective studio floor mesh (`studio_floor.glb`)
- `SUNLIT_LOFT`: `environments/sunlit_loft_ibl.ktx` (warm architectural afternoon key + golden rim)
- `MIDNIGHT_OBSERVATORY`: `environments/midnight_observatory_ibl.ktx` (deep indigo starlit dome)
- `ZEN_GARDEN`: `environments/zen_courtyard_ibl.ktx` (tranquil twilight mist + emerald bounce)

## 5. Audio & Voice Assets
- Phase 2 target: Optional `oliver_voice_profile.json` + subtle spatial studio SFX (`sfx_gesture_chime.ogg`, `sfx_listen_start.ogg`, `sfx_listen_end.ogg`) normalized to `-18 LUFS`.
