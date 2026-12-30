package com.example.ui.screens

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.*
import com.example.ui.PtaskUiState
import com.example.ui.components.LockedMomentCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.ptaskActionTap
import com.example.ui.components.ptaskNavTick
import com.example.ui.theme.LocalPtaskColors
import com.example.ui.theme.parseHexColor
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun StatsScreen(
    state: PtaskUiState,
    onOpenEveningReview: () -> Unit,
    onOpenSundayRitual: () -> Unit,
    onJumpToDay: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val extra = LocalPtaskColors.current
    val view = LocalView.current
    val today = state.todayKey

    val last7 = remember(today) { PtaskLogic.last7(today) }
    val prev7 = remember(today) { (13 downTo 7).map { PtaskLogic.addDays(today, -it) } }
    val next7 = remember(today) { PtaskLogic.next7(today) }

    val doneWeek = remember(state.tasks, last7) { state.tasks.count { it.done && it.doneAt != null && last7.contains(it.doneAt) } }
    val donePrev = remember(state.tasks, prev7) { state.tasks.count { it.done && it.doneAt != null && prev7.contains(it.doneAt) } }
    val activeCount = remember(state.tasks) { state.tasks.count { !it.done } }
    val overdueCount = remember(state.tasks, today) { PtaskLogic.overdue(state.tasks, today).size }
    val avgAdh = remember(state.habits, last7) {
        if (state.habits.isEmpty()) 0 else state.habits.map { PtaskLogic.adh(it, last7) }.average().roundToInt()
    }
    val avgAdhPrev = remember(state.habits, prev7) {
        if (state.habits.isEmpty()) 0 else state.habits.map { PtaskLogic.adh(it, prev7) }.average().roundToInt()
    }
    val focusToday = state.reviews[today]?.focus ?: 0
    val focusWeek = last7.sumOf { state.reviews[it]?.focus ?: 0 }
    val focusPrev = prev7.sumOf { state.reviews[it]?.focus ?: 0 }
    val bestStreak = remember(state.habits, last7, today) {
        state.habits.map { it to PtaskLogic.bestRun(it, last7, today) }.maxByOrNull { it.second }
    }

    val revToday = state.reviews[today]
    val revDone = PtaskLogic.reviewDone(state.reviews, today)
    val eveningUnlocked = PtaskLogic.eveningOpen(state.reviews, today)
    val ritualUnlocked = PtaskLogic.ritualOpen(today)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Bilan du jour
        SectionHeader(title = "Bilan du jour")
        if (!eveningUnlocked) {
            LockedMomentCard(kind = "evening", onClick = {
                view.ptaskActionTap()
                onOpenEveningReview()
            })
        } else {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = cs.primaryContainer.copy(alpha = 0.65f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        view.ptaskActionTap()
                        onOpenEveningReview()
                    }
                    .testTag("evening_review_card")
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val revMood = PtaskConstants.moodFor(revToday?.emoji, revToday?.mood ?: 0)
                    Box(
                        modifier = Modifier.size(48.dp).clip(CircleShape).background(cs.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        if (revMood != null) {
                            Icon(
                                painter = painterResource(revMood.iconRes),
                                contentDescription = revMood.label,
                                tint = cs.onPrimary,
                                modifier = Modifier.size(26.dp)
                            )
                        } else {
                            Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = cs.onPrimary)
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (revDone) "Bilan du jour enregistré" else "Faire mon bilan du soir",
                            style = MaterialTheme.typography.titleMedium,
                            color = cs.onPrimaryContainer
                        )
                        Text(
                            text = if (revToday?.note?.isNotBlank() == true) revToday.note
                            else "Prends 2 minutes pour faire le point en douceur.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onPrimaryContainer.copy(alpha = 0.8f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = cs.onPrimaryContainer)
                }
            }
        }

        // 2. Charge des 7 prochains jours (cliquable)
        SectionHeader(title = "Charge des 7 prochains jours")
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = cs.surfaceContainerLow,
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            val loads = next7.map { it to PtaskLogic.loadOf(state.tasks, it, state.settings) }
            val maxRatio = max(1.0, loads.maxOf { PtaskLogic.ratioOf(it.second.count, it.second.minutes, state.settings.maxDaily, state.settings.capMin) })
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Bottom
            ) {
                loads.forEach { (ds, ld) ->
                    val ratio = PtaskLogic.ratioOf(ld.count, ld.minutes, state.settings.maxDaily, state.settings.capMin)
                    val frac = (ratio / maxRatio).coerceIn(0.06, 1.0).toFloat()
                    val barColor = when (ld.state) {
                        LoadState.OVER -> cs.error
                        LoadState.WARN -> extra.prioMed
                        LoadState.OK -> cs.primary
                    }
                    val isToday = ds == today
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                view.ptaskNavTick()
                                onJumpToDay(ds)
                            }
                            .padding(vertical = 4.dp)
                    ) {
                        Text(ld.count.toString(), style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = if (ld.state == LoadState.OVER) cs.error else cs.onSurfaceVariant)
                        Box(
                            modifier = Modifier.width(20.dp).height(84.dp).clip(RoundedCornerShape(8.dp)).background(cs.surfaceContainerHighest),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(frac)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (ld.count == 0) cs.outlineVariant.copy(alpha = 0.4f) else barColor)
                            )
                        }
                        Text(
                            text = if (isToday) "Auj" else PtaskConstants.DOW_TWO[PtaskLogic.dow(ds)],
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.SemiBold
                            ),
                            color = if (isToday) cs.primary else cs.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // 3. Weekly Stats Grid
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("Faites (7 j)", doneWeek.toString(), cs.primary, Modifier.weight(1f))
            StatTile("En cours", activeCount.toString(), cs.secondary, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("Habitudes", "$avgAdh%", extra.success, Modifier.weight(1f))
            StatTile("En retard", overdueCount.toString(), if (overdueCount > 0) cs.error else cs.onSurfaceVariant, Modifier.weight(1f))
        }

        // 4. Ta semaine vs la précédente
        SectionHeader(title = "Ta semaine vs la précédente")
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = cs.surfaceContainerLow,
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                DeltaRow("Tâches terminées", "$doneWeek", doneWeek - donePrev, "")
                DeltaRow("Régularité habitudes", "$avgAdh%", avgAdh - avgAdhPrev, " pt")
                DeltaRow("Concentration", PtaskLogic.fmtDur(focusWeek).ifEmpty { "0 min" }, focusWeek - focusPrev, " min")
                if (bestStreak != null && bestStreak.second > 0) {
                    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.5f))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = extra.prioMed, modifier = Modifier.size(18.dp))
                        Text(
                            "Meilleure série : ${bestStreak.first.name} (${bestStreak.second} j)",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                        )
                    }
                }
            }
        }

        // 5. Préparer ma semaine (Rituel du dimanche)
        SectionHeader(title = "Préparer ma semaine")
        if (!ritualUnlocked) {
            LockedMomentCard(kind = "ritual", onClick = {
                view.ptaskActionTap()
                onOpenSundayRitual()
            })
        } else {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = cs.secondaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        view.ptaskActionTap()
                        onOpenSundayRitual()
                    }
                    .testTag("sunday_ritual_card")
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = cs.onSecondaryContainer, modifier = Modifier.size(28.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Rituel du dimanche", style = MaterialTheme.typography.titleMedium, color = cs.onSecondaryContainer)
                        Text("Trie tes retards, équilibre ta semaine et choisis ton top 3 de lundi.", style = MaterialTheme.typography.bodySmall, color = cs.onSecondaryContainer.copy(alpha = 0.8f))
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = cs.onSecondaryContainer)
                }
            }
        }

        // 6. Focus summary
        SectionHeader(title = "Concentration")
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = cs.surfaceContainerLow,
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(PtaskLogic.fmtDur(focusToday).ifEmpty { "0 min" }, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold), color = cs.primary)
                    Text("Aujourd'hui", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
                Box(Modifier.width(1.dp).height(42.dp).background(cs.outlineVariant))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(PtaskLogic.fmtDur(focusWeek).ifEmpty { "0 min" }, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold), color = cs.primary)
                    Text("7 derniers jours", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
            }
        }

        // 7. 7-day completed bars
        SectionHeader(title = "Tâches accomplies (7 jours)")
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = cs.surfaceContainerLow,
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            val counts = last7.map { d -> d to state.tasks.count { it.done && it.doneAt == d } }
            val maxC = max(1, counts.maxOf { it.second })
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Bottom
            ) {
                counts.forEach { (d, c) ->
                    val frac = if (c == 0) 0.05f else (c.toFloat() / maxC).coerceIn(0.1f, 1f)
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                        Text(c.toString(), style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = cs.onSurfaceVariant)
                        Box(
                            modifier = Modifier.width(20.dp).height(76.dp).clip(RoundedCornerShape(8.dp)).background(cs.surfaceContainerHighest),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(frac)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (c == 0) cs.outlineVariant.copy(alpha = 0.4f) else cs.primary)
                            )
                        }
                        Text(PtaskConstants.DOW_TWO[PtaskLogic.dow(d)], style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp), color = if (d == today) cs.primary else cs.onSurfaceVariant)
                    }
                }
            }
        }

        // 8. Habit adherence bars
        if (state.habits.isNotEmpty()) {
            SectionHeader(title = "Régularité des habitudes")
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = cs.surfaceContainerLow,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    state.habits.forEach { h ->
                        val a = PtaskLogic.adh(h, last7)
                        val hc = parseHexColor(h.color)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(PtaskConstants.iconFor(h.icon), contentDescription = null, tint = hc, modifier = Modifier.size(16.dp))
                                    Text(h.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text("$a%", style = MaterialTheme.typography.labelLarge, color = hc)
                            }
                            LinearProgressIndicator(
                                progress = { a / 100f },
                                color = hc,
                                trackColor = cs.surfaceContainerHighest,
                                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp))
                            )
                        }
                    }
                }
            }
        }

        // 9. Recent notes ("Ce que je retiens")
        val notes = remember(state.reviews) {
            state.reviews.entries
                .filter { it.value.note.isNotBlank() || it.value.mood > 0 }
                .sortedByDescending { it.key }
                .take(7)
        }
        if (notes.isNotEmpty()) {
            SectionHeader(title = "Ce que je retiens")
            notes.forEach { (ds, rev) ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = cs.surfaceContainerLow,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val itemMood = PtaskConstants.moodFor(rev.emoji, rev.mood)
                        val badgeTint = itemMood?.let { parseHexColor(it.accentHex) } ?: cs.primary
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(badgeTint.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(itemMood?.iconRes ?: R.drawable.ic_mood_note),
                                contentDescription = itemMood?.label ?: "Note du soir",
                                tint = badgeTint,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(PtaskLogic.capFirst(PtaskLogic.fmtDate(ds)), style = MaterialTheme.typography.labelLarge, color = cs.primary)
                            if (rev.note.isNotBlank()) {
                                Text(rev.note, style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cs.surfaceContainerLow,
        shadowElevation = 1.dp,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(value, style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold), color = color)
            Text(label, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        }
    }
}

@Composable
private fun DeltaRow(label: String, value: String, delta: Int, unit: String) {
    val cs = MaterialTheme.colorScheme
    val extra = LocalPtaskColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            val deltaTxt = when {
                delta > 0 -> "+$delta$unit"
                delta < 0 -> "$delta$unit"
                else -> "="
            }
            val bg = when {
                delta > 0 -> extra.success.copy(alpha = 0.16f)
                delta < 0 -> cs.errorContainer
                else -> cs.surfaceContainerHigh
            }
            val fg = when {
                delta > 0 -> extra.success
                delta < 0 -> cs.onErrorContainer
                else -> cs.onSurfaceVariant
            }
            Surface(shape = RoundedCornerShape(8.dp), color = bg) {
                Text(deltaTxt, style = MaterialTheme.typography.labelSmall, color = fg, modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp))
            }
        }
    }
}
