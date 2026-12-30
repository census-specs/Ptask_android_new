package com.example.ui.overlays

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PtaskConstants
import com.example.data.PtaskSettings
import com.example.ui.PtaskUiState
import com.example.ui.sheets.SheetLabel

@Composable
fun AiAssistantOverlay(
    state: PtaskUiState,
    onSend: (String) -> Unit,
    onNewChat: () -> Unit,
    onSelectChat: (String) -> Unit,
    onDeleteChat: (String) -> Unit,
    onOpenSetup: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }
    val cs = MaterialTheme.colorScheme
    var input by remember { mutableStateOf("") }
    val activeChat = state.chats.firstOrNull { it.id == state.curChatId } ?: state.chats.firstOrNull()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.surface)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Retour") }
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = cs.primary)
                Text("Assistant Ptask", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = onNewChat) { Icon(Icons.Rounded.AddComment, contentDescription = "Nouvelle conversation") }
                IconButton(onClick = onOpenSetup) { Icon(Icons.Rounded.Key, contentDescription = "Clé API Gemini") }
            }

            // Conversations strip
            if (state.chats.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.chats.forEach { c ->
                        FilterChip(
                            selected = c.id == activeChat?.id,
                            onClick = { onSelectChat(c.id) },
                            label = { Text(c.title, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 120.dp)) },
                            trailingIcon = {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Supprimer",
                                    modifier = Modifier.size(16.dp).clickable { onDeleteChat(c.id) }
                                )
                            }
                        )
                    }
                }
            }

            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.5f))

            if (state.settings.aiKey.isBlank()) {
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = cs.primary, modifier = Modifier.size(56.dp))
                    Spacer(Modifier.height(14.dp))
                    Text(stringResource(R.string.ai_empty_title), style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(R.string.ai_empty_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant
                    )
                    Spacer(Modifier.height(18.dp))
                    Button(onClick = onOpenSetup, shape = RoundedCornerShape(14.dp)) {
                        Text(stringResource(R.string.ai_empty_cta))
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val msgs = activeChat?.messages.orEmpty()
                    if (msgs.isEmpty()) {
                        item {
                            Text(
                                stringResource(R.string.ai_example_prompt),
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                    items(msgs) { m ->
                        val isUser = m.role == "user"
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = when {
                                    isUser -> cs.primary
                                    m.isError -> cs.errorContainer
                                    m.isSys -> cs.secondaryContainer
                                    else -> cs.surfaceContainerLow
                                },
                                modifier = Modifier.widthIn(max = 310.dp)
                            ) {
                                val fg = when {
                                    isUser -> cs.onPrimary
                                    m.isError -> cs.onErrorContainer
                                    m.isSys -> cs.onSecondaryContainer
                                    else -> cs.onSurface
                                }
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (m.isError || m.isSys) {
                                        Icon(
                                            imageVector = if (m.isError) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircleOutline,
                                            contentDescription = null,
                                            tint = fg,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                    Text(
                                        text = m.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = fg
                                    )
                                }
                            }
                        }
                    }
                    if (state.aiPending) {
                        item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
                    }
                }

                // Composer
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        placeholder = { Text(stringResource(R.string.ai_composer_hint)) },
                        shape = RoundedCornerShape(22.dp),
                        maxLines = 3,
                        modifier = Modifier.weight(1f)
                    )
                    FilledIconButton(
                        onClick = { if (input.isNotBlank() && !state.aiPending) { onSend(input); input = "" } },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Envoyer")
                    }
                }
            }
        }
    }
}

@Composable
fun AiSetupSheetContent(
    settings: PtaskSettings,
    onSave: (String, String) -> Unit,
    onClose: () -> Unit
) {
    var key by remember { mutableStateOf(settings.aiKey) }
    var model by remember { mutableStateOf(settings.aiModel) }

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(stringResource(R.string.ai_setup_title), style = MaterialTheme.typography.titleLarge)
        Text(
            stringResource(R.string.ai_setup_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = key,
            onValueChange = { key = it },
            label = { Text(stringResource(R.string.ai_setup_key_label)) },
            visualTransformation = PasswordVisualTransformation(),
            trailingIcon = {
                if (key.isNotEmpty()) {
                    IconButton(onClick = { key = "" }) {
                        Icon(Icons.Rounded.Clear, contentDescription = stringResource(R.string.action_clear))
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        SheetLabel(stringResource(R.string.ai_setup_model_label))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            PtaskConstants.AI_MODEL_OPTIONS.forEach { opt ->
                val selected = model == opt.id
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth().clickable { model = opt.id }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RadioButton(selected = selected, onClick = { model = opt.id })
                        Column(modifier = Modifier.weight(1f)) {
                            Text(opt.label, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${opt.subtitle} · ${opt.id}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onClose, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f).height(48.dp)) { Text(stringResource(R.string.action_cancel)) }
            Button(onClick = { onSave(key.trim(), model); onClose() }, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f).height(48.dp)) { Text(stringResource(R.string.action_save)) }
        }
        if (settings.aiKey.isNotBlank()) {
            TextButton(
                onClick = { onSave("", model); onClose() },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.ai_setup_remove_key))
            }
        }
    }
}
