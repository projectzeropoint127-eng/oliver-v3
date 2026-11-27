# INTEGRATION CONTRACT — OLIVER (AI Studio -> Google Antigravity)

## 1. Character Runtime Contract (`CharacterAssetLoader`)
- **Interface**: `com.example.oliver.character.runtime.CharacterAssetLoader`
- **Phase 1 Implementation**: `Phase1CharacterAssetLoader` (OpenGL ES 3.0 proxy rig)
- **Phase 2 Implementation**: `FilamentCharacterAssetLoader` (Google Filament 1.56.0 + glTF.io) — **IMPLEMENTED**
- **Handoff Rule**: Antigravity provides `oliver_base.glb` + outfit variant GLBs; `FilamentCharacterAssetLoader` loads them via `AssetLoader` and exposes `FilamentAsset` to renderer.
- **Composable**: `FilamentCharacterStageView` replaces `OpenGlCharacterStageView`, accepts same parameters plus `filamentAssetLoader: FilamentCharacterAssetLoader` and `animationController: AnimationController`.

## 2. Animation & Gesture Queue Contract (`AnimationController`)
- **Producer**: `CharacterGestureController` (via `GestureDetector`) and `OliverViewModel` (conversational states).
- **Queue Object**: `AnimationAssetRequest(requestId, assetKey, interactionState, targetState, targetEmotion, priority, blendInMs, durationMs, loop, queuedAtMs)`
- **Consumer**: Filament renderer observes `animationController.runtimeState` for state/emotion, and calls `animationController.getViseme*()` getters for phoneme-accurate morph targets.
- **Animation Clip Binding**: `AnimationAssetRequest.assetKey` (e.g., `anim_headpat_shy_01`) maps to Filament `Animator` clips — **PENDING** Antigravity animation clips in `.glb`.
- **BlendShapeWeights**: Extended with viseme getters (`getVisemeAA()`, `getVisemeEE()`, etc.) for Filament morph targets.

## 3. Lip-Sync Contract (`LipSyncDriver` → `VisemeLipSyncDriver`)
- **Interface**: `com.example.oliver.character.animation.LipSyncDriver`
- **Phase 2 Implementation**: `VisemeLipSyncDriver` — **IMPLEMENTED**
  - `onAudioAmplitude(normalizedAmplitude: Float)` — amplitude fallback
  - `onVisemeWeights(mouthOpen: Float, smile: Float)` — direct viseme injection
  - `startVisemeAnalysis(pcmProvider)` — real-time PCM spectral analysis (ZCR + spectral tilt)
  - `stopVisemeAnalysis()` — smooth return to neutral
  - Viseme getters: `getVisemeMouthOpen()`, `getVisemeAA()`, `getVisemeEE()`, `getVisemeIH()`, `getVisemeOH()`, `getVisemeOU()`, `getVisemeMBP()`, `getVisemeFV()`, `getVisemeJawOpen()`, `getVisemeSmile()`
- **VoiceEngine Integration**: TTS `onStart`/`onDone` and Live API `startLiveConversation`/`stopLiveConversation` call `VisemeLipSyncDriver` methods.
- **PCM Frame Providers**: `getTtsPcmFrame()` and `getLivePcmFrame()` stubbed — **NEEDS PRODUCTION IMPLEMENTATION** (Oboe/AudioTrack).

## 4. Hybrid AI Provider Contract (`AiModelProvider`)
- **Interface**: `com.example.oliver.ai.AiModelProvider`
- **Methods**: `streamConversation(prompt, tier, domain, contextWindow, memories, deviceContext, locale): Flow<AiStreamEvent>`
- **Implementations**: `GeminiOrchestrator` (Firebase AI Logic), `OfflineCompanionProvider` (local fallback).
- **Future**: Gemini Nano / AICore / MediaPipe LLM plug directly into `OliverViewModel`.

## 5. Conversation Memory Contract (`ConversationRepository`)
- `retrieveRecentContext(sessionId, maxRecentTurns)` -> returns `ConversationContextWindow(rollingSummary, recentMessages)`.
- `summarizeOlderInteractions(sessionId, keepRecentCount, syncToCloud, summarizer)` -> compresses older unsummarized Room turns into `ConversationSessionEntity.summary` and marks processed rows `summarized = true`.

## 6. Filament Renderer Contract (`FilamentCharacterStageView`)
- **Parameters**: Same as `OpenGlCharacterStageView` plus `filamentAssetLoader: FilamentCharacterAssetLoader`, `animationController: AnimationController`.
- **Responsibilities**:
  - Filament `Engine`, `Scene`, `View`, `Camera` lifecycle.
  - IBL skybox + indirect light per `EnvironmentPreset`.
  - `ModelViewer` for glTF asset rendering with `Animator` animation support.
  - Per-frame `updateBlendShapes()` reading viseme weights from `AnimationController`.
  - Camera orbit/zoom from `VirtualEnvironmentController`.
  - FPS reporting via `onFpsSample`.
- **Asset Loading**: `FilamentCharacterAssetLoader.loadCharacter(outfit)` loads `oliver_base.glb` + outfit variant, merges, returns `LoadedCharacterAsset`.
