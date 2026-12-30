package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.PtaskUiState
import com.example.ui.components.*
import com.example.ui.theme.LocalPtaskColors
import com.example.ui.theme.parseHexColor
import java.util.Calendar

@Composable
fun CalendarScreen(
    state: PtaskUiState,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDay: (String) -> Unit,
    onAddTaskForDay: (String) -> Unit,
    onToggleTaskDone: (String) -> Unit,
    onEditTask: (String) -> Unit,
    onToggleTaskExpanded: (String) -> Unit,
    onStartFocus: (String) -> Unit,
    onToggleStar: (String) -> Unit,
    onOpenSnooze: (List<String>) -> Unit,
    onToggleSub: (String, String) -> Unit,
    onAddSub: (String, String) -> Unit,
    onEditSub: (String, String, String) -> Unit,
    onDeleteSub: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val view = LocalView.current
    val extra = LocalPtaskColors.current
    val today = state.todayKey
    val groupsMap = remember(state.groups) { state.groups.associateBy { it.id } }
    val goalsMap = remember(state.goals) { state.goals.associateBy { it.id } }

    val (leadingEmpty, daysInMonth) = remember(state.calYear, state.calMonth) {
        val cal = Calendar.getInstance().apply {
            clear()
            set(state.calYear, state.calMonth, 1, 12, 0, 0)
        }
        val dow0 = cal.get(Calendar.DAY_OF_WEEK) - 1 // 0=Dim..6=Sam
        val monIndex = if (dow0 == 0) 6 else dow0 - 1
        monIndex to cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    val selTasks = remember(state.tasks, state.calSel) {
        state.tasks.filter { it.due == state.calSel }.sortedWith(compareBy<TaskItem> { it.done }.then(PtaskLogic.byTimeComparator()))
    }
    val selLoad = remember(state.tasks, state.calSel, state.settings) {
        PtaskLogic.loadOf(state.tasks, state.calSel, state.settings)
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Monthly Calendar Card
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = cs.surfaceContainerLow,
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = { view.ptaskNavTick(); onPrevMonth() }, modifier = Modifier.testTag("cal_prev")) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Mois précédent")
                    }
                    Text(
                        text = PtaskLogic.capFirst(PtaskLogic.fmtMonthYear(state.calYear, state.calMonth)),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    IconButton(onClick = { view.ptaskNavTick(); onNextMonth() }, modifier = Modifier.testTag("cal_next")) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Mois suivant")
                    }
                }

                // Weekday headers (Lun..Dim)
                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("L", "M", "M", "J", "V", "S", "D").forEach { d ->
                        Text(
                            text = d,
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Day cells grid
                val totalCells = leadingEmpty + daysInMonth
                val rows = (totalCells + 6) / 7
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (r in 0 until rows) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            for (c in 0 until 7) {
                                val cellIdx = r * 7 + c
                                val dayNum = cellIdx - leadingEmpty + 1
                                if (dayNum !in 1..daysInMonth) {
                                    Spacer(Modifier.weight(1f).height(48.dp))
                                } else {
                                    val ds = "${state.calYear}-${PtaskLogic.pad(state.calMonth + 1)}-${PtaskLogic.pad(dayNum)}"
                                    val dayTasks = state.tasks.filter { it.due == ds }
                                    val openTasks = dayTasks.filter { !it.done }
                                    val ld = PtaskLogic.loadOf(state.tasks, ds, state.settings)
                                    val isSel = ds == state.calSel
                                    val isToday = ds == today

                                    val cellBg = when {
                                        isSel -> cs.primary
                                        ld.state == LoadState.OVER -> cs.errorContainer.copy(alpha = 0.7f)
                                        ld.state == LoadState.WARN -> extra.warnBg.copy(alpha = 0.55f)
                                        else -> Color.Transparent
                                    }
                                    val txtColor = when {
                                        isSel -> cs.onPrimary
                                        isToday -> cs.primary
                                        else -> cs.onSurface
                                    }
                                    val dots = openTasks.take(3).map { t ->
                                        if (isSel) cs.onPrimary else (t.groupId?.let { groupsMap[it]?.color }?.let { parseHexColor(it) } ?: cs.primary)
                                    }

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(cellBg)
                                            .then(
                                                if (isToday && !isSel) Modifier.border(1.5.dp, cs.primary, RoundedCornerShape(14.dp))
                                                else Modifier
                                            )
                                            .clickable { view.ptaskNavTick(); onSelectDay(ds) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = dayNum.toString(),
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontWeight = if (isToday || isSel) FontWeight.ExtraBold else FontWeight.Medium
                                                ),
                                                color = txtColor
                                            )
                                            if (dots.isNotEmpty()) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                                    dots.forEach { dotColor ->
                                                        Box(Modifier.size(5.dp).clip(CircleShape).background(dotColor))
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
            }
        }

        // Selected Day header + load pill
        SectionHeader(
            title = PtaskLogic.capFirst(PtaskLogic.fmtLong(state.calSel)),
            trailing = { LoadPill(load = selLoad, settings = state.settings, mini = true) }
        )

        if (selTasks.isEmpty()) {
            EmptyState(
                icon = Icons.Rounded.CalendarMonth,
                title = "Journée libre",
                message = "Aucune tâche prévue pour cette date.",
                actionLabel = "Ajouter une tâche",
                onAction = { onAddTaskForDay(state.calSel) }
            )
        } else {
            selTasks.forEach { task ->
                TaskCard(
                    task = task,
                    group = task.groupId?.let { groupsMap[it] },
                    goal = task.goalId?.let { goalsMap[it] },
                    isExpanded = state.expandedTaskIds.contains(task.id),
                    onToggleDone = { onToggleTaskDone(task.id) },
                    onTapBody = { if (task.subtasks.isNotEmpty()) onToggleTaskExpanded(task.id) else onEditTask(task.id) },
                    onOpenEdit = { onEditTask(task.id) },
                    onFocusStart = { onStartFocus(task.id) },
                    onToggleStar = { onToggleStar(task.id) },
                    onSnooze = { onOpenSnooze(listOf(task.id)) },
                    onToggleSub = { onToggleSub(task.id, it) },
                    onAddSub = { onAddSub(task.id, it) },
                    onEditSub = { sid, txt -> onEditSub(task.id, sid, txt) },
                    onDeleteSub = { onDeleteSub(task.id, it) }
                )
            }
            OutlinedButton(
                onClick = { onAddTaskForDay(state.calSel) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Ajouter ce jour")
            }
        }
    }
}
