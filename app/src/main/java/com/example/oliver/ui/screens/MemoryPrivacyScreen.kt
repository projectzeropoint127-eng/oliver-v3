package com.example.oliver.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.oliver.core.foundation.UiState
import com.example.oliver.memory.cloud.MemoryItem
import com.example.oliver.ui.OliverViewModel
import kotlin.math.roundToInt

@Composable
fun MemoryPrivacyScreen(
    viewModel: OliverViewModel,
    modifier: Modifier = Modifier
) {
    val memoriesState by viewModel.memoriesState.collectAsStateWithLifecycle()
    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data

    var showEditorDialog by remember { mutableStateOf(false) }
    var editingMemory by remember { mutableStateOf<MemoryItem?>(null) }
    var feedbackError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingMemory = null
                    showEditorDialog = true
                },
                modifier = Modifier.testTag("add_memory_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add memory")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Memory & Privacy", style = MaterialTheme.typography.headlineMedium)

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Cloud Memory Sync", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Save structured memories & summaries to your private Firestore.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = profile?.memoryPersistenceEnabled ?: true,
                                onCheckedChange = { enabled ->
                                    viewModel.updateProfileField(mapOf("memoryPersistenceEnabled" to enabled))
                                },
                                modifier = Modifier.testTag("memory_sync_switch")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Camera Perception", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Allow multimodal visual context capture in Vision.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = profile?.cameraPerceptionEnabled ?: true,
                                onCheckedChange = { enabled ->
                                    viewModel.updateProfileField(mapOf("cameraPerceptionEnabled" to enabled))
                                },
                                modifier = Modifier.testTag("camera_perception_switch")
                            )
                        }
                    }
                }

                if (feedbackError != null) {
                    Text(
                        text = feedbackError!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                when (val state = memoriesState) {
                    is UiState.Loading -> {
                        CircularProgressIndicator()
                    }
                    is UiState.Error -> {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    is UiState.Success -> {
                        if (state.data.isEmpty()) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No memories stored yet. Tap + to teach Oliver a preference, project, or fact.",
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f, fill = false)
                            ) {
                                items(state.data, key = { it.id }) { item ->
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${item.category} • Priority ${item.importance}/5",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Spacer(Modifier.height(4.dp))
                                                Text(item.title, style = MaterialTheme.typography.titleMedium)
                                                Spacer(Modifier.height(2.dp))
                                                Text(
                                                    item.content,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    editingMemory = item
                                                    showEditorDialog = true
                                                }
                                            ) {
                                                Icon(Icons.Filled.Edit, contentDescription = "Edit memory")
                                            }
                                            IconButton(
                                                onClick = {
                                                    viewModel.deleteMemory(item.id) { res ->
                                                        feedbackError = res.exceptionOrNull()?.localizedMessage
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    Icons.Filled.Delete,
                                                    contentDescription = "Delete memory",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    is UiState.Idle -> Unit
                }
            }
        }
    }

    if (showEditorDialog) {
        MemoryEditorDialog(
            initial = editingMemory,
            onDismiss = { showEditorDialog = false },
            onSave = { category, title, content, importance ->
                val existing = editingMemory
                if (existing == null) {
                    viewModel.saveManualMemory(category, title, content, importance) { res ->
                        feedbackError = res.exceptionOrNull()?.localizedMessage
                    }
                } else {
                    viewModel.updateMemory(existing.id, category, title, content, importance) { res ->
                        feedbackError = res.exceptionOrNull()?.localizedMessage
                    }
                }
                showEditorDialog = false
            }
        )
    }
}

@Composable
private fun MemoryEditorDialog(
    initial: MemoryItem?,
    onDismiss: () -> Unit,
    onSave: (category: String, title: String, content: String, importance: Int) -> Unit
) {
    var category by remember(initial) { mutableStateOf(initial?.category ?: "FACT") }
    var title by remember(initial) { mutableStateOf(initial?.title ?: "") }
    var content by remember(initial) { mutableStateOf(initial?.content ?: "") }
    var importance by remember(initial) { mutableIntStateOf(initial?.importance ?: 3) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Memory" else "Edit Memory") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("PREFERENCE", "PROJECT", "FACT").forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.lowercase().replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it.take(2000) },
                    label = { Text("Details") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Importance: $importance / 5", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = importance.toFloat(),
                    onValueChange = { importance = it.roundToInt().coerceIn(1, 5) },
                    valueRange = 1f..5f,
                    steps = 3
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(category, title, content, importance) },
                enabled = title.isNotBlank() && content.isNotBlank()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
