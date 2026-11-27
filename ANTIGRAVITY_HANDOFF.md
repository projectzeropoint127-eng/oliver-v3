# ANTIGRAVITY HANDOFF GUIDE — PROJECT OLIVER (PHASE 1 -> PHASE 2)

## 1. Handoff Summary
Phase 1 establishes Oliver's complete Android-first Kotlin + Jetpack Compose application skeleton, live Firebase backend (Credential Manager Auth, App Check, zero-trust Firestore with custom DB ID, and Firebase AI Logic across Gemini 4 / 3.8 Live / 3.1 Flash Lite), Room sliding-window memory + summarization, CameraX + Photo Picker perception, OpenGL ES 3.0 3D interactive gesture stage, and decoupled character/animation contracts.

## 2. How to Open & Build Immediately
1. Export/download the full repository ZIP from Google AI Studio.
2. Open the root directory in Android Studio (AGP 8.x/9.x compatible; Gradle 9.3.1 wrapper properties included).
3. Ensure `app/google-services.json` and `app/src/main/res/values/firebase_applet_config.xml` remain intact (they are already provisioned for project `gen-lang-client-0198069968`).
4. Do **not** add a `GEMINI_API_KEY` to `.env` or `local.properties` — Gemini calls authenticate automatically via Firebase App Check + `google-services.json`.
5. Run local verification:
   - `gradle :app:compileDebugKotlin`
   - `gradle :app:testDebugUnitTest`
   - To add a new debug SHA-1 on a developer workstation, register the workstation's debug keystore SHA-1 in Firebase Console for `com.aistudio.olivercompanion.k7m2xp` so Google Sign-In (`CredentialManager`) works on new physical devices/emulators.

## 3. Clean Extension Boundaries (Do Not Break)
- **`CharacterGestureController` + `AnimationController`:** Keep `GestureDetector` hit-zone mapping and `AnimationAssetRequest` queue emission decoupled from the graphics backend. Phase 2 Filament rendering simply consumes `AnimationController.activeClip` + `blendWeights` + `queueSnapshot`.
- **`ConversationRepository`:** Keep `retrieveRecentContext(sessionId, maxRecentTurns)` and `summarizeOlderInteractions(...)` as the single source of truth for context assembly before `GeminiOrchestrator` calls.
- **`ModelRegistry`:** Keep model IDs centralized (`gemini-4-hydrogen`, `gemini-3.1-flash-lite`, `gemini-4-neon`, `gemini-4-carbon`, `gemini-3.8-live`).

## 4. Prioritized Phase 2 Engineering Backlog for Antigravity
1. **P0 — Filament glTF 2.0 Renderer (`CharacterStageRenderer`):** Replace `OpenGlCharacterStageView` proxy geometry with Filament + `gltfio` loading `assets/character/oliver_base.glb`, outfit variants, IBL `.ktx` studio lighting, and `Animator` skeletal + morph-target blending.
2. **P0 — Real-Time Audio Lip-Sync & Viseme Driver:** Feed `LiveSession` / `VoiceEngine` PCM energy envelopes into `jawOpen` + `viseme_*` blendshapes at 60fps.
3. **P1 — Spring Hair & Cloth Physics:** Drive `hair_*` (6 chains) and jacket hem bones from head angular velocity + studio ambient wind.
4. **P1 — Background Wake-Word & Proactivity Policies:** Implement opt-in privacy-preserving foreground audio service (Play-compliant microphone foreground service type) and contextual device-battery/time greetings.
5. **P2 — On-Device Fallback LLM (Gemini Nano / AICore):** Wire local inference adapter behind `GeminiOrchestrator` when `ConnectivityMonitor` reports `OFFLINE`.
6. **P2 — Multilingual Localization (`OliverStringCatalog`):** Extract UI strings and character system prompts into localized `values-si`, `values-ja`, etc. resource bundles.

## 5. Known Phase 1 Boundaries (Honest Scope)
- **3D Character Visuals:** Phase 1 renders a genuine OpenGL ES 3.0 articulated humanoid 3D rig (not a 2D image), while the final stylized `.glb` anime boy mesh, hair physics, and 52 morph targets await Antigravity asset binding.
- **On-Device Offline AI:** Offline mode currently preserves full Room local chat history, deterministic offline summarization, and gesture/stage interactivity with honest fallback replies; local LLM weights are slated for Phase 2.
- **Emulator Execution:** Physical Android device / local Android Studio emulator testing is needed for live CameraX optical preview, `CredentialManager` Google Sign-In sheet, and real microphone `LiveSession` streaming.
