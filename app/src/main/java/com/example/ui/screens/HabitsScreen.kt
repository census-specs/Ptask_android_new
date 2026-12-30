package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.PtaskUiState
import com.example.ui.components.EmptyState
import com.example.ui.theme.LocalPtaskColors
import com.example.ui.theme.parseHexColor

@Composable
fun HabitsScreen(
    state: PtaskUiState,
    onToggleHabitDay: (String, String) -> Unit,
    onEditHabit: (String) -> Unit,
    onCreateHabit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val extra = LocalPtaskColors.current
    val today = state.todayKey
    val days = remember(today) { PtaskLogic.last7(today) }
    val goalsMap = remember(state.goals) { state.goals.associateBy { it.id } }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (state.habits.isEmpty()) {
            EmptyState(
                icon = Icons.Rounded.Repeat,
                title = "Aucune habitude",
                message = "Crée une routine quotidienne ou hebdomadaire pour suivre ta régularité.",
                actionLabel = "Nouvelle habitude",
                onAction = onCreateHabit
            )
        } else {
            state.habits.forEach { h ->
                val color = parseHexColor(h.color)
                val streak = PtaskLogic.streakOf(h, today)
                val schedDays = days.filter { PtaskLogic.isSched(h, it) }
                val doneCount = schedDays.count { h.days[it] == true }
                val goal = h.goalId?.let { goalsMap[it] }

                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = cs.surfaceContainerLow,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth().clickable { onEditHabit(h.id) }
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(color.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(PtaskConstants.iconFor(h.icon), contentDescription = null, tint = color, modifier = Modifier.size(23.dp))
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(h.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(PtaskLogic.freqLabel(h), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (h.remind != null) {
                                        Text("· ${h.remind}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                    }
                                }
                                if (goal != null) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(PtaskConstants.iconFor(goal.icon), contentDescription = null, tint = parseHexColor(goal.color), modifier = Modifier.size(13.dp))
                                        Text(goal.name, style = MaterialTheme.typography.bodySmall, color = parseHexColor(goal.color))
                                    }
                                }
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Icon(
                                        Icons.Rounded.LocalFireDepartment,
                                        contentDescription = null,
                                        tint = if (streak >= 3) extra.prioMed else cs.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "$streak j",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (streak >= 3) extra.prioMed else cs.onSurface
                                    )
                                }
                                Text(
                                    text = "$doneCount/${schedDays.size} sem.",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                    color = cs.onSurfaceVariant
                                )
                            }
                        }

                        // 7-day dot matrix
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = cs.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                days.forEach { d ->
                                    val on = h.days[d] == true
                                    val sched = PtaskLogic.isSched(h, d)
                                    val isToday = d == today
                                    val label = PtaskConstants.DOW_TWO[PtaskLogic.dow(d)]
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .alpha(if (sched || on) 1f else 0.42f)
                                            .clickable { onToggleHabitDay(h.id, d) }
                                            .padding(horizontal = 2.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 10.sp,
                                                fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.SemiBold
                                            ),
                                            color = if (isToday) color else cs.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        Box(
                                            modifier = Modifier
                                                .sizeIn(maxWidth = 30.dp, maxHeight = 30.dp)
                                                .fillMaxWidth()
                                                .aspectRatio(1f)
                                                .clip(CircleShape)
                                                .background(if (on) color else cs.surfaceContainerLowest)
                                                .then(
                                                    if (!on) Modifier.border(
                                                        width = if (isToday) 2.dp else 1.dp,
                                                        color = if (isToday) color else cs.outlineVariant,
                                                        shape = CircleShape
                                                    ) else Modifier
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (on) {
                                                Icon(Icons.Rounded.Check, contentDescription = "Fait", tint = Color.White, modifier = Modifier.size(16.dp))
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
