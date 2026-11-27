package com.example.oliver.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.oliver.ai.AiModelTier
import com.example.oliver.auth.findActivity
import com.example.oliver.auth.signOutUser
import com.example.oliver.character.runtime.CharacterOutfitPreset
import com.example.oliver.core.foundation.UiState
import com.example.oliver.environment.EnvironmentPreset
import com.example.oliver.environment.PerformanceQuality
import com.example.oliver.ui.OliverViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: OliverViewModel,
    onSignedOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activityContext = remember(context) { context.findActivity() ?: context }
    val scope = rememberCoroutineScope()
    val credentialManager = remember(activityContext) { CredentialManager.create(activityContext) }

    val runtimeState by viewModel.characterRuntimeState.collectAsStateWithLifecycle()
    val envState by viewModel.environmentState.collectAsStateWithLifecycle()
    val studioState by viewModel.studioState.collectAsStateWithLifecycle()
    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val localPrefs by viewModel.localPrefs.collectAsStateWithLifecycle()
    val diagnostics by viewModel.diagnostics.collectAsStateWithLifecycle()
    val deviceContext by viewModel.deviceContext.collectAsStateWithLifecycle()
    val networkStatus by viewModel.networkStatus.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Studio & Diagnostics", style = MaterialTheme.typography.headlineMedium)

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Oliver Outfit", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CharacterOutfitPreset.entries.forEach { outfit ->
                            FilterChip(
                                selected = runtimeState.outfit == outfit,
                                onClick = { viewModel.setOutfitPreset(outfit) },
                                label = { Text(outfit.displayName) }
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Text("Studio Environment", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EnvironmentPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = envState.preset == preset,
                                onClick = { viewModel.setEnvironmentPreset(preset) },
                                label = { Text(preset.displayName) }
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Text("Gemini Intelligence Tier", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AiModelTier.entries.forEach { tier ->
                            FilterChip(
                                selected = studioState.selectedTier == tier,
                                onClick = { viewModel.setSelectedTier(tier) },
                                label = { Text(tier.displayName) }
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Text("Render Performance", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PerformanceQuality.entries.forEach { q ->
                            FilterChip(
                                selected = envState.quality == q,
                                onClick = { viewModel.setPerformanceQuality(q) },
                                label = { Text(q.displayName) }
                            )
                        }
                    }
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Voice & Interface", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Spoken Voice Output", style = MaterialTheme.typography.bodyLarge)
                        Switch(
                            checked = profile?.voiceEnabled ?: true,
                            onCheckedChange = { viewModel.updateProfileField(mapOf("voiceEnabled" to it)) }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Live Studio Captions", style = MaterialTheme.typography.bodyLarge)
                        Switch(
                            checked = localPrefs.showLiveTranscription,
                            onCheckedChange = { viewModel.setShowLiveTranscription(it) }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Dark Studio Theme", style = MaterialTheme.typography.bodyLarge)
                        Switch(
                            checked = localPrefs.darkStudioTheme,
                            onCheckedChange = { viewModel.setDarkStudioTheme(it) }
                        )
                    }
                    val pitch = (profile?.voicePitch ?: 1.0).toFloat()
                    Text("Voice Pitch: ${"%.2f".format(pitch)}x", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = pitch,
                        onValueChange = { v ->
                            viewModel.updateProfileField(mapOf("voicePitch" to v.toDouble()))
                        },
                        valueRange = 0.6f..1.6f
                    )
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Live Diagnostics", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Stage FPS: ${diagnostics.currentFps} FPS • Rig: ${runtimeState.activeClipKey}",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Text(
                        "Network: ${networkStatus.name} • AI Latency: ${diagnostics.lastAiLatencyMs} ms (${diagnostics.lastModelUsed})",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Text(
                        "Device: ${deviceContext.batteryPercent}% • Thermal: ${deviceContext.thermalStatusLabel} • ${deviceContext.timeOfDayLabel}",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            Button(
                onClick = {
                    signOutUser(
                        credentialManager = credentialManager,
                        scope = scope,
                        onBeforeSignOut = { viewModel.prepareSignOut() },
                        onSignOutComplete = onSignedOut
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.18f),
                    contentColor = MaterialTheme.colorScheme.error
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sign_out_button")
            ) {
                Text("Sign Out")
            }
        }
    }
}
