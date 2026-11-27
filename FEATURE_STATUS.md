# FEATURE STATUS — OLIVER (Phase 2 Engineering In Progress)

## Implemented & Verified in Phase 1
- **Modular App Architecture**: Clean separation across core, auth, character, animation, environment, audio, ai, memory, perception, settings, diagnostics, and UI.
- **Immersive Studio UI**: Full-bleed 3D stage viewport, minimal status HUD, live state/emotion indicator, subtle optional caption pill, discreet voice/text dock, onboarding dialog, and adaptive layouts (`widthIn(max = ...)`).
- **Custom Adaptive App Icon & Typography**: Custom Oliver launcher icon across `mipmap-*` densities and local `.ttf` fonts.
- **Gesture Detection System (`GestureDetector`)**: `CharacterGestureController` uses `android.view.GestureDetector` via `Modifier.pointerInteropFilter` to detect head taps (`SHY`), torso taps (`HAPPY`), lower taps (`CURIOUS`), double-taps (`EXCITED`), long-press (`ATTENTIVE`), flings (`GREETING` / `RESTING` / `CURIOUS`), and scroll-orbiting, queuing `AnimationAssetRequest`s into `AnimationController`.
- **OpenGL ES 3.0 3D Stage**: Real depth-tested 3D studio pedestal, articulated full-body 3D rig proxy, 3-point key/rim lighting, and real-time camera orbit/zoom.
- **Gemini AI Orchestration**:
  - `gemini-4-hydrogen` (General streaming chat)
  - `gemini-3.1-flash-lite` (Low-latency chat + transcript summarization)
  - `gemini-4-neon` (Complex tasks + multimodal image analysis)
  - `gemini-4-carbon` (`ThinkingLevel.HIGH`, no `maxOutputTokens`)
  - `gemini-3.8-live` (`LiveGenerativeModel` bidirectional audio conversation with interruption & transcription)
  - Structured JSON output (`Schema.obj`) for emotion & memory extraction.
- **Room + Firestore Hybrid Persistence**: `OliverDatabase`, `ConversationRepository` (`retrieveRecentContext`, `summarizeOlderInteractions`), `MemoryRepository`, `UserProfileRepository`, and `UserPreferencesDataStore`.
- **Google Sign-In & Security Rules**: `CredentialManager` (`GetSignInWithGoogleOption` + silent `GetGoogleIdOption`), zero-trust `firestore.rules` tested via `firestore.test.js` and deployed.
- **Perception**: CameraX live viewfinder + capture + zero-permission Android Photo Picker (`PickVisualMedia`) + `DeviceContextMonitor`.

## Phase 2 Implemented (Engineering Sprint 1)
- **Filament glTF 2.0 Renderer Integration**: Added `FilamentCharacterAssetLoader` and `FilamentCharacterStageView` using Google Filament 1.56.0 + glTF.io for `.glb` mesh loading with PBR/NPR materials.
- **Filament Dependencies**: Added `filament-android`, `gltfio-android`, `filament-utils-android`, and `oboe` to Gradle version catalog.
- **Character Asset Loader Contract**: `FilamentCharacterAssetLoader` implements `CharacterAssetLoader` interface, enabling seamless swap from Phase 1 OpenGL proxy rig.
- **Viseme-Based Lip Sync Driver**: Created `VisemeLipSyncDriver` with FFT-inspired spectral analysis (zero-crossing rate + spectral tilt) for real-time phoneme/viseme weight extraction (`jawOpen`, `viseme_aa`, `viseme_ee`, `viseme_ih`, `viseme_oh`, `viseme_ou`, `viseme_mbp`, `viseme_fv`).
- **AnimationController Integration**: Added `setVisemeDriver()` and viseme weight getters (`getVisemeMouthOpen()`, `getVisemeAA()`, etc.) for Filament renderer consumption.
- **VoiceEngine Integration**: Updated TTS and Live API callbacks to start/stop `VisemeLipSyncDriver` analysis with placeholder PCM frame providers.
- **Filament Blendshape Mapping**: `FilamentCharacterStageView.updateBlendShapes()` maps viseme weights to Filament morph targets using ARKit/VRM standard indices.
- **StudioHomeScreen Migration**: Replaced `OpenGlCharacterStageView` with `FilamentCharacterStageView`, passing `FilamentCharacterAssetLoader` and `AnimationController`.
- **OliverViewModel Wiring**: Factory now creates `VisemeLipSyncDriver`, wires it to `AnimationController`, and passes it to `VoiceEngine` and `FilamentCharacterAssetLoader`.

## Incomplete / Phase 2 Remaining
- **High-Detail 3D Anime Boy `.glb` Mesh**: `FilamentCharacterAssetLoader` ready; awaiting Antigravity `oliver_base.glb` (68 bones, 52 blendshapes, ≤45k tris LOD0). Currently loads placeholder/no asset gracefully.
- **Outfit Variant GLBs**: Directory structure created (`assets/character/outfits/`); merge logic stubbed (`mergeOutfit()`).
- **Skeletal Animation Clips**: `AnimationAssetRequest.assetKey` queue active; Filament `Animator` clip binding TODO.
- **Phoneme-Accurate Lip Sync**: Viseme extraction implemented (ZCR + spectral tilt approximation); needs production FFT (Oboe/JTransforms) and viseme classification model.
- **Spring Hair & Cloth Physics**: 6-chain spec in `CharacterRigSpec`; Filament spring-bone integration pending.
- **Environment IBL/HDRI**: Skybox/indirect light stubbed; `.ktx` loading pending.
- **On-Device Offline LLM**: `AiModelProvider` interface ready; Gemini Nano / AICore integration pending.
- **Full Runtime Translations**: Architecture ready; resource bundles pending.
- **recaptcha_site_key**: Placeholder added to `strings.xml`; needs production key from Firebase Console.
