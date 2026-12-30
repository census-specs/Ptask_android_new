package com.example.ui.sheets

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.*
import com.example.notifications.FocusSystemController
import com.example.notifications.ReminderScheduler
import com.example.ui.ActiveSheet
import com.example.ui.PtaskUiState
import com.example.ui.SnackbarTone
import com.example.ui.components.ColorSwatchRow
import com.example.ui.components.TimePickerField
import com.example.ui.components.ptaskNavTick
import java.io.File

private enum class SettingsTab(
    val id: String,
    val labelRes: Int,
    val icon: ImageVector
) {
    APPEARANCE("appearance", R.string.settings_tab_appearance, Icons.Rounded.Palette),
    RHYTHM("rhythm", R.string.settings_tab_rhythm, Icons.Rounded.Schedule),
    TOOLS("tools", R.string.settings_tab_tools, Icons.Rounded.Tune),
    DATA("data", R.string.settings_tab_data, Icons.Rounded.Storage)
}

@Composable
fun SettingsSheetContent(
    state: PtaskUiState,
    displayName: String,
    onUpdateSettings: ((PtaskSettings) -> PtaskSettings) -> Unit,
    onExportJson: () -> String,
    onImportJson: (String) -> Unit,
    onCleanOld: () -> Unit,
    onOpenSheet: (ActiveSheet) -> Unit,
    onShowToast: (String, SnackbarTone) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cs = MaterialTheme.colorScheme
    val s = state.settings
    var selectedTab by rememberSaveable { mutableStateOf(SettingsTab.APPEARANCE) }
    var dndGranted by remember { mutableStateOf(FocusSystemController.hasDndPermission(context)) }
    var fullScreenGranted by remember { mutableStateOf(ReminderScheduler.canUseFullScreenIntent(context)) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                dndGranted = FocusSystemController.hasDndPermission(context)
                fullScreenGranted = ReminderScheduler.canUseFullScreenIntent(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifOnMsg = stringResource(R.string.settings_notif_on)
    val notifOffMsg = stringResource(R.string.settings_notif_off)
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onUpdateSettings { it.copy(notif = granted) }
        onShowToast(
            if (granted) notifOnMsg else notifOffMsg,
            if (granted) SnackbarTone.SUCCESS else SnackbarTone.WARNING
        )
    }

    var pendingImportJson by remember { mutableStateOf<String?>(null) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()?.let { pendingImportJson = it }
        }
    }

    if (pendingImportJson != null) {
        AlertDialog(
            onDismissRequest = { pendingImportJson = null },
            icon = { Icon(Icons.Rounded.Warning, contentDescription = null, tint = cs.error) },
            title = { Text(stringResource(R.string.settings_import_confirm_title)) },
            text = { Text(stringResource(R.string.settings_import_confirm_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        pendingImportJson?.let(onImportJson)
                        pendingImportJson = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary)
                ) { Text(stringResource(R.string.action_import)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingImportJson = null }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 640.dp)
            .padding(horizontal = 20.dp)
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        // Thematic Tab Switcher
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surfaceContainer,
            border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SettingsTab.entries.forEach { tab ->
                    val selected = selectedTab == tab
                    val label = stringResource(tab.labelRes)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) cs.primaryContainer else cs.surfaceContainer.copy(alpha = 0f),
                        shadowElevation = if (selected) 1.dp else 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                view.ptaskNavTick()
                                selectedTab = tab
                            }
                            .testTag("settings_tab_${tab.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = label,
                                tint = if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Scrollable Tab Content
        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "settings_tab_content",
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
        ) { tab ->
            Column(
                modifier = Modifier.fillMaxWidth().padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (tab) {
                    SettingsTab.APPEARANCE -> {
                        SheetLabel(stringResource(R.string.settings_section_appearance))
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = cs.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            if (s.theme == "dark") Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                                            contentDescription = null,
                                            tint = cs.primary
                                        )
                                        Text(stringResource(R.string.settings_dark_theme), style = MaterialTheme.typography.bodyLarge)
                                    }
                                    Switch(
                                        checked = s.theme == "dark",
                                        onCheckedChange = { dark -> onUpdateSettings { it.copy(theme = if (dark) "dark" else "light") } }
                                    )
                                }
                                HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                                Text(
                                    stringResource(R.string.settings_primary_color),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )
                                ColorSwatchRow(
                                    selectedHex = s.seed,
                                    onSelect = { hex -> onUpdateSettings { it.copy(seed = hex) } }
                                )
                            }
                        }

                        // Live Theme Preview Card
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = cs.primaryContainer.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(cs.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = cs.onPrimary, modifier = Modifier.size(20.dp))
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        stringResource(R.string.settings_appearance_preview_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = cs.onPrimaryContainer
                                    )
                                    Text(
                                        stringResource(R.string.settings_appearance_preview_sub),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onPrimaryContainer.copy(alpha = 0.8f)
                                    )
                                }
                            }
                        }
                    }

                    SettingsTab.RHYTHM -> {
                        SheetLabel(stringResource(R.string.settings_section_load))
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = cs.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                StepperRow(
                                    label = stringResource(R.string.settings_max_daily),
                                    value = "${s.maxDaily}",
                                    onMinus = { onUpdateSettings { it.copy(maxDaily = (it.maxDaily - 1).coerceAtLeast(1)) } },
                                    onPlus = { onUpdateSettings { it.copy(maxDaily = (it.maxDaily + 1).coerceAtMost(20)) } }
                                )
                                StepperRow(
                                    label = stringResource(R.string.settings_cap_daily),
                                    value = PtaskLogic.fmtDur(s.capMin),
                                    onMinus = { onUpdateSettings { it.copy(capMin = (it.capMin - 30).coerceAtLeast(60)) } },
                                    onPlus = { onUpdateSettings { it.copy(capMin = (it.capMin + 30).coerceAtMost(960)) } }
                                )
                                HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(stringResource(R.string.settings_work_start), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                        TimePickerField(timeStr = s.workStart, label = "08:00", onTimePicked = { t ->
                                            if (t != null) onUpdateSettings { it.copy(workStart = t) }
                                        })
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(stringResource(R.string.settings_work_end), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                        TimePickerField(timeStr = s.workEnd, label = "18:00", onTimePicked = { t ->
                                            if (t != null) onUpdateSettings { it.copy(workEnd = t) }
                                        })
                                    }
                                }
                            }
                        }

                        SheetLabel(stringResource(R.string.settings_section_reminders))
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = cs.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(stringResource(R.string.settings_notif_active), style = MaterialTheme.typography.bodyLarge)
                                    Switch(checked = s.notif, onCheckedChange = { enable ->
                                        if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                        ) {
                                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            onUpdateSettings { it.copy(notif = enable) }
                                        }
                                    })
                                }
                                HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(stringResource(R.string.settings_streak_alert), style = MaterialTheme.typography.bodyMedium)
                                    Switch(checked = s.streakAlert, onCheckedChange = { v -> onUpdateSettings { it.copy(streakAlert = v) } })
                                }
                                if (s.streakAlert) {
                                    TimePickerField(timeStr = s.streakTime, label = "20:00", icon = Icons.Rounded.LocalFireDepartment, onTimePicked = { t ->
                                        if (t != null) onUpdateSettings { it.copy(streakTime = t) }
                                    }, modifier = Modifier.fillMaxWidth())
                                }
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(stringResource(R.string.settings_evening_alert), style = MaterialTheme.typography.bodyMedium)
                                    Switch(
                                        checked = s.eveningAlert,
                                        onCheckedChange = { v -> onUpdateSettings { it.copy(eveningAlert = v) } },
                                        modifier = Modifier.testTag("settings_evening_alert_switch")
                                    )
                                }
                                if (s.eveningAlert) {
                                    TimePickerField(timeStr = s.eveningTime, label = "19:30", icon = Icons.Rounded.DarkMode, onTimePicked = { t ->
                                        if (t != null) onUpdateSettings { it.copy(eveningTime = t) }
                                    }, modifier = Modifier.fillMaxWidth())
                                }
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(stringResource(R.string.settings_sunday_alert), style = MaterialTheme.typography.bodyMedium)
                                    Switch(checked = s.sundayAlert, onCheckedChange = { v -> onUpdateSettings { it.copy(sundayAlert = v) } })
                                }
                                if (s.sundayAlert) {
                                    TimePickerField(timeStr = s.sundayTime, label = "18:00", icon = Icons.Rounded.AutoFixHigh, onTimePicked = { t ->
                                        if (t != null) onUpdateSettings { it.copy(sundayTime = t) }
                                    }, modifier = Modifier.fillMaxWidth())
                                }
                                HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = if (fullScreenGranted) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationImportant,
                                        contentDescription = null,
                                        tint = if (fullScreenGranted) cs.primary else cs.error
                                    )
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(stringResource(R.string.settings_fullscreen_title), style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            text = if (fullScreenGranted) stringResource(R.string.settings_fullscreen_granted)
                                            else stringResource(R.string.settings_fullscreen_missing),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (fullScreenGranted) cs.onSurfaceVariant else cs.error
                                        )
                                    }
                                }
                                if (!fullScreenGranted) {
                                    OutlinedButton(
                                        onClick = { ReminderScheduler.openFullScreenIntentSettings(context) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Rounded.Fullscreen, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(stringResource(R.string.settings_fullscreen_grant))
                                    }
                                }
                            }
                        }

                        SheetLabel(stringResource(R.string.settings_section_focus))
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = cs.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(Icons.Rounded.ScreenLockPortrait, contentDescription = null, tint = cs.primary)
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(stringResource(R.string.settings_focus_keep_awake), style = MaterialTheme.typography.bodyLarge)
                                            Text(
                                                stringResource(R.string.settings_focus_keep_awake_sub),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = cs.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Switch(
                                        checked = s.focusKeepAwake,
                                        onCheckedChange = { enable ->
                                            onUpdateSettings { it.copy(focusKeepAwake = enable) }
                                        },
                                        modifier = Modifier.testTag("settings_focus_keep_awake_switch")
                                    )
                                }

                                HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(Icons.Rounded.DoNotDisturbOn, contentDescription = null, tint = cs.primary)
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(stringResource(R.string.settings_focus_auto_dnd), style = MaterialTheme.typography.bodyLarge)
                                            Text(
                                                if (dndGranted) stringResource(R.string.settings_focus_auto_dnd_granted)
                                                else stringResource(R.string.settings_focus_auto_dnd_missing),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (dndGranted) cs.onSurfaceVariant else cs.error
                                            )
                                        }
                                    }
                                    Switch(
                                        checked = s.focusAutoDnd,
                                        onCheckedChange = { enable ->
                                            onUpdateSettings { it.copy(focusAutoDnd = enable) }
                                            if (enable && !dndGranted) {
                                                FocusSystemController.openDndSettings(context)
                                            }
                                        },
                                        modifier = Modifier.testTag("settings_focus_auto_dnd_switch")
                                    )
                                }

                                if (!dndGranted) {
                                    OutlinedButton(
                                        onClick = { FocusSystemController.openDndSettings(context) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Rounded.NotificationsOff, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(stringResource(R.string.settings_focus_grant_dnd))
                                    }
                                }
                            }
                        }
                    }

                    SettingsTab.TOOLS -> {
                        SheetLabel(stringResource(R.string.settings_section_groups))
                        SettingsRow(
                            icon = Icons.Rounded.Folder,
                            title = stringResource(R.string.settings_groups_title),
                            subtitle = "${state.groups.size} groupe${if (state.groups.size > 1) "s" else ""}",
                            onClick = { onOpenSheet(ActiveSheet.Groups) }
                        )

                        SheetLabel(stringResource(R.string.settings_section_ai))
                        SettingsRow(
                            icon = Icons.Rounded.AutoAwesome,
                            title = stringResource(R.string.settings_ai_title),
                            subtitle = if (s.aiKey.isNotBlank()) stringResource(R.string.settings_ai_configured, s.aiModel) else stringResource(R.string.settings_ai_hint),
                            onClick = { onOpenSheet(ActiveSheet.AiSetup) }
                        )

                        SheetLabel(stringResource(R.string.settings_section_widget))
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = cs.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Rounded.Widgets, contentDescription = null, tint = cs.primary)
                                Text(
                                    stringResource(R.string.settings_widget_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                        }
                    }

                    SettingsTab.DATA -> {
                        SheetLabel(stringResource(R.string.settings_section_account))
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = cs.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth().clickable {
                                if (state.account != null) onOpenSheet(ActiveSheet.Profile)
                                else if (state.supabaseConfigured) onOpenSheet(ActiveSheet.Login)
                                else onOpenSheet(ActiveSheet.NameEditor)
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier.size(38.dp).clip(CircleShape).background(cs.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Person, contentDescription = null, tint = cs.onPrimaryContainer, modifier = Modifier.size(20.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(displayName.ifBlank { stringResource(R.string.settings_profile_local) }, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        when {
                                            state.account != null -> when {
                                                state.syncBusy -> "${state.account.email} · Synchronisation…"
                                                state.syncError.isNotBlank() -> "${state.account.email} · ${state.syncError}"
                                                state.lastSyncMs > 0L -> "${state.account.email} · Synchronisé"
                                                else -> state.account.email
                                            }
                                            state.supabaseConfigured -> stringResource(R.string.settings_profile_sync_hint)
                                            else -> stringResource(R.string.settings_profile_name_hint)
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (state.account != null && state.syncError.isNotBlank()) cs.error else cs.onSurfaceVariant
                                    )
                                }
                                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = cs.onSurfaceVariant)
                            }
                        }

                        SheetLabel(stringResource(R.string.settings_section_data))
                        val exportErrMsg = stringResource(R.string.settings_export_error)
                        Surface(shape = RoundedCornerShape(18.dp), color = cs.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    if (s.lastBackup != null) stringResource(R.string.settings_last_backup, PtaskLogic.fmtFullFrenchDate(s.lastBackup)) else stringResource(R.string.settings_no_backup),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilledTonalButton(
                                        onClick = {
                                            runCatching {
                                                val json = onExportJson()
                                                val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                                                val file = File(dir, "ptask-backup-${PtaskLogic.today()}.json")
                                                file.writeText(json)
                                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                                val intent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "application/json"
                                                    putExtra(Intent.EXTRA_STREAM, uri)
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                context.startActivity(Intent.createChooser(intent, "Exporter la sauvegarde Ptask"))
                                            }.onFailure { onShowToast(exportErrMsg, SnackbarTone.ERROR) }
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.action_export))
                                    }
                                    OutlinedButton(
                                        onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.action_import))
                                    }
                                }
                                OutlinedButton(
                                    onClick = onCleanOld,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.action_clean_old))
                                }
                            }
                        }

                        SheetLabel(stringResource(R.string.settings_section_info))
                        SettingsRow(
                            icon = Icons.Rounded.NewReleases,
                            title = stringResource(R.string.settings_news_title, PtaskConstants.APP_VERSION),
                            subtitle = stringResource(R.string.settings_news_subtitle),
                            onClick = { onOpenSheet(ActiveSheet.News) }
                        )
                        SettingsRow(
                            icon = Icons.Rounded.Info,
                            title = stringResource(R.string.settings_about_title),
                            subtitle = stringResource(R.string.settings_about_subtitle, PtaskConstants.APP_VERSION),
                            onClick = { onOpenSheet(ActiveSheet.About) }
                        )

                        OutlinedButton(
                            onClick = { onOpenSheet(ActiveSheet.ResetConfirm) },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = cs.error),
                            border = BorderStroke(1.dp, cs.error.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("reset_all_button")
                        ) {
                            Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.action_reset_all))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(18.dp), color = cs.surfaceContainerLow, modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, contentDescription = null, tint = cs.primary)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = cs.onSurfaceVariant)
        }
    }
}

@Composable
private fun StepperRow(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            FilledTonalIconButton(onClick = onMinus) {
                Icon(Icons.Rounded.Remove, contentDescription = "Diminuer")
            }
            Text(value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.padding(horizontal = 8.dp))
            FilledTonalIconButton(onClick = onPlus) {
                Icon(Icons.Rounded.Add, contentDescription = "Augmenter")
            }
        }
    }
}

@Composable
fun ResetConfirmSheetContent(onConfirm: () -> Unit, onClose: () -> Unit) {
    var typed by remember { mutableStateOf("") }
    val cs = MaterialTheme.colorScheme
    val confirmWord = stringResource(R.string.settings_reset_confirm_word)
    val ok = typed.trim().uppercase() == confirmWord

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(stringResource(R.string.settings_reset_title), style = MaterialTheme.typography.titleLarge, color = cs.error)
        Text(
            stringResource(R.string.settings_reset_body),
            style = MaterialTheme.typography.bodyMedium,
            color = cs.onSurfaceVariant
        )
        OutlinedTextField(
            value = typed,
            onValueChange = { typed = it },
            placeholder = { Text(confirmWord) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onClose, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f).height(48.dp)) { Text(stringResource(R.string.action_cancel)) }
            Button(
                onClick = { onConfirm(); onClose() },
                enabled = ok,
                colors = ButtonDefaults.buttonColors(containerColor = cs.error, contentColor = cs.onError),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).height(48.dp)
            ) { Text(stringResource(R.string.action_clear)) }
        }
    }
}
