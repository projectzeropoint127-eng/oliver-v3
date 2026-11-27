package com.example.oliver.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.oliver.ai.AiModelTier
import com.example.oliver.audio.VoiceSessionState
import com.example.oliver.character.runtime.OpenGlCharacterStageView
import com.example.oliver.core.networking.NetworkStatus
import com.example.oliver.ui.OliverViewModel

@OptIn(ExperimentalComposeUiApi::class, ExperimentalMaterial3Api::class)
@Composable
fun StudioHomeScreen(
    viewModel: OliverViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val runtimeState by viewModel.characterRuntimeState.collectAsStateWithLifecycle()
    val envState by viewModel.environmentState.collectAsStateWithLifecycle()
    val studioState by viewModel.studioState.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialVoiceTranscript.collectAsStateWithLifecycle()
    val networkStatus by viewModel.networkStatus.collectAsStateWithLifecycle()
    val localPrefs by viewModel.localPrefs.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()

    var draftPrompt by rememberSaveable { mutableStateOf("") }
    var showChatSheet by rememberSaveable { mutableStateOf(false) }
    var stageHeightPx by remember { mutableFloatStateOf(900f) }

    val gestureDetector = remember(context, viewModel) {
        viewModel.gestureController.createGestureDetector(context) { stageHeightPx }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startVoiceCapture()
        }
    }

    if (showChatSheet) {
        BackHandler { showChatSheet = false }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Full-bleed OpenGL ES 3.0 3D Character Stage
        OpenGlCharacterStageView(
            runtimeState = runtimeState,
            environmentState = envState,
            onFpsSample = { fps -> viewModel.diagnosticsTracker.recordFpsSample(fps) },
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { stageHeightPx = it.height.toFloat().coerceAtLeast(1f) }
                .pointerInteropFilter { event ->
                    gestureDetector.onTouchEvent(event)
                }
        )

        // Subtle atmospheric gradient scrims for legible HUD over 3D canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xAA070B14), Color.Transparent)
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color(0xCC070B14))
                    )
                )
        )

        // Top Minimal HUD
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(
                                        color = if (networkStatus == NetworkStatus.OFFLINE) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.tertiary
                                        },
                                        shape = CircleShape
                                    )
                            )
                            Text(
                                text = "${runtimeState.state.name} • ${runtimeState.emotion.name}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                Text(
                    text = "${envState.preset.displayName} • ${studioState.selectedTier.modelId}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(
                    onClick = { viewModel.environmentController.focusCloseUp() },
                    modifier = Modifier.testTag("camera_focus_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CenterFocusStrong,
                        contentDescription = "Focus portrait framing",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = { viewModel.environmentController.resetCamera() },
                    modifier = Modifier.testTag("camera_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Reset studio camera",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Bottom Caption Pill + Discreet Voice/Text Dock
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AnimatedVisibility(visible = studioState.statusBanner != null) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.18f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = studioState.statusBanner.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { viewModel.dismissBanner() }) {
                            Icon(Icons.Filled.Close, contentDescription = "Dismiss notice")
                        }
                    }
                }
            }

            if (localPrefs.showLiveTranscription && (studioState.activeCaption.isNotBlank() || partialTranscript.isNotBlank())) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.84f)
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        if (!studioState.thinkingTrace.isNullOrBlank() && studioState.isGenerating) {
                            Text(
                                text = studioState.thinkingTrace!!,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                        val displayCaption = if (voiceState == VoiceSessionState.LISTENING && partialTranscript.isNotBlank()) {
                            "Listening: $partialTranscript"
                        } else {
                            studioState.activeCaption
                        }
                        Text(
                            text = displayCaption,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Tier Quick Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(AiModelTier.GENERAL, AiModelTier.FAST, AiModelTier.THINKING).forEach { tier ->
                    val selected = studioState.selectedTier == tier
                    AssistChip(
                        onClick = { viewModel.setSelectedTier(tier) },
                        label = {
                            Text(
                                text = when (tier) {
                                    AiModelTier.GENERAL -> "Hydrogen"
                                    AiModelTier.FAST -> "Lite"
                                    AiModelTier.THINKING -> "Carbon"
                                    else -> tier.name
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        modifier = Modifier.testTag("tier_chip_${tier.name.lowercase()}")
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                AssistChip(
                    onClick = { showChatSheet = true },
                    label = { Text("History (${messages.size})", style = MaterialTheme.typography.labelSmall) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.ChatBubbleOutline,
                            contentDescription = stringResource(R.string.open_chat),
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.testTag("open_conversation_button")
                )
            }

            // Discreet Voice + Message Dock
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val isListeningOrSpeaking = voiceState != VoiceSessionState.IDLE
                FilledIconButton(
                    onClick = {
                        if (isListeningOrSpeaking) {
                            viewModel.stopVoiceCapture()
                        } else {
                            val hasMic = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasMic) {
                                viewModel.startVoiceCapture()
                            } else {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (voiceState == VoiceSessionState.LISTENING) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        }
                    ),
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("voice_toggle_button")
                ) {
                    Icon(
                        imageVector = if (isListeningOrSpeaking) Icons.Filled.Stop else Icons.Filled.Mic,
                        contentDescription = stringResource(R.string.toggle_voice),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                OutlinedTextField(
                    value = draftPrompt,
                    onValueChange = { draftPrompt = it },
                    placeholder = { Text(stringResource(R.string.chat_placeholder)) },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("studio_message_input")
                )

                FilledIconButton(
                    onClick = {
                        val toSend = draftPrompt
                        draftPrompt = ""
                        viewModel.sendMessage(toSend)
                    },
                    enabled = draftPrompt.isNotBlank() && !studioState.isGenerating,
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("studio_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = stringResource(R.string.send_message)
                    )
                }
            }
        }
    }

    if (showChatSheet) {
        ModalBottomSheet(
            onDismissRequest = { showChatSheet = false }
        ) {
            ConversationSheetContent(
                messages = messages,
                onDismiss = { showChatSheet = false }
            )
        }
    }

    if (!localPrefs.onboardingCompleted) {
        AlertDialog(
            onDismissRequest = { viewModel.completeOnboarding() },
            title = { Text(stringResource(R.string.onboarding_title)) },
            text = { Text(stringResource(R.string.onboarding_body)) },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.completeOnboarding() },
                    modifier = Modifier.testTag("onboarding_dismiss_button")
                ) {
                    Text(stringResource(R.string.onboarding_dismiss))
                }
            }
        )
    }
}

@Composable
private fun ConversationSheetContent(
    messages: List<com.example.oliver.memory.local.ConversationMessageEntity>,
    onDismiss: () -> Unit
) {
    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 240.dp, max = 460.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Conversation History", style = MaterialTheme.typography.titleLarge)
            IconButton(onClick = onDismiss) {
                Icon(Icons.Filled.Close, contentDescription = "Close history")
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (messages.isEmpty()) {
            Text(
                text = "Start chatting or tap Oliver in the 3D studio to begin your session.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 24.dp)
            )
        } else {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages, key = { it.messageId }) { msg ->
                    val isUser = msg.role == "USER"
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isUser) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = if (isUser) "You" else "Oliver • ${msg.emotion} • ${msg.modelId}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            }
        }
    }
}
