# PROJECT ARCHITECTURE — OLIVER (Phase 1)

## 1. Architectural Philosophy
**OLIVER** is built as a modular, MVVM + Clean-Boundary Android application using **Kotlin**, **Jetpack Compose (Material 3)**, **Room**, **Firebase (Auth, Firestore, App Check, AI Logic)**, **CameraX**, and **OpenGL ES 3.0**.

The design strictly decouples:
- **UI Presentation (`ui.*`)** from
- **Character Runtime & Animation (`character.*`)** from
- **AI Intelligence & Hybrid Providers (`ai.*`)** from
- **Memory & Persistence (`memory.*`, `settings.*`)** from
- **Audio & Live Voice (`audio.*`)** and
- **Perception (`perception.*`)** and **Virtual Environment (`environment.*`)**.

## 2. Package & Module Layout (`app/src/main/java/com/example/`)

| Module Package | Responsibility | Key Classes |
| :--- | :--- | :--- |
| `com.example` | Entry activity & auth-gated root | `MainActivity` |
| `oliver.core.foundation` | App Check initialization, `UiState`, locale foundation | `AppCheckInitializer.kt`, `UiState.kt`, `OliverLocale` |
| `oliver.core.networking` | Real-time network capability monitoring | `ConnectivityMonitor`, `NetworkStatus` |
| `oliver.core.diagnostics` | Telemetry, FPS/thermal tracking, structured Firestore error logging | `DiagnosticsTracker`, `handleFirestoreError` |
| `oliver.core.android` | Battery, charging, thermal, time-of-day context | `DeviceContextMonitor` |
| `oliver.auth` | Jetpack Credential Manager Google Sign-In & `NonCancellable` sign-out | `GoogleAuthHelper.kt` |
| `oliver.character.runtime` | Character state machine, rig contract, OpenGL ES 3.0 3D stage | `CharacterModels.kt`, `CharacterAssetLoader`, `OpenGlCharacterStageView` |
| `oliver.character.animation` | Priority `AnimationAssetRequest` queue, blendshapes, `GestureDetector` bridge | `AnimationController`, `CharacterGestureController` |
| `oliver.environment` | Adaptive Studio presets, camera framing, orbit/zoom, interactive objects | `VirtualEnvironmentController` |
| `oliver.assets` | Phase 2 Antigravity asset manifest | `AssetCatalog` |
| `oliver.ai` | Gemini 4 / 3.8 / 3.1 orchestration, ThinkingLevel.HIGH, JSON schema, offline provider | `ModelRegistry`, `GeminiOrchestrator`, `OfflineCompanionProvider` |
| `oliver.audio` | Gemini 3.8 Live API audio, `SpeechRecognizer` STT, `TextToSpeech` + lip-sync | `VoiceEngine` |
| `oliver.memory.local` | Room SQLite database, DAOs, entities | `OliverDatabase`, `ConversationDao`, `MemoryDao` |
| `oliver.memory.cloud` | Firestore `@Keep` / `@DocumentId` models | `FirestoreModels.kt` |
| `oliver.memory` | Sliding-window context retrieval, interaction summarization, memory CRUD | `ConversationRepository`, `MemoryRepository` |
| `oliver.perception` | CameraX viewfinder, frame capture, Android Photo Picker bitmap scaling | `PerceptionEngine.kt` |
| `oliver.settings` | DataStore local prefs & Firestore user profile sync | `UserPreferencesDataStore`, `UserProfileRepository` |
| `oliver.ui` / `oliver.ui.screens` | Compose screens & ViewModel orchestration | `OliverViewModel`, `StudioHomeScreen`, `ConversationSheet`, `PerceptionScreen`, `MemoryPrivacyScreen`, `SettingsScreen`, `AuthScreen` |

## 3. Data & Persistence Architecture
1. **Room (`oliver_companion.db`)**: Stores `conversation_sessions`, `conversation_messages`, and `local_memory_notes` for instant offline access, sliding-window prompt assembly (`retrieveRecentContext`), and interaction compression (`summarizeOlderInteractions`).
2. **Firebase Firestore (`ai-studio-android-oliver-...`)**: Stores owner-isolated `/users/{userId}`, `/users/{userId}/memories/{memoryId}`, `/users/{userId}/conversations/{sessionId}`, and `/messages/{messageId}` protected by zero-trust `firestore.rules`.
3. **DataStore Preferences**: Stores local-only flags (`onboardingCompleted`, `showLiveTranscription`, `darkStudioTheme`, `lastSessionId`).

## 4. Security & Privacy Architecture
- **Authentication**: Google Sign-In exclusively via `CredentialManager` (`GetSignInWithGoogleOption` + silent `GetGoogleIdOption`). Feature UI and ViewModels are gated behind `auth.authStateFlow()` and keyed by `uid`.
- **App Check**: `configureAppCheck(this, intent)` runs synchronously in `MainActivity.onCreate()` before Compose or Firebase operations.
- **Zero-Trust Firestore Rules**: Verified locally against Firestore Emulator via `firestore.test.js` and deployed via `DeployRules`.
