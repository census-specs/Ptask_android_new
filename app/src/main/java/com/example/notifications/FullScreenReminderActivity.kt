package com.example.notifications

import android.app.KeyguardManager
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.PtaskApp
import com.example.R
import com.example.data.PtaskSettings
import com.example.ui.components.ptaskActionTap
import com.example.ui.components.ptaskNavTick
import com.example.ui.theme.PtaskTheme
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class FullScreenPayload(
    val notifId: Int,
    val kind: NotificationKind,
    val title: String,
    val body: String,
    val detail: String,
    val taskId: String?
)

class FullScreenReminderActivity : ComponentActivity() {
    private var payloadState by mutableStateOf<FullScreenPayload?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        configureLockScreenDisplay()
        payloadState = parsePayload(intent)

        val prefs = (application as PtaskApp).container.prefs
        setContent {
            val settings by prefs.settingsFlow.collectAsStateWithLifecycle(initialValue = PtaskSettings())
            val payload = payloadState ?: return@setContent

            PtaskTheme(seedHex = settings.seed, darkTheme = true) {
                FullScreenReminderScreen(
                    payload = payload,
                    onPrimaryAction = {
                        val route = when (payload.kind) {
                            NotificationKind.TASK_HIGH -> {
                                if (!payload.taskId.isNullOrBlank()) "task_focus:${payload.taskId}"
                                else "tasks"
                            }
                            NotificationKind.EVENING -> "evening"
                            NotificationKind.RITUAL -> "ritual"
                            else -> payload.kind.targetRoute
                        }
                        openMainRoute(payload.notifId, route)
                    },
                    onSecondaryViewTask = {
                        val route = if (!payload.taskId.isNullOrBlank()) "task_edit:${payload.taskId}" else "tasks"
                        openMainRoute(payload.notifId, route)
                    },
                    onSnooze = { mins ->
                        ReminderScheduler.cancelNotification(this, payload.notifId)
                        ReminderScheduler.scheduleSnooze(
                            context = this,
                            notifId = payload.notifId,
                            kind = payload.kind,
                            title = payload.title,
                            body = payload.body,
                            detail = payload.detail,
                            taskId = payload.taskId,
                            minutes = mins
                        )
                        Toast.makeText(
                            this,
                            getString(R.string.fullscreen_snoozed_toast, mins),
                            Toast.LENGTH_SHORT
                        ).show()
                        finish()
                    },
                    onDismiss = {
                        ReminderScheduler.cancelNotification(this, payload.notifId)
                        finish()
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        payloadState = parsePayload(intent)
    }

    private fun configureLockScreenDisplay() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun openMainRoute(notifId: Int, route: String) {
        ReminderScheduler.cancelNotification(this, notifId)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val km = getSystemService(KeyguardManager::class.java)
            if (km?.isKeyguardLocked == true) {
                km.requestDismissKeyguard(this, null)
            }
        }
        startActivity(ReminderScheduler.buildOpenMainIntent(this, route))
        finish()
    }

    private fun parsePayload(intent: Intent?): FullScreenPayload {
        val kind = NotificationKind.fromId(intent?.getStringExtra(ReminderScheduler.EXTRA_KIND))
        val notifId = intent?.getIntExtra(ReminderScheduler.EXTRA_NOTIF_ID, 1) ?: 1
        val title = intent?.getStringExtra(ReminderScheduler.EXTRA_TITLE)
            ?.takeIf { it.isNotBlank() }
            ?: when (kind) {
                NotificationKind.EVENING -> "Rituel du soir"
                NotificationKind.RITUAL -> "Rituel du dimanche"
                else -> "Tâche prioritaire"
            }
        val body = intent?.getStringExtra(ReminderScheduler.EXTRA_BODY)
            ?.takeIf { it.isNotBlank() }
            ?: when (kind) {
                NotificationKind.EVENING -> "Prends 2 minutes pour clôturer ta journée en douceur et poser ton intention pour demain."
                NotificationKind.RITUAL -> "Fais le point sur tes retards, équilibre ta semaine et choisis ton top 3 de lundi."
                else -> "Une action importante t’attend maintenant."
            }
        val detail = intent?.getStringExtra(ReminderScheduler.EXTRA_DETAIL).orEmpty()
        val taskId = intent?.getStringExtra(ReminderScheduler.EXTRA_TASK_ID)
        return FullScreenPayload(
            notifId = notifId,
            kind = kind,
            title = title,
            body = body,
            detail = detail,
            taskId = taskId
        )
    }
}

private data class FullScreenPalette(
    val bgTop: Color,
    val bgMid: Color,
    val bgBottom: Color,
    val glowPrimary: Color,
    val glowSecondary: Color,
    val ctaBg: Color,
    val ctaFg: Color
)

@Composable
private fun paletteFor(kind: NotificationKind): FullScreenPalette = when (kind) {
    NotificationKind.TASK_HIGH -> FullScreenPalette(
        bgTop = Color(0xFF19080C),
        bgMid = Color(0xFF3E1019),
        bgBottom = Color(0xFF140910),
        glowPrimary = Color(0xFFFF5A5F),
        glowSecondary = Color(0xFFFF9F68),
        ctaBg = Color(0xFFFF5E62),
        ctaFg = Color.White
    )
    NotificationKind.EVENING -> FullScreenPalette(
        bgTop = Color(0xFF0A0F24),
        bgMid = Color(0xFF1B234F),
        bgBottom = Color(0xFF281C47),
        glowPrimary = Color(0xFF8AA2FF),
        glowSecondary = Color(0xFFF6C469),
        ctaBg = Color(0xFFF3C669),
        ctaFg = Color(0xFF191305)
    )
    else -> FullScreenPalette(
        bgTop = Color(0xFF120B24),
        bgMid = Color(0xFF2D1D58),
        bgBottom = Color(0xFF18102E),
        glowPrimary = Color(0xFFB69DF8),
        glowSecondary = Color(0xFF7AD7F0),
        ctaBg = Color(0xFFD0BCFF),
        ctaFg = Color(0xFF21005D)
    )
}

@Composable
private fun FullScreenReminderScreen(
    payload: FullScreenPayload,
    onPrimaryAction: () -> Unit,
    onSecondaryViewTask: () -> Unit,
    onSnooze: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val view = LocalView.current
    val palette = paletteFor(payload.kind)
    val snoozeMinutes = if (payload.kind == NotificationKind.TASK_HIGH) 15 else 30

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    val timeStr = remember(nowMs) {
        SimpleDateFormat("HH:mm", Locale.FRENCH).format(Date(nowMs))
    }
    val dateStr = remember(nowMs) {
        SimpleDateFormat("EEEE d MMMM", Locale.FRENCH)
            .format(Date(nowMs))
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.FRENCH) else it.toString() }
    }

    val infinite = rememberInfiniteTransition(label = "fullscreen_pulse")
    val haloScale by infinite.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_scale"
    )
    val outerScale by infinite.animateFloat(
        initialValue = 1.04f,
        targetValue = 1.28f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "outer_scale"
    )
    val orbShift by infinite.animateFloat(
        initialValue = -0.06f,
        targetValue = 0.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_shift"
    )

    val badgeLabel = when (payload.kind) {
        NotificationKind.TASK_HIGH -> stringResource(R.string.fullscreen_badge_high)
        NotificationKind.EVENING -> stringResource(R.string.fullscreen_badge_evening)
        else -> stringResource(R.string.fullscreen_badge_sunday)
    }
    val heroIcon = when (payload.kind) {
        NotificationKind.TASK_HIGH -> Icons.Rounded.Flag
        NotificationKind.EVENING -> Icons.Rounded.DarkMode
        else -> Icons.Rounded.AutoFixHigh
    }
    val primaryLabel = when (payload.kind) {
        NotificationKind.TASK_HIGH -> if (!payload.taskId.isNullOrBlank()) {
            stringResource(R.string.fullscreen_cta_task)
        } else {
            stringResource(R.string.fullscreen_cta_task_alt)
        }
        NotificationKind.EVENING -> stringResource(R.string.fullscreen_cta_evening)
        else -> stringResource(R.string.fullscreen_cta_sunday)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.bgTop, palette.bgMid, palette.bgBottom)
                )
            )
    ) {
        // Atmospheric background glows
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.glowPrimary.copy(alpha = 0.28f), Color.Transparent),
                    center = Offset(size.width * (0.5f + orbShift), size.height * 0.24f),
                    radius = size.maxDimension * 0.45f
                ),
                radius = size.maxDimension * 0.45f,
                center = Offset(size.width * (0.5f + orbShift), size.height * 0.24f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.glowSecondary.copy(alpha = 0.16f), Color.Transparent),
                    center = Offset(size.width * (0.35f - orbShift), size.height * 0.72f),
                    radius = size.maxDimension * 0.38f
                ),
                radius = size.maxDimension * 0.38f,
                center = Offset(size.width * (0.35f - orbShift), size.height * 0.72f)
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 18.dp),
            contentAlignment = Alignment.Center
        ) {
            val compactHeight = maxHeight < 640.dp
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .widthIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top clock & date header
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(top = if (compactHeight) 6.dp else 18.dp)
                ) {
                    Text(
                        text = timeStr,
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = if (compactHeight) 36.sp else 44.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-1).sp
                        ),
                        color = Color.White.copy(alpha = 0.96f)
                    )
                    Text(
                        text = dateStr,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = Color.White.copy(alpha = 0.72f)
                    )
                }

                // Center pulsing emblem + badge + card
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (compactHeight) 14.dp else 18.dp),
                    modifier = Modifier.padding(vertical = 20.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(if (compactHeight) 118.dp else 142.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (compactHeight) 114.dp else 136.dp)
                                .scale(outerScale)
                                .clip(CircleShape)
                                .background(palette.glowPrimary.copy(alpha = 0.14f))
                        )
                        Box(
                            modifier = Modifier
                                .size(if (compactHeight) 88.dp else 106.dp)
                                .scale(haloScale)
                                .clip(CircleShape)
                                .background(palette.glowPrimary.copy(alpha = 0.24f))
                        )
                        Surface(
                            shape = CircleShape,
                            color = palette.ctaBg,
                            shadowElevation = 10.dp,
                            modifier = Modifier.size(if (compactHeight) 68.dp else 80.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = heroIcon,
                                    contentDescription = badgeLabel,
                                    tint = palette.ctaFg,
                                    modifier = Modifier.size(if (compactHeight) 32.dp else 38.dp)
                                )
                            }
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = palette.glowPrimary.copy(alpha = 0.20f),
                        border = BorderStroke(1.dp, palette.glowPrimary.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = badgeLabel.uppercase(Locale.FRENCH),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.1.sp
                            ),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }

                    Text(
                        text = payload.title,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = if (compactHeight) 24.sp else 28.sp,
                            lineHeight = if (compactHeight) 30.sp else 34.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )

                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color.White.copy(alpha = 0.09f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = payload.body,
                                style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 22.sp),
                                color = Color.White.copy(alpha = 0.90f),
                                textAlign = TextAlign.Center
                            )
                            if (payload.detail.isNotBlank() && payload.detail != payload.body) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.12f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Schedule,
                                            contentDescription = null,
                                            tint = Color.White.copy(alpha = 0.85f),
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = payload.detail,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White.copy(alpha = 0.92f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom actions
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            view.ptaskActionTap()
                            onPrimaryAction()
                        },
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.ctaBg,
                            contentColor = palette.ctaFg
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .testTag("fullscreen_primary_cta")
                    ) {
                        Icon(
                            imageVector = if (payload.kind == NotificationKind.TASK_HIGH) Icons.Rounded.PlayArrow else heroIcon,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = primaryLabel,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                        )
                    }

                    if (payload.kind == NotificationKind.TASK_HIGH && !payload.taskId.isNullOrBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    view.ptaskNavTick()
                                    onSecondaryViewTask()
                                },
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 50.dp)
                                    .testTag("fullscreen_view_task_btn")
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.fullscreen_cta_task_alt),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    view.ptaskNavTick()
                                    onSnooze(snoozeMinutes)
                                },
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 50.dp)
                                    .testTag("fullscreen_snooze_btn")
                            ) {
                                Icon(Icons.Rounded.Snooze, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.fullscreen_snooze_15),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                view.ptaskNavTick()
                                onSnooze(snoozeMinutes)
                            },
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("fullscreen_snooze_btn")
                        ) {
                            Icon(Icons.Rounded.Snooze, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (snoozeMinutes == 15) {
                                    stringResource(R.string.fullscreen_snooze_15)
                                } else {
                                    stringResource(R.string.fullscreen_snooze_30)
                                }
                            )
                        }
                    }

                    TextButton(
                        onClick = {
                            view.ptaskNavTick()
                            onDismiss()
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = Color.White.copy(alpha = 0.78f)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("fullscreen_dismiss_btn")
                    ) {
                        Text(
                            text = stringResource(R.string.fullscreen_dismiss),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}
