package com.example.ui.overlays

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.*
import com.example.notifications.FocusSystemController
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun FocusTimerOverlay(
    session: FocusSession,
    title: String,
    canCompleteTask: Boolean,
    remainingMs: Long,
    keepAwake: Boolean,
    autoDnd: Boolean,
    onToggleKeepAwake: (Boolean) -> Unit,
    onToggleAutoDnd: (Boolean) -> Unit,
    onDndPermissionChanged: () -> Unit,
    onMinimize: () -> Unit,
    onSelectLen: (Int) -> Unit,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onExtend5: () -> Unit,
    onFinishEarly: () -> Unit,
    onStartBreak: () -> Unit,
    onStartAgain: () -> Unit,
    onCompleteTask: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onMinimize() }
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var dndGranted by remember { mutableStateOf(FocusSystemController.hasDndPermission(context)) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val nowGranted = FocusSystemController.hasDndPermission(context)
                if (nowGranted != dndGranted) {
                    dndGranted = nowGranted
                    onDndPermissionChanged()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val isBreak = session.mode == "break"
    val totalMs = (session.len * 60_000L).coerceAtLeast(1L)
    val progress = (1f - (remainingMs.toFloat() / totalMs)).coerceIn(0f, 1f)
    val accent = if (isBreak) Color(0xFF2B8C6E) else cs.primary
    val dndActiveNow = autoDnd && dndGranted && session.running && !isBreak

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.surface)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onMinimize, modifier = Modifier.testTag("focus_minimize")) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Réduire")
                }
                Text(
                    text = if (isBreak) "PAUSE" else "CONCENTRATION",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    letterSpacing = 1.6.sp
                )
                IconButton(onClick = onClose, modifier = Modifier.testTag("focus_close")) {
                    Icon(Icons.Rounded.Close, contentDescription = "Fermer")
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = if (isBreak) "Respire et détends-toi" else title.ifBlank { "Session de concentration" },
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            // Keep Awake & Do Not Disturb quick controls
            if (session.state != "done" && !isBreak) {
                Spacer(Modifier.height(14.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = keepAwake,
                        onClick = { onToggleKeepAwake(!keepAwake) },
                        leadingIcon = {
                            Icon(
                                imageVector = if (keepAwake) Icons.Rounded.LightMode else Icons.Rounded.Bedtime,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(stringResource(R.string.focus_keep_awake_chip), maxLines = 1) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("focus_keep_awake_chip")
                    )
                    FilterChip(
                        selected = dndGranted && autoDnd,
                        onClick = {
                            if (!dndGranted) {
                                FocusSystemController.openDndSettings(context)
                            } else {
                                onToggleAutoDnd(!autoDnd)
                            }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (dndGranted && autoDnd) Icons.Rounded.DoNotDisturbOn else Icons.Rounded.DoNotDisturbOff,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(if (dndGranted) R.string.focus_dnd_chip_on else R.string.focus_dnd_chip_allow),
                                maxLines = 1
                            )
                        },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("focus_dnd_chip")
                    )
                }
                if (dndActiveNow) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Ne pas déranger activé automatiquement",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                } else if (!dndGranted && autoDnd) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Touche « Activer NPD » pour autoriser le mode silencieux",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            // 60-tick circular dial
            Box(
                modifier = Modifier.size(280.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeW = 12.dp.toPx()
                    val pad = strokeW + 14.dp.toPx()
                    val diameter = size.minDimension - pad * 2
                    val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                    val arcSize = Size(diameter, diameter)
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val tickOuter = size.minDimension / 2f - 4.dp.toPx()

                    // 60 ticks
                    for (i in 0 until 60) {
                        val angle = (i * 6f - 90f) * (PI / 180f).toFloat()
                        val isMajor = i % 5 == 0
                        val len = if (isMajor) 10.dp.toPx() else 5.dp.toPx()
                        val start = Offset(center.x + cos(angle) * (tickOuter - len), center.y + sin(angle) * (tickOuter - len))
                        val end = Offset(center.x + cos(angle) * tickOuter, center.y + sin(angle) * tickOuter)
                        drawLine(
                            color = if (isMajor) cs.outline.copy(alpha = 0.7f) else cs.outlineVariant.copy(alpha = 0.45f),
                            start = start,
                            end = end,
                            strokeWidth = if (isMajor) 2.5.dp.toPx() else 1.5.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }

                    // Track
                    drawArc(
                        color = cs.surfaceContainerHighest,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(strokeW, cap = StrokeCap.Round)
                    )
                    // Sweep arc
                    val sweep = if (session.state == "done") 360f else (360f * progress)
                    drawArc(
                        color = accent,
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(strokeW, cap = StrokeCap.Round)
                    )
                    // Indicator dot
                    if (session.state != "ready") {
                        val dotAngle = (-90f + sweep) * (PI / 180f).toFloat()
                        val r = diameter / 2f
                        drawCircle(
                            color = cs.surface,
                            radius = 7.dp.toPx(),
                            center = Offset(center.x + cos(dotAngle) * r, center.y + sin(dotAngle) * r)
                        )
                        drawCircle(
                            color = accent,
                            radius = 4.5.dp.toPx(),
                            center = Offset(center.x + cos(dotAngle) * r, center.y + sin(dotAngle) * r)
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (session.state == "done") {
                        Icon(Icons.Rounded.Celebration, contentDescription = null, tint = accent, modifier = Modifier.size(44.dp))
                        Spacer(Modifier.height(4.dp))
                        Text("+${session.resultMin} min", style = MaterialTheme.typography.displaySmall, color = accent)
                        Text("Session terminée !", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                    } else {
                        Text(
                            text = PtaskLogic.mmss(remainingMs),
                            style = MaterialTheme.typography.displaySmall.copy(fontSize = 48.sp, fontWeight = FontWeight.ExtraBold)
                        )
                        Text(
                            text = when {
                                session.state == "ready" -> "${session.len} min prêtes"
                                session.running -> "En cours…"
                                else -> "En pause"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            // Controls by state
            when (session.state) {
                "ready" -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PtaskConstants.FOCUS_LENS.forEach { l ->
                            FilterChip(
                                selected = session.len == l,
                                onClick = { onSelectLen(l) },
                                label = { Text("$l min") }
                            )
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    Button(
                        onClick = onStart,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth().height(56.dp).testTag("focus_start_button")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Démarrer", style = MaterialTheme.typography.titleMedium)
                    }
                }

                "run" -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalButton(
                            onClick = onExtend5,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f).height(52.dp)
                        ) { Text("+5 min") }
                        Button(
                            onClick = if (session.running) onPause else onStart,
                            colors = ButtonDefaults.buttonColors(containerColor = accent),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1.4f).height(52.dp).testTag("focus_play_pause")
                        ) {
                            Icon(if (session.running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (session.running) "Pause" else "Reprendre")
                        }
                        FilledTonalButton(
                            onClick = onFinishEarly,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f).height(52.dp)
                        ) { Text("Finir") }
                    }
                }

                "done" -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        if (canCompleteTask) {
                            Button(
                                onClick = onCompleteTask,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().height(52.dp)
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Marquer la tâche terminée")
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            FilledTonalButton(
                                onClick = onStartBreak,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.weight(1f).height(50.dp)
                            ) { Text("Pause 5 min") }
                            OutlinedButton(
                                onClick = onStartAgain,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.weight(1f).height(50.dp)
                            ) { Text("Encore") }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun FocusMiniBar(
    session: FocusSession?,
    visible: Boolean,
    taskTitle: String,
    remainingMs: Long,
    dndActive: Boolean = false,
    onOpen: () -> Unit,
    onTogglePause: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    AnimatedVisibility(visible = visible && session != null, enter = fadeIn(), exit = fadeOut(), modifier = modifier) {
        if (session == null) return@AnimatedVisibility
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = cs.inverseSurface,
            shadowElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clickable(onClick = onOpen)
                .testTag("focus_mini_bar")
        ) {
            Row(
                modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(if (session.mode == "break") Color(0xFF6FD39B) else cs.inversePrimary))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (session.mode == "break") "Pause" else taskTitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = cs.inverseOnSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = PtaskLogic.mmss(remainingMs) + if (dndActive) " · NPD" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.inverseOnSurface.copy(alpha = 0.8f)
                    )
                }
                IconButton(onClick = onTogglePause) {
                    Icon(
                        if (session.running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (session.running) "Pause" else "Reprendre",
                        tint = cs.inverseOnSurface
                    )
                }
            }
        }
    }
}
