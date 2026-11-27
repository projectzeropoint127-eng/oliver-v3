package com.example.oliver.ui

import android.app.Application
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.oliver.ai.AiModelTier
import com.example.oliver.ai.AiStreamEvent
import com.example.oliver.ai.GeminiOrchestrator
import com.example.oliver.ai.OfflineCompanionProvider
import com.example.oliver.audio.VoiceEngine
import com.example.oliver.audio.VoiceSessionState
import com.example.oliver.character.animation.AnimationController
import com.example.oliver.character.animation.CharacterGestureController
import com.example.oliver.character.runtime.CharacterAssetLoader
import com.example.oliver.character.runtime.CharacterOutfitPreset
import com.example.oliver.character.runtime.CharacterRuntimeState
import com.example.oliver.character.runtime.CharacterState
import com.example.oliver.character.runtime.EmotionCategory
import com.example.oliver.character.runtime.Phase1CharacterAssetLoader
import com.example.oliver.core.android.DeviceContextMonitor
import com.example.oliver.core.android.DeviceContextSnapshot
import com.example.oliver.core.diagnostics.DiagnosticsSnapshot
import com.example.oliver.core.diagnostics.DiagnosticsTracker
import com.example.oliver.core.foundation.OliverLocale
import com.example.oliver.core.foundation.OliverStringCatalog
import com.example.oliver.core.foundation.UiState
import com.example.oliver.core.networking.ConnectivityMonitor
import com.example.oliver.core.networking.NetworkStatus
import com.example.oliver.environment.EnvironmentPreset
import com.example.oliver.environment.PerformanceQuality
import com.example.oliver.environment.VirtualEnvironmentController
import com.example.oliver.environment.VirtualEnvironmentState
import com.example.oliver.memory.ConversationRepository
import com.example.oliver.memory.MemoryRepository
import com.example.oliver.memory.cloud.MemoryItem
import com.example.oliver.memory.cloud.UserProfile
import com.example.oliver.memory.local.ConversationMessageEntity
import com.example.oliver.memory.local.OliverDatabase
import com.example.oliver.settings.LocalUserPreferences
import com.example.oliver.settings.UserPreferencesDataStore
import com.example.oliver.settings.UserProfileRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "OliverVM"

data class StudioUiSnapshot(
    val activeCaption: String = "",
    val thinkingTrace: String? = null,
    val isGenerating: Boolean = false,
    val selectedTier: AiModelTier = AiModelTier.GENERAL,
    val visionResponse: UiState<String> = UiState.Idle,
    val statusBanner: String? = null
)

class OliverViewModel(
    private val currentUserId: String,
    private val userDisplayName: String,
    private val conversationRepository: ConversationRepository,
    private val memoryRepository: MemoryRepository,
    private val userProfileRepository: UserProfileRepository,
    private val userPreferencesDataStore: UserPreferencesDataStore,
    private val geminiOrchestrator: GeminiOrchestrator,
    private val offlineProvider: OfflineCompanionProvider,
    val animationController: AnimationController,
    val environmentController: VirtualEnvironmentController,
    val assetLoader: CharacterAssetLoader,
    private val voiceEngine: VoiceEngine,
    private val connectivityMonitor: ConnectivityMonitor,
    private val deviceContextMonitor: DeviceContextMonitor,
    val diagnosticsTracker: DiagnosticsTracker
) : ViewModel() {

    private val sessionId = "sess_studio_main"

    val gestureController = CharacterGestureController(
        animationController = animationController,
        environmentController = environmentController,
        onInteractionFeedback = { feedback ->
            _studioState.update { it.copy(activeCaption = feedback) }
            scheduleGestureReturnToIdle()
        }
    )

    val characterRuntimeState: StateFlow<CharacterRuntimeState> = animationController.runtimeState
    val environmentState: StateFlow<VirtualEnvironmentState> = environmentController.state
    val voiceState: StateFlow<VoiceSessionState> = voiceEngine.voiceState
    val partialVoiceTranscript: StateFlow<String> = voiceEngine.partialTranscript
    val networkStatus: StateFlow<NetworkStatus> = connectivityMonitor.status
    val diagnostics: StateFlow<DiagnosticsSnapshot> = diagnosticsTracker.snapshot

    val localPrefs: StateFlow<LocalUserPreferences> = userPreferencesDataStore.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), LocalUserPreferences())

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        userProfileRepository.observeProfile(currentUserId)
            .map<UserProfile?, UiState<UserProfile?>> { profile ->
                if (profile != null) {
                    applyProfileSettings(profile)
                }
                UiState.Success(profile)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing profile", rootError)
                diagnosticsTracker.recordFirestoreError()
                emit(UiState.Error(rootError.message ?: "Failed to load profile"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val memoriesState: StateFlow<UiState<List<MemoryItem>>> =
        memoryRepository.observeMemories(currentUserId)
            .map<List<MemoryItem>, UiState<List<MemoryItem>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing memories", rootError)
                diagnosticsTracker.recordFirestoreError()
                emit(UiState.Error(rootError.message ?: "Failed to load memories"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val messages: StateFlow<List<ConversationMessageEntity>> =
        conversationRepository.observeLocalMessages(sessionId, currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _deviceContext = MutableStateFlow(deviceContextMonitor.captureSnapshot())
    val deviceContext: StateFlow<DeviceContextSnapshot> = _deviceContext.asStateFlow()

    private val _studioState = MutableStateFlow(
        StudioUiSnapshot(
            activeCaption = OliverStringCatalog.greetingForLocale(OliverLocale.EN, userDisplayName)
        )
    )
    val studioState: StateFlow<StudioUiSnapshot> = _studioState.asStateFlow()

    private var gestureResetJob: Job? = null
    private var activeGenerationJob: Job? = null

    init {
        viewModelScope.launch {
            userProfileRepository.ensureDefaultProfile(currentUserId, userDisplayName)
            conversationRepository.ensureSession(sessionId, currentUserId, "Studio Session", syncToCloud = true)
            conversationRepository.syncRecentFromCloud(sessionId, currentUserId)
            animationController.setConversationalState(CharacterState.GREETING, EmotionCategory.HAPPY)
            delay(1600L)
            animationController.advanceQueue()
        }
    }

    private fun applyProfileSettings(profile: UserProfile) {
        val outfit = CharacterOutfitPreset.fromRaw(profile.characterOutfit)
        val env = EnvironmentPreset.fromRaw(profile.environmentPreset)
        val quality = PerformanceQuality.fromRaw(profile.performanceQuality)
        val tier = AiModelTier.fromRaw(profile.aiModelTier)

        animationController.setOutfit(outfit)
        environmentController.setEnvironmentPreset(env)
        environmentController.setPerformanceQuality(quality)
        voiceEngine.updateVoiceParameters(profile.voicePitch.toFloat(), profile.voiceSpeed.toFloat())
        _studioState.update { it.copy(selectedTier = tier) }
    }

    fun sendMessage(prompt: String, overrideTier: AiModelTier? = null) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) return

        activeGenerationJob?.cancel()
        activeGenerationJob = viewModelScope.launch {
            val profile = (userProfileState.value as? UiState.Success)?.data
            val syncCloud = profile?.memoryPersistenceEnabled ?: true
            val tier = overrideTier ?: _studioState.value.selectedTier
            val locale = OliverLocale.fromCode(profile?.preferredLanguage ?: "en")
            val contextSnap = deviceContextMonitor.captureSnapshot()
            _deviceContext.value = contextSnap

            _studioState.update {
                it.copy(
                    isGenerating = true,
                    thinkingTrace = null,
                    activeCaption = "Thinking...",
                    statusBanner = null
                )
            }
            animationController.setConversationalState(CharacterState.THINKING, EmotionCategory.CURIOUS)

            val userSave = conversationRepository.appendMessage(
                sessionId = sessionId,
                userId = currentUserId,
                role = "USER",
                text = cleanPrompt,
                modelId = tier.modelId,
                emotion = EmotionCategory.NEUTRAL,
                syncToCloud = syncCloud
            )
            if (userSave.isFailure) {
                diagnosticsTracker.recordSyncStatus("Cloud write skipped/offline")
            }

            val contextWindow = conversationRepository.retrieveRecentContext(sessionId, currentUserId)
            val memories = memoryRepository.getTopLocalMemories(currentUserId)
            val provider = if (networkStatus.value == NetworkStatus.OFFLINE) {
                offlineProvider
            } else {
                geminiOrchestrator
            }

            val startMs = System.currentTimeMillis()
            val streamBuilder = StringBuilder()

            provider.streamConversation(
                prompt = cleanPrompt,
                tier = tier,
                contextWindow = contextWindow,
                memories = memories,
                deviceContext = contextSnap,
                locale = locale
            ).collect { event ->
                when (event) {
                    is AiStreamEvent.ThinkingTrace -> {
                        _studioState.update { it.copy(thinkingTrace = event.text) }
                    }
                    is AiStreamEvent.TokenChunk -> {
                        streamBuilder.append(event.text)
                        _studioState.update {
                            it.copy(activeCaption = streamBuilder.toString())
                        }
                    }
                    is AiStreamEvent.Completed -> {
                        val latency = System.currentTimeMillis() - startMs
                        diagnosticsTracker.recordAiLatency(event.modelId, latency)

                        _studioState.update {
                            it.copy(
                                isGenerating = false,
                                activeCaption = event.fullText
                            )
                        }
                        animationController.setConversationalState(
                            state = CharacterState.SPEAKING,
                            emotion = event.emotion
                        )

                        conversationRepository.appendMessage(
                            sessionId = sessionId,
                            userId = currentUserId,
                            role = "OLIVER",
                            text = event.fullText,
                            modelId = event.modelId,
                            emotion = event.emotion,
                            syncToCloud = syncCloud
                        )

                        if (syncCloud && !event.extractedMemoryContent.isNullOrBlank()) {
                            memoryRepository.saveMemory(
                                category = event.extractedMemoryCategory ?: "FACT",
                                title = event.extractedMemoryTitle ?: "Conversation Note",
                                content = event.extractedMemoryContent,
                                importance = 3,
                                source = "CONVERSATION",
                                syncToCloud = true
                            )
                        }

                        if (profile?.voiceEnabled != false) {
                            voiceEngine.speak(event.fullText)
                        } else {
                            delay(1500L)
                            animationController.setConversationalState(CharacterState.IDLE, event.emotion)
                        }

                        conversationRepository.summarizeOlderInteractions(
                            sessionId = sessionId,
                            userId = currentUserId,
                            keepRecentCount = 8,
                            syncToCloud = syncCloud
                        ) { transcript ->
                            geminiOrchestrator.summarizeTranscript(transcript)
                        }
                    }
                    is AiStreamEvent.Error -> {
                        _studioState.update {
                            it.copy(
                                isGenerating = false,
                                statusBanner = event.message,
                                activeCaption = event.message
                            )
                        }
                        animationController.setConversationalState(CharacterState.IDLE, EmotionCategory.CONFUSED)
                    }
                }
            }
        }
    }

    fun analyzeVisualContext(bitmap: Bitmap, question: String) {
        val cleanQuestion = question.trim().ifBlank { "Describe what you see and offer a helpful observation." }
        viewModelScope.launch {
            val profile = (userProfileState.value as? UiState.Success)?.data
            val syncCloud = profile?.memoryPersistenceEnabled ?: true
            val locale = OliverLocale.fromCode(profile?.preferredLanguage ?: "en")
            val contextSnap = deviceContextMonitor.captureSnapshot()

            _studioState.update { it.copy(visionResponse = UiState.Loading) }
            animationController.setConversationalState(CharacterState.CONCENTRATING, EmotionCategory.CURIOUS)

            val contextWindow = conversationRepository.retrieveRecentContext(sessionId, currentUserId)
            val memories = memoryRepository.getTopLocalMemories(currentUserId)
            val provider = if (networkStatus.value == NetworkStatus.OFFLINE) {
                offlineProvider
            } else {
                geminiOrchestrator
            }

            val acc = StringBuilder()
            provider.streamConversation(
                prompt = cleanQuestion,
                tier = AiModelTier.COMPLEX,
                contextWindow = contextWindow,
                memories = memories,
                deviceContext = contextSnap,
                locale = locale,
                imageBitmap = bitmap
            ).collect { event ->
                when (event) {
                    is AiStreamEvent.TokenChunk -> {
                        acc.append(event.text)
                        _studioState.update { it.copy(visionResponse = UiState.Success(acc.toString())) }
                    }
                    is AiStreamEvent.Completed -> {
                        _studioState.update {
                            it.copy(
                                visionResponse = UiState.Success(event.fullText),
                                activeCaption = event.fullText
                            )
                        }
                        animationController.setEmotion(event.emotion)
                        conversationRepository.appendMessage(
                            sessionId = sessionId,
                            userId = currentUserId,
                            role = "USER",
                            text = "[Visual Share] $cleanQuestion",
                            modelId = event.modelId,
                            emotion = EmotionCategory.CURIOUS,
                            hasAttachment = true,
                            syncToCloud = syncCloud
                        )
                        conversationRepository.appendMessage(
                            sessionId = sessionId,
                            userId = currentUserId,
                            role = "OLIVER",
                            text = event.fullText,
                            modelId = event.modelId,
                            emotion = event.emotion,
                            hasAttachment = false,
                            syncToCloud = syncCloud
                        )
                    }
                    is AiStreamEvent.Error -> {
                        _studioState.update { it.copy(visionResponse = UiState.Error(event.message)) }
                        animationController.setConversationalState(CharacterState.IDLE, EmotionCategory.CONFUSED)
                    }
                    is AiStreamEvent.ThinkingTrace -> Unit
                }
            }
        }
    }

    fun startVoiceCapture() {
        voiceEngine.startListening(
            onFinalResult = { transcript ->
                sendMessage(transcript)
            },
            onError = { err ->
                _studioState.update { it.copy(statusBanner = err) }
            }
        )
    }

    fun stopVoiceCapture() {
        voiceEngine.stopListening()
        voiceEngine.stopSpeaking()
    }

    fun saveManualMemory(
        category: String,
        title: String,
        content: String,
        importance: Int,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            val result = memoryRepository.saveMemory(
                category = category,
                title = title,
                content = content,
                importance = importance,
                source = "USER_ADDED",
                syncToCloud = true
            )
            if (result.isFailure) diagnosticsTracker.recordFirestoreError()
            onResult(result)
        }
    }

    fun updateMemory(
        memoryId: String,
        category: String,
        title: String,
        content: String,
        importance: Int,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            val result = memoryRepository.updateMemory(memoryId, category, title, content, importance)
            if (result.isFailure) diagnosticsTracker.recordFirestoreError()
            onResult(result)
        }
    }

    fun deleteMemory(memoryId: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val result = memoryRepository.deleteMemory(memoryId)
            if (result.isFailure) diagnosticsTracker.recordFirestoreError()
            onResult(result)
        }
    }

    fun updateProfileField(updates: Map<String, Any>) {
        viewModelScope.launch {
            val res = userProfileRepository.updateProfileFields(updates)
            if (res.isFailure) {
                diagnosticsTracker.recordFirestoreError()
                _studioState.update {
                    it.copy(statusBanner = res.exceptionOrNull()?.localizedMessage ?: "Failed to sync setting")
                }
            }
        }
    }

    fun setSelectedTier(tier: AiModelTier) {
        _studioState.update { it.copy(selectedTier = tier) }
        updateProfileField(mapOf("aiModelTier" to tier.name))
    }

    fun setOutfitPreset(outfit: CharacterOutfitPreset) {
        animationController.setOutfit(outfit)
        updateProfileField(mapOf("characterOutfit" to outfit.name))
    }

    fun setEnvironmentPreset(preset: EnvironmentPreset) {
        environmentController.setEnvironmentPreset(preset)
        updateProfileField(mapOf("environmentPreset" to preset.name))
    }

    fun setPerformanceQuality(quality: PerformanceQuality) {
        environmentController.setPerformanceQuality(quality)
        updateProfileField(mapOf("performanceQuality" to quality.name))
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            userPreferencesDataStore.setOnboardingCompleted(true)
        }
    }

    fun setShowLiveTranscription(show: Boolean) {
        viewModelScope.launch {
            userPreferencesDataStore.setShowLiveTranscription(show)
        }
    }

    fun setDarkStudioTheme(dark: Boolean) {
        viewModelScope.launch {
            userPreferencesDataStore.setDarkStudioTheme(dark)
        }
    }

    fun dismissBanner() {
        _studioState.update { it.copy(statusBanner = null) }
    }

    suspend fun prepareSignOut() {
        activeGenerationJob?.cancel()
        voiceEngine.stopListening()
        voiceEngine.stopSpeaking()
    }

    private fun scheduleGestureReturnToIdle() {
        gestureResetJob?.cancel()
        gestureResetJob = viewModelScope.launch {
            delay(2200L)
            animationController.advanceQueue()
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceEngine.release()
        connectivityMonitor.release()
    }

    companion object {
        fun factory(currentUserId: String, displayName: String) = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) as Application
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val auth = Firebase.auth
                val roomDb = OliverDatabase.getInstance(app)

                val animationCtrl = AnimationController()
                val envCtrl = VirtualEnvironmentController()
                val vmScope = kotlinx.coroutines.CoroutineScope(
                    kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main.immediate
                )

                OliverViewModel(
                    currentUserId = currentUserId,
                    userDisplayName = displayName,
                    conversationRepository = ConversationRepository(db, roomDb.conversationDao(), auth),
                    memoryRepository = MemoryRepository(db, roomDb.memoryDao(), auth),
                    userProfileRepository = UserProfileRepository(db, auth),
                    userPreferencesDataStore = UserPreferencesDataStore(app),
                    geminiOrchestrator = GeminiOrchestrator(),
                    offlineProvider = OfflineCompanionProvider(),
                    animationController = animationCtrl,
                    environmentController = envCtrl,
                    assetLoader = Phase1CharacterAssetLoader(),
                    voiceEngine = VoiceEngine(app, animationCtrl, vmScope),
                    connectivityMonitor = ConnectivityMonitor(app),
                    deviceContextMonitor = DeviceContextMonitor(app),
                    diagnosticsTracker = DiagnosticsTracker()
                )
            }
        }
    }
}
