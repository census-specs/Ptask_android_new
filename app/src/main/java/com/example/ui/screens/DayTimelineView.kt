package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.theme.LocalPtaskColors
import com.example.ui.theme.parseHexColor
import kotlin.math.max

private const val GRID_START_HOUR = 6
private const val GRID_END_HOUR = 23
private val HOUR_HEIGHT = 60.dp

@Composable
fun DayTimelineView(
    ds: String,
    tasks: List<TaskItem>,
    groups: List<GroupItem>,
    settings: PtaskSettings,
    onStepDay: (Int) -> Unit,
    onGoToday: () -> Unit,
    onPlanDay: () -> Unit,
    onOpenPlace: (String) -> Unit,
    onToggleDone: (String) -> Unit,
    onEditTask: (String) -> Unit,
    onCreateAtTime: (String, String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val extra = LocalPtaskColors.current
    val today = PtaskLogic.today()
    val load = remember(tasks, ds, settings) { PtaskLogic.loadOf(tasks, ds, settings) }
    val tray = remember(tasks, ds) { PtaskLogic.trayOf(tasks, ds) }
    val blocks = remember(tasks, ds) { PtaskLogic.buildTimelineBlocks(tasks, ds) }
    val groupsMap = remember(groups) { groups.associateBy { it.id } }

    val wsMin = PtaskLogic.tmin(settings.workStart)
    val weMin = PtaskLogic.tmin(settings.workEnd)
    val totalHours = GRID_END_HOUR - GRID_START_HOUR
    val totalHeight = HOUR_HEIGHT * totalHours
    val nowMin = PtaskLogic.nowMinutes()

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Day switcher header
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = cs.surfaceContainerLow,
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onStepDay(-1) }, modifier = Modifier.testTag("day_prev")) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Jour précédent")
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = PtaskLogic.capFirst(PtaskLogic.fmtLong(ds)),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (ds != today) {
                            TextButton(
                                onClick = onGoToday,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.heightIn(min = 32.dp)
                            ) {
                                Text("Revenir à aujourd'hui", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    IconButton(onClick = { onStepDay(1) }, modifier = Modifier.testTag("day_next")) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Jour suivant")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    com.example.ui.components.LoadPill(load = load, settings = settings, mini = true)
                    if (tray.isNotEmpty()) {
                        FilledTonalButton(
                            onClick = onPlanDay,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.heightIn(min = 38.dp).testTag("plan_day_button")
                        ) {
                            Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Planifier", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // Tray ("À placer")
        if (tray.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = cs.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "À PLACER (${tray.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                            letterSpacing = 1.sp
                        )
                        Text(
                            "${settings.workStart}–${settings.workEnd}",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        tray.forEach { t ->
                            val prioColor = when (t.priority) {
                                2 -> extra.prioHigh
                                1 -> extra.prioMed
                                else -> cs.outlineVariant
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = cs.surfaceContainerLowest,
                                border = BorderStroke(1.dp, if (t.focusDate == ds) cs.primary else prioColor.copy(alpha = 0.6f)),
                                modifier = Modifier.clickable { onOpenPlace(t.id) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (t.focusDate == ds) {
                                        Icon(Icons.Rounded.Star, contentDescription = null, tint = Color(0xFFD99A00), modifier = Modifier.size(15.dp))
                                    }
                                    Column {
                                        Text(
                                            t.title,
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.widthIn(max = 170.dp)
                                        )
                                        Text(
                                            text = buildString {
                                                append(if (t.dur != null) PtaskLogic.fmtDur(t.dur) else "30 min par défaut")
                                                if (t.due != null && t.due < today) append(" · en retard")
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (t.due != null && t.due < today) cs.error else cs.onSurfaceVariant
                                        )
                                    }
                                    FilledTonalIconButton(
                                        onClick = { onOpenPlace(t.id) },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(Icons.Rounded.Schedule, contentDescription = "Placer", modifier = Modifier.size(17.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Hourly grid
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = cs.surfaceContainerLow,
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 16.dp, end = 12.dp)
                    .height(totalHeight)
            ) {
                val labelWidth = 54.dp
                val gridWidth = maxWidth - labelWidth

                // Off-hours shading
                val startGridMin = GRID_START_HOUR * 60
                val endGridMin = GRID_END_HOUR * 60
                if (wsMin > startGridMin) {
                    val hFrac = (wsMin - startGridMin).coerceAtLeast(0).toFloat() / 60f
                    Box(
                        modifier = Modifier
                            .offset(x = labelWidth)
                            .width(gridWidth)
                            .height(HOUR_HEIGHT * hFrac)
                            .background(cs.surfaceContainerHighest.copy(alpha = 0.55f))
                    )
                }
                if (weMin < endGridMin) {
                    val topH = (weMin - startGridMin).coerceAtLeast(0).toFloat() / 60f
                    val hFrac = (endGridMin - weMin).coerceAtLeast(0).toFloat() / 60f
                    Box(
                        modifier = Modifier
                            .offset(x = labelWidth, y = HOUR_HEIGHT * topH)
                            .width(gridWidth)
                            .height(HOUR_HEIGHT * hFrac)
                            .background(cs.surfaceContainerHighest.copy(alpha = 0.55f))
                    )
                }

                // Hour rows (clickable to create task)
                for (h in GRID_START_HOUR until GRID_END_HOUR) {
                    val yOff = HOUR_HEIGHT * (h - GRID_START_HOUR)
                    Row(
                        modifier = Modifier
                            .offset(y = yOff)
                            .fillMaxWidth()
                            .height(HOUR_HEIGHT)
                            .clickable { onCreateAtTime(ds, "${PtaskLogic.pad(h)}:00") }
                    ) {
                        Box(
                            modifier = Modifier.width(labelWidth).padding(end = 8.dp),
                            contentAlignment = Alignment.TopEnd
                        ) {
                            Text(
                                text = "${PtaskLogic.pad(h)}:00",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                color = cs.onSurfaceVariant,
                                modifier = Modifier.offset(y = (-7).dp)
                            )
                        }
                        HorizontalDivider(
                            color = cs.outlineVariant.copy(alpha = 0.4f),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Now indicator line
                if (ds == today && nowMin in startGridMin..endGridMin) {
                    val topDp = HOUR_HEIGHT * ((nowMin - startGridMin) / 60f)
                    Row(
                        modifier = Modifier.offset(x = labelWidth - 5.dp, y = topDp - 4.dp).width(gridWidth + 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(9.dp).clip(CircleShape).background(cs.error))
                        Box(Modifier.weight(1f).height(2.dp).background(cs.error))
                    }
                }

                // Scheduled blocks with overlap lanes
                blocks.forEach { b ->
                    val clampedStart = b.startMin.coerceIn(startGridMin, endGridMin - 15)
                    val clampedEnd = max(clampedStart + 30, b.endMin.coerceAtMost(endGridMin))
                    val topDp = HOUR_HEIGHT * ((clampedStart - startGridMin) / 60f)
                    val heightDp = HOUR_HEIGHT * ((clampedEnd - clampedStart) / 60f)
                    val laneW = gridWidth / b.laneCount
                    val xDp = labelWidth + laneW * b.lane + 2.dp
                    val wDp = (laneW - 4.dp).coerceAtLeast(36.dp)
                    val grp = b.task.groupId?.let { groupsMap[it] }
                    val accent = grp?.let { parseHexColor(it.color) } ?: cs.primary

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (b.task.done) cs.surfaceContainerHigh else accent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, if (b.task.done) cs.outlineVariant else accent.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .offset(x = xDp, y = topDp)
                            .width(wDp)
                            .height(heightDp - 2.dp)
                            .alpha(if (b.task.done) 0.65f else 1f)
                            .clickable { onEditTask(b.task.id) }
                    ) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .fillMaxHeight()
                                    .background(if (b.task.done) cs.outline else accent)
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = b.task.title,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontSize = 12.sp,
                                            textDecoration = if (b.task.done) TextDecoration.LineThrough else TextDecoration.None
                                        ),
                                        color = cs.onSurface,
                                        maxLines = if (heightDp >= 54.dp) 2 else 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = if (b.task.done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = "Terminer",
                                        tint = if (b.task.done) cs.primary else accent,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clickable { onToggleDone(b.task.id) }
                                    )
                                }
                                Text(
                                    text = "${b.task.time}${b.task.dur?.let { " · ${PtaskLogic.fmtDur(it)}" } ?: ""}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                    color = cs.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
