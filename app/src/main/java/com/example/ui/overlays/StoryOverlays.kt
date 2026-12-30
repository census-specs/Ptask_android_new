package com.example.ui.overlays

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.PtaskUiState
import com.example.ui.components.ProgressRing
import com.example.ui.components.StoryBackdrop
import com.example.ui.components.StoryKind
import com.example.ui.theme.parseHexColor
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun MyDayOverlay(
    state: PtaskUiState,
    shortName: String,
    onQuickAddToday: (String) -> Unit,
    onToggleTask: (String) -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }
    val today = state.todayKey
    val todayTasks = remember(state.tasks, today) {
        state.tasks.filter { it.due == today || (it.focusDate == today && !it.done) }
            .distinctBy { it.id }
            .sortedWith(compareBy<TaskItem> { it.done }.thenByDescending { it.focusDate == today }.then(PtaskLogic.byTimeComparator()))
    }
    var draft by remember { mutableStateOf("") }

    StoryBackdrop(kind = StoryKind.DAY, totalSteps = 1, currentStep = 0, onClose = onClose) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (shortName.isNotBlank()) "Bonjour $shortName" else "Ma journée",
                style = MaterialTheme.typography.displaySmall.copy(color = Color.White)
            )
            Text(
                text = PtaskLogic.capFirst(PtaskLogic.fmtTodayHeader()),
                style = MaterialTheme.typography.bodyLarge.copy(color = Color.White.copy(alpha = 0.85f))
            )

            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (todayTasks.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White.copy(alpha = 0.16f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Aucune tâche prévue aujourd'hui. Profite de cette journée libre ou ajoute une priorité ci-dessous.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                } else {
                    todayTasks.forEach { t ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color.White.copy(alpha = if (t.done) 0.12f else 0.22f),
                            modifier = Modifier.fillMaxWidth().clickable { onToggleTask(t.id) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    if (t.done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = "Terminer",
                                    tint = Color.White
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(t.title, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 2)
                                    val sub = listOfNotNull(t.time, PtaskLogic.fmtDur(t.dur).ifEmpty { null }).joinToString(" · ")
                                    if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f))
                                }
                                if (t.focusDate == today) {
                                    Icon(Icons.Rounded.Star, contentDescription = null, tint = Color(0xFFFFD54F), modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Quick add inside My Day
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text("Ajouter pour aujourd'hui…", color = Color.White.copy(alpha = 0.7f)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color.White,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.5f),
                        cursorColor = Color.White
                    ),
                    modifier = Modifier.weight(1f)
                )
                FilledIconButton(
                    onClick = { if (draft.isNotBlank()) { onQuickAddToday(draft); draft = "" } },
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.White, contentColor = Color(0xFF6B53A8)),
                    modifier = Modifier.size(50.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Ajouter")
                }
            }

            Button(
                onClick = onClose,
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF6B53A8)),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().height(54.dp)
            ) {
                Text("Se lancer", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
fun EveningReviewOverlay(
    state: PtaskUiState,
    onMoveTasks: (List<String>, String?) -> Unit,
    onSaveReview: (String, Int, String) -> Unit,
    onPickTomorrowFocus: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }
    val today = state.todayKey
    val tomorrow = PtaskLogic.addDays(today, 1)
    val last7 = remember(today) { PtaskLogic.last7(today) }
    val doneToday = remember(state.tasks, today) { state.tasks.count { it.done && it.doneAt == today } }
    val leftToday = remember(state.tasks, today) { state.tasks.filter { !it.done && it.due != null && it.due <= today } }
    val totalToday = doneToday + leftToday.size
    val pct = if (totalToday > 0) (doneToday.toDouble() / totalToday * 100).roundToInt() else 100
    val habitsToday = remember(state.habits, today) { state.habits.filter { PtaskLogic.isSched(it, today) } }

    val existingRev = state.reviews[today]
    var step by remember { mutableStateOf(0) }
    var emoji by remember { mutableStateOf(existingRev?.emoji ?: "") }
    var note by remember { mutableStateOf(existingRev?.note ?: "") }
    val totalSteps = 5

    StoryBackdrop(kind = StoryKind.EVENING, totalSteps = totalSteps, currentStep = step, onClose = onClose) {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 14.dp)) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                AnimatedContent(
                    targetState = step,
                    transitionSpec = { (slideInHorizontally { it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 3 } + fadeOut()) },
                    label = "evening_step"
                ) { s ->
                    Column(
                        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        when (s) {
                            0 -> {
                                Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = Color(0xFFFFD580), modifier = Modifier.size(64.dp))
                                Text("Bilan du soir", style = MaterialTheme.typography.displaySmall, color = Color.White, textAlign = TextAlign.Center)
                                Text("Prenons un instant calme pour fermer la journée et préparer demain en douceur.", style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.85f), textAlign = TextAlign.Center)
                            }
                            1 -> {
                                Text("Tes tâches du jour", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                                ProgressRing(
                                    percent = pct,
                                    size = 140.dp,
                                    strokeWidth = 12.dp,
                                    trackColor = Color.White.copy(alpha = 0.2f),
                                    progressColor = Color(0xFF9F8CFF)
                                ) {
                                    Text("$pct%", style = MaterialTheme.typography.displaySmall, color = Color.White)
                                }
                                Text("$doneToday terminée${if (doneToday > 1) "s" else ""} sur $totalToday", style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.9f))
                            }
                            2 -> {
                                Text("Tes habitudes", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                                if (habitsToday.isEmpty()) {
                                    Text("Aucune habitude prévue aujourd'hui.", color = Color.White.copy(alpha = 0.8f))
                                } else {
                                    habitsToday.forEach { h ->
                                        val ok = h.days[today] == true
                                        Surface(shape = RoundedCornerShape(16.dp), color = Color.White.copy(alpha = if (ok) 0.22f else 0.1f), modifier = Modifier.fillMaxWidth()) {
                                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                                Icon(if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, contentDescription = null, tint = if (ok) Color(0xFF7ED9A4) else Color.White.copy(alpha = 0.6f))
                                                Text(h.name, style = MaterialTheme.typography.titleSmall, color = Color.White, modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }
                            3 -> {
                                Text("Ta semaine en un coup d'œil", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                                val counts = last7.map { d -> d to state.tasks.count { it.done && it.doneAt == d } }
                                val maxC = max(1, counts.maxOf { it.second })
                                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
                                    counts.forEach { (d, c) ->
                                        val frac = if (c == 0) 0.08f else (c.toFloat() / maxC).coerceIn(0.12f, 1f)
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(c.toString(), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
                                            Box(modifier = Modifier.width(24.dp).height(110.dp).clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.12f)), contentAlignment = Alignment.BottomCenter) {
                                                Box(modifier = Modifier.fillMaxWidth().fillMaxHeight(frac).clip(RoundedCornerShape(8.dp)).background(if (d == today) Color(0xFFFFD580) else Color(0xFF9F8CFF)))
                                            }
                                            Text(PtaskConstants.DOW_TWO[PtaskLogic.dow(d)], style = MaterialTheme.typography.labelSmall, color = Color.White)
                                        }
                                    }
                                }
                                if (leftToday.isNotEmpty()) {
                                    OutlinedButton(
                                        onClick = { onMoveTasks(leftToday.map { it.id }, tomorrow) },
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.7f)),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                                    ) {
                                        Text("Reporter les ${leftToday.size} restantes à demain")
                                    }
                                }
                            }
                            4 -> {
                                val selectedMood = PtaskConstants.moodFor(emoji)
                                Text("Comment s'est passée ta journée ?", style = MaterialTheme.typography.headlineSmall, color = Color.White, textAlign = TextAlign.Center)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    PtaskConstants.DAY_MOODS.forEach { dm ->
                                        val sel = selectedMood?.key == dm.key
                                        val accent = parseHexColor(dm.accentHex)
                                        Surface(
                                            shape = CircleShape,
                                            color = if (sel) Color.White else Color.White.copy(alpha = 0.14f),
                                            border = if (sel) BorderStroke(2.dp, accent) else null,
                                            modifier = Modifier.size(54.dp).clickable { emoji = dm.key }
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    painter = painterResource(dm.iconRes),
                                                    contentDescription = dm.label,
                                                    tint = if (sel) accent else Color.White.copy(alpha = 0.92f),
                                                    modifier = Modifier.size(28.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                if (selectedMood != null) {
                                    Text(
                                        text = selectedMood.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White.copy(alpha = 0.9f)
                                    )
                                }
                                OutlinedTextField(
                                    value = note,
                                    onValueChange = { note = it },
                                    placeholder = { Text("Une pensée, une fierté, une note…", color = Color.White.copy(alpha = 0.6f)) },
                                    minLines = 3,
                                    shape = RoundedCornerShape(18.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White,
                                        focusedBorderColor = Color.White,
                                        unfocusedBorderColor = Color.White.copy(alpha = 0.45f),
                                        cursorColor = Color.White
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (step > 0) {
                    OutlinedButton(
                        onClick = { step-- },
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.5f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f).height(52.dp)
                    ) { Text("Retour") }
                }
                Button(
                    onClick = {
                        if (step < totalSteps - 1) step++
                        else {
                            val mood = PtaskConstants.MOOD_SCORES[emoji] ?: if (note.isNotBlank()) 2 else 0
                            onSaveReview(emoji, mood, note)
                            onClose()
                            onPickTomorrowFocus()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF1F1D4A)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1.4f).height(52.dp)
                ) {
                    Text(if (step < totalSteps - 1) "Suivant" else "Enregistrer")
                }
            }
        }
    }
}

@Composable
fun SundayRitualOverlay(
    state: PtaskUiState,
    onSpreadOverdue: (List<String>) -> Unit,
    onBalanceWeek: (List<String>) -> List<TaskItem>,
    onRestoreSnapshot: (List<TaskItem>) -> Unit,
    onSaveRitual: (String, String, Set<String>) -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }
    val today = state.todayKey
    val weekStart = remember(today) { PtaskLogic.weekStart(today) }
    val weekDays = remember(weekStart) { (0..6).map { PtaskLogic.addDays(weekStart, it) } }
    val last7 = remember(today) { PtaskLogic.last7(today) }
    val overdue = remember(state.tasks, today) { PtaskLogic.overdue(state.tasks, today) }
    val doneLast7 = remember(state.tasks, last7) { state.tasks.count { it.done && it.doneAt != null && last7.contains(it.doneAt) } }

    var step by remember { mutableStateOf(0) }
    var balanceSnapshot by remember { mutableStateOf<List<TaskItem>?>(null) }
    var intent by remember { mutableStateOf(state.reviews[weekStart]?.intent.orEmpty()) }
    var monTop by remember { mutableStateOf(state.tasks.filter { it.focusDate == weekStart && !it.done }.map { it.id }.toSet()) }
    val totalSteps = 5

    StoryBackdrop(kind = StoryKind.RITUAL, totalSteps = totalSteps, currentStep = step, onClose = onClose) {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 14.dp)) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                AnimatedContent(
                    targetState = step,
                    transitionSpec = { (slideInHorizontally { it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 3 } + fadeOut()) },
                    label = "ritual_step"
                ) { s ->
                    Column(
                        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        when (s) {
                            0 -> {
                                Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = Color(0xFF9DF2BD), modifier = Modifier.size(64.dp))
                                Text("Rituel du dimanche", style = MaterialTheme.typography.displaySmall, color = Color.White, textAlign = TextAlign.Center)
                                Text("Prépare une semaine claire, équilibrée et alignée sur ce qui compte.", style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.85f), textAlign = TextAlign.Center)
                            }
                            1 -> {
                                Text("Ta semaine passée", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                                Surface(shape = RoundedCornerShape(22.dp), color = Color.White.copy(alpha = 0.16f), modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("$doneLast7", style = MaterialTheme.typography.displaySmall.copy(fontSize = 48.sp), color = Color.White)
                                        Text("tâches terminées ces 7 derniers jours", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f))
                                    }
                                }
                            }
                            2 -> {
                                Text("Trier tes retards", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                                if (overdue.isEmpty()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF9DF2BD), modifier = Modifier.size(22.dp))
                                        Text("Bravo ! Aucune tâche en retard", style = MaterialTheme.typography.titleMedium, color = Color(0xFF9DF2BD))
                                    }
                                } else {
                                    Text("${overdue.size} tâche${if (overdue.size > 1) "s" else ""} en retard à replanifier.", color = Color.White.copy(alpha = 0.85f))
                                    Button(
                                        onClick = { onSpreadOverdue(weekDays) },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF153B34))
                                    ) {
                                        Text("Répartir sur la semaine")
                                    }
                                }
                            }
                            3 -> {
                                Text("Équilibrer la semaine", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                                val loads = weekDays.map { d -> d to PtaskLogic.loadOf(state.tasks, d, state.settings) }
                                val maxC = max(1, max(state.settings.maxDaily, loads.maxOf { it.second.count }))
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    loads.forEach { (d, ld) ->
                                        val frac = if (ld.count == 0) 0.08f else (ld.count.toFloat() / maxC).coerceIn(0.14f, 1f)
                                        val barColor = when (ld.state) {
                                            LoadState.OVER -> Color(0xFFFFB4AB)
                                            LoadState.WARN -> Color(0xFFFFD580)
                                            LoadState.OK -> Color(0xFF9DF2BD)
                                        }
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Text("${ld.count}", color = barColor, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall)
                                            Box(
                                                modifier = Modifier
                                                    .width(24.dp)
                                                    .height(92.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(Color.White.copy(alpha = 0.14f)),
                                                contentAlignment = Alignment.BottomCenter
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .fillMaxHeight(frac)
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(barColor)
                                                )
                                            }
                                            Text(PtaskConstants.DOW_TWO[PtaskLogic.dow(d)], style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
                                        }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = { balanceSnapshot = onBalanceWeek(weekDays) },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF153B34))
                                    ) { Text("Équilibrer auto") }
                                    if (balanceSnapshot != null) {
                                        OutlinedButton(
                                            onClick = {
                                                balanceSnapshot?.let(onRestoreSnapshot)
                                                balanceSnapshot = null
                                            },
                                            border = BorderStroke(1.dp, Color.White),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                                        ) { Text("Annuler") }
                                    }
                                }
                            }
                            4 -> {
                                Text("Ton intention de la semaine", style = MaterialTheme.typography.headlineSmall, color = Color.White, textAlign = TextAlign.Center)
                                OutlinedTextField(
                                    value = intent,
                                    onValueChange = { intent = it },
                                    placeholder = { Text("Ex. Avancer calmement sur le projet X", color = Color.White.copy(alpha = 0.6f)) },
                                    singleLine = false,
                                    minLines = 2,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White,
                                        focusedBorderColor = Color.White,
                                        unfocusedBorderColor = Color.White.copy(alpha = 0.5f),
                                        cursorColor = Color.White
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text("Top 3 pour lundi (${monTop.size}/3)", style = MaterialTheme.typography.titleSmall, color = Color.White)
                                val candidates = remember(state.tasks, weekStart) {
                                    state.tasks.filter { !it.done }
                                        .sortedWith(
                                            compareByDescending<TaskItem> { it.focusDate == weekStart }
                                                .thenByDescending { it.due == weekStart }
                                                .thenByDescending { it.priority }
                                                .thenBy { it.due ?: "9999" }
                                        )
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 260.dp)
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    candidates.forEach { t ->
                                        val sel = monTop.contains(t.id)
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (sel) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.12f),
                                            modifier = Modifier.fillMaxWidth().clickable {
                                                val next = monTop.toMutableSet()
                                                if (sel) next.remove(t.id) else if (next.size < 3) next.add(t.id)
                                                monTop = next
                                            }
                                        ) {
                                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Icon(if (sel) Icons.Rounded.Star else Icons.Rounded.StarOutline, contentDescription = null, tint = if (sel) Color(0xFFFFD54F) else Color.White.copy(alpha = 0.7f))
                                                Text(t.title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                                if (t.due != null) {
                                                    Text(PtaskLogic.fmtDate(t.due), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (step > 0) {
                    OutlinedButton(
                        onClick = { step-- },
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.5f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f).height(52.dp)
                    ) { Text("Retour") }
                }
                Button(
                    onClick = {
                        if (step < totalSteps - 1) step++
                        else {
                            onSaveRitual(weekStart, intent, monTop)
                            onClose()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF153B34)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1.4f).height(52.dp)
                ) {
                    Text(if (step < totalSteps - 1) "Suivant" else "Terminer")
                }
            }
        }
    }
}
