package com.example.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.*
import com.example.ui.PtaskUiState
import com.example.ui.components.*
import com.example.ui.theme.parseHexColor

@Composable
fun HabitSheetContent(
    state: PtaskUiState,
    habitId: String?,
    onSave: (HabitItem, Boolean) -> Unit,
    onDelete: (String) -> Unit,
    onClose: () -> Unit
) {
    val existing = remember(habitId, state.habits) { habitId?.let { id -> state.habits.firstOrNull { it.id == id } } }
    val isNew = existing == null
    val cs = MaterialTheme.colorScheme

    var name by remember(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
    var icon by remember(existing?.id) { mutableStateOf(existing?.icon ?: "target") }
    var color by remember(existing?.id) { mutableStateOf(existing?.color ?: PtaskConstants.COLORS[0]) }
    var freq by remember(existing?.id) { mutableStateOf(existing?.freq?.toSet() ?: setOf(0, 1, 2, 3, 4, 5, 6)) }
    var remind by remember(existing?.id) { mutableStateOf(existing?.remind) }
    var goalId by remember(existing?.id) { mutableStateOf(existing?.goalId) }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(if (isNew) "Nouvelle habitude" else "Modifier l'habitude", style = MaterialTheme.typography.titleLarge)
            if (!isNew) {
                IconButton(onClick = { onDelete(existing.id); onClose() }) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Supprimer", tint = cs.error)
                }
            }
        }
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Nom") },
            placeholder = { Text("Ex. Méditer 10 min") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )
        SheetLabel("Fréquence")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PtaskConstants.FREQ_ORDER.forEach { d ->
                val sel = freq.contains(d)
                Surface(
                    shape = CircleShape,
                    color = if (sel) parseHexColor(color) else cs.surfaceContainerHigh,
                    modifier = Modifier.weight(1f).aspectRatio(1f).clickable {
                        val next = freq.toMutableSet()
                        if (sel && next.size > 1) next.remove(d) else next.add(d)
                        freq = next
                    }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(PtaskConstants.DOW_ONE[d], style = MaterialTheme.typography.labelMedium, color = if (sel) Color.White else cs.onSurfaceVariant)
                    }
                }
            }
        }
        SheetLabel("Rappel quotidien")
        TimePickerField(timeStr = remind, label = "Aucun rappel", icon = Icons.Rounded.Notifications, onTimePicked = { remind = it }, modifier = Modifier.fillMaxWidth())

        if (state.goals.isNotEmpty()) {
            SheetLabel("Objectif lié")
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = goalId == null, onClick = { goalId = null }, label = { Text("Aucun") })
                state.goals.forEach { g ->
                    FilterChip(
                        selected = goalId == g.id,
                        onClick = { goalId = if (goalId == g.id) null else g.id },
                        label = { Text(g.name) }
                    )
                }
            }
        }
        SheetLabel("Couleur")
        ColorSwatchRow(selectedHex = color, onSelect = { color = it })
        SheetLabel("Icône")
        IconPickerGrid(selectedKey = icon, accentHex = color, onSelect = { icon = it })

        Button(
            onClick = {
                val built = (existing ?: HabitItem(id = PtaskLogic.uid(), name = name)).copy(
                    name = name,
                    icon = icon,
                    color = color,
                    freq = freq.toList().sorted(),
                    remind = remind,
                    goalId = goalId
                )
                onSave(built, isNew)
                onClose()
            },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) {
            Text(if (isNew) "Créer l'habitude" else "Enregistrer")
        }
    }
}

@Composable
fun GoalSheetContent(
    state: PtaskUiState,
    goalId: String?,
    onSave: (GoalItem, Boolean) -> Unit,
    onDelete: (String) -> Unit,
    onClose: () -> Unit
) {
    val existing = remember(goalId, state.goals) { goalId?.let { id -> state.goals.firstOrNull { it.id == id } } }
    val isNew = existing == null
    val cs = MaterialTheme.colorScheme

    var name by remember(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
    var color by remember(existing?.id) { mutableStateOf(existing?.color ?: PtaskConstants.COLORS[0]) }
    var icon by remember(existing?.id) { mutableStateOf(existing?.icon ?: "target") }
    var due by remember(existing?.id) { mutableStateOf(existing?.due) }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(if (isNew) "Nouvel objectif" else "Modifier l'objectif", style = MaterialTheme.typography.titleLarge)
            if (!isNew) {
                IconButton(onClick = { onDelete(existing.id); onClose() }) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Supprimer", tint = cs.error)
                }
            }
        }
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Nom") },
            placeholder = { Text("Ex. Courir un semi-marathon") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )
        SheetLabel("Échéance (optionnel)")
        DatePickerField(dateStr = due, label = "Aucune échéance", onDatePicked = { due = it }, modifier = Modifier.fillMaxWidth())
        SheetLabel("Couleur")
        ColorSwatchRow(selectedHex = color, onSelect = { color = it })
        SheetLabel("Icône")
        IconPickerGrid(selectedKey = icon, accentHex = color, onSelect = { icon = it })

        Button(
            onClick = {
                val built = (existing ?: GoalItem(id = PtaskLogic.uid(), name = name)).copy(
                    name = name, color = color, icon = icon, due = due
                )
                onSave(built, isNew)
                onClose()
            },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) {
            Text(if (isNew) "Créer l'objectif" else "Enregistrer")
        }
    }
}

@Composable
fun GoalDetailSheetContent(
    state: PtaskUiState,
    goalId: String,
    onEditGoal: (String) -> Unit,
    onAddTask: (String) -> Unit,
    onToggleTask: (String) -> Unit,
    onEditTask: (String) -> Unit,
    onStartFocus: (String) -> Unit,
    onShareProject: (String) -> Unit,
    onClose: () -> Unit
) {
    val g = state.goals.firstOrNull { it.id == goalId } ?: return
    val st = PtaskLogic.goalStats(g, state.tasks, state.habits)
    val color = parseHexColor(g.color)
    val cs = MaterialTheme.colorScheme

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(color.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                Icon(PtaskConstants.iconFor(g.icon), contentDescription = null, tint = color, modifier = Modifier.size(26.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(g.name, style = MaterialTheme.typography.titleLarge)
                Text("${st.pct}% · ${st.doneCount}/${st.tasks.size} tâches" + (g.due?.let { " · ${PtaskLogic.dueLabel(it)}" } ?: ""), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
            IconButton(onClick = { onEditGoal(g.id) }) {
                Icon(Icons.Rounded.Edit, contentDescription = "Modifier")
            }
        }
        LinearProgressIndicator(
            progress = { st.pct / 100f },
            color = color,
            trackColor = cs.surfaceContainerHighest,
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
        )

        SheetLabel("Tâches liées")
        if (st.tasks.isEmpty()) {
            Text("Aucune tâche liée pour l'instant.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        } else {
            st.tasks.sortedWith(compareBy<TaskItem> { it.done }.then(PtaskLogic.byDueComparator())).forEach { t ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = cs.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth().clickable { onEditTask(t.id) }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 12.dp)) {
                        CheckCircle(checked = t.done, tint = color, onClick = { onToggleTask(t.id) })
                        Column(modifier = Modifier.weight(1f)) {
                            Text(t.title, style = MaterialTheme.typography.bodyMedium.copy(textDecoration = if (t.done) TextDecoration.LineThrough else TextDecoration.None))
                            if (t.due != null) Text(PtaskLogic.fmtDate(t.due), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        Button(onClick = { onAddTask(g.id) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(48.dp)) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Ajouter une étape")
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
                onClick = { onClose(); onStartFocus(g.id) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.goal_start_focus), maxLines = 1)
            }
            if (state.supabaseConfigured) {
                OutlinedButton(
                    onClick = { onShareProject(g.id) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.goal_share_project), maxLines = 1)
                }
            }
        }
        if (st.habits.isNotEmpty()) {
            SheetLabel("Habitudes liées")
            st.habits.forEach { h ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(PtaskConstants.iconFor(h.icon), contentDescription = null, tint = parseHexColor(h.color))
                    Text(h.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text("${PtaskLogic.streakOf(h)} j", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                }
            }
        }
        TextButton(onClick = onClose, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Fermer") }
    }
}

@Composable
fun GroupsSheetContent(
    groups: List<GroupItem>,
    onAdd: (String, String) -> Unit,
    onDelete: (String) -> Unit,
    onClose: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var color by remember { mutableStateOf(PtaskConstants.COLORS[0]) }
    val cs = MaterialTheme.colorScheme

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Groupes", style = MaterialTheme.typography.titleLarge)
        groups.forEach { g ->
            Surface(shape = RoundedCornerShape(14.dp), color = cs.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(Modifier.size(12.dp).clip(CircleShape).background(parseHexColor(g.color)))
                    Text(g.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    IconButton(onClick = { onDelete(g.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Supprimer", tint = cs.error)
                    }
                }
            }
        }
        HorizontalDivider()
        SheetLabel("Nouveau groupe")
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            placeholder = { Text("Ex. Projets") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        ColorSwatchRow(selectedHex = color, onSelect = { color = it })
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onClose, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f).height(48.dp)) { Text("Fermer") }
            Button(
                onClick = {
                    if (name.isNotBlank()) { onAdd(name, color); name = "" }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).height(48.dp)
            ) { Text("Ajouter") }
        }
    }
}

@Composable
fun SnoozeSheetContent(
    taskIds: List<String>,
    today: String,
    onMove: (List<String>, String?) -> Unit,
    onClose: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val options = listOf(
        Triple("Aujourd'hui", today, Icons.Rounded.Today),
        Triple("Demain", PtaskLogic.addDays(today, 1), Icons.Rounded.WbSunny),
        Triple("Dans 2 jours", PtaskLogic.addDays(today, 2), Icons.Rounded.Event),
        Triple("Lundi prochain", PtaskLogic.nextDow(1), Icons.Rounded.DateRange),
        Triple("Sans date", null, Icons.Rounded.Inbox)
    )
    var customDate by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            "Reporter ${taskIds.size} tâche${if (taskIds.size > 1) "s" else ""}",
            style = MaterialTheme.typography.titleLarge
        )
        options.forEach { (label, ds, icon) ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = cs.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth().clickable { onMove(taskIds, ds); onClose() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(icon, contentDescription = null, tint = cs.primary)
                    Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    if (ds != null) Text(PtaskLogic.fmtDate(ds), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
            }
        }
        DatePickerField(dateStr = customDate, label = "Choisir une autre date", onDatePicked = {
            if (it != null) { onMove(taskIds, it); onClose() }
        }, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun FocusPickerSheetContent(
    state: PtaskUiState,
    dateStr: String,
    onSave: (String, Set<String>) -> Unit,
    onClose: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val candidates = remember(state.tasks, dateStr) {
        state.tasks.filter { !it.done }.sortedWith(
            compareByDescending<TaskItem> { it.focusDate == dateStr }
                .thenByDescending { it.due == dateStr }
                .thenByDescending { it.priority }
        )
    }
    var selected by remember(dateStr) {
        mutableStateOf(state.tasks.filter { it.focusDate == dateStr && !it.done }.map { it.id }.toSet())
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Essentiel · ${PtaskLogic.fmtDate(dateStr)}", style = MaterialTheme.typography.titleLarge)
        Text("Sélectionne jusqu'à 3 tâches prioritaires (${selected.size}/3).", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        Column(modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            candidates.forEach { t ->
                val isSel = selected.contains(t.id)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSel) cs.primaryContainer else cs.surfaceContainerLow,
                    border = if (isSel) BorderStroke(1.5.dp, cs.primary) else null,
                    modifier = Modifier.fillMaxWidth().clickable {
                        val next = selected.toMutableSet()
                        if (isSel) next.remove(t.id) else if (next.size < 3) next.add(t.id)
                        selected = next
                    }
                ) {
                    Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(
                            if (isSel) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            contentDescription = null,
                            tint = if (isSel) Color(0xFFD99A00) else cs.onSurfaceVariant
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(t.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (t.due != null) Text(PtaskLogic.fmtDate(t.due), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        Button(
            onClick = { onSave(dateStr, selected); onClose() },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) { Text("Valider mon essentiel") }
    }
}

@Composable
fun PlaceTaskSheetContent(
    state: PtaskUiState,
    taskId: String,
    dateStr: String,
    onPlace: (String, String, String) -> Unit,
    onClose: () -> Unit
) {
    val task = state.tasks.firstOrNull { it.id == taskId } ?: return
    val slots = remember(state.tasks, dateStr, taskId, state.settings) {
        PtaskLogic.suggestSlots(state.tasks, dateStr, task, state.settings)
    }
    var picked by remember { mutableStateOf(task.time ?: slots.firstOrNull() ?: "09:00") }
    val cs = MaterialTheme.colorScheme

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Placer la tâche", style = MaterialTheme.typography.titleLarge)
        Text(task.title, style = MaterialTheme.typography.titleMedium, color = cs.primary)
        if (slots.isNotEmpty()) {
            SheetLabel("Créneaux libres conseillés")
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                slots.forEach { s ->
                    FilterChip(selected = picked == s, onClick = { picked = s }, label = { Text(s) })
                }
            }
        }
        SheetLabel("Ou choisir une heure")
        TimePickerField(timeStr = picked, label = "Heure", onTimePicked = { if (it != null) picked = it }, modifier = Modifier.fillMaxWidth())
        Button(
            onClick = { onPlace(taskId, dateStr, picked); onClose() },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) { Text("Placer à $picked") }
    }
}

@Composable
fun LockedMomentSheetContent(kind: String, onClose: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val isEvening = kind == "evening"
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(shape = CircleShape, color = cs.primaryContainer, modifier = Modifier.size(64.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(if (isEvening) Icons.Rounded.DarkMode else Icons.Rounded.AutoFixHigh, contentDescription = null, tint = cs.onPrimaryContainer, modifier = Modifier.size(30.dp))
            }
        }
        Text(if (isEvening) "Rendez-vous ce soir" else "Rendez-vous dimanche", style = MaterialTheme.typography.titleLarge)
        Text(
            if (isEvening) "Le bilan du soir s'ouvre à ${PtaskLogic.EVENING_HOUR}:00 pour te laisser profiter pleinement de ta journée."
            else "Le rituel du dimanche est réservé au dimanche (${PtaskLogic.untilSunday()}) pour préparer sereinement la semaine suivante.",
            style = MaterialTheme.typography.bodyMedium,
            color = cs.onSurfaceVariant
        )
        Button(onClick = onClose, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(48.dp)) {
            Text("Compris")
        }
    }
}

@Composable
fun NewsSheetContent(onClose: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Nouveautés Ptask", style = MaterialTheme.typography.titleLarge)
        PtaskConstants.NEWS.forEach { ver ->
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(shape = RoundedCornerShape(8.dp), color = cs.primaryContainer) {
                        Text("v${ver.version}", style = MaterialTheme.typography.labelSmall, color = cs.onPrimaryContainer, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                    }
                    Text(ver.title, style = MaterialTheme.typography.titleSmall)
                }
                ver.items.forEach { item ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                        Icon(item.icon, contentDescription = null, tint = cs.primary, modifier = Modifier.size(20.dp).padding(top = 2.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                            Text(item.desc, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                    }
                }
            }
            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.5f))
        }
        Button(onClick = onClose, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(48.dp)) {
            Text("Super !")
        }
    }
}

@Composable
fun AboutSheetContent(onOpenNews: () -> Unit, onClose: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(shape = RoundedCornerShape(20.dp), color = cs.primaryContainer, modifier = Modifier.size(64.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = cs.onPrimaryContainer, modifier = Modifier.size(34.dp))
            }
        }
        Text("Ptask", style = MaterialTheme.typography.headlineSmall)
        Text("Version ${PtaskConstants.APP_VERSION} · Android", style = MaterialTheme.typography.labelMedium, color = cs.primary)
        Text(
            "Organise tes journées, tes habitudes et tes objectifs en toute sérénité. Tes données restent stockées localement sur ton appareil.",
            style = MaterialTheme.typography.bodyMedium,
            color = cs.onSurfaceVariant
        )
        OutlinedButton(onClick = onOpenNews, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(48.dp)) {
            Text("Voir les nouveautés")
        }
        Button(onClick = onClose, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(48.dp)) {
            Text("Fermer")
        }
    }
}
