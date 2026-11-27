# API AND DEPENDENCIES — PROJECT OLIVER (ANTIGRAVITY HANDOFF)

## 1. Zero-Key Security & Firebase Architecture
- **No Client Gemini API Keys:** `.env.example` intentionally contains **no** `GEMINI_API_KEY`. All Gemini inference routes through **Firebase AI Logic** (`com.google.firebase:firebase-ai`) protected by **Firebase App Check**.
- **App Check Wiring (`AppCheckInitializer.kt`):**
  - `configureAppCheck(context, launchIntent)` installs `RecaptchaAppCheckProviderFactory` (using `R.string.recaptcha_site_key`) in release builds and `DebugAppCheckProviderFactory` in debug builds, respecting `FIREBASE_APPCHECK_DEBUG_TOKEN` intent extra when provided.
  - Executed first in `MainActivity.onCreate()` before `enableEdgeToEdge()` and ViewModel initialization.
- **Authentication (`GoogleAuthHelper.kt`):**
  - Exclusively uses Jetpack **Credential Manager** (`GetSignInWithGoogleOption` for explicit button sign-in, `GetGoogleIdOption` for silent auto-sign-in) + `GoogleAuthProvider.getCredential(...)` into `Firebase.auth`.
  - Web Client ID is read cleanly from `R.string.default_web_client_id` (generated from `app/google-services.json`).
  - `signInAnonymously()` is never used.
- **Cloud Firestore (`OliverDatabase`, `MemoryRepository`, `ConversationRepository`, `UserProfileRepository`):**
  - **Custom Database ID:** Every Firestore instance is obtained via `Firebase.firestore(context.getString(R.string.firestore_database_id))` (`"ai-studio-android-oliver-8a10af67-bfd9-4bbe-a63d-bf9a9fb7bcf7"`).
  - **Zero-Trust Security Rules (`firestore.rules` + `firebase-blueprint.json`):**
    - `users/{userId}`: owner-only read/write, strict field validation.
    - `users/{userId}/memories/{memoryId}`: owner-only read/write, schema-checked (`category`, `title`, `content`, `importance`, `source`, `createdAt`, `updatedAt`).
    - `users/{userId}/conversations/{sessionId}` & `/messages/{messageId}`: owner-only read/write, strict size and field caps.
    - Verified with 4/4 passing tests in `firestore.test.js` against Firestore Emulator and deployed via `fax.DeployRules`.

## 2. Gemini Model Routing (`ModelRegistry.kt` & `GeminiOrchestrator.kt`)
All AI calls go through `Firebase.ai(backend = GenerativeBackend.googleAI())`:
- **`AiModelTier.GENERAL` -> `gemini-4-hydrogen`**: Conversational companionship with system instructions, character emotion/state tags, and streaming output (`generateContentStream`).
- **`AiModelTier.FAST` -> `gemini-3.1-flash-lite`**: Ultra-low-latency quick replies AND rolling conversation summarization in `ConversationRepository.summarizeOlderInteractions(...)`.
- **`AiModelTier.COMPLEX` -> `gemini-4-neon`**: Multimodal image understanding (`PerceptionScreen` CameraX + Photo Picker `Bitmap` input) and complex multi-step tasks.
- **`AiModelTier.THINKING` -> `gemini-4-carbon`**: Configured with `thinkingConfig { thinkingLevel = ThinkingLevel.HIGH; includeThoughts = true }` and explicitly **no** `maxOutputTokens` cap so reasoning finishes cleanly; surfaces optional thought trace alongside final response.
- **Real-Time Bidirectional Voice -> `gemini-3.8-live` (`VoiceEngine.kt`):** Uses `Firebase.ai(...).liveModel(modelName = "gemini-3.8-live", generationConfig = liveGenerationConfig { ... })`, connecting a `LiveSession` (`startAudioConversation` with barge-in interruptions and input/output transcription handlers). Fallback to Android `SpeechRecognizer` + `TextToSpeech` is provided when offline or preview live socket is unavailable.

## 3. Gradle & Android Library Stack (`gradle/libs.versions.toml` & `app/build.gradle.kts`)
- **UI & Navigation:** Jetpack Compose BOM, Material 3, `androidx.navigation:navigation-compose`, Material Icons Extended, bundled TTF fonts (`Space Grotesk`, `Plus Jakarta Sans`, `JetBrains Mono`).
- **Local Persistence:** Room (`2.7.0` with KSP annotation processing) + `androidx.datastore:datastore-preferences`.
- **Camera & Media:** CameraX (`camera-core`, `camera-camera2`, `camera-lifecycle`, `camera-view` `1.5.0`) + zero-permission Android Photo Picker (`PickVisualMedia`) + Coil Compose.
- **Firebase & Auth:** Firebase BOM (`35.1.0`: `firebase-ai`, `firebase-firestore`, `firebase-auth`, `firebase-appcheck-recaptcha`, `firebase-appcheck-debug`), `androidx.credentials` (`1.5.0`), `com.google.android.libraries.identity.googleid:googleid`.
- **Testing:** JUnit4, Robolectric (`@Config(sdk = [36])`), `androidx.compose.ui:ui-test-junit4`, `kotlinx-coroutines-test`, Room in-memory DB.

## 4. Recommended Phase 2 Dependencies for Antigravity
- **Google Filament (`com.google.android.filament:filament-android`, `gltfio-android`, `filament-utils-android`):** Drop behind existing `CharacterStageRenderer` / `CharacterAssetLoader` interfaces to swap the OpenGL ES 3.0 articulated proxy rig for the full `.glb` anime boy mesh, PBR/NPR shaders, and skeletal animation mixer.
- **Optional On-Device Speech/Wake-Word:** Porcupine / Sherpa-ONNX or Android `SpeechRecognizer` continuous mode for hands-free offline wake-word activation.
- **Optional Oboe / AudioTrack:** Low-latency PCM amplitude & viseme extraction for lip-sync blendshapes (`viseme_aa`..`viseme_ou`).
