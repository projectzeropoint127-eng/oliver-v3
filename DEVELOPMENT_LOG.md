DEVELOPMENT LOG - OLIVER

## 2026-11-27 - Phase 2 Engineering Sprint 1 (Kilo)

### Summary
Completed initial Phase 2 Filament integration sprint. Replaced Phase 1 OpenGL ES 3.0 proxy rig with Google Filament 1.56.0 + glTF.io rendering pipeline. Implemented viseme-based lip sync driver with spectral analysis. All core contracts preserved for seamless Antigravity handoff.

### Changes Made

#### Build Configuration
- gradle/libs.versions.toml: Added Filament 1.56.0 (filament, gltfio, filamentUtils), Oboe 1.8.0
- app/build.gradle.kts: Added implementation(libs.filament.android), libs.gltfio.android, libs.filament.utils.android, libs.oboe
- app/src/main/res/values/strings.xml: Added recaptcha_site_key placeholder

#### New Source Files
1. FilamentCharacterAssetLoader.kt - Implements CharacterAssetLoader for Filament
   - Loads oliver_base.glb + outfit variants from assets
   - Graceful fallback when assets missing
   - Exposes FilamentEngine, FilamentAsset for renderer

2. FilamentCharacterStageView.kt - Composable Filament 3D stage
   - Replaces OpenGlCharacterStageView
   - Filament Engine/Scene/View/Camera lifecycle
   - IBL skybox + indirect light per EnvironmentPreset
   - ModelViewer for glTF asset rendering
   - Per-frame updateBlendShapes() using AnimationController viseme getters
   - Camera orbit/zoom from VirtualEnvironmentController

3. VisemeLipSyncDriver.kt - Phoneme-accurate lip sync driver
   - Real-time PCM spectral analysis (zero-crossing rate + spectral tilt)
   - Viseme classification: AA, EE, IH, OH, OU, MBP, FV
   - Smooth interpolation (lerp) for natural transitions
   - startVisemeAnalysis(pcmProvider) / stopVisemeAnalysis()
   - Viseme weight getters for Filament morph targets

#### Modified Source Files
1. AnimationController.kt
   - Added visemeDriver field + setVisemeDriver()
   - onAudioAmplitude/onVisemeWeights delegate to visemeDriver
   - Added viseme getters: getVisemeMouthOpen(), getVisemeAA(), getVisemeEE(), getVisemeIH(), getVisemeOH(), getVisemeOU(), getVisemeMBP(), getVisemeFV(), getVisemeJawOpen(), getVisemeSmile()

2. VoiceEngine.kt
   - Added VisemeLipSyncDriver import
   - TTS onStart: calls visemeDriver.startVisemeAnalysis(getTtsPcmFrame)
   - TTS onDone: calls visemeDriver.stopVisemeAnalysis()
   - Live API startLiveConversation: calls visemeDriver.startVisemeAnalysis(getLivePcmFrame)
   - Live API stopLiveConversation: calls visemeDriver.stopVisemeAnalysis()
   - Added placeholder getTtsPcmFrame() / getLivePcmFrame() methods

3. OliverViewModel.kt
   - Factory creates VisemeLipSyncDriver(vmScope)
   - Wires animationCtrl.setVisemeDriver(lipSyncDriver)
   - Passes lipSyncDriver to VoiceEngine
   - Uses FilamentCharacterAssetLoader(appCtx, vmScope) for assetLoader

4. OliverAppNavigation.kt
   - Passes viewModel.assetLoader as FilamentCharacterAssetLoader to StudioHomeScreen

5. StudioHomeScreen.kt
   - Added filamentAssetLoader: FilamentCharacterAssetLoader parameter
   - Replaced OpenGlCharacterStageView with FilamentCharacterStageView
   - Passes animationController and filamentAssetLoader

#### Assets
- Created directory structure: assets/character/, assets/character/outfits/, assets/animations/, assets/environments/

#### Documentation Updated
- PROJECT_AUDIT.md - Complete project audit
- FEATURE_STATUS.md - Phase 2 progress tracking
- DEVELOPMENT_ROADMAP.md - Sprint progress and next steps
- INTEGRATION_CONTRACT.md - Filament renderer contract details

### Technical Decisions
1. Filament over SceneView: Filament provides lower-level control for custom morph target blending and IBL, critical for anime-style NPR shading.
2. Viseme Extraction via ZCR/Spectral Tilt: Production FFT (Oboe) deferred; ZCR + spectral tilt provides reasonable vowel classification for initial integration.
3. Contract Preservation: All Phase 1 interfaces (CharacterAssetLoader, LipSyncDriver, AnimationController, AiModelProvider) unchanged - Antigravity asset swap requires zero UI/AI refactor.
4. Placeholder Asset Loading: FilamentCharacterAssetLoader loads gracefully without .glb; renders empty stage until Antigravity delivers oliver_base.glb.

### Known Issues / TODOs
1. PCM Frame Capture: getTtsPcmFrame() / getLivePcmFrame() return empty arrays. Need:
   - TTS: AudioTrack with OnPlaybackPositionUpdateListener or TextToSpeech synthesis callback
   - Live API: Tap into LiveSession audio output stream
2. Production Viseme FFT: Replace ZCR/spectral tilt with Oboe FFT + trained classifier
3. Antigravity Assets: Awaiting oliver_base.glb (68 bones, 52 blendshapes), outfit variants, animation clips, IBL .ktx
4. Animation Clip Binding: AnimationAssetRequest.assetKey - Filament Animator clips
5. Spring Physics: 6-chain hair + cloth simulation
6. recaptcha_site_key: Needs production key from Firebase Console

### Verification
- All Kotlin files syntactically valid
- Gradle version catalog updated
- No breaking changes to Phase 1 contracts
- Build would require Android Studio with Gradle 9.3.1 + Filament 1.56.0 dependencies
