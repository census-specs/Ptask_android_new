package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.*
import com.example.ui.components.ptaskActionTap
import com.example.ui.components.ptaskNavTick
import com.example.ui.overlays.*
import com.example.ui.screens.*
import com.example.ui.sheets.*
import com.example.ui.theme.LocalPtaskColors

private data class NavDest(
    val view: PtaskView,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val NAV_DESTS = listOf(
    NavDest(PtaskView.TASKS, R.string.nav_tasks, Icons.Rounded.CheckCircle, Icons.Outlined.CheckCircle),
    NavDest(PtaskView.CALENDAR, R.string.nav_calendar, Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth),
    NavDest(PtaskView.HABITS, R.string.nav_habits, Icons.Rounded.Repeat, Icons.Outlined.Repeat),
    NavDest(PtaskView.GOALS, R.string.nav_goals, Icons.Rounded.TrackChanges, Icons.Outlined.TrackChanges),
    NavDest(PtaskView.STATS, R.string.nav_stats, Icons.Rounded.BarChart, Icons.Outlined.BarChart)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PtaskRoot(
    vm: PtaskViewModel,
    state: PtaskUiState
) {
    val cs = MaterialTheme.colorScheme
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollState = rememberScrollState()
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                vm.refreshOnResume()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Keep device screen awake during active Focus Mode work sessions
    val keepAwakeActive = state.focus != null && state.focus.running && state.focus.mode == "work" && state.settings.focusKeepAwake
    DisposableEffect(view, keepAwakeActive) {
        val prev = view.keepScreenOn
        view.keepScreenOn = keepAwakeActive
        onDispose { view.keepScreenOn = prev }
    }

    // Reset scroll when switching primary tab
    LaunchedEffect(state.view) { scrollState.scrollTo(0) }

    // Snackbar handler with optional Undo
    val currentTone = state.snackbar?.tone ?: SnackbarTone.INFO
    LaunchedEffect(state.snackbar?.id) {
        val msg = state.snackbar ?: return@LaunchedEffect
        val res = snackbarHostState.showSnackbar(
            message = msg.text,
            actionLabel = msg.undoLabel,
            duration = if (msg.undoLabel != null) SnackbarDuration.Long else SnackbarDuration.Short
        )
        if (res == SnackbarResult.ActionPerformed) msg.onUndo?.invoke()
        vm.clearSnackbar()
    }

    // Back handler when search is open
    BackHandler(enabled = state.searchOpen) {
        vm.toggleSearch()
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(cs.surface)) {
        val isExpanded = maxWidth >= 840.dp

        val mainContent: @Composable (Modifier) -> Unit = { m ->
            Column(
                modifier = m
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 18.dp)
                    .padding(bottom = if (state.focus != null && !state.focusOpen) 144.dp else 88.dp)
                    .widthIn(max = 680.dp)
                    .align(Alignment.TopCenter)
            ) {
                when (state.view) {
                    PtaskView.TASKS -> TasksScreen(
                        state = state,
                        sharedEntries = vm.sharedMyTasks(),
                        onQuickAdd = { vm.quickAddTask(it) },
                        onOpenMyDay = { vm.openMyDay() },
                        onOpenEveningReview = { vm.openEveningReview() },
                        onOpenSundayRitual = { vm.openSundayRitual() },
                        onOpenFocusPicker = { vm.openSheet(ActiveSheet.FocusPicker(it)) },
                        onOpenSnooze = { vm.openSheet(ActiveSheet.Snooze(it)) },
                        onOpenTaskEditor = { id, due, time -> vm.openSheet(ActiveSheet.TaskEditor(id, due, time)) },
                        onToggleTaskDone = { vm.toggleTaskDone(it) },
                        onToggleTaskExpanded = { vm.toggleTaskExpanded(it) },
                        onStartFocus = { vm.startFocusForTask(it) },
                        onToggleStar = { vm.toggleFocusStar(it) },
                        onToggleSub = { tid, sid -> vm.toggleSubTask(tid, sid) },
                        onAddSub = { tid, title -> vm.addInlineSubTask(tid, title) },
                        onEditSub = { tid, sid, txt -> vm.editInlineSubTask(tid, sid, txt) },
                        onDeleteSub = { tid, sid -> vm.deleteInlineSubTask(tid, sid) },
                        onToggleInbox = { vm.toggleInbox() },
                        onToggleOldDone = { vm.toggleOldDone() },
                        onToggleHabitToday = { vm.toggleHabitDay(it, state.todayKey) },
                        onEditHabit = { vm.openSheet(ActiveSheet.HabitEditor(it)) },
                        onOpenSharedGoal = { vm.openSheet(ActiveSheet.SharedDetail(it)) },
                        onStepDay = { vm.stepDay(it) },
                        onGoTodayTimeline = { vm.goToTodayTimeline() },
                        onPlanDay = { vm.planDay(state.dayDs) },
                        onOpenPlace = { vm.openSheet(ActiveSheet.PlaceTask(it, state.dayDs)) }
                    )

                    PtaskView.CALENDAR -> CalendarScreen(
                        state = state,
                        onPrevMonth = { vm.navigateCalendarMonth(-1) },
                        onNextMonth = { vm.navigateCalendarMonth(1) },
                        onSelectDay = { vm.selectCalendarDay(it) },
                        onAddTaskForDay = { vm.openSheet(ActiveSheet.TaskEditor(presetDue = it)) },
                        onToggleTaskDone = { vm.toggleTaskDone(it) },
                        onEditTask = { vm.openSheet(ActiveSheet.TaskEditor(taskId = it)) },
                        onToggleTaskExpanded = { vm.toggleTaskExpanded(it) },
                        onStartFocus = { vm.startFocusForTask(it) },
                        onToggleStar = { vm.toggleFocusStar(it) },
                        onOpenSnooze = { vm.openSheet(ActiveSheet.Snooze(it)) },
                        onToggleSub = { tid, sid -> vm.toggleSubTask(tid, sid) },
                        onAddSub = { tid, title -> vm.addInlineSubTask(tid, title) },
                        onEditSub = { tid, sid, txt -> vm.editInlineSubTask(tid, sid, txt) },
                        onDeleteSub = { tid, sid -> vm.deleteInlineSubTask(tid, sid) }
                    )

                    PtaskView.HABITS -> HabitsScreen(
                        state = state,
                        onToggleHabitDay = { id, ds -> vm.toggleHabitDay(id, ds) },
                        onEditHabit = { vm.openSheet(ActiveSheet.HabitEditor(it)) },
                        onCreateHabit = { vm.openSheet(ActiveSheet.HabitEditor()) }
                    )

                    PtaskView.GOALS -> GoalsScreen(
                        state = state,
                        onOpenGoalDetail = { vm.openSheet(ActiveSheet.GoalDetail(it)) },
                        onCreateGoal = { vm.openSheet(ActiveSheet.GoalEditor()) },
                        onOpenLogin = { vm.openSheet(ActiveSheet.Login) },
                        onOpenRegister = { vm.openSheet(ActiveSheet.Register) },
                        onOpenSharedNew = { vm.openSheet(ActiveSheet.SharedNew()) },
                        onOpenSharedJoin = { vm.openSheet(ActiveSheet.SharedJoinBox) },
                        onOpenSharedDetail = { vm.openSheet(ActiveSheet.SharedDetail(it)) },
                        onRefreshShared = { vm.refreshSharedGoals() }
                    )

                    PtaskView.STATS -> StatsScreen(
                        state = state,
                        onOpenEveningReview = { vm.openEveningReview() },
                        onOpenSundayRitual = { vm.openSundayRitual() },
                        onJumpToDay = { vm.jumpToCalendarDay(it) }
                    )
                }
            }
        }

        val topBarContent: @Composable () -> Unit = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cs.surface.copy(alpha = 0.94f))
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(cs.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = "Ptask", tint = cs.onPrimaryContainer, modifier = Modifier.size(22.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        val first = vm.shortFirstName()
                        val navTitle = NAV_DESTS.firstOrNull { it.view == state.view }?.labelRes?.let { stringResource(it) } ?: state.view.label
                        Text(
                            text = if (state.view == PtaskView.TASKS && first.isNotBlank()) stringResource(R.string.greeting_hello, first) else navTitle,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = PtaskLogic.capFirst(PtaskLogic.fmtTodayHeader()),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    if (state.view == PtaskView.TASKS) {
                        IconButton(onClick = { view.ptaskNavTick(); vm.toggleSearch() }, modifier = Modifier.testTag("search_button")) {
                            Icon(if (state.searchOpen) Icons.Rounded.SearchOff else Icons.Rounded.Search, contentDescription = stringResource(R.string.action_search))
                        }
                    }
                    IconButton(onClick = { view.ptaskActionTap(); vm.openAi() }, modifier = Modifier.testTag("ai_button")) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = stringResource(R.string.action_assistant))
                    }
                    IconButton(onClick = { view.ptaskActionTap(); vm.openSheet(ActiveSheet.Settings) }, modifier = Modifier.testTag("settings_button")) {
                        Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.action_settings))
                    }
                }

                // Search Bar
                AnimatedVisibility(visible = state.searchOpen && state.view == PtaskView.TASKS) {
                    OutlinedTextField(
                        value = state.query,
                        onValueChange = { vm.updateQuery(it) },
                        placeholder = { Text(stringResource(R.string.search_placeholder)) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (state.query.isNotEmpty()) {
                                IconButton(onClick = { vm.updateQuery("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_clear))
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp).testTag("search_input")
                    )
                }

                // Filter chips on Tasks view
                if (state.view == PtaskView.TASKS && state.query.isBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TaskFilter.entries.forEach { f ->
                            FilterChip(
                                selected = state.filter == f,
                                onClick = { view.ptaskNavTick(); vm.selectFilter(f) },
                                label = { Text(f.label) },
                                modifier = Modifier.testTag("filter_${f.id}")
                            )
                        }
                    }
                }
            }
        }

        val fabContent: @Composable () -> Unit = {
            if (state.view != PtaskView.STATS) {
                ExtendedFloatingActionButton(
                    onClick = {
                        view.ptaskActionTap()
                        when (state.view) {
                            PtaskView.TASKS -> vm.openSheet(ActiveSheet.TaskEditor(presetDue = if (state.filter == TaskFilter.DAY) state.dayDs else state.todayKey))
                            PtaskView.CALENDAR -> vm.openSheet(ActiveSheet.TaskEditor(presetDue = state.calSel))
                            PtaskView.HABITS -> vm.openSheet(ActiveSheet.HabitEditor())
                            PtaskView.GOALS -> vm.openSheet(ActiveSheet.GoalEditor())
                            PtaskView.STATS -> Unit
                        }
                    },
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = {
                        Text(
                            stringResource(
                                when (state.view) {
                                    PtaskView.HABITS -> R.string.fab_habit
                                    PtaskView.GOALS -> R.string.fab_goal
                                    else -> R.string.fab_task
                                }
                            )
                        )
                    },
                    containerColor = cs.primaryContainer,
                    contentColor = cs.onPrimaryContainer,
                    modifier = Modifier.testTag("main_fab")
                )
            }
        }

        if (isExpanded) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(
                    containerColor = cs.surfaceContainer,
                    modifier = Modifier.fillMaxHeight().statusBarsPadding()
                ) {
                    Spacer(Modifier.height(12.dp))
                    NAV_DESTS.forEach { d ->
                        val sel = state.view == d.view
                        val lbl = stringResource(d.labelRes)
                        NavigationRailItem(
                            selected = sel,
                            onClick = { view.ptaskNavTick(); vm.selectView(d.view) },
                            icon = { Icon(if (sel) d.selectedIcon else d.unselectedIcon, contentDescription = lbl) },
                            label = { Text(lbl, maxLines = 1) }
                        )
                    }
                }
                Scaffold(
                    containerColor = cs.surface,
                    snackbarHost = { PtaskSnackbarHost(snackbarHostState, currentTone) },
                    topBar = topBarContent,
                    floatingActionButton = fabContent,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0)
                ) { innerPadding ->
                    Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                        mainContent(Modifier.align(Alignment.TopCenter))
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .widthIn(max = 460.dp)
                        ) {
                            FocusMiniBar(
                                session = state.focus,
                                visible = !state.focusOpen,
                                taskTitle = vm.focusTitle(state.focus),
                                remainingMs = state.focus?.let { vm.fcRemain(it, state.focusTickMs) } ?: 0L,
                                dndActive = state.focus?.prevInterruptionFilter != null,
                                onOpen = { vm.openFocusOverlay() },
                                onTogglePause = { if (state.focus?.running == true) vm.pauseFocus() else vm.resumeFocus() }
                            )
                        }
                    }
                }
            }
        } else {
            Scaffold(
                containerColor = cs.surface,
                snackbarHost = { PtaskSnackbarHost(snackbarHostState, currentTone) },
                topBar = topBarContent,
                bottomBar = {
                    PtaskFloatingBottomBar(
                        currentView = state.view,
                        onSelectView = { vm.selectView(it) }
                    )
                },
                floatingActionButton = fabContent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0)
            ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    mainContent(Modifier.align(Alignment.TopCenter))
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 16.dp, end = if (state.view == PtaskView.STATS) 16.dp else 136.dp, bottom = 12.dp)
                    ) {
                        FocusMiniBar(
                            session = state.focus,
                            visible = !state.focusOpen,
                            taskTitle = vm.focusTitle(state.focus),
                            remainingMs = state.focus?.let { vm.fcRemain(it, state.focusTickMs) } ?: 0L,
                            dndActive = state.focus?.prevInterruptionFilter != null,
                            onOpen = { vm.openFocusOverlay() },
                            onTogglePause = { if (state.focus?.running == true) vm.pauseFocus() else vm.resumeFocus() }
                        )
                    }
                }
            }
        }

        // Modal Bottom Sheet Router
        val sheet = state.activeSheet
        if (sheet != null) {
            ModalBottomSheet(
                onDismissRequest = { vm.closeSheet() },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = cs.surface
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Show inline toast banner inside ModalBottomSheet (Scaffold snackbar sits behind the dialog window)
                    val activeMsg = state.snackbar
                    AnimatedVisibility(visible = activeMsg != null, enter = fadeIn(), exit = fadeOut()) {
                        if (activeMsg != null) {
                            val bg = when (activeMsg.tone) {
                                SnackbarTone.ERROR -> cs.errorContainer
                                SnackbarTone.SUCCESS -> LocalPtaskColors.current.success.copy(alpha = 0.16f)
                                SnackbarTone.WARNING -> cs.tertiaryContainer
                                else -> cs.primaryContainer
                            }
                            val fg = when (activeMsg.tone) {
                                SnackbarTone.ERROR -> cs.onErrorContainer
                                SnackbarTone.SUCCESS -> LocalPtaskColors.current.success
                                SnackbarTone.WARNING -> cs.onTertiaryContainer
                                else -> cs.onPrimaryContainer
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = bg,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp)
                                    .padding(bottom = 10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = when (activeMsg.tone) {
                                            SnackbarTone.ERROR -> Icons.Rounded.ErrorOutline
                                            SnackbarTone.SUCCESS -> Icons.Rounded.CheckCircleOutline
                                            SnackbarTone.WARNING -> Icons.Rounded.WarningAmber
                                            else -> Icons.Rounded.Info
                                        },
                                        contentDescription = null,
                                        tint = fg,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = activeMsg.text,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = fg,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                    when (sheet) {
                    is ActiveSheet.TaskEditor -> TaskSheetContent(
                        state = state,
                        taskId = sheet.taskId,
                        presetDue = sheet.presetDue,
                        presetTime = sheet.presetTime,
                        presetGoalId = sheet.presetGoalId,
                        onSave = { t, isNew -> vm.saveTask(t, isNew) },
                        onDelete = { vm.deleteTask(it) },
                        onStartFocus = { vm.startFocusForTask(it) },
                        onOpenGroups = { vm.openSheet(ActiveSheet.Groups) },
                        onClose = { vm.closeSheet() }
                    )
                    is ActiveSheet.HabitEditor -> HabitSheetContent(
                        state = state,
                        habitId = sheet.habitId,
                        onSave = { h, isNew -> vm.saveHabit(h, isNew) },
                        onDelete = { vm.deleteHabit(it) },
                        onClose = { vm.closeSheet() }
                    )
                    is ActiveSheet.GoalEditor -> GoalSheetContent(
                        state = state,
                        goalId = sheet.goalId,
                        onSave = { g, isNew -> vm.saveGoal(g, isNew) },
                        onDelete = { vm.deleteGoal(it) },
                        onClose = { vm.closeSheet() }
                    )
                    is ActiveSheet.GoalDetail -> GoalDetailSheetContent(
                        state = state,
                        goalId = sheet.goalId,
                        onEditGoal = { vm.openSheet(ActiveSheet.GoalEditor(it)) },
                        onAddTask = { vm.openSheet(ActiveSheet.TaskEditor(presetGoalId = it, presetDue = state.todayKey)) },
                        onToggleTask = { vm.toggleTaskDone(it) },
                        onEditTask = { vm.openSheet(ActiveSheet.TaskEditor(taskId = it)) },
                        onStartFocus = { vm.startFocusForGoal(it) },
                        onShareProject = { vm.shareExistingGoal(it) },
                        onClose = { vm.closeSheet() }
                    )
                    ActiveSheet.Groups -> GroupsSheetContent(
                        groups = state.groups,
                        onAdd = { n, c -> vm.addGroup(n, c) },
                        onDelete = { vm.deleteGroup(it) },
                        onClose = { vm.closeSheet() }
                    )
                    is ActiveSheet.Snooze -> SnoozeSheetContent(
                        taskIds = sheet.taskIds,
                        today = state.todayKey,
                        onMove = { ids, d -> vm.moveTasks(ids, d) },
                        onClose = { vm.closeSheet() }
                    )
                    is ActiveSheet.FocusPicker -> FocusPickerSheetContent(
                        state = state,
                        dateStr = sheet.dateStr,
                        onSave = { ds, ids -> vm.saveFocusPicks(ds, ids) },
                        onClose = { vm.closeSheet() }
                    )
                    is ActiveSheet.PlaceTask -> PlaceTaskSheetContent(
                        state = state,
                        taskId = sheet.taskId,
                        dateStr = sheet.dateStr,
                        onPlace = { id, ds, hh -> vm.placeTaskAt(id, ds, hh) },
                        onClose = { vm.closeSheet() }
                    )
                    is ActiveSheet.LockedMoment -> LockedMomentSheetContent(
                        kind = sheet.kind,
                        onClose = { vm.closeSheet() }
                    )
                    ActiveSheet.Settings -> SettingsSheetContent(
                        state = state,
                        displayName = vm.displayName(),
                        onUpdateSettings = { vm.updateSettings(it) },
                        onExportJson = { vm.exportBackupJson() },
                        onImportJson = { vm.importBackupJson(it) },
                        onCleanOld = { vm.cleanOldDone() },
                        onOpenSheet = { vm.openSheet(it) },
                        onShowToast = { msg, tone -> vm.showToast(msg, tone) }
                    )
                    ActiveSheet.ResetConfirm -> ResetConfirmSheetContent(
                        onConfirm = { vm.resetAllData() },
                        onClose = { vm.closeSheet() }
                    )
                    ActiveSheet.About -> AboutSheetContent(
                        onOpenNews = { vm.openNews() },
                        onClose = { vm.closeSheet() }
                    )
                    ActiveSheet.News -> NewsSheetContent(onClose = { vm.closeSheet() })
                    ActiveSheet.AiSetup -> AiSetupSheetContent(
                        settings = state.settings,
                        onSave = { k, m ->
                            vm.updateSettings { it.copy(aiKey = k, aiModel = m) }
                            vm.showToast(
                                if (k.isNotBlank()) "Clé Gemini enregistrée" else "Clé Gemini effacée",
                                if (k.isNotBlank()) SnackbarTone.SUCCESS else SnackbarTone.INFO
                            )
                        },
                        onClose = { vm.closeSheet() }
                    )
                    ActiveSheet.NameEditor -> NameEditorSheetContent(
                        current = state.settings.username,
                        onSave = { vm.saveLocalUsername(it) },
                        onClose = { vm.closeSheet() }
                    )
                    ActiveSheet.Login -> LoginSheetContent(
                        busy = state.authBusy,
                        onSignIn = { e, p -> vm.signIn(e, p) { vm.closeSheet() } },
                        onOpenRegister = { vm.openSheet(ActiveSheet.Register) },
                        onOpenForgot = { vm.openSheet(ActiveSheet.ForgotPassword) }
                    )
                    ActiveSheet.Register -> RegisterSheetContent(
                        busy = state.authBusy,
                        onRegister = { f, l, u, e, ph, p, p2 -> vm.register(f, l, u, e, ph, p, p2) { vm.closeSheet() } },
                        onOpenLogin = { vm.openSheet(ActiveSheet.Login) }
                    )
                    ActiveSheet.ForgotPassword -> ForgotPasswordSheetContent(
                        busy = state.authBusy,
                        onReset = { vm.resetPassword(it) { vm.closeSheet() } },
                        onClose = { vm.closeSheet() }
                    )
                    ActiveSheet.Profile -> state.account?.let { acc ->
                        ProfileSheetContent(
                            account = acc,
                            syncBusy = state.syncBusy,
                            syncError = state.syncError,
                            lastSyncMs = state.lastSyncMs,
                            onSyncNow = {
                                vm.syncPersonalData(showFeedback = true)
                                vm.refreshSharedGoals()
                            },
                            onSignOut = { vm.signOut() },
                            onClose = { vm.closeSheet() }
                        )
                    }
                    is ActiveSheet.SharedNew -> SharedNewSheetContent(
                        busy = state.sharedBusy,
                        presetName = sheet.presetName,
                        presetDue = sheet.presetDue,
                        presetColor = sheet.presetColor,
                        presetTasks = sheet.presetTasks,
                        onCreate = { n, d, due, cap, col, tasks -> vm.createSharedGoal(n, d, due, cap, col, tasks) }
                    )
                    is ActiveSheet.SharedDetail -> SharedDetailSheetContent(
                        state = state,
                        goalId = sheet.goalId,
                        busy = state.sharedBusy,
                        onRefresh = { vm.refreshSharedGoals() },
                        onStartFocus = { title, dur -> vm.startFocusForCustom(title, dur) },
                        onAction = { fn, params, msg -> vm.sharedGoalAction(fn, params, msg) },
                        onVoidAction = { fn, params, removeId, msg, onOk -> vm.sharedGoalVoidAction(fn, params, removeId, msg, onOk) },
                        onShowToast = { msg, tone -> vm.showToast(msg, tone) },
                        onClose = { vm.closeSheet() }
                    )
                    ActiveSheet.SharedJoinBox -> SharedJoinBoxSheetContent(
                        busy = state.sharedBusy,
                        onPreview = { vm.previewJoinSharedGoal(it) }
                    )
                    is ActiveSheet.SharedJoinPreview -> SharedJoinPreviewSheetContent(
                        busy = state.sharedBusy,
                        goal = sheet.goal,
                        onJoin = { vm.joinSharedGoal(it) },
                        onClose = { vm.closeSheet() }
                    )
                }
                }
            }
        }

        // Full-screen animated overlays
        AnimatedVisibility(visible = state.showMyDay, enter = fadeIn(), exit = fadeOut()) {
            MyDayOverlay(
                state = state,
                shortName = vm.shortFirstName(),
                onQuickAddToday = { vm.quickAddTask(it, forceToday = true) },
                onToggleTask = { vm.toggleTaskDone(it) },
                onClose = { vm.closeMyDay() }
            )
        }

        AnimatedVisibility(visible = state.showEveningReview, enter = fadeIn(), exit = fadeOut()) {
            EveningReviewOverlay(
                state = state,
                onMoveTasks = { ids, d -> vm.moveTasks(ids, d) },
                onSaveReview = { emo, mood, note ->
                    vm.saveReviewPatch(state.todayKey) { it.copy(emoji = emo, mood = mood, note = note) }
                    vm.showToast("Bilan enregistré", SnackbarTone.SUCCESS)
                },
                onPickTomorrowFocus = {
                    vm.openSheet(ActiveSheet.FocusPicker(PtaskLogic.addDays(state.todayKey, 1)))
                },
                onClose = { vm.closeEveningReview() }
            )
        }

        AnimatedVisibility(visible = state.showSundayRitual, enter = fadeIn(), exit = fadeOut()) {
            SundayRitualOverlay(
                state = state,
                onSpreadOverdue = { vm.spreadOverdueAcrossWeek(it) },
                onBalanceWeek = { vm.balanceWeek(it) },
                onRestoreSnapshot = { vm.restoreTasksSnapshot(it) },
                onSaveRitual = { wkStart, intent, monTop ->
                    vm.saveReviewPatch(wkStart) { it.copy(intent = intent, wk = true) }
                    if (monTop.isNotEmpty()) vm.saveFocusPicks(wkStart, monTop)
                    vm.showToast("Semaine prête", SnackbarTone.SUCCESS)
                },
                onClose = { vm.closeSundayRitual() }
            )
        }

        AnimatedVisibility(visible = state.focus != null && state.focusOpen, enter = fadeIn(), exit = fadeOut()) {
            val f = state.focus ?: return@AnimatedVisibility
            val task = state.tasks.firstOrNull { it.id == f.taskId }
            FocusTimerOverlay(
                session = f,
                title = vm.focusTitle(f),
                canCompleteTask = task != null && !task.done,
                remainingMs = vm.fcRemain(f, state.focusTickMs),
                keepAwake = state.settings.focusKeepAwake,
                autoDnd = state.settings.focusAutoDnd,
                onToggleKeepAwake = { on -> vm.updateSettings { it.copy(focusKeepAwake = on) } },
                onToggleAutoDnd = { on -> vm.updateSettings { it.copy(focusAutoDnd = on) } },
                onDndPermissionChanged = { vm.syncFocusDnd() },
                onMinimize = { vm.minimizeFocusOverlay() },
                onSelectLen = { vm.setFocusLength(it) },
                onStart = { vm.resumeFocus() },
                onPause = { vm.pauseFocus() },
                onExtend5 = { vm.extendFocus5() },
                onFinishEarly = { vm.finishFocus(auto = false) },
                onStartBreak = { vm.startFocusBreak(5) },
                onStartAgain = { vm.startFocusAgain() },
                onCompleteTask = { vm.completeFocusTaskAndClose() },
                onClose = { vm.closeFocus() }
            )
        }

        AnimatedVisibility(visible = state.showAiSheet, enter = fadeIn(), exit = fadeOut()) {
            AiAssistantOverlay(
                state = state,
                onSend = { vm.sendAiMessage(it) },
                onNewChat = { vm.newAiChat() },
                onSelectChat = { vm.selectAiChat(it) },
                onDeleteChat = { vm.deleteAiChat(it) },
                onOpenSetup = { vm.openSheet(ActiveSheet.AiSetup) },
                onClose = { vm.closeAi() }
            )
        }

        AnimatedVisibility(visible = state.showOnboarding, enter = fadeIn(), exit = fadeOut()) {
            OnboardingOverlay(
                supabaseConfigured = state.supabaseConfigured,
                onContinueLocal = { vm.finishOnboarding(openNamePrompt = true) },
                onOpenLogin = { vm.finishOnboarding(false); vm.openSheet(ActiveSheet.Login) },
                onOpenRegister = { vm.finishOnboarding(false); vm.openSheet(ActiveSheet.Register) }
            )
        }
    }
}

@Composable
private fun PtaskFloatingBottomBar(
    currentView: PtaskView,
    onSelectView: (PtaskView) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val view = LocalView.current
    val isDark = LocalPtaskColors.current.isDark
    val dockColor = if (isDark) cs.surfaceContainerHigh.copy(alpha = 0.90f) else cs.surfaceContainerLowest.copy(alpha = 0.93f)
    val borderColor = cs.outlineVariant.copy(alpha = if (isDark) 0.36f else 0.56f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(15.dp),
            color = dockColor,
            tonalElevation = 2.dp,
            shadowElevation = 10.dp,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NAV_DESTS.forEach { d ->
                    val sel = currentView == d.view
                    val lbl = stringResource(d.labelRes)
                    val itemBg by animateColorAsState(
                        targetValue = if (sel) cs.primary.copy(alpha = if (isDark) 0.22f else 0.13f) else Color.Transparent,
                        label = "nav_bg"
                    )
                    val tint by animateColorAsState(
                        targetValue = if (sel) cs.primary else cs.onSurfaceVariant,
                        label = "nav_tint"
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (sel) 1.07f else 1f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                        label = "nav_scale"
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(itemBg)
                            .clickable { view.ptaskNavTick(); onSelectView(d.view) }
                            .testTag("nav_${d.view.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.padding(horizontal = 2.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = if (sel) d.selectedIcon else d.unselectedIcon,
                                contentDescription = lbl,
                                tint = tint,
                                modifier = Modifier.size(22.dp).scale(iconScale)
                            )
                            Text(
                                text = lbl,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.5.sp,
                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                    letterSpacing = 0.sp
                                ),
                                color = tint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PtaskSnackbarHost(
    hostState: SnackbarHostState,
    tone: SnackbarTone
) {
    val cs = MaterialTheme.colorScheme
    val extra = LocalPtaskColors.current

    SnackbarHost(hostState = hostState) { data ->
        val (icon, accent, container, fg) = when (tone) {
            SnackbarTone.SUCCESS -> Quad(Icons.Rounded.CheckCircle, extra.success, cs.inverseSurface, cs.inverseOnSurface)
            SnackbarTone.WARNING -> Quad(Icons.Rounded.WarningAmber, extra.prioMed, cs.inverseSurface, cs.inverseOnSurface)
            SnackbarTone.ERROR -> Quad(Icons.Rounded.ErrorOutline, cs.error, cs.errorContainer, cs.onErrorContainer)
            SnackbarTone.REMINDER -> Quad(Icons.Rounded.NotificationsActive, cs.primary, cs.inverseSurface, cs.inverseOnSurface)
            SnackbarTone.INFO -> Quad(Icons.Rounded.Info, cs.primary, cs.inverseSurface, cs.inverseOnSurface)
        }
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = container,
            shadowElevation = 6.dp,
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                Text(
                    text = data.visuals.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = fg,
                    modifier = Modifier.weight(1f)
                )
                data.visuals.actionLabel?.let { label ->
                    TextButton(
                        onClick = { data.performAction() },
                        colors = ButtonDefaults.textButtonColors(contentColor = accent)
                    ) {
                        Text(label, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
