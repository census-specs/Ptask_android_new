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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.PtaskUiState
import com.example.ui.components.EmptyState
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalPtaskColors
import com.example.ui.theme.parseHexColor
import kotlin.math.roundToInt

@Composable
fun GoalsScreen(
    state: PtaskUiState,
    onOpenGoalDetail: (String) -> Unit,
    onCreateGoal: () -> Unit,
    onOpenLogin: () -> Unit,
    onOpenRegister: () -> Unit,
    onOpenSharedNew: () -> Unit,
    onOpenSharedJoin: () -> Unit,
    onOpenSharedDetail: (String) -> Unit,
    onRefreshShared: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val extra = LocalPtaskColors.current

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (state.goals.isEmpty()) {
            EmptyState(
                icon = Icons.Rounded.TrackChanges,
                title = "Aucun objectif",
                message = "Regroupe tes tâches et habitudes autour de grands objectifs personnels.",
                actionLabel = "Nouvel objectif",
                onAction = onCreateGoal
            )
        } else {
            state.goals.forEach { g ->
                val st = PtaskLogic.goalStats(g, state.tasks, state.habits)
                val color = parseHexColor(g.color)
                val due = g.due
                val isOverdue = due != null && due < state.todayKey && st.pct < 100

                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = cs.surfaceContainerLow,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth().clickable { onOpenGoalDetail(g.id) }.testTag("goal_card_${g.id}")
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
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
                                Icon(PtaskConstants.iconFor(g.icon), contentDescription = null, tint = color, modifier = Modifier.size(23.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(g.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = "${st.doneCount}/${st.tasks.size} tâche${if (st.tasks.size > 1) "s" else ""}" +
                                        (if (due != null) " · ${PtaskLogic.dueLabel(due)}" else ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isOverdue) cs.error else cs.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "${st.pct}%",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = color
                            )
                        }

                        LinearProgressIndicator(
                            progress = { st.pct / 100f },
                            color = color,
                            trackColor = cs.surfaceContainerHighest,
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                        )

                        if (st.nextTask != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "Prochaine étape : ${st.nextTask.title}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (st.habits.isNotEmpty()) {
                            @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                st.habits.forEach { h ->
                                    Surface(shape = RoundedCornerShape(10.dp), color = cs.surfaceContainerHigh) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(PtaskConstants.iconFor(h.icon), contentDescription = null, tint = parseHexColor(h.color), modifier = Modifier.size(13.dp))
                                            Text(h.name, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Shared Goals Section
        SectionHeader(
            title = "Objectifs partagés",
            countText = if (state.account != null) state.sharedGoals.size.toString() else null,
            trailing = {
                if (state.account != null && state.supabaseConfigured) {
                    IconButton(onClick = onRefreshShared) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Actualiser", modifier = Modifier.size(20.dp))
                    }
                }
            }
        )

        if (!state.supabaseConfigured) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = cs.surfaceContainer,
                border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.Group, contentDescription = null, tint = cs.onSurfaceVariant)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Collaboration optionnelle", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Configure SUPABASE_URL et SUPABASE_PUBLISHABLE_KEY dans les secrets pour activer les objectifs partagés.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
            }
        } else if (state.account == null) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = cs.surfaceContainerLow,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Group, contentDescription = null, tint = cs.primary)
                        Text("Avance à plusieurs", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "Connecte-toi pour créer un objectif partagé, inviter tes proches par lien ou QR code et valider vos étapes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onOpenLogin,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("Se connecter", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onOpenRegister,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("Créer un compte", maxLines = 1)
                        }
                    }
                    TextButton(
                        onClick = onOpenSharedJoin,
                        modifier = Modifier.align(Alignment.Start)
                    ) {
                        Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("J'ai déjà un code ou un lien")
                    }
                }
            }
        } else {
            if (state.sharedLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)))
            }
            if (state.sharedError.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = cs.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = cs.onErrorContainer, modifier = Modifier.size(18.dp))
                        Text(state.sharedError, style = MaterialTheme.typography.bodySmall, color = cs.onErrorContainer, modifier = Modifier.weight(1f))
                        TextButton(onClick = onRefreshShared) {
                            Text("Réessayer", color = cs.onErrorContainer)
                        }
                    }
                }
            }
            state.sharedGoals.forEach { sg ->
                val done = sg.tasks.count { it.status == "validated" }
                val tot = sg.tasks.size
                val pct = if (tot > 0) (done.toDouble() / tot * 100).roundToInt() else 0
                val color = parseHexColor(sg.color)
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = cs.surfaceContainerLow,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth().clickable { onOpenSharedDetail(sg.id) }
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(Modifier.size(12.dp).clip(CircleShape).background(color))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(sg.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${sg.members.size}/${sg.capacity} membres · $done/$tot validées" +
                                        (if (sg.status == "done") " · Terminé" else ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (sg.status == "done") extra.success else cs.onSurfaceVariant
                                )
                            }
                            Text("$pct%", style = MaterialTheme.typography.labelLarge, color = color)
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = cs.onSurfaceVariant)
                        }
                        LinearProgressIndicator(
                            progress = { pct / 100f },
                            color = if (sg.status == "done") extra.success else color,
                            trackColor = cs.surfaceContainerHighest,
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                        )
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = onOpenSharedNew,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Partager", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenSharedJoin,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Rejoindre", maxLines = 1)
                }
            }
        }
    }
}
