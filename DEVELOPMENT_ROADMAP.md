# DEVELOPMENT ROADMAP — OLIVER

## Phase 1: Foundation, Architecture, AI & Studio UI (Completed in AI Studio)
- Modular Kotlin + Jetpack Compose M3 codebase with `OliverTheme` and bundled Google Fonts (`Space Grotesk`, `Plus Jakarta Sans`, `JetBrains Mono`).
- Google Sign-In (`CredentialManager`) + Firebase App Check + Zero-Trust Firestore database & rules.
- Hybrid Room (`OliverDatabase`) + Firestore persistence via `ConversationRepository` (including `retrieveRecentContext` and `summarizeOlderInteractions`) and `MemoryRepository`.
- Firebase AI Logic (`Firebase.ai`) integration:
  - `gemini-4-hydrogen` (General), `gemini-3.1-flash-lite` (Low-latency & summarization), `gemini-4-neon` (Complex & multimodal image analysis), `gemini-4-carbon` (`ThinkingLevel.HIGH`, no `maxOutputTokens`), and `gemini-3.8-live` (Live bidirectional voice).
- Genuine OpenGL ES 3.0 3D stage (`OpenGlCharacterStageView`) with articulated full-body rig proxy + Android `GestureDetector` (`CharacterGestureController`) queuing `AnimationAssetRequest` items into `AnimationController`.
- CameraX + Photo Picker perception screen, Memory & Privacy manager, Settings & Diagnostics dashboard.

## Phase 2: Antigravity 3D Character & Rendering Engine (In Progress)
1. **DONE** Replace `Phase1CharacterAssetLoader` and `OpenGlCharacterStageView` with **Google Filament 1.56.0** + glTF.io rendering pipeline.
   - Added `FilamentCharacterAssetLoader : CharacterAssetLoader` and `FilamentCharacterStageView` Composable.
   - Gradle dependencies: `filament-android`, `gltfio-android`, `filament-utils-android`, `oboe`.
2. **DONE** Wire `AnimationController.runtimeState` viseme getters to Filament `Animator` + morph target blending.
   - `VisemeLipSyncDriver` with spectral analysis (ZCR + spectral tilt) for real-time phoneme extraction.
   - `AnimationController.setVisemeDriver()` + viseme getters for Filament renderer.
   - `VoiceEngine` TTS/Live API callbacks start/stop viseme analysis.
   - `FilamentCharacterStageView.updateBlendShapes()` maps viseme weights to ARKit/VRM morph target indices.
3. **DONE** Migrate `StudioHomeScreen` and `OliverAppRoot` to Filament renderer with `FilamentCharacterAssetLoader` injection.
4. **PENDING** Load actual `oliver_base.glb` (68 bones, 52 blendshapes, ≤45k tris LOD0) from Antigravity handoff.
   - Placeholder asset loading with graceful fallback implemented.
   - Outfit variant merge logic (`mergeOutfit()`) stubbed in `FilamentCharacterAssetLoader`.
5. **PENDING** Skeletal animation clip binding: `AnimationAssetRequest.assetKey` → Filament `Animator` clips.
6. **PENDING** Spring-bone physics for 6 hair chains + jacket/cloth simulation.
7. **PENDING** Full IBL/HDRI environment skyboxes (`.ktx`), planar floor reflections, soft PCF shadows.

## Phase 3: Advanced Voice, Lip-Sync & On-Device Intelligence
1. **PARTIAL** Viseme extraction implemented via `VisemeLipSyncDriver` (ZCR/spectral tilt approximation).
   - Needs production FFT (Oboe/JTransforms) and trained viseme classification model.
   - PCM frame capture from TTS (`TextToSpeech` playback) and Live API (`LiveSession` audio output) TODO.
2. Add optional local on-device LLM provider (e.g., MediaPipe LLM / Gemini Nano via AICore) implementing `AiModelProvider` for full offline conversational reasoning.
3. Expand `OliverStringCatalog` and Compose string resources for full Sinhala (`si`), Japanese (`ja`), and Spanish (`es`) runtime localization.

## Immediate Next Steps (Sprint 2)
1. Obtain/integrate Antigravity `oliver_base.glb` + outfit variant GLBs.
2. Bind `AnimationAssetRequest` asset keys to Filament `Animator` animation clips.
3. Implement production PCM frame capture for TTS (AudioTrack/OnPlaybackPositionUpdateListener) and Live API.
4. Upgrade `VisemeLipSyncDriver` to use Oboe FFT for accurate viseme classification.
5. Add Filament spring-bone physics for hair/cloth.
6. Load IBL `.ktx` environment maps for studio presets.
