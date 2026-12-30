package com.example.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.PtaskUiState
import com.example.ui.components.DatePickerField
import com.example.ui.components.LoadPill
import com.example.ui.components.TimePickerField
import com.example.ui.theme.LocalPtaskColors
import com.example.ui.theme.parseHexColor

@Composable
fun TaskSheetContent(
    state: PtaskUiState,
    taskId: String?,
    presetDue: String?,
    presetTime: String?,
    presetGoalId: String?,
    onSave: (TaskItem, Boolean) -> Unit,
    onDelete: (String) -> Unit,
    onStartFocus: (String) -> Unit,
    onOpenGroups: () -> Unit,
    onClose: () -> Unit
) {
    val existing = remember(taskId, state.tasks) { taskId?.let { id -> state.tasks.firstOrNull { it.id == id } } }
    val isNew = existing == null
    val today = state.todayKey
    val cs = MaterialTheme.colorScheme
    val extra = LocalPtaskColors.current

    var title by remember(existing?.id) { mutableStateOf(existing?.title.orEmpty()) }
    var notes by remember(existing?.id) { mutableStateOf(existing?.notes.orEmpty()) }
    var due by remember(existing?.id) { mutableStateOf(if (isNew) presetDue else existing.due) }
    var time by remember(existing?.id) { mutableStateOf(if (isNew) presetTime else existing.time) }
    var dur by remember(existing?.id) { mutableStateOf(existing?.dur) }
    var remind by remember(existing?.id) { mutableStateOf(existing?.remind) }
    var repeat by remember(existing?.id) { mutableStateOf(existing?.repeat ?: "none") }
    var priority by remember(existing?.id) { mutableStateOf(existing?.priority ?: 0) }
    var groupId by remember(existing?.id) { mutableStateOf(existing?.groupId) }
    var goalId by remember(existing?.id) { mutableStateOf(if (isNew) presetGoalId else existing.goalId) }
    var focusDate by remember(existing?.id) { mutableStateOf(existing?.focusDate) }
    var subtasks by remember(existing?.id) { mutableStateOf(existing?.subtasks.orEmpty()) }
    var newSub by remember { mutableStateOf("") }

    val loadHint = remember(due, dur, state.tasks, state.settings, existing?.id) {
        due?.let { d ->
            val dummy = TaskItem("tmp", "", due = d, dur = dur)
            val list = state.tasks.filterNot { it.id == existing?.id } + dummy
            PtaskLogic.loadOf(list, d, state.settings)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                if (isNew) "Nouvelle tâche" else "Modifier la tâche",
                style = MaterialTheme.typography.titleLarge
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!isNew && !existing.done) {
                    IconButton(onClick = { onClose(); onStartFocus(existing.id) }) {
                        Icon(Icons.Rounded.Timer, contentDescription = "Concentration", tint = cs.primary)
                    }
                }
                if (!isNew) {
                    IconButton(onClick = { onDelete(existing.id); onClose() }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Supprimer", tint = cs.error)
                    }
                }
            }
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Titre") },
            placeholder = { Text("Ex. Préparer la réunion") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().testTag("task_title_input")
        )

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Notes (optionnel)") },
            minLines = 2,
            maxLines = 4,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )

        // Date & quick chips
        SheetLabel("Échéance")
        DatePickerField(dateStr = due, onDatePicked = { due = it }, modifier = Modifier.fillMaxWidth())
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val tomorrow = PtaskLogic.addDays(today, 1)
            val monday = PtaskLogic.nextDow(1)
            FilterChip(selected = due == today, onClick = { due = today }, label = { Text("Aujourd'hui") })
            FilterChip(selected = due == tomorrow, onClick = { due = tomorrow }, label = { Text("Demain") })
            FilterChip(selected = due == monday, onClick = { due = monday }, label = { Text("Lundi") })
            FilterChip(selected = due == null, onClick = { due = null }, label = { Text("Sans date") })
        }
        if (loadHint != null) {
            LoadPill(load = loadHint, settings = state.settings, mini = true)
        }

        // Time & quick hour chips
        SheetLabel("Heure")
        TimePickerField(timeStr = time, label = "Aucune heure", onTimePicked = { time = it }, modifier = Modifier.fillMaxWidth())
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PtaskConstants.QUICK_HOURS.forEach { h ->
                FilterChip(selected = time == h, onClick = { time = if (time == h) null else h }, label = { Text(h) })
            }
        }

        // Duration
        SheetLabel("Durée estimée")
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PtaskConstants.DURS.forEach { d ->
                FilterChip(
                    selected = dur == d,
                    onClick = { dur = if (dur == d) null else d },
                    label = { Text(PtaskLogic.fmtDur(d)) }
                )
            }
        }

        // Priority & Essential star
        SheetLabel("Priorité")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PtaskConstants.PRIO_LABELS.forEachIndexed { idx, label ->
                val sel = priority == idx
                val pColor = when (idx) {
                    2 -> extra.prioHigh
                    1 -> extra.prioMed
                    else -> cs.primary
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (sel) pColor.copy(alpha = 0.16f) else cs.surfaceContainerHigh,
                    border = if (sel) BorderStroke(1.5.dp, pColor) else null,
                    modifier = Modifier.weight(1f).heightIn(min = 44.dp).clickable { priority = idx }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(label, style = MaterialTheme.typography.labelLarge, color = if (sel) pColor else cs.onSurfaceVariant)
                    }
                }
            }
        }

        // Essential star toggle
        val targetFocusDate = due ?: today
        val isFocus = focusDate == targetFocusDate
        val otherFocusCount = remember(state.tasks, targetFocusDate, existing?.id) {
            state.tasks.count { it.focusDate == targetFocusDate && it.id != existing?.id }
        }
        val focusLimitReached = !isFocus && otherFocusCount >= 3
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = when {
                isFocus -> Color(0x28D99A00)
                focusLimitReached -> cs.surfaceContainerHighest.copy(alpha = 0.6f)
                else -> cs.surfaceContainer
            },
            modifier = Modifier.fillMaxWidth().clickable(enabled = !focusLimitReached) {
                focusDate = if (isFocus) null else targetFocusDate
            }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    if (isFocus) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    contentDescription = null,
                    tint = when {
                        isFocus -> Color(0xFFD99A00)
                        focusLimitReached -> cs.onSurfaceVariant.copy(alpha = 0.5f)
                        else -> cs.onSurfaceVariant
                    }
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (isFocus) "Marquée comme essentiel du jour" else "Marquer comme essentiel du jour",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = if (focusLimitReached) cs.onSurfaceVariant.copy(alpha = 0.7f) else cs.onSurface
                    )
                    if (focusLimitReached) {
                        Text(
                            "3 essentielles maximum pour cette journée",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.error
                        )
                    }
                }
            }
        }

        // Repeat
        SheetLabel("Répétition")
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RepeatMode.entries.forEach { rm ->
                FilterChip(
                    selected = repeat == rm.id,
                    onClick = { repeat = rm.id },
                    label = { Text(rm.label) }
                )
            }
        }

        // Reminder
        SheetLabel("Rappel")
        TimePickerField(timeStr = remind, label = "Aucun rappel", icon = Icons.Rounded.Notifications, onTimePicked = { remind = it }, modifier = Modifier.fillMaxWidth())
        if (time != null) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(0 to "À l'heure", 15 to "-15 min", 30 to "-30 min", 60 to "-1 h").forEach { (off, lbl) ->
                    val target = PtaskLogic.hhmm((PtaskLogic.tmin(time!!) - off).coerceAtLeast(0))
                    FilterChip(
                        selected = remind == target,
                        onClick = { remind = if (remind == target) null else target },
                        label = { Text(lbl) }
                    )
                }
            }
        }

        // Group
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SheetLabel("Groupe")
            TextButton(onClick = onOpenGroups, contentPadding = PaddingValues(horizontal = 8.dp)) {
                Text("Gérer", style = MaterialTheme.typography.labelMedium)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(selected = groupId == null, onClick = { groupId = null }, label = { Text("Aucun") })
            state.groups.forEach { g ->
                FilterChip(
                    selected = groupId == g.id,
                    onClick = { groupId = if (groupId == g.id) null else g.id },
                    leadingIcon = { Box(Modifier.size(8.dp).clip(CircleShape).background(parseHexColor(g.color))) },
                    label = { Text(g.name) }
                )
            }
        }

        // Goal
        if (state.goals.isNotEmpty()) {
            SheetLabel("Objectif lié")
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(selected = goalId == null, onClick = { goalId = null }, label = { Text("Aucun") })
                state.goals.forEach { g ->
                    FilterChip(
                        selected = goalId == g.id,
                        onClick = { goalId = if (goalId == g.id) null else g.id },
                        leadingIcon = { Icon(PtaskConstants.iconFor(g.icon), contentDescription = null, tint = parseHexColor(g.color), modifier = Modifier.size(16.dp)) },
                        label = { Text(g.name) }
                    )
                }
            }
        }

        // Subtasks
        SheetLabel("Sous-tâches (${subtasks.size})")
        subtasks.forEachIndexed { idx, s ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Checkbox(
                    checked = s.done,
                    onCheckedChange = { ck ->
                        subtasks = subtasks.toMutableList().also { it[idx] = s.copy(done = ck) }
                    }
                )
                Text(s.title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = { subtasks = subtasks.filterNot { it.id == s.id } }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Retirer", modifier = Modifier.size(18.dp))
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = newSub,
                onValueChange = { newSub = it },
                placeholder = { Text("Ajouter une étape…") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    if (newSub.isNotBlank()) {
                        subtasks = subtasks + SubTask(PtaskLogic.uid(), newSub.trim(), false)
                        newSub = ""
                    }
                })
            )
            FilledTonalIconButton(
                onClick = {
                    if (newSub.isNotBlank()) {
                        subtasks = subtasks + SubTask(PtaskLogic.uid(), newSub.trim(), false)
                        newSub = ""
                    }
                },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Ajouter une étape")
            }
        }

        Spacer(Modifier.height(4.dp))
        Button(
            onClick = {
                val finalSubs = if (newSub.isNotBlank()) subtasks + SubTask(PtaskLogic.uid(), newSub.trim(), false) else subtasks
                val built = (existing ?: TaskItem(id = PtaskLogic.uid(), title = title, createdAt = today)).copy(
                    title = title,
                    notes = notes,
                    due = due,
                    time = time,
                    dur = dur,
                    remind = remind,
                    repeat = repeat,
                    priority = priority,
                    groupId = groupId,
                    goalId = goalId,
                    focusDate = focusDate,
                    subtasks = finalSubs
                )
                onSave(built, isNew)
                onClose()
            },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_task_button")
        ) {
            Text(if (isNew) "Créer la tâche" else "Enregistrer")
        }
    }
}

@Composable
fun SheetLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
