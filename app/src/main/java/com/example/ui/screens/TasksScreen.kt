package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.PtaskUiState
import com.example.ui.components.*
import com.example.ui.theme.LocalPtaskColors
import com.example.ui.theme.parseHexColor
import kotlin.math.roundToInt

@Composable
fun TasksScreen(
    state: PtaskUiState,
    sharedEntries: List<SharedTaskEntry>,
    onQuickAdd: (String) -> Unit,
    onOpenMyDay: () -> Unit,
    onOpenEveningReview: () -> Unit,
    onOpenSundayRitual: () -> Unit,
    onOpenFocusPicker: (String) -> Unit,
    onOpenSnooze: (List<String>) -> Unit,
    onOpenTaskEditor: (String?, String?, String?) -> Unit,
    onToggleTaskDone: (String) -> Unit,
    onToggleTaskExpanded: (String) -> Unit,
    onStartFocus: (String) -> Unit,
    onToggleStar: (String) -> Unit,
    onToggleSub: (String, String) -> Unit,
    onAddSub: (String, String) -> Unit,
    onEditSub: (String, String, String) -> Unit,
    onDeleteSub: (String, String) -> Unit,
    onToggleInbox: () -> Unit,
    onToggleOldDone: () -> Unit,
    onToggleHabitToday: (String) -> Unit,
    onEditHabit: (String) -> Unit,
    onOpenSharedGoal: (String) -> Unit,
    onStepDay: (Int) -> Unit,
    onGoTodayTimeline: () -> Unit,
    onPlanDay: () -> Unit,
    onOpenPlace: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val view = LocalView.current
    val today = state.todayKey
    val groupsMap = remember(state.groups) { state.groups.associateBy { it.id } }
    val goalsMap = remember(state.goals) { state.goals.associateBy { it.id } }

    val q = state.query.trim().lowercase()
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Search results mode
        if (q.isNotEmpty()) {
            val hits = remember(state.tasks, q, groupsMap, goalsMap) {
                state.tasks.filter { x ->
                    val hay = buildString {
                        append(x.title).append(' ').append(x.notes).append(' ')
                        append(groupsMap[x.groupId]?.name.orEmpty()).append(' ')
                        append(goalsMap[x.goalId]?.name.orEmpty()).append(' ')
                        x.subtasks.forEach { append(it.title).append(' ') }
                    }.lowercase()
                    hay.contains(q)
                }.sortedWith(compareBy<TaskItem> { it.done }.then(PtaskLogic.byDueComparator()))
            }
            SectionHeader(title = "Résultats pour « ${state.query.trim()} »", countText = hits.size.toString())
            if (hits.isEmpty()) {
                EmptyState(Icons.Rounded.SearchOff, "Aucun résultat", "Essaie avec un autre mot-clé.")
            } else {
                hits.forEach { task ->
                    TaskCardItem(
                        task = task,
                        groupsMap = groupsMap,
                        goalsMap = goalsMap,
                        isExpanded = state.expandedTaskIds.contains(task.id),
                        onToggleDone = { onToggleTaskDone(task.id) },
                        onTapBody = { if (task.subtasks.isNotEmpty()) onToggleTaskExpanded(task.id) else onOpenTaskEditor(task.id, null, null) },
                        onOpenEdit = { onOpenTaskEditor(task.id, null, null) },
                        onFocusStart = { onStartFocus(task.id) },
                        onToggleStar = { onToggleStar(task.id) },
                        onSnooze = { onOpenSnooze(listOf(task.id)) },
                        onToggleSub = { onToggleSub(task.id, it) },
                        onAddSub = { onAddSub(task.id, it) },
                        onEditSub = { sid, txt -> onEditSub(task.id, sid, txt) },
                        onDeleteSub = { onDeleteSub(task.id, it) }
                    )
                }
            }
            return@Column
        }

        when (state.filter) {
            TaskFilter.DAY -> {
                DayTimelineView(
                    ds = state.dayDs,
                    tasks = state.tasks,
                    groups = state.groups,
                    settings = state.settings,
                    onStepDay = { view.ptaskNavTick(); onStepDay(it) },
                    onGoToday = { view.ptaskNavTick(); onGoTodayTimeline() },
                    onPlanDay = { view.ptaskActionTap(); onPlanDay() },
                    onOpenPlace = { view.ptaskActionTap(); onOpenPlace(it) },
                    onToggleDone = onToggleTaskDone,
                    onEditTask = { view.ptaskActionTap(); onOpenTaskEditor(it, null, null) },
                    onCreateAtTime = { ds, time -> view.ptaskActionTap(); onOpenTaskEditor(null, ds, time) }
                )
            }

            TaskFilter.TODAY -> {
                val overdue = remember(state.tasks, today) { PtaskLogic.overdue(state.tasks, today).sortedWith(PtaskLogic.byDueComparator()) }
                val todayOpen = remember(state.tasks, today) { state.tasks.filter { !it.done && it.due == today }.sortedWith(PtaskLogic.byTimeComparator()) }
                val doneToday = remember(state.tasks, today) { state.tasks.filter { it.done && it.doneAt == today } }
                val inbox = remember(state.tasks) { state.tasks.filter { !it.done && it.due == null }.sortedByDescending { it.priority } }
                val focusTasks = remember(state.tasks, today) { state.tasks.filter { it.focusDate == today }.sortedWith(compareBy<TaskItem> { it.done }.then(PtaskLogic.byTimeComparator())) }
                val todayHabits = remember(state.habits, today) { state.habits.filter { PtaskLogic.isSched(it, today) } }
                val load = remember(state.tasks, today, state.settings) { PtaskLogic.loadOf(state.tasks, today, state.settings) }
                val suggest = remember(state.tasks, state.settings, load) { if (load.state == LoadState.OVER) PtaskLogic.suggestLighten(state.tasks, state.settings) else emptyList() }
                val tot = todayOpen.size + doneToday.size
                val pct = if (tot > 0) (doneToday.size.toDouble() / tot * 100).roundToInt() else 0

                // Hero Progress Card
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    shadowElevation = 3.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(cs.primaryContainer, cs.secondaryContainer)
                                )
                            )
                            .padding(20.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                ProgressRing(
                                    percent = pct,
                                    trackColor = if (LocalPtaskColors.current.isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.55f),
                                    progressColor = cs.primary
                                ) {
                                    Text("$pct%", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold), color = cs.onPrimaryContainer)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    val headline = when {
                                        tot == 0 -> "Journée libre"
                                        pct == 100 -> "Tout est accompli !"
                                        else -> "${doneToday.size} sur $tot faites"
                                    }
                                    val sub = when {
                                        tot == 0 -> "Ajoute ta première tâche ci-dessous"
                                        todayOpen.isEmpty() -> "Profite de ta journée"
                                        else -> "${todayOpen.size} restante${if (todayOpen.size > 1) "s" else ""}" +
                                            (if (overdue.isNotEmpty()) " · ${overdue.size} en retard" else "")
                                    }
                                    Text(headline, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold), color = cs.onPrimaryContainer)
                                    Text(sub, style = MaterialTheme.typography.bodySmall, color = cs.onPrimaryContainer.copy(alpha = 0.82f))
                                }
                            }
                            @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = cs.primary,
                                    shadowElevation = 2.dp,
                                    modifier = Modifier.clickable { view.ptaskActionTap(); onOpenMyDay() }.testTag("my_day_pill")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Rounded.WbSunny, contentDescription = null, tint = cs.onPrimary, modifier = Modifier.size(16.dp))
                                        Text("Ma journée", style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp), color = cs.onPrimary)
                                    }
                                }
                                LoadPill(load = load, settings = state.settings, onPrimaryCard = true)
                                if (suggest.isNotEmpty()) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = cs.error,
                                        modifier = Modifier.clickable { onOpenSnooze(suggest) }.testTag("lighten_button")
                                    ) {
                                        Text(
                                            text = "Reporter ${suggest.size} tâche${if (suggest.size > 1) "s" else ""}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = cs.onError,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Weekly intention card
                val weekIntent = state.reviews[PtaskLogic.curMonday(today)]?.intent.orEmpty()
                if (weekIntent.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = cs.surfaceContainerLow,
                        shadowElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = cs.primary, modifier = Modifier.size(20.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("CETTE SEMAINE", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = cs.primary)
                                Text(weekIntent, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = cs.onSurface)
                            }
                        }
                    }
                }

                // Sunday Ritual Banner
                if (PtaskLogic.ritualDue(state.reviews)) {
                    BannerCard(
                        icon = Icons.Rounded.AutoFixHigh,
                        text = "Rituel du dimanche · prépare une semaine sereine",
                        isErrorTone = false,
                        primaryActionLabel = "Commencer",
                        onPrimaryAction = onOpenSundayRitual
                    )
                }

                // Streak risk Banner
                val risk = remember(state.habits, state.settings, today) { PtaskLogic.streakRisk(state.habits, state.settings) }
                if (risk.isNotEmpty()) {
                    val top = risk.first()
                    BannerCard(
                        icon = Icons.Rounded.LocalFireDepartment,
                        text = "Série en danger : « ${top.habit.name} » (${top.streak} j)" + if (risk.size > 1) " et ${risk.size - 1} autre(s)" else "",
                        isErrorTone = false,
                        primaryActionLabel = "Marquer fait",
                        onPrimaryAction = { onToggleHabitToday(top.habit.id) }
                    )
                }

                // Overdue Banner
                if (overdue.isNotEmpty()) {
                    BannerCard(
                        icon = Icons.Rounded.History,
                        text = "${overdue.size} tâche${if (overdue.size > 1) "s" else ""} en retard",
                        isErrorTone = true,
                        primaryActionLabel = "Tout reporter",
                        onPrimaryAction = { onOpenSnooze(overdue.map { it.id }) }
                    )
                }

                // Evening Review Banner (only after 18:00 and not yet done)
                if (PtaskLogic.nowHour() >= PtaskLogic.EVENING_HOUR && !PtaskLogic.reviewDone(state.reviews, today)) {
                    BannerCard(
                        icon = Icons.Rounded.DarkMode,
                        text = "Prêt pour ton bilan du soir ?",
                        isErrorTone = false,
                        primaryActionLabel = "Faire le bilan",
                        onPrimaryAction = onOpenEveningReview
                    )
                }

                // Quick add bar
                QuickAddBar(
                    placeholder = "Ex. Appeler Paul demain 14h 30min !!",
                    onAdd = onQuickAdd
                )

                // Essentiel du jour (max 3)
                SectionHeader(
                    title = "Essentiel du jour",
                    countText = "${focusTasks.size}/3",
                    trailing = {
                        TextButton(
                            onClick = { onOpenFocusPicker(today) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.heightIn(min = 32.dp)
                        ) {
                            Text(if (focusTasks.isEmpty()) "Choisir" else "Modifier", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                )
                if (focusTasks.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = cs.surfaceContainer,
                        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth().clickable { onOpenFocusPicker(today) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.StarOutline, contentDescription = null, tint = cs.primary)
                            Text("Choisis jusqu'à 3 tâches qui comptent vraiment aujourd'hui", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                    }
                } else {
                    focusTasks.forEach { task ->
                        TaskCardItem(
                            task = task, groupsMap = groupsMap, goalsMap = goalsMap,
                            isExpanded = state.expandedTaskIds.contains(task.id),
                            hideTodayDate = true,
                            onToggleDone = { onToggleTaskDone(task.id) },
                            onTapBody = { if (task.subtasks.isNotEmpty()) onToggleTaskExpanded(task.id) else onOpenTaskEditor(task.id, null, null) },
                            onOpenEdit = { onOpenTaskEditor(task.id, null, null) },
                            onFocusStart = { onStartFocus(task.id) },
                            onToggleStar = { onToggleStar(task.id) },
                            onSnooze = { onOpenSnooze(listOf(task.id)) },
                            onToggleSub = { onToggleSub(task.id, it) },
                            onAddSub = { onAddSub(task.id, it) },
                            onEditSub = { sid, txt -> onEditSub(task.id, sid, txt) },
                            onDeleteSub = { onDeleteSub(task.id, it) }
                        )
                    }
                }

                // Overdue tasks section
                if (overdue.isNotEmpty()) {
                    SectionHeader(title = "En retard", countText = overdue.size.toString())
                    overdue.forEach { task ->
                        TaskCardItem(
                            task = task, groupsMap = groupsMap, goalsMap = goalsMap,
                            isExpanded = state.expandedTaskIds.contains(task.id),
                            onToggleDone = { onToggleTaskDone(task.id) },
                            onTapBody = { if (task.subtasks.isNotEmpty()) onToggleTaskExpanded(task.id) else onOpenTaskEditor(task.id, null, null) },
                            onOpenEdit = { onOpenTaskEditor(task.id, null, null) },
                            onFocusStart = { onStartFocus(task.id) },
                            onToggleStar = { onToggleStar(task.id) },
                            onSnooze = { onOpenSnooze(listOf(task.id)) },
                            onToggleSub = { onToggleSub(task.id, it) },
                            onAddSub = { onAddSub(task.id, it) },
                            onEditSub = { sid, txt -> onEditSub(task.id, sid, txt) },
                            onDeleteSub = { onDeleteSub(task.id, it) }
                        )
                    }
                }

                // Today's tasks
                val restToday = todayOpen.filterNot { it.focusDate == today }
                SectionHeader(title = "Aujourd'hui", countText = restToday.size.toString())
                if (restToday.isEmpty() && focusTasks.isEmpty() && overdue.isEmpty()) {
                    EmptyState(
                        icon = Icons.Rounded.TaskAlt,
                        title = "Tout est calme",
                        message = "Ajoute une tâche avec le champ rapide ou le bouton +."
                    )
                } else {
                    restToday.forEach { task ->
                        TaskCardItem(
                            task = task, groupsMap = groupsMap, goalsMap = goalsMap,
                            isExpanded = state.expandedTaskIds.contains(task.id),
                            hideTodayDate = true,
                            onToggleDone = { onToggleTaskDone(task.id) },
                            onTapBody = { if (task.subtasks.isNotEmpty()) onToggleTaskExpanded(task.id) else onOpenTaskEditor(task.id, null, null) },
                            onOpenEdit = { onOpenTaskEditor(task.id, null, null) },
                            onFocusStart = { onStartFocus(task.id) },
                            onToggleStar = { onToggleStar(task.id) },
                            onSnooze = { onOpenSnooze(listOf(task.id)) },
                            onToggleSub = { onToggleSub(task.id, it) },
                            onAddSub = { onAddSub(task.id, it) },
                            onEditSub = { sid, txt -> onEditSub(task.id, sid, txt) },
                            onDeleteSub = { onDeleteSub(task.id, it) }
                        )
                    }
                }

                // Collapsible Inbox
                if (inbox.isNotEmpty()) {
                    SectionHeader(
                        title = "Boîte de réception",
                        countText = inbox.size.toString(),
                        modifier = Modifier.clickable(onClick = onToggleInbox),
                        trailing = {
                            Icon(
                                if (state.inboxOpen) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (state.inboxOpen) "Replier" else "Déplier",
                                tint = cs.onSurfaceVariant
                            )
                        }
                    )
                    if (state.inboxOpen) {
                        inbox.forEach { task ->
                            TaskCardItem(
                                task = task, groupsMap = groupsMap, goalsMap = goalsMap,
                                isExpanded = state.expandedTaskIds.contains(task.id),
                                onToggleDone = { onToggleTaskDone(task.id) },
                                onTapBody = { if (task.subtasks.isNotEmpty()) onToggleTaskExpanded(task.id) else onOpenTaskEditor(task.id, null, null) },
                                onOpenEdit = { onOpenTaskEditor(task.id, null, null) },
                                onFocusStart = { onStartFocus(task.id) },
                                onToggleStar = { onToggleStar(task.id) },
                                onSnooze = { onOpenSnooze(listOf(task.id)) },
                                onToggleSub = { onToggleSub(task.id, it) },
                                onAddSub = { onAddSub(task.id, it) },
                                onEditSub = { sid, txt -> onEditSub(task.id, sid, txt) },
                                onDeleteSub = { onDeleteSub(task.id, it) }
                            )
                        }
                    }
                }

                // Shared Goals Tasks
                if (sharedEntries.isNotEmpty()) {
                    SectionHeader(title = "Objectifs partagés", countText = sharedEntries.size.toString())
                    sharedEntries.forEach { e ->
                        val gc = parseHexColor(e.goal.color)
                        val badge = when (e.kind) {
                            "val" -> "À valider" to cs.tertiaryContainer
                            "wait" -> "En attente" to cs.surfaceContainerHighest
                            else -> "À faire" to gc.copy(alpha = 0.16f)
                        }
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = cs.surfaceContainerLow,
                            shadowElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth().clickable { onOpenSharedGoal(e.goal.id) }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(Modifier.size(10.dp).clip(CircleShape).background(gc))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(e.task.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(e.goal.name, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                }
                                Surface(shape = RoundedCornerShape(8.dp), color = badge.second) {
                                    Text(badge.first, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                                }
                                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = cs.onSurfaceVariant)
                            }
                        }
                    }
                }

                // Today's Habits
                if (todayHabits.isNotEmpty()) {
                    SectionHeader(
                        title = "Habitudes du jour",
                        countText = "${todayHabits.count { it.days[today] == true }}/${todayHabits.size}"
                    )
                    todayHabits.forEach { h ->
                        HabitRowCard(
                            habit = h,
                            dayStr = today,
                            onToggle = { onToggleHabitToday(h.id) },
                            onClick = { onEditHabit(h.id) }
                        )
                    }
                }

                // Completed today
                if (doneToday.isNotEmpty()) {
                    SectionHeader(title = "Terminées aujourd'hui", countText = doneToday.size.toString())
                    doneToday.forEach { task ->
                        TaskCardItem(
                            task = task, groupsMap = groupsMap, goalsMap = goalsMap,
                            isExpanded = state.expandedTaskIds.contains(task.id),
                            hideTodayDate = true,
                            onToggleDone = { onToggleTaskDone(task.id) },
                            onTapBody = { onOpenTaskEditor(task.id, null, null) },
                            onOpenEdit = { onOpenTaskEditor(task.id, null, null) },
                            onFocusStart = { onStartFocus(task.id) },
                            onToggleStar = { onToggleStar(task.id) },
                            onSnooze = { onOpenSnooze(listOf(task.id)) },
                            onToggleSub = { onToggleSub(task.id, it) },
                            onAddSub = { onAddSub(task.id, it) },
                            onEditSub = { sid, txt -> onEditSub(task.id, sid, txt) },
                            onDeleteSub = { onDeleteSub(task.id, it) }
                        )
                    }
                }
            }

            TaskFilter.WEEK -> {
                QuickAddBar(placeholder = "Ajouter une tâche rapide…", onAdd = onQuickAdd)
                val days = remember(today) { PtaskLogic.next7(today) }
                days.forEach { d ->
                    val list = state.tasks.filter { !it.done && it.due == d }.sortedWith(PtaskLogic.byTimeComparator())
                    val load = PtaskLogic.loadOf(state.tasks, d, state.settings)
                    SectionHeader(
                        title = PtaskLogic.capFirst(PtaskLogic.fmtLong(d)),
                        trailing = { LoadPill(load = load, settings = state.settings, mini = true) }
                    )
                    if (list.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = cs.surfaceContainer,
                            modifier = Modifier.fillMaxWidth().clickable { onOpenTaskEditor(null, d, null) }
                        ) {
                            Text(
                                "Rien de prévu — toucher pour ajouter",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                        }
                    } else {
                        list.forEach { task ->
                            TaskCardItem(
                                task = task, groupsMap = groupsMap, goalsMap = goalsMap,
                                isExpanded = state.expandedTaskIds.contains(task.id),
                                onToggleDone = { onToggleTaskDone(task.id) },
                                onTapBody = { if (task.subtasks.isNotEmpty()) onToggleTaskExpanded(task.id) else onOpenTaskEditor(task.id, null, null) },
                                onOpenEdit = { onOpenTaskEditor(task.id, null, null) },
                                onFocusStart = { onStartFocus(task.id) },
                                onToggleStar = { onToggleStar(task.id) },
                                onSnooze = { onOpenSnooze(listOf(task.id)) },
                                onToggleSub = { onToggleSub(task.id, it) },
                                onAddSub = { onAddSub(task.id, it) },
                                onEditSub = { sid, txt -> onEditSub(task.id, sid, txt) },
                                onDeleteSub = { onDeleteSub(task.id, it) }
                            )
                        }
                    }
                }
            }

            TaskFilter.ALL -> {
                QuickAddBar(placeholder = "Ajouter dans toutes les tâches…", onAdd = onQuickAdd)
                val open = remember(state.tasks) { state.tasks.filter { !it.done }.sortedWith(PtaskLogic.byDueComparator()) }
                val done = remember(state.tasks) { state.tasks.filter { it.done }.sortedByDescending { it.doneAt.orEmpty() } }
                SectionHeader(title = "À faire", countText = open.size.toString())
                if (open.isEmpty()) {
                    EmptyState(Icons.Rounded.Inbox, "Aucune tâche", "Crée ta première tâche pour commencer.")
                } else {
                    open.forEach { task ->
                        TaskCardItem(
                            task = task, groupsMap = groupsMap, goalsMap = goalsMap,
                            isExpanded = state.expandedTaskIds.contains(task.id),
                            onToggleDone = { onToggleTaskDone(task.id) },
                            onTapBody = { if (task.subtasks.isNotEmpty()) onToggleTaskExpanded(task.id) else onOpenTaskEditor(task.id, null, null) },
                            onOpenEdit = { onOpenTaskEditor(task.id, null, null) },
                            onFocusStart = { onStartFocus(task.id) },
                            onToggleStar = { onToggleStar(task.id) },
                            onSnooze = { onOpenSnooze(listOf(task.id)) },
                            onToggleSub = { onToggleSub(task.id, it) },
                            onAddSub = { onAddSub(task.id, it) },
                            onEditSub = { sid, txt -> onEditSub(task.id, sid, txt) },
                            onDeleteSub = { onDeleteSub(task.id, it) }
                        )
                    }
                }
                if (done.isNotEmpty()) {
                    SectionHeader(
                        title = "Terminées",
                        countText = done.size.toString(),
                        modifier = Modifier.clickable(onClick = onToggleOldDone),
                        trailing = {
                            Icon(
                                if (state.showOldDone) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = cs.onSurfaceVariant
                            )
                        }
                    )
                    if (state.showOldDone) {
                        done.forEach { task ->
                            TaskCardItem(
                                task = task, groupsMap = groupsMap, goalsMap = goalsMap,
                                isExpanded = state.expandedTaskIds.contains(task.id),
                                onToggleDone = { onToggleTaskDone(task.id) },
                                onTapBody = { onOpenTaskEditor(task.id, null, null) },
                                onOpenEdit = { onOpenTaskEditor(task.id, null, null) },
                                onFocusStart = { onStartFocus(task.id) },
                                onToggleStar = { onToggleStar(task.id) },
                                onSnooze = { onOpenSnooze(listOf(task.id)) },
                                onToggleSub = { onToggleSub(task.id, it) },
                                onAddSub = { onAddSub(task.id, it) },
                                onEditSub = { sid, txt -> onEditSub(task.id, sid, txt) },
                                onDeleteSub = { onDeleteSub(task.id, it) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskCardItem(
    task: TaskItem,
    groupsMap: Map<String, GroupItem>,
    goalsMap: Map<String, GoalItem>,
    isExpanded: Boolean,
    hideTodayDate: Boolean = false,
    onToggleDone: () -> Unit,
    onTapBody: () -> Unit,
    onOpenEdit: () -> Unit,
    onFocusStart: () -> Unit,
    onToggleStar: () -> Unit,
    onSnooze: () -> Unit,
    onToggleSub: (String) -> Unit,
    onAddSub: (String) -> Unit,
    onEditSub: (String, String) -> Unit,
    onDeleteSub: (String) -> Unit
) {
    TaskCard(
        task = task,
        group = task.groupId?.let { groupsMap[it] },
        goal = task.goalId?.let { goalsMap[it] },
        isExpanded = isExpanded,
        hideTodayDate = hideTodayDate,
        onToggleDone = onToggleDone,
        onTapBody = onTapBody,
        onOpenEdit = onOpenEdit,
        onFocusStart = onFocusStart,
        onToggleStar = onToggleStar,
        onSnooze = onSnooze,
        onToggleSub = onToggleSub,
        onAddSub = onAddSub,
        onEditSub = onEditSub,
        onDeleteSub = onDeleteSub
    )
}
