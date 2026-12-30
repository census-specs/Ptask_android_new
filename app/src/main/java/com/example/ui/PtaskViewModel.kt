package com.example.ui

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.*
import com.example.notifications.FocusSystemController
import com.example.notifications.NotificationKind
import com.example.notifications.ReminderScheduler
import com.example.widget.PtaskWidgetProvider
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.util.Calendar
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

sealed class ActiveSheet {
    data class TaskEditor(val taskId: String? = null, val presetDue: String? = null, val presetTime: String? = null, val presetGoalId: String? = null) : ActiveSheet()
    data class HabitEditor(val habitId: String? = null) : ActiveSheet()
    data class GoalEditor(val goalId: String? = null) : ActiveSheet()
    data class GoalDetail(val goalId: String) : ActiveSheet()
    data object Groups : ActiveSheet()
    data class Snooze(val taskIds: List<String>) : ActiveSheet()
    data class FocusPicker(val dateStr: String) : ActiveSheet()
    data class PlaceTask(val taskId: String, val dateStr: String) : ActiveSheet()
    data class LockedMoment(val kind: String) : ActiveSheet() // "evening" or "ritual"
    data object Settings : ActiveSheet()
    data object ResetConfirm : ActiveSheet()
    data object About : ActiveSheet()
    data object News : ActiveSheet()
    data object AiSetup : ActiveSheet()
    data object NameEditor : ActiveSheet()
    data object Login : ActiveSheet()
    data object Register : ActiveSheet()
    data object ForgotPassword : ActiveSheet()
    data object Profile : ActiveSheet()
    data class SharedNew(
        val presetName: String = "",
        val presetDue: String? = null,
        val presetColor: String = PtaskConstants.COLORS[0],
        val presetTasks: List<Pair<String, Int?>> = emptyList()
    ) : ActiveSheet()
    data class SharedDetail(val goalId: String) : ActiveSheet()
    data object SharedJoinBox : ActiveSheet()
    data class SharedJoinPreview(val goal: SharedGoal) : ActiveSheet()
}

enum class SnackbarTone { INFO, SUCCESS, WARNING, ERROR, REMINDER }

data class SnackbarMessage(
    val id: Long = System.nanoTime(),
    val text: String,
    val tone: SnackbarTone = SnackbarTone.INFO,
    val undoLabel: String? = null,
    val onUndo: (() -> Unit)? = null
)

data class PtaskUiState(
    val loaded: Boolean = false,
    val view: PtaskView = PtaskView.TASKS,
    val filter: TaskFilter = TaskFilter.TODAY,
    val searchOpen: Boolean = false,
    val query: String = "",
    val dayDs: String = PtaskLogic.today(),
    val calYear: Int = Calendar.getInstance().get(Calendar.YEAR),
    val calMonth: Int = Calendar.getInstance().get(Calendar.MONTH),
    val calSel: String = PtaskLogic.today(),
    val groups: List<GroupItem> = emptyList(),
    val goals: List<GoalItem> = emptyList(),
    val tasks: List<TaskItem> = emptyList(),
    val habits: List<HabitItem> = emptyList(),
    val reviews: Map<String, DayReview> = emptyMap(),
    val settings: PtaskSettings = PtaskSettings(),
    val focus: FocusSession? = null,
    val focusOpen: Boolean = false,
    val focusTickMs: Long = System.currentTimeMillis(),
    val expandedTaskIds: Set<String> = emptySet(),
    val inboxOpen: Boolean = false,
    val showOldDone: Boolean = false,
    val activeSheet: ActiveSheet? = null,
    val showMyDay: Boolean = false,
    val showEveningReview: Boolean = false,
    val showSundayRitual: Boolean = false,
    val showOnboarding: Boolean = false,
    val showAiSheet: Boolean = false,
    val chats: List<ChatConversation> = emptyList(),
    val curChatId: String? = null,
    val aiPending: Boolean = false,
    val account: AccountProfile? = null,
    val sharedGoals: List<SharedGoal> = emptyList(),
    val sharedError: String = "",
    val sharedLoading: Boolean = false,
    val authBusy: Boolean = false,
    val sharedBusy: Boolean = false,
    val pendingJoinSlug: String? = null,
    val supabaseConfigured: Boolean = false,
    val syncBusy: Boolean = false,
    val syncError: String = "",
    val lastSyncMs: Long = 0L,
    val lastFocusLen: Int = 25,
    val habitNotified: Map<String, String> = emptyMap(),
    val todayKey: String = PtaskLogic.today(),
    val snackbar: SnackbarMessage? = null
)

@OptIn(kotlinx.coroutines.FlowPreview::class)
class PtaskViewModel(
    private val app: Application,
    private val container: AppContainer
) : AndroidViewModel(app) {

    private val repo = container.repository
    private val prefs = repo.prefs
    val supabase = container.supabase
    private val assistant = container.assistant

    private val _uiState = MutableStateFlow(PtaskUiState(supabaseConfigured = supabase.isConfigured))
    val uiState: StateFlow<PtaskUiState> = _uiState.asStateFlow()

    private val syncMutex = Mutex()
    private var syncQueue: PersonalSyncQueue = PersonalSyncQueue()
    private var syncQueueLoaded = false
    private var syncPushJob: Job? = null

    init {
        viewModelScope.launch {
            syncQueue = prefs.syncQueueFlow.first()
            syncQueueLoaded = true
            _uiState.update { it.copy(lastSyncMs = syncQueue.lastSyncMs) }
        }
        viewModelScope.launch {
            combine(
                repo.groupsFlow,
                repo.goalsFlow,
                repo.tasksFlow,
                repo.habitsFlow,
                repo.reviewsFlow
            ) { groups, goals, tasks, habits, reviews ->
                Triple(Triple(groups, goals, tasks), habits, reviews)
            }.collect { (ggt, habits, reviews) ->
                _uiState.update {
                    it.copy(
                        loaded = true,
                        groups = ggt.first,
                        goals = ggt.second,
                        tasks = ggt.third,
                        habits = habits,
                        reviews = reviews
                    )
                }
            }
        }
        var onboardingChecked = false
        viewModelScope.launch {
            prefs.settingsFlow.collect { s ->
                _uiState.update { cur ->
                    val showOnb = if (!onboardingChecked) {
                        onboardingChecked = true
                        !s.onboarded
                    } else if (s.onboarded) {
                        false
                    } else {
                        cur.showOnboarding
                    }
                    cur.copy(
                        settings = s,
                        showOnboarding = showOnb
                    )
                }
            }
        }
        viewModelScope.launch {
            prefs.focusFlow.collect { f -> _uiState.update { it.copy(focus = f) } }
        }
        viewModelScope.launch {
            prefs.chatsFlow.collect { c -> _uiState.update { it.copy(chats = c) } }
        }
        viewModelScope.launch {
            prefs.curChatFlow.collect { id -> _uiState.update { it.copy(curChatId = id) } }
        }
        var initialCloudSynced = false
        viewModelScope.launch {
            prefs.accountFlow.collect { acc ->
                _uiState.update { it.copy(account = acc) }
                if (acc != null && supabase.isConfigured && !initialCloudSynced) {
                    initialCloudSynced = true
                    refreshSharedGoals()
                    syncPersonalData(showFeedback = false)
                } else if (acc == null) {
                    initialCloudSynced = false
                }
            }
        }
        viewModelScope.launch {
            prefs.sharedGoalsFlow.collect { list -> _uiState.update { it.copy(sharedGoals = list) } }
        }
        viewModelScope.launch {
            prefs.habitNotifiedFlow.collect { m -> _uiState.update { it.copy(habitNotified = m) } }
        }
        viewModelScope.launch {
            prefs.lastFocusLenFlow.collect { l -> _uiState.update { it.copy(lastFocusLen = l) } }
        }
        viewModelScope.launch {
            val savedView = prefs.lastViewFlow.first()
            val savedFilter = prefs.lastFilterFlow.first()
            _uiState.update { it.copy(view = savedView, filter = savedFilter) }
        }
        // Keep Android AlarmManager notifications synced with tasks, habits & settings
        viewModelScope.launch {
            combine(repo.tasksFlow, repo.habitsFlow, prefs.settingsFlow) { tasks, habits, settings ->
                Triple(tasks, habits, settings)
            }.debounce(600).collect { (tasks, habits, settings) ->
                ReminderScheduler.rescheduleAll(app, tasks, habits, settings)
                PtaskWidgetProvider.refreshAll(app)
            }
        }
        // Prompt What's New once after onboarding when APP_VERSION changed
        viewModelScope.launch {
            delay(800)
            val s = _uiState.value
            if (s.settings.onboarded && s.settings.seenVersion != PtaskConstants.APP_VERSION && s.activeSheet == null && !s.showOnboarding) {
                openNews()
            }
        }
        // Focus timer tick loop
        viewModelScope.launch {
            while (true) {
                delay(500)
                val f = _uiState.value.focus
                if (f != null && f.running) {
                    val now = System.currentTimeMillis()
                    _uiState.update { it.copy(focusTickMs = now) }
                    if (fcRemain(f, now) <= 0L) {
                        finishFocus(auto = true)
                    }
                }
            }
        }
        // Periodic day tick & in-app reminders loop
        viewModelScope.launch {
            while (true) {
                delay(20_000)
                val t = PtaskLogic.today()
                if (t != _uiState.value.todayKey) {
                    _uiState.update { it.copy(todayKey = t, dayDs = if (it.dayDs == it.todayKey) t else it.dayDs, calSel = if (it.calSel == it.todayKey) t else it.calSel) }
                }
                checkReminders()
            }
        }
    }

    // ---- Navigation & UI Chrome ----
    fun selectView(view: PtaskView) {
        _uiState.update {
            it.copy(
                view = view,
                query = if (view != PtaskView.TASKS) "" else it.query,
                searchOpen = if (view != PtaskView.TASKS) false else it.searchOpen
            )
        }
        val filter = _uiState.value.filter
        viewModelScope.launch { prefs.saveLastNav(view, filter) }
        if (view == PtaskView.GOALS) refreshSharedGoals()
    }

    fun selectFilter(filter: TaskFilter) {
        _uiState.update { it.copy(filter = filter) }
        val view = _uiState.value.view
        viewModelScope.launch { prefs.saveLastNav(view, filter) }
    }

    fun toggleSearch() {
        _uiState.update {
            val next = !it.searchOpen
            it.copy(searchOpen = next, query = if (next) it.query else "")
        }
    }

    fun updateQuery(q: String) {
        _uiState.update { it.copy(query = q) }
    }

    fun toggleTheme() {
        val next = if (_uiState.value.settings.theme == "light") "dark" else "light"
        updateSettings { it.copy(theme = next) }
    }

    fun updateSettings(transform: (PtaskSettings) -> PtaskSettings) {
        val prev = _uiState.value.settings
        var next = transform(prev)
        if (PtaskLogic.okTime(next.workStart) && PtaskLogic.okTime(next.workEnd) &&
            PtaskLogic.tmin(next.workStart) >= PtaskLogic.tmin(next.workEnd)
        ) {
            showToast("L'heure de fin doit être après le début", SnackbarTone.WARNING)
            next = prev
            return
        }
        _uiState.update { it.copy(settings = next) }
        viewModelScope.launch { prefs.saveSettings(next) }
        if (prev.focusAutoDnd != next.focusAutoDnd) {
            syncFocusDnd()
        }
        if (PtaskLogic.syncedSettingsDiffer(prev, next)) {
            markSettingsDirty()
        }
    }

    fun showToast(text: String, tone: SnackbarTone = SnackbarTone.INFO, undo: (() -> Unit)? = null) {
        _uiState.update {
            it.copy(
                snackbar = SnackbarMessage(
                    text = text,
                    tone = tone,
                    undoLabel = if (undo != null) "Annuler" else null,
                    onUndo = undo
                )
            )
        }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbar = null) }
    }

    fun openSheet(sheet: ActiveSheet?) {
        _uiState.update { it.copy(activeSheet = sheet) }
    }

    fun closeSheet() {
        _uiState.update { it.copy(activeSheet = null) }
    }

    fun toggleInbox() = _uiState.update { it.copy(inboxOpen = !it.inboxOpen) }
    fun toggleOldDone() = _uiState.update { it.copy(showOldDone = !it.showOldDone) }

    fun toggleTaskExpanded(id: String) {
        _uiState.update {
            val set = it.expandedTaskIds.toMutableSet()
            if (!set.add(id)) set.remove(id)
            it.copy(expandedTaskIds = set)
        }
    }

    fun stepDay(delta: Int) {
        _uiState.update { it.copy(dayDs = PtaskLogic.addDays(it.dayDs, delta)) }
    }

    fun goToTodayTimeline() {
        _uiState.update { it.copy(dayDs = PtaskLogic.today()) }
    }

    fun navigateCalendarMonth(delta: Int) {
        _uiState.update {
            var m = it.calMonth + delta
            var y = it.calYear
            if (m < 0) { m = 11; y-- }
            if (m > 11) { m = 0; y++ }
            it.copy(calMonth = m, calYear = y)
        }
    }

    fun selectCalendarDay(ds: String) {
        _uiState.update { it.copy(calSel = ds) }
    }

    fun jumpToCalendarDay(ds: String) {
        val cal = PtaskLogic.parseCal(ds)
        _uiState.update {
            it.copy(
                view = PtaskView.CALENDAR,
                calSel = ds,
                calYear = cal.get(Calendar.YEAR),
                calMonth = cal.get(Calendar.MONTH)
            )
        }
    }

    fun openMyDay() = _uiState.update { it.copy(showMyDay = true) }
    fun closeMyDay() = _uiState.update { it.copy(showMyDay = false) }

    fun openEveningReview(force: Boolean = false) {
        if (!force && !PtaskLogic.eveningOpen(_uiState.value.reviews)) {
            openSheet(ActiveSheet.LockedMoment("evening"))
            return
        }
        _uiState.update { it.copy(showEveningReview = true) }
    }

    fun closeEveningReview() = _uiState.update { it.copy(showEveningReview = false) }

    fun openSundayRitual() {
        if (!PtaskLogic.ritualOpen()) {
            openSheet(ActiveSheet.LockedMoment("ritual"))
            return
        }
        _uiState.update { it.copy(showSundayRitual = true) }
    }

    fun closeSundayRitual() = _uiState.update { it.copy(showSundayRitual = false) }

    fun finishOnboarding(openNamePrompt: Boolean = false) {
        updateSettings { it.copy(onboarded = true, seenVersion = PtaskConstants.APP_VERSION) }
        _uiState.update { it.copy(showOnboarding = false) }
        if (openNamePrompt && _uiState.value.settings.username.isBlank() && _uiState.value.account == null) {
            openSheet(ActiveSheet.NameEditor)
        }
    }

    fun openNews() {
        updateSettings { it.copy(seenVersion = PtaskConstants.APP_VERSION) }
        openSheet(ActiveSheet.News)
    }

    fun openAi() = _uiState.update { it.copy(showAiSheet = true) }
    fun closeAi() = _uiState.update { it.copy(showAiSheet = false) }

    // ---- Tasks CRUD ----
    private fun persistTasks(list: List<TaskItem>, trackSync: Boolean = true) {
        val old = _uiState.value.tasks
        _uiState.update { it.copy(tasks = list) }
        viewModelScope.launch { repo.saveTasks(list) }
        if (trackSync) queueCollectionDiff(old, list, { it.id }) { q, dirty, deleted ->
            q.copy(dirtyTasks = (q.dirtyTasks - deleted) + dirty, deletedTasks = (q.deletedTasks - dirty) + deleted)
        }
    }

    private fun persistHabits(list: List<HabitItem>, trackSync: Boolean = true) {
        val old = _uiState.value.habits
        _uiState.update { it.copy(habits = list) }
        viewModelScope.launch { repo.saveHabits(list) }
        if (trackSync) queueCollectionDiff(old, list, { it.id }) { q, dirty, deleted ->
            q.copy(dirtyHabits = (q.dirtyHabits - deleted) + dirty, deletedHabits = (q.deletedHabits - dirty) + deleted)
        }
    }

    private fun persistGoals(list: List<GoalItem>, trackSync: Boolean = true) {
        val old = _uiState.value.goals
        _uiState.update { it.copy(goals = list) }
        viewModelScope.launch { repo.saveGoals(list) }
        if (trackSync) queueCollectionDiff(old, list, { it.id }) { q, dirty, deleted ->
            q.copy(dirtyGoals = (q.dirtyGoals - deleted) + dirty, deletedGoals = (q.deletedGoals - dirty) + deleted)
        }
    }

    private fun persistGroups(list: List<GroupItem>, trackSync: Boolean = true) {
        val old = _uiState.value.groups
        _uiState.update { it.copy(groups = list) }
        viewModelScope.launch { repo.saveGroups(list) }
        if (trackSync) queueCollectionDiff(old, list, { it.id }) { q, dirty, deleted ->
            q.copy(dirtyGroups = (q.dirtyGroups - deleted) + dirty, deletedGroups = (q.deletedGroups - dirty) + deleted)
        }
    }

    private fun persistReviews(map: Map<String, DayReview>, trackSync: Boolean = true) {
        val old = _uiState.value.reviews
        _uiState.update { it.copy(reviews = map) }
        viewModelScope.launch { repo.saveReviews(map) }
        if (trackSync) {
            val dirty = map.entries.filter { (k, v) -> old[k] != v }.map { it.key }.toSet()
            val deleted = old.keys - map.keys
            if (dirty.isNotEmpty() || deleted.isNotEmpty()) {
                mutateSyncQueue { q ->
                    q.copy(dirtyReviews = (q.dirtyReviews - deleted) + dirty, deletedReviews = (q.deletedReviews - dirty) + deleted)
                }
            }
        }
    }

    private fun <T> queueCollectionDiff(
        oldList: List<T>,
        newList: List<T>,
        keyOf: (T) -> String,
        applyDiff: (PersonalSyncQueue, dirty: Set<String>, deleted: Set<String>) -> PersonalSyncQueue
    ) {
        val oldMap = oldList.associateBy(keyOf)
        val newKeys = newList.map(keyOf).toSet()
        val dirty = newList.filter { item -> oldMap[keyOf(item)] != item }.map(keyOf).toSet()
        val deleted = oldMap.keys - newKeys
        if (dirty.isEmpty() && deleted.isEmpty()) return
        mutateSyncQueue { q -> applyDiff(q, dirty, deleted) }
    }

    private fun markSettingsDirty() {
        mutateSyncQueue { it.copy(dirtySettings = true) }
    }

    private fun mutateSyncQueue(transform: (PersonalSyncQueue) -> PersonalSyncQueue) {
        syncQueue = transform(syncQueue)
        val snapshot = syncQueue
        viewModelScope.launch { prefs.saveSyncQueue(snapshot) }
        scheduleDebouncedSyncPush()
    }

    private fun scheduleDebouncedSyncPush() {
        if (!supabase.isConfigured || _uiState.value.account == null) return
        syncPushJob?.cancel()
        syncPushJob = viewModelScope.launch {
            delay(900)
            pushDirtyPersonalData()
        }
    }

    fun refreshOnResume() {
        val acc = _uiState.value.account ?: return
        if (!supabase.isConfigured || acc.accessToken.isBlank()) return
        val now = System.currentTimeMillis()
        if (now - _uiState.value.lastSyncMs > 15_000L && !_uiState.value.syncBusy) {
            refreshSharedGoals()
            syncPersonalData(showFeedback = false)
        }
    }

    fun syncPersonalData(showFeedback: Boolean = false) {
        if (!supabase.isConfigured || _uiState.value.account == null) return
        viewModelScope.launch {
            _uiState.first { it.loaded }
            if (!syncQueueLoaded) {
                syncQueue = prefs.syncQueueFlow.first()
                syncQueueLoaded = true
            }
            syncMutex.withLock {
                val acc = _uiState.value.account ?: return@withLock
                _uiState.update { it.copy(syncBusy = true, syncError = "") }

                val isAccountSwitch = syncQueue.syncedUserId != null && syncQueue.syncedUserId != acc.userId
                val activeQueue = if (isAccountSwitch) PersonalSyncQueue(syncedUserId = acc.userId) else syncQueue
                val allowLocalUpload = !isAccountSwitch

                val pullRes = withAuthRetry { tok -> supabase.fetchPersonalSnapshot(tok, acc.userId) }
                if (pullRes is SupabaseService.Result.Err) {
                    _uiState.update { it.copy(syncBusy = false, syncError = pullRes.message) }
                    if (showFeedback) showToast(pullRes.message, SnackbarTone.ERROR)
                    return@withLock
                }
                val cloud = (pullRes as SupabaseService.Result.Ok).data
                val cur = _uiState.value

                val mGroups = PtaskLogic.mergeCloudList(
                    local = cur.groups,
                    cloudActive = cloud.groups,
                    cloudDeletedKeys = cloud.deletedGroupIds,
                    dirtyKeys = activeQueue.dirtyGroups,
                    pendingDeleteKeys = activeQueue.deletedGroups,
                    allowLocalUpload = allowLocalUpload,
                    keyOf = { it.id }
                )
                val mGoals = PtaskLogic.mergeCloudList(
                    local = cur.goals,
                    cloudActive = cloud.goals,
                    cloudDeletedKeys = cloud.deletedGoalIds,
                    dirtyKeys = activeQueue.dirtyGoals,
                    pendingDeleteKeys = activeQueue.deletedGoals,
                    allowLocalUpload = allowLocalUpload,
                    keyOf = { it.id }
                )
                val mTasks = PtaskLogic.mergeCloudList(
                    local = cur.tasks,
                    cloudActive = cloud.tasks,
                    cloudDeletedKeys = cloud.deletedTaskIds,
                    dirtyKeys = activeQueue.dirtyTasks,
                    pendingDeleteKeys = activeQueue.deletedTasks,
                    allowLocalUpload = allowLocalUpload,
                    keyOf = { it.id }
                )
                val mHabits = PtaskLogic.mergeCloudList(
                    local = cur.habits,
                    cloudActive = cloud.habits,
                    cloudDeletedKeys = cloud.deletedHabitIds,
                    dirtyKeys = activeQueue.dirtyHabits,
                    pendingDeleteKeys = activeQueue.deletedHabits,
                    allowLocalUpload = allowLocalUpload,
                    keyOf = { it.id }
                )
                val mReviews = PtaskLogic.mergeCloudMap(
                    local = cur.reviews,
                    cloudActive = cloud.reviews,
                    cloudDeletedKeys = cloud.deletedReviewDays,
                    dirtyKeys = activeQueue.dirtyReviews,
                    pendingDeleteKeys = activeQueue.deletedReviews,
                    allowLocalUpload = allowLocalUpload
                )

                val pushSettings: PtaskSettings?
                val nextSettings = if (cloud.settings != null && (!allowLocalUpload || !activeQueue.dirtySettings)) {
                    pushSettings = null
                    PtaskLogic.applyCloudSettings(cur.settings, cloud.settings)
                } else {
                    pushSettings = if (allowLocalUpload && (cloud.settings == null || activeQueue.dirtySettings)) cur.settings else null
                    cur.settings
                }

                // Apply merged data to Room & DataStore without re-queuing as dirty
                if (mGroups.merged != cur.groups) persistGroups(mGroups.merged, trackSync = false)
                if (mGoals.merged != cur.goals) persistGoals(mGoals.merged, trackSync = false)
                if (mTasks.merged != cur.tasks) persistTasks(mTasks.merged, trackSync = false)
                if (mHabits.merged != cur.habits) persistHabits(mHabits.merged, trackSync = false)
                if (mReviews.merged != cur.reviews) persistReviews(mReviews.merged, trackSync = false)
                if (nextSettings != cur.settings) {
                    _uiState.update { it.copy(settings = nextSettings) }
                    prefs.saveSettings(nextSettings)
                }

                val hasUploads = mGroups.toUpload.isNotEmpty() ||
                    mGoals.toUpload.isNotEmpty() ||
                    mTasks.toUpload.isNotEmpty() ||
                    mHabits.toUpload.isNotEmpty() ||
                    mReviews.toUpload.isNotEmpty() ||
                    pushSettings != null ||
                    activeQueue.deletedGroups.isNotEmpty() ||
                    activeQueue.deletedGoals.isNotEmpty() ||
                    activeQueue.deletedTasks.isNotEmpty() ||
                    activeQueue.deletedHabits.isNotEmpty() ||
                    activeQueue.deletedReviews.isNotEmpty()

                if (hasUploads) {
                    val validGroupIds = mGroups.merged.map { it.id }.toSet()
                    val validGoalIds = mGoals.merged.map { it.id }.toSet()
                    val pushRes = withAuthRetry { tok ->
                        supabase.pushPersonalChanges(
                            token = tok,
                            userId = acc.userId,
                            groups = mGroups.toUpload,
                            deletedGroupIds = activeQueue.deletedGroups,
                            goals = mGoals.toUpload,
                            deletedGoalIds = activeQueue.deletedGoals,
                            tasks = mTasks.toUpload,
                            deletedTaskIds = activeQueue.deletedTasks,
                            habits = mHabits.toUpload,
                            deletedHabitIds = activeQueue.deletedHabits,
                            reviews = mReviews.toUpload,
                            deletedReviewDays = activeQueue.deletedReviews,
                            settings = pushSettings,
                            validGroupIds = validGroupIds,
                            validGoalIds = validGoalIds
                        )
                    }
                    if (pushRes is SupabaseService.Result.Err) {
                        syncQueue = activeQueue.copy(syncedUserId = acc.userId)
                        prefs.saveSyncQueue(syncQueue)
                        _uiState.update { it.copy(syncBusy = false, syncError = pushRes.message) }
                        if (showFeedback) showToast(pushRes.message, SnackbarTone.ERROR)
                        return@withLock
                    }
                }

                val now = System.currentTimeMillis()
                syncQueue = PersonalSyncQueue(syncedUserId = acc.userId, lastSyncMs = now)
                prefs.saveSyncQueue(syncQueue)
                _uiState.update { it.copy(syncBusy = false, syncError = "", lastSyncMs = now) }
                if (showFeedback) showToast("Données synchronisées", SnackbarTone.SUCCESS)
            }
        }
    }

    private suspend fun pushDirtyPersonalData() {
        if (!supabase.isConfigured || _uiState.value.account == null) return
        syncMutex.withLock {
            val acc = _uiState.value.account ?: return@withLock
            if (!syncQueueLoaded) {
                syncQueue = prefs.syncQueueFlow.first()
                syncQueueLoaded = true
            }
            val q = syncQueue
            if (q.syncedUserId != null && q.syncedUserId != acc.userId) {
                return@withLock
            }
            val nothingDirty = q.dirtyGroups.isEmpty() && q.deletedGroups.isEmpty() &&
                q.dirtyGoals.isEmpty() && q.deletedGoals.isEmpty() &&
                q.dirtyTasks.isEmpty() && q.deletedTasks.isEmpty() &&
                q.dirtyHabits.isEmpty() && q.deletedHabits.isEmpty() &&
                q.dirtyReviews.isEmpty() && q.deletedReviews.isEmpty() &&
                !q.dirtySettings
            if (nothingDirty) return@withLock

            val cur = _uiState.value
            val groupsToPush = cur.groups.filter { it.id in q.dirtyGroups }
            val goalsToPush = cur.goals.filter { it.id in q.dirtyGoals }
            val tasksToPush = cur.tasks.filter { it.id in q.dirtyTasks }
            val habitsToPush = cur.habits.filter { it.id in q.dirtyHabits }
            val reviewsToPush = cur.reviews.filterKeys { it in q.dirtyReviews }
            val settingsToPush = if (q.dirtySettings) cur.settings else null
            val validGroupIds = cur.groups.map { it.id }.toSet()
            val validGoalIds = cur.goals.map { it.id }.toSet()

            val res = withAuthRetry { tok ->
                supabase.pushPersonalChanges(
                    token = tok,
                    userId = acc.userId,
                    groups = groupsToPush,
                    deletedGroupIds = q.deletedGroups,
                    goals = goalsToPush,
                    deletedGoalIds = q.deletedGoals,
                    tasks = tasksToPush,
                    deletedTaskIds = q.deletedTasks,
                    habits = habitsToPush,
                    deletedHabitIds = q.deletedHabits,
                    reviews = reviewsToPush,
                    deletedReviewDays = q.deletedReviews,
                    settings = settingsToPush,
                    validGroupIds = validGroupIds,
                    validGoalIds = validGoalIds
                )
            }
            if (res is SupabaseService.Result.Ok) {
                val now = System.currentTimeMillis()
                // Subtract only what we actually pushed in case new local edits happened during network call
                val latest = syncQueue
                syncQueue = latest.copy(
                    syncedUserId = acc.userId,
                    lastSyncMs = now,
                    dirtyGroups = latest.dirtyGroups - groupsToPush.map { it.id }.toSet(),
                    deletedGroups = latest.deletedGroups - q.deletedGroups,
                    dirtyGoals = latest.dirtyGoals - goalsToPush.map { it.id }.toSet(),
                    deletedGoals = latest.deletedGoals - q.deletedGoals,
                    dirtyTasks = latest.dirtyTasks - tasksToPush.map { it.id }.toSet(),
                    deletedTasks = latest.deletedTasks - q.deletedTasks,
                    dirtyHabits = latest.dirtyHabits - habitsToPush.map { it.id }.toSet(),
                    deletedHabits = latest.deletedHabits - q.deletedHabits,
                    dirtyReviews = latest.dirtyReviews - reviewsToPush.keys,
                    deletedReviews = latest.deletedReviews - q.deletedReviews,
                    dirtySettings = if (q.dirtySettings && !PtaskLogic.syncedSettingsDiffer(_uiState.value.settings, settingsToPush!!)) false else latest.dirtySettings
                )
                prefs.saveSyncQueue(syncQueue)
                _uiState.update { it.copy(lastSyncMs = now, syncError = "") }
            } else if (res is SupabaseService.Result.Err) {
                _uiState.update { it.copy(syncError = res.message) }
            }
        }
    }

    fun quickAddTask(raw: String, forceToday: Boolean = false) {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return
        val p = PtaskLogic.parseQuick(trimmed)
        val t = PtaskLogic.today()
        val due = when {
            p.hasDueOverride -> p.due
            forceToday -> t
            _uiState.value.filter == TaskFilter.ALL -> null
            else -> t
        }
        val task = TaskItem(
            id = PtaskLogic.uid(),
            title = p.title,
            due = due,
            time = p.time,
            dur = p.dur,
            priority = p.priority,
            createdAt = t
        )
        val updated = listOf(task) + _uiState.value.tasks
        persistTasks(updated)
        if (p.hit) {
            val l = due?.let { PtaskLogic.loadOf(updated, it, _uiState.value.settings) }
            showToast(
                text = "Ajoutée · ${due?.let { PtaskLogic.fmtDate(it).lowercase() } ?: "sans date"}" +
                    (p.time?.let { " · $it" } ?: "") +
                    (if (l?.state == LoadState.OVER) " · jour chargé" else ""),
                tone = if (l?.state == LoadState.OVER) SnackbarTone.WARNING else SnackbarTone.SUCCESS
            )
        }
    }

    fun saveTask(task: TaskItem, isNew: Boolean) {
        var clean = task.copy(title = task.title.trim())
        if (clean.title.isEmpty()) {
            showToast("Donne un titre à ta tâche", SnackbarTone.WARNING)
            return
        }
        val cur = _uiState.value.tasks.toMutableList()
        if (clean.focusDate != null) {
            val fDate = clean.focusDate!!
            val otherEssentials = cur.count { it.focusDate == fDate && it.id != clean.id && !it.done }
            if (otherEssentials >= 3) {
                clean = clean.copy(focusDate = null)
                showToast("3 essentielles maximum pour ${PtaskLogic.fmtDate(fDate).lowercase()}", SnackbarTone.WARNING)
            }
        }
        val idx = cur.indexOfFirst { it.id == clean.id }
        if (idx >= 0) cur[idx] = clean else cur.add(0, clean)
        persistTasks(cur)
        val due = clean.due
        val l = due?.let { PtaskLogic.loadOf(cur, it, _uiState.value.settings) }
        showToast(
            text = if (l?.state == LoadState.OVER) "Enregistrée · ${PtaskLogic.fmtDate(due)} est chargé"
            else if (isNew) "Tâche créée" else "Tâche mise à jour",
            tone = if (l?.state == LoadState.OVER) SnackbarTone.WARNING else SnackbarTone.SUCCESS
        )
    }

    fun deleteTask(id: String) {
        val cur = _uiState.value.tasks.toMutableList()
        val idx = cur.indexOfFirst { it.id == id }
        if (idx < 0) return
        val copy = cur.removeAt(idx)
        if (_uiState.value.focus?.taskId == id) {
            closeFocus()
        }
        persistTasks(cur)
        showToast("Tâche supprimée", SnackbarTone.INFO) {
            val restored = _uiState.value.tasks.toMutableList()
            restored.add(min(idx, restored.size), copy)
            persistTasks(restored)
        }
    }

    fun toggleTaskDone(id: String, showFeedback: Boolean = true) {
        val t = PtaskLogic.today()
        val cur = _uiState.value.tasks.toMutableList()
        val idx = cur.indexOfFirst { it.id == id }
        if (idx < 0) return
        val old = cur[idx]
        val nowDone = !old.done
        var spawned: TaskItem? = null

        val updated = if (nowDone) {
            val subs = old.subtasks.map { it.copy(done = true) }
            if (old.repeat != "none" && old.spawned == null) {
                val next = old.copy(
                    id = PtaskLogic.uid(),
                    done = false,
                    doneAt = null,
                    due = PtaskLogic.nextOcc(old),
                    focusDate = null,
                    notified = null,
                    spawned = null,
                    spent = null,
                    createdAt = t,
                    subtasks = old.subtasks.map { SubTask(PtaskLogic.uid(), it.title, false) }
                )
                spawned = next
                old.copy(done = true, doneAt = t, subtasks = subs, spawned = next.id)
            } else {
                old.copy(done = true, doneAt = t, subtasks = subs)
            }
        } else {
            val subs = old.subtasks.map { it.copy(done = false) }
            if (old.spawned != null) {
                val spIdx = cur.indexOfFirst { it.id == old.spawned && !it.done }
                if (spIdx >= 0) cur.removeAt(spIdx)
            }
            old.copy(done = false, doneAt = null, subtasks = subs, spawned = null)
        }
        val newIdx = cur.indexOfFirst { it.id == id }
        if (newIdx >= 0) cur[newIdx] = updated
        if (spawned != null) cur.add(0, spawned)
        persistTasks(cur)

        if (showFeedback && nowDone) {
            showToast(
                if (spawned != null) "Bien joué ! Prochaine : ${PtaskLogic.fmtDate(spawned.due).lowercase()}" else "Bien joué",
                SnackbarTone.SUCCESS
            )
        }
    }

    fun toggleSubTask(taskId: String, subId: String) {
        val cur = _uiState.value.tasks.toMutableList()
        val idx = cur.indexOfFirst { it.id == taskId }
        if (idx < 0) return
        val task = cur[idx]
        val newSubs = task.subtasks.map { if (it.id == subId) it.copy(done = !it.done) else it }
        if (newSubs.isNotEmpty() && newSubs.all { it.done } && !task.done) {
            cur[idx] = task.copy(subtasks = newSubs)
            persistTasks(cur)
            toggleTaskDone(taskId, showFeedback = false)
            showToast("Tâche accomplie : toutes les sous-tâches sont faites", SnackbarTone.SUCCESS)
        } else {
            val reopen = task.done && newSubs.any { !it.done }
            cur[idx] = task.copy(subtasks = newSubs, done = if (reopen) false else task.done, doneAt = if (reopen) null else task.doneAt)
            persistTasks(cur)
        }
    }

    fun addInlineSubTask(taskId: String, title: String) {
        val v = title.trim()
        if (v.isEmpty()) return
        val cur = _uiState.value.tasks.toMutableList()
        val idx = cur.indexOfFirst { it.id == taskId }
        if (idx < 0) return
        val task = cur[idx]
        val sub = SubTask(PtaskLogic.uid(), v.take(200), false)
        cur[idx] = task.copy(subtasks = task.subtasks + sub, done = false, doneAt = null)
        _uiState.update { it.copy(expandedTaskIds = it.expandedTaskIds + taskId) }
        persistTasks(cur)
    }

    fun editInlineSubTask(taskId: String, subId: String, newTitle: String) {
        val v = newTitle.trim().take(200)
        if (v.isEmpty()) { showToast("Le titre ne peut pas être vide", SnackbarTone.WARNING); return }
        val cur = _uiState.value.tasks.toMutableList()
        val idx = cur.indexOfFirst { it.id == taskId }
        if (idx < 0) return
        val task = cur[idx]
        cur[idx] = task.copy(subtasks = task.subtasks.map { if (it.id == subId) it.copy(title = v) else it })
        persistTasks(cur)
    }

    fun deleteInlineSubTask(taskId: String, subId: String) {
        val cur = _uiState.value.tasks.toMutableList()
        val idx = cur.indexOfFirst { it.id == taskId }
        if (idx < 0) return
        val task = cur[idx]
        val sIdx = task.subtasks.indexOfFirst { it.id == subId }
        if (sIdx < 0) return
        val copy = task.subtasks[sIdx]
        cur[idx] = task.copy(subtasks = task.subtasks.filterNot { it.id == subId })
        persistTasks(cur)
        showToast("Sous-tâche supprimée", SnackbarTone.INFO) {
            val latest = _uiState.value.tasks.toMutableList()
            val ti = latest.indexOfFirst { it.id == taskId }
            if (ti >= 0) {
                val subs = latest[ti].subtasks.toMutableList()
                subs.add(min(sIdx, subs.size), copy)
                latest[ti] = latest[ti].copy(subtasks = subs)
                persistTasks(latest)
            }
        }
    }

    fun toggleFocusStar(taskId: String) {
        val t = PtaskLogic.today()
        val cur = _uiState.value.tasks.toMutableList()
        val idx = cur.indexOfFirst { it.id == taskId }
        if (idx < 0) return
        val task = cur[idx]
        if (task.focusDate == t) {
            cur[idx] = task.copy(focusDate = null)
        } else {
            val count = cur.count { it.focusDate == t && it.id != taskId }
            if (count >= 3) {
                showToast("3 essentielles maximum — retire-en une d'abord")
                return
            }
            cur[idx] = task.copy(focusDate = t)
        }
        persistTasks(cur)
    }

    fun saveFocusPicks(ds: String, selectedIds: Set<String>) {
        val cur = _uiState.value.tasks.map { x ->
            when {
                selectedIds.contains(x.id) -> x.copy(focusDate = ds)
                x.focusDate == ds && !x.done -> x.copy(focusDate = null)
                else -> x
            }
        }
        persistTasks(cur)
        showToast(if (selectedIds.isNotEmpty()) "Ton essentiel est posé" else "Essentiel vidé", SnackbarTone.SUCCESS)
    }

    fun moveTasks(ids: List<String>, targetDate: String?) {
        val snapshot = _uiState.value.tasks
        val idSet = ids.toSet()
        val updated = snapshot.map { x ->
            if (!idSet.contains(x.id)) x
            else x.copy(
                due = targetDate,
                notified = null,
                focusDate = if (x.focusDate != null && x.focusDate != targetDate) null else x.focusDate
            )
        }
        persistTasks(updated)
        val l = targetDate?.let { PtaskLogic.loadOf(updated, it, _uiState.value.settings) }
        showToast(
            text = "${ids.size} tâche${if (ids.size > 1) "s" else ""} · ${targetDate?.let { PtaskLogic.fmtDate(it).lowercase() } ?: "sans date"}" +
                (if (l?.state == LoadState.OVER) " · jour chargé" else ""),
            tone = if (l?.state == LoadState.OVER) SnackbarTone.WARNING else SnackbarTone.SUCCESS
        ) {
            persistTasks(snapshot)
        }
    }

    fun placeTaskAt(taskId: String, ds: String, hhmm: String) {
        val cur = _uiState.value.tasks.map { x ->
            if (x.id == taskId) x.copy(due = ds, time = hhmm, notified = null) else x
        }
        persistTasks(cur)
        showToast("Placée à $hhmm", SnackbarTone.SUCCESS)
    }

    fun planDay(ds: String) {
        val state = _uiState.value
        val list = PtaskLogic.trayOf(state.tasks, ds)
        if (list.isEmpty()) {
            showToast("Rien à placer : tout est déjà à son heure", SnackbarTone.SUCCESS)
            return
        }
        val snapshot = state.tasks
        val busy = PtaskLogic.busyOf(state.tasks, ds, list.map { it.id }.toSet())
        val end = PtaskLogic.tmin(state.settings.workEnd)
        val from = PtaskLogic.dayStart(ds, state.settings)
        val placements = mutableMapOf<String, String>()
        for (x in list) {
            val d = x.dur ?: 30
            val slot = PtaskLogic.findSlot(busy, d, from, end)
            if (slot < 0) continue
            placements[x.id] = PtaskLogic.hhmm(slot)
            busy.add(intArrayOf(slot, slot + d))
            busy.sortBy { it[0] }
        }
        val placed = placements.size
        val left = list.size - placed
        if (placed > 0) {
            val updated = snapshot.map { x ->
                placements[x.id]?.let { tm -> x.copy(due = ds, time = tm, notified = null) } ?: x
            }
            persistTasks(updated)
            showToast(
                text = "$placed tâche${if (placed > 1) "s" else ""} placée${if (placed > 1) "s" else ""}" +
                    if (left > 0) " · $left sans place (journée pleine)" else "",
                tone = if (left > 0) SnackbarTone.WARNING else SnackbarTone.SUCCESS
            ) {
                persistTasks(snapshot)
            }
        } else {
            showToast("Plus de place aujourd'hui : reporte une tâche", SnackbarTone.WARNING)
        }
    }

    // ---- Habits CRUD ----
    fun toggleHabitDay(habitId: String, ds: String) {
        val cur = _uiState.value.habits.map { h ->
            if (h.id != habitId) h
            else {
                val days = h.days.toMutableMap()
                if (days[ds] == true) days.remove(ds) else days[ds] = true
                h.copy(days = days)
            }
        }
        persistHabits(cur)
    }

    fun saveHabit(habit: HabitItem, isNew: Boolean) {
        val clean = habit.copy(name = habit.name.trim())
        if (clean.name.isEmpty()) { showToast("Donne un nom à ton habitude", SnackbarTone.WARNING); return }
        val cur = _uiState.value.habits.toMutableList()
        val idx = cur.indexOfFirst { it.id == clean.id }
        if (idx >= 0) cur[idx] = clean else cur.add(0, clean)
        persistHabits(cur)
        showToast(if (isNew) "Habitude créée" else "Habitude mise à jour", SnackbarTone.SUCCESS)
    }

    fun deleteHabit(id: String) {
        val cur = _uiState.value.habits.toMutableList()
        val idx = cur.indexOfFirst { it.id == id }
        if (idx < 0) return
        val copy = cur.removeAt(idx)
        persistHabits(cur)
        showToast("Habitude supprimée", SnackbarTone.INFO) {
            val restored = _uiState.value.habits.toMutableList()
            restored.add(min(idx, restored.size), copy)
            persistHabits(restored)
        }
    }

    // ---- Goals CRUD ----
    fun saveGoal(goal: GoalItem, isNew: Boolean) {
        val clean = goal.copy(name = goal.name.trim())
        if (clean.name.isEmpty()) { showToast("Donne un nom à ton objectif", SnackbarTone.WARNING); return }
        val cur = _uiState.value.goals.toMutableList()
        val idx = cur.indexOfFirst { it.id == clean.id }
        if (idx >= 0) cur[idx] = clean else cur.add(0, clean)
        persistGoals(cur)
        showToast(if (isNew) "Objectif créé" else "Objectif mis à jour", SnackbarTone.SUCCESS)
    }

    fun deleteGoal(id: String) {
        val curGoals = _uiState.value.goals.toMutableList()
        val idx = curGoals.indexOfFirst { it.id == id }
        if (idx < 0) return
        val copy = curGoals.removeAt(idx)
        val oldTasks = _uiState.value.tasks
        val oldHabits = _uiState.value.habits
        persistGoals(curGoals)
        persistTasks(oldTasks.map { if (it.goalId == id) it.copy(goalId = null) else it })
        persistHabits(oldHabits.map { if (it.goalId == id) it.copy(goalId = null) else it })
        showToast("Objectif supprimé", SnackbarTone.INFO) {
            val rg = _uiState.value.goals.toMutableList()
            rg.add(min(idx, rg.size), copy)
            persistGoals(rg)
            persistTasks(oldTasks)
            persistHabits(oldHabits)
        }
    }

    // ---- Groups CRUD ----
    fun addGroup(name: String, color: String) {
        val clean = name.trim().take(60)
        if (clean.isEmpty()) { showToast("Donne un nom au groupe", SnackbarTone.WARNING); return }
        persistGroups(_uiState.value.groups + GroupItem(PtaskLogic.uid(), clean, color))
        showToast("Groupe créé", SnackbarTone.SUCCESS)
    }

    fun deleteGroup(id: String) {
        persistTasks(_uiState.value.tasks.map { if (it.groupId == id) it.copy(groupId = null) else it })
        persistGroups(_uiState.value.groups.filterNot { it.id == id })
        showToast("Groupe supprimé", SnackbarTone.INFO)
    }

    // ---- Reviews & Sunday Ritual ----
    fun saveReviewPatch(ds: String, transform: (DayReview) -> DayReview) {
        val map = _uiState.value.reviews.toMutableMap()
        val cur = map[ds] ?: DayReview()
        map[ds] = transform(cur)
        persistReviews(map)
    }

    fun spreadOverdueAcrossWeek(days: List<String>) {
        val state = _uiState.value
        val od = PtaskLogic.overdue(state.tasks)
        if (od.isEmpty() || days.isEmpty()) return
        val loads = days.associateWith { d ->
            val l = PtaskLogic.loadOf(state.tasks, d, state.settings)
            intArrayOf(l.count, l.minutes)
        }
        val assignments = mutableMapOf<String, String>()
        od.sortedByDescending { it.priority }.forEach { x ->
            val best = days.minByOrNull { d ->
                val lm = loads[d]!!
                PtaskLogic.ratioOf(lm[0] + 1, lm[1] + (x.dur ?: 0), state.settings.maxDaily, state.settings.capMin)
            } ?: days.first()
            assignments[x.id] = best
            loads[best]!![0]++
            loads[best]!![1] += (x.dur ?: 0)
        }
        val updated = state.tasks.map { x -> assignments[x.id]?.let { d -> x.copy(due = d, notified = null) } ?: x }
        persistTasks(updated)
        showToast("${od.size} tâche${if (od.size > 1) "s" else ""} répartie${if (od.size > 1) "s" else ""} sur la semaine")
    }

    fun balanceWeek(days: List<String>): List<TaskItem> {
        val state = _uiState.value
        val snapshot = state.tasks
        val mutable = snapshot.toMutableList()
        var moved = 0
        for (k in 0 until 60) {
            val overDay = days.filter { PtaskLogic.loadOf(mutable, it, state.settings).state == LoadState.OVER }
                .maxByOrNull { d ->
                    val l = PtaskLogic.loadOf(mutable, d, state.settings)
                    PtaskLogic.ratioOf(l.count, l.minutes, state.settings.maxDaily, state.settings.capMin)
                } ?: break
            val overLoad = PtaskLogic.loadOf(mutable, overDay, state.settings)
            val overRatio = PtaskLogic.ratioOf(overLoad.count, overLoad.minutes, state.settings.maxDaily, state.settings.capMin)
            val candIdx = mutable.indices.filter { i ->
                val x = mutable[i]
                !x.done && x.time == null && x.focusDate != overDay && x.due == overDay
            }.minWithOrNull(compareBy<Int> { mutable[it].priority }.thenByDescending { mutable[it].dur ?: 0 }) ?: break
            val cand = mutable[candIdx]
            val target = days.filter { it != overDay }
                .map { d ->
                    val l = PtaskLogic.loadOf(mutable, d, state.settings)
                    d to PtaskLogic.ratioOf(l.count + 1, l.minutes + (cand.dur ?: 0), state.settings.maxDaily, state.settings.capMin)
                }
                .minByOrNull { it.second } ?: break
            if (target.second >= 1.0 || target.second >= overRatio) break
            mutable[candIdx] = cand.copy(due = target.first, notified = null)
            moved++
        }
        if (moved > 0) {
            persistTasks(mutable)
            showToast("$moved tâche${if (moved > 1) "s" else ""} déplacée${if (moved > 1) "s" else ""} vers des jours plus légers", SnackbarTone.SUCCESS)
        } else {
            showToast("Ta semaine est déjà équilibrée", SnackbarTone.SUCCESS)
        }
        return snapshot
    }

    fun restoreTasksSnapshot(snapshot: List<TaskItem>) {
        persistTasks(snapshot)
    }

    // ---- Focus Timer ----
    fun fcElapsed(f: FocusSession, nowMs: Long = System.currentTimeMillis()): Long =
        f.elapsedMs + if (f.running) max(0L, nowMs - f.startMs) else 0L

    fun fcRemain(f: FocusSession, nowMs: Long = System.currentTimeMillis()): Long =
        max(0L, f.len * 60_000L - fcElapsed(f, nowMs))

    fun focusTitle(f: FocusSession?): String {
        if (f == null) return ""
        return f.customTitle?.takeIf { it.isNotBlank() }
            ?: _uiState.value.tasks.firstOrNull { it.id == f.taskId }?.title
            ?: "Session de concentration"
    }

    fun startFocusForTask(taskId: String) {
        val task = _uiState.value.tasks.firstOrNull { it.id == taskId } ?: return
        if (task.done) return
        if (_uiState.value.focus != null) {
            showToast("Une session est déjà en cours")
            _uiState.update { it.copy(focusOpen = true) }
            return
        }
        val suggested = if (task.dur != null && task.dur in 10..90 && task.spent == null) {
            min(60, ((task.dur / 5.0).roundToInt() * 5))
        } else _uiState.value.lastFocusLen
        val len = if (PtaskConstants.FOCUS_LENS.contains(suggested)) suggested else _uiState.value.lastFocusLen
        val session = FocusSession(
            taskId = taskId,
            len = len,
            mode = "work",
            state = "ready",
            createdAtMs = System.currentTimeMillis()
        )
        saveFocusState(session, open = true)
    }

    fun startFocusForGoal(goalId: String) {
        val g = _uiState.value.goals.firstOrNull { it.id == goalId } ?: return
        val nextOpen = _uiState.value.tasks.firstOrNull { it.goalId == goalId && !it.done }
        if (nextOpen != null) {
            startFocusForTask(nextOpen.id)
        } else {
            startFocusForCustom(title = g.name, suggestedMin = null)
        }
    }

    fun startFocusForCustom(title: String, suggestedMin: Int? = null) {
        if (_uiState.value.focus != null) {
            showToast("Une session est déjà en cours")
            _uiState.update { it.copy(focusOpen = true) }
            return
        }
        val rounded = suggestedMin?.takeIf { it in 10..90 }?.let { min(60, (it / 5.0).roundToInt() * 5) }
        val len = if (rounded != null && PtaskConstants.FOCUS_LENS.contains(rounded)) rounded else _uiState.value.lastFocusLen
        val session = FocusSession(
            taskId = "custom_${PtaskLogic.uid()}",
            len = len,
            mode = "work",
            state = "ready",
            createdAtMs = System.currentTimeMillis(),
            customTitle = title.trim().ifBlank { "Session de concentration" }
        )
        saveFocusState(session, open = true)
    }

    fun syncFocusDnd() {
        val f = _uiState.value.focus ?: return
        saveFocusState(f, open = _uiState.value.focusOpen)
    }

    fun openFocusOverlay() {
        if (_uiState.value.focus != null) _uiState.update { it.copy(focusOpen = true) }
    }

    fun minimizeFocusOverlay() {
        _uiState.update { it.copy(focusOpen = false) }
    }

    fun setFocusLength(len: Int) {
        val f = _uiState.value.focus ?: return
        saveFocusState(f.copy(len = len), open = true)
    }

    fun resumeFocus() {
        val f = _uiState.value.focus ?: return
        val now = System.currentTimeMillis()
        viewModelScope.launch { prefs.saveLastFocusLen(f.len) }
        saveFocusState(f.copy(running = true, startMs = now, state = "run"), open = true)
    }

    fun pauseFocus() {
        val f = _uiState.value.focus ?: return
        if (!f.running) return
        val now = System.currentTimeMillis()
        saveFocusState(f.copy(elapsedMs = fcElapsed(f, now), running = false), open = true)
    }

    fun extendFocus5() {
        val f = _uiState.value.focus ?: return
        saveFocusState(f.copy(len = f.len + 5), open = true)
    }

    fun finishFocus(auto: Boolean) {
        val f = _uiState.value.focus ?: return
        val now = System.currentTimeMillis()
        val elapsed = if (auto) f.len * 60_000L else fcElapsed(f, now)
        if (f.mode == "break") {
            saveFocusState(null, open = false)
            showToast("Pause terminée, on repart ?", SnackbarTone.REMINDER)
            return
        }
        val m = ((elapsed / 60_000.0).roundToInt() - f.loggedMin).coerceAtLeast(0)
        if (m > 0) logFocusMinutes(f.taskId, m)
        if (!auto && m <= 0) {
            saveFocusState(null, open = false)
            return
        }
        if (auto) {
            vibrate()
            if (!_uiState.value.focusOpen) showToast("Session terminée · +$m min", SnackbarTone.SUCCESS)
        }
        saveFocusState(
            f.copy(elapsedMs = elapsed, running = false, loggedMin = f.loggedMin + m, state = "done", resultMin = m),
            open = true
        )
    }

    fun startFocusBreak(min: Int = 5) {
        val prev = _uiState.value.focus ?: return
        FocusSystemController.restoreDnd(app, prev.prevInterruptionFilter)
        saveFocusState(
            FocusSession(
                taskId = prev.taskId,
                len = min,
                mode = "break",
                elapsedMs = 0L,
                startMs = System.currentTimeMillis(),
                running = true,
                state = "run",
                createdAtMs = System.currentTimeMillis(),
                customTitle = prev.customTitle,
                prevInterruptionFilter = null
            ),
            open = true
        )
    }

    fun startFocusAgain() {
        val prev = _uiState.value.focus ?: return
        saveFocusState(
            FocusSession(
                taskId = prev.taskId,
                len = prev.len,
                mode = "work",
                elapsedMs = 0L,
                startMs = System.currentTimeMillis(),
                running = true,
                state = "run",
                createdAtMs = System.currentTimeMillis(),
                customTitle = prev.customTitle,
                prevInterruptionFilter = prev.prevInterruptionFilter
            ),
            open = true
        )
    }

    fun completeFocusTaskAndClose() {
        val f = _uiState.value.focus ?: return
        val task = _uiState.value.tasks.firstOrNull { it.id == f.taskId }
        if (task != null && !task.done) {
            toggleTaskDone(task.id, showFeedback = true)
        }
        closeFocus()
    }

    fun closeFocus() {
        saveFocusState(null, open = false)
    }

    private fun saveFocusState(f: FocusSession?, open: Boolean) {
        val now = System.currentTimeMillis()
        val oldFilter = _uiState.value.focus?.prevInterruptionFilter
        val wantsDnd = f != null && f.running && f.mode == "work" && _uiState.value.settings.focusAutoDnd
        val resolvedSession = when {
            f == null -> {
                FocusSystemController.restoreDnd(app, oldFilter)
                null
            }
            wantsDnd -> {
                if (f.prevInterruptionFilter != null) {
                    f
                } else if (oldFilter != null) {
                    f.copy(prevInterruptionFilter = oldFilter)
                } else {
                    val captured = FocusSystemController.enableDnd(app)
                    f.copy(prevInterruptionFilter = captured)
                }
            }
            else -> {
                val filterToRestore = f.prevInterruptionFilter ?: oldFilter
                FocusSystemController.restoreDnd(app, filterToRestore)
                f.copy(prevInterruptionFilter = null)
            }
        }
        _uiState.update { it.copy(focus = resolvedSession, focusOpen = open, focusTickMs = now) }
        viewModelScope.launch { prefs.saveFocus(resolvedSession) }
        if (resolvedSession != null && resolvedSession.running && _uiState.value.settings.notif) {
            val endAt = now + fcRemain(resolvedSession, now)
            val title = if (resolvedSession.mode == "break") "Pause terminée" else focusTitle(resolvedSession)
            ReminderScheduler.scheduleFocusEnd(app, endAt, title)
        } else {
            ReminderScheduler.cancelFocusEnd(app)
        }
    }

    private fun logFocusMinutes(taskId: String, minutes: Int) {
        if (minutes <= 0) return
        val updatedTasks = _uiState.value.tasks.map { x ->
            if (x.id == taskId) x.copy(spent = min(5760, (x.spent ?: 0) + minutes)) else x
        }
        persistTasks(updatedTasks)
        val t = PtaskLogic.today()
        saveReviewPatch(t) { r -> r.copy(focus = min(1440, r.focus + minutes)) }
    }

    // ---- Maintenance & Backup ----
    fun cleanOldDone() {
        val lim = PtaskLogic.addDays(PtaskLogic.today(), -30)
        val old = _uiState.value.tasks.filter { it.done && it.doneAt != null && it.doneAt < lim }
        if (old.isEmpty()) { showToast("Rien à nettoyer", SnackbarTone.INFO); return }
        val kept = _uiState.value.tasks.filterNot { old.contains(it) }
        persistTasks(kept)
        showToast("${old.size} ancienne${if (old.size > 1) "s" else ""} tâche${if (old.size > 1) "s" else ""} supprimée${if (old.size > 1) "s" else ""}", SnackbarTone.SUCCESS) {
            persistTasks(_uiState.value.tasks + old)
        }
    }

    fun resetAllData() {
        syncPushJob?.cancel()
        syncQueue = PersonalSyncQueue()
        viewModelScope.launch {
            repo.clearAllData()
            _uiState.update {
                PtaskUiState(
                    loaded = true,
                    showOnboarding = true,
                    supabaseConfigured = supabase.isConfigured
                )
            }
            showToast("Toutes les données ont été effacées", SnackbarTone.INFO)
        }
    }

    fun exportBackupJson(): String {
        val s = _uiState.value
        val json = repo.exportBackupJson(s.groups, s.goals, s.tasks, s.habits, s.reviews, s.settings)
        updateSettings { it.copy(lastBackup = PtaskLogic.today()) }
        return json
    }

    fun importBackupJson(raw: String) {
        val parsed = repo.parseBackupJson(raw)
        if (parsed == null) {
            showToast("Fichier invalide", SnackbarTone.ERROR)
            return
        }
        persistGroups(parsed.groups)
        persistGoals(parsed.goals)
        persistTasks(parsed.tasks)
        persistHabits(parsed.habits)
        persistReviews(parsed.reviews)
        updateSettings { cur ->
            cur.copy(
                theme = parsed.theme,
                seed = parsed.seed,
                notif = parsed.notif,
                maxDaily = parsed.maxDaily,
                capMin = parsed.capMin,
                workStart = parsed.workStart,
                workEnd = parsed.workEnd,
                streakAlert = parsed.streakAlert,
                streakTime = parsed.streakTime,
                sundayAlert = parsed.sundayAlert,
                sundayTime = parsed.sundayTime,
                eveningAlert = parsed.eveningAlert,
                eveningTime = parsed.eveningTime,
                onboarded = true
            )
        }
        showToast("Sauvegarde importée", SnackbarTone.SUCCESS)
    }

    // ---- Reminders (foreground sync + real notification posting) ----
    private fun checkReminders() {
        val s = _uiState.value
        if (!s.settings.notif) return
        val t = PtaskLogic.today()
        val nowHhmm = PtaskLogic.nowHhmm()
        val nowM = PtaskLogic.nowMinutes()
        fun inWin(at: String) = PtaskLogic.okTime(at) && nowM >= PtaskLogic.tmin(at) && nowM - PtaskLogic.tmin(at) <= 120
        val busyInFocus = s.focus != null && s.focus.running
        var launchedFullScreen = false

        var taskChanged = false
        val newTasks = s.tasks.map { x ->
            if (x.remind != null && x.due == t && !x.done && x.notified != t && x.remind <= nowHhmm) {
                taskChanged = true
                val isHigh = x.priority == 2
                val nid = 10000 + (x.id.hashCode() and 0x3FFF)
                val detail = listOfNotNull(
                    x.time?.let { "Prévu à $it" },
                    x.dur?.let { PtaskLogic.fmtDur(it) }
                ).joinToString(" · ")
                val notifTitle = if (isHigh) x.title else "À ne pas oublier"
                val notifBody = when {
                    isHigh && detail.isNotEmpty() -> detail
                    isHigh -> "Tâche haute priorité à traiter maintenant."
                    else -> x.title
                }
                showToast("Rappel : ${x.title}", if (isHigh) SnackbarTone.WARNING else SnackbarTone.REMINDER)
                ReminderScheduler.showNotification(
                    context = app,
                    notifId = nid,
                    channelId = if (isHigh) ReminderScheduler.CHANNEL_URGENT_REMINDERS else ReminderScheduler.CHANNEL_REMINDERS,
                    title = notifTitle,
                    body = notifBody,
                    kind = if (isHigh) NotificationKind.TASK_HIGH else NotificationKind.TASK,
                    detail = detail,
                    taskId = x.id
                )
                if (isHigh && !busyInFocus && !launchedFullScreen) {
                    launchedFullScreen = true
                    ReminderScheduler.launchFullScreenNow(
                        context = app,
                        notifId = nid,
                        kind = NotificationKind.TASK_HIGH,
                        title = notifTitle,
                        body = notifBody,
                        detail = detail,
                        taskId = x.id
                    )
                }
                vibrate()
                x.copy(notified = t)
            } else x
        }
        if (taskChanged) persistTasks(newTasks)

        val hn = s.habitNotified.toMutableMap()
        var hnChanged = false
        s.habits.forEach { h ->
            if (h.remind != null && PtaskLogic.isSched(h, t) && h.days[t] != true && hn[h.id] != t && inWin(h.remind)) {
                hn[h.id] = t
                hnChanged = true
                showToast("Habitude : ${h.name}", SnackbarTone.REMINDER)
                ReminderScheduler.showNotification(
                    app,
                    30000 + (h.id.hashCode() and 0x3FFF),
                    ReminderScheduler.CHANNEL_REMINDERS,
                    h.name,
                    "Prends un instant pour valider ton habitude du jour.",
                    NotificationKind.HABIT
                )
                vibrate()
            }
        }
        if (s.settings.streakAlert && hn["streak"] != t && inWin(s.settings.streakTime)) {
            val risk = PtaskLogic.streakRisk(s.habits, s.settings)
            if (risk.isNotEmpty()) {
                hn["streak"] = t
                hnChanged = true
                val msg = "Ta série est en danger : ${risk.first().habit.name}"
                showToast(msg, SnackbarTone.WARNING)
                ReminderScheduler.showNotification(
                    app,
                    ReminderScheduler.REQ_STREAK,
                    ReminderScheduler.CHANNEL_REMINDERS,
                    "Protège tes séries",
                    msg,
                    NotificationKind.STREAK
                )
            }
        }
        if (s.settings.eveningAlert && !PtaskLogic.reviewDone(s.reviews, t) && hn["evening"] != t && inWin(s.settings.eveningTime)) {
            hn["evening"] = t
            hnChanged = true
            val title = "Rituel du soir"
            val msg = "Prends 2 minutes pour clôturer ta journée en douceur et poser ton intention pour demain."
            showToast("C'est l'heure du rituel du soir", SnackbarTone.REMINDER)
            ReminderScheduler.showNotification(
                context = app,
                notifId = ReminderScheduler.REQ_EVENING,
                channelId = ReminderScheduler.CHANNEL_URGENT_REMINDERS,
                title = title,
                body = msg,
                kind = NotificationKind.EVENING
            )
            if (!busyInFocus && !launchedFullScreen) {
                launchedFullScreen = true
                ReminderScheduler.launchFullScreenNow(
                    context = app,
                    notifId = ReminderScheduler.REQ_EVENING,
                    kind = NotificationKind.EVENING,
                    title = title,
                    body = msg
                )
            }
            vibrate()
        }
        if (PtaskLogic.ritualDue(s.reviews) && s.settings.sundayAlert && hn["sunday"] != t && inWin(s.settings.sundayTime)) {
            hn["sunday"] = t
            hnChanged = true
            val title = "Rituel du dimanche"
            val msg = "Fais le point sur tes retards, équilibre ta semaine et choisis ton top 3 de lundi."
            showToast("C'est l'heure du rituel du dimanche", SnackbarTone.REMINDER)
            ReminderScheduler.showNotification(
                context = app,
                notifId = ReminderScheduler.REQ_SUNDAY,
                channelId = ReminderScheduler.CHANNEL_URGENT_REMINDERS,
                title = title,
                body = msg,
                kind = NotificationKind.RITUAL
            )
            if (!busyInFocus && !launchedFullScreen) {
                launchedFullScreen = true
                ReminderScheduler.launchFullScreenNow(
                    context = app,
                    notifId = ReminderScheduler.REQ_SUNDAY,
                    kind = NotificationKind.RITUAL,
                    title = title,
                    body = msg
                )
            }
            vibrate()
        }
        if (hnChanged) {
            _uiState.update { it.copy(habitNotified = hn) }
            viewModelScope.launch { prefs.saveHabitNotified(hn) }
        }
    }

    private fun vibrate() {
        runCatching {
            val pattern = longArrayOf(0, 120, 60, 120)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = app.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                val v = app.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                @Suppress("DEPRECATION")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v?.vibrate(VibrationEffect.createWaveform(pattern, -1))
                } else {
                    v?.vibrate(pattern, -1)
                }
            }
        }
    }

    // ---- Account & Supabase Shared Goals ----
    fun displayName(): String {
        val a = _uiState.value.account
        if (a != null && (a.firstName.isNotBlank() || a.lastName.isNotBlank())) {
            return "${a.firstName} ${a.lastName}".trim()
        }
        return _uiState.value.settings.username
    }

    fun shortFirstName(): String {
        val a = _uiState.value.account
        val raw = if (!a?.firstName.isNullOrBlank()) a!!.firstName else _uiState.value.settings.username
        return raw.trim().split(Regex("\\s+")).firstOrNull().orEmpty()
    }

    fun saveLocalUsername(name: String) {
        val v = name.trim().take(60)
        if (v.isEmpty()) { showToast("Entre un nom", SnackbarTone.WARNING); return }
        updateSettings { it.copy(username = v) }
        showToast("Profil mis à jour", SnackbarTone.SUCCESS)
        closeSheet()
    }

    fun handleDeepLink(rawUri: String?) {
        if (rawUri.isNullOrBlank()) return
        val slug = PtaskLogic.slugFrom(rawUri)
        if (slug.isEmpty()) return
        selectView(PtaskView.GOALS)
        previewJoinSharedGoal(slug)
    }

    private suspend fun ensureValidToken(forceRefresh: Boolean = false): String? {
        val acc = _uiState.value.account ?: return null
        if (acc.accessToken.isBlank()) return null
        val expiringSoon = forceRefresh || (acc.expiresAtMs > 0L && System.currentTimeMillis() > acc.expiresAtMs - 60_000L)
        if (!expiringSoon) return acc.accessToken
        if (acc.refreshToken.isBlank()) return if (forceRefresh) null else acc.accessToken
        return when (val r = supabase.refreshSession(acc.refreshToken)) {
            is SupabaseService.Result.Ok -> {
                _uiState.update { it.copy(account = r.data) }
                prefs.saveAccount(r.data)
                r.data.accessToken
            }
            is SupabaseService.Result.Err -> {
                if (r.unauthorized) {
                    showToast("Session expirée : reconnecte-toi", SnackbarTone.WARNING)
                    null
                } else {
                    if (forceRefresh) null else acc.accessToken
                }
            }
        }
    }

    private suspend fun <T> withAuthRetry(
        block: suspend (token: String) -> SupabaseService.Result<T>
    ): SupabaseService.Result<T> {
        val tok = ensureValidToken(forceRefresh = false)
            ?: return SupabaseService.Result.Err("Session expirée : reconnecte-toi", unauthorized = true)
        val first = block(tok)
        if (first is SupabaseService.Result.Err && first.unauthorized) {
            val refreshed = ensureValidToken(forceRefresh = true) ?: return first
            return block(refreshed)
        }
        return first
    }

    fun signIn(email: String, password: String, onDone: () -> Unit) {
        if (!PtaskLogic.okEmail(email)) { showToast("Adresse e-mail invalide", SnackbarTone.WARNING); return }
        if (password.isEmpty()) { showToast("Entre ton mot de passe", SnackbarTone.WARNING); return }
        if (_uiState.value.authBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(authBusy = true) }
            when (val r = supabase.signIn(email, password)) {
                is SupabaseService.Result.Ok -> {
                    val pendingSlug = _uiState.value.pendingJoinSlug
                    _uiState.update { it.copy(account = r.data, authBusy = false, pendingJoinSlug = null) }
                    prefs.saveAccount(r.data)
                    if (r.data.username.isNotBlank()) updateSettings { it.copy(username = r.data.username) }
                    showToast("Connecté", SnackbarTone.SUCCESS)
                    onDone()
                    refreshSharedGoals()
                    syncPersonalData(showFeedback = false)
                    if (!pendingSlug.isNullOrBlank()) {
                        joinSharedGoal(pendingSlug)
                    }
                }
                is SupabaseService.Result.Err -> {
                    _uiState.update { it.copy(authBusy = false) }
                    showToast(r.message, SnackbarTone.ERROR)
                }
            }
        }
    }

    fun register(first: String, last: String, user: String, email: String, phone: String, pass: String, pass2: String, onDone: () -> Unit) {
        if (first.isBlank() || last.isBlank()) { showToast("Prénom et nom sont requis", SnackbarTone.WARNING); return }
        if (user.isBlank()) { showToast("Choisis un nom d'utilisateur", SnackbarTone.WARNING); return }
        if (!PtaskLogic.okEmail(email)) { showToast("Adresse e-mail invalide", SnackbarTone.WARNING); return }
        if (phone.isBlank()) { showToast("Le numéro de téléphone est requis", SnackbarTone.WARNING); return }
        if (pass.length < 6) { showToast("Mot de passe trop court (6 caractères min.)", SnackbarTone.WARNING); return }
        if (pass != pass2) { showToast("Les mots de passe ne correspondent pas", SnackbarTone.ERROR); return }
        if (_uiState.value.authBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(authBusy = true) }
            when (val r = supabase.signUp(first.trim(), last.trim(), user.trim(), email.trim(), phone.trim(), pass)) {
                is SupabaseService.Result.Ok -> {
                    val pendingSlug = _uiState.value.pendingJoinSlug
                    _uiState.update { it.copy(authBusy = false) }
                    if (r.data != null) {
                        _uiState.update { it.copy(account = r.data, pendingJoinSlug = null) }
                        prefs.saveAccount(r.data)
                        updateSettings { it.copy(username = user.trim()) }
                        showToast("Compte créé — bienvenue, $first", SnackbarTone.SUCCESS)
                        onDone()
                        refreshSharedGoals()
                        syncPersonalData(showFeedback = false)
                        if (!pendingSlug.isNullOrBlank()) {
                            joinSharedGoal(pendingSlug)
                        }
                    } else {
                        showToast("Vérifie ta boîte mail pour confirmer ton compte", SnackbarTone.INFO)
                        onDone()
                    }
                }
                is SupabaseService.Result.Err -> {
                    _uiState.update { it.copy(authBusy = false) }
                    showToast(r.message, SnackbarTone.ERROR)
                }
            }
        }
    }

    fun resetPassword(email: String, onDone: () -> Unit) {
        if (!PtaskLogic.okEmail(email)) { showToast("Adresse e-mail invalide", SnackbarTone.WARNING); return }
        if (_uiState.value.authBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(authBusy = true) }
            when (val r = supabase.resetPassword(email)) {
                is SupabaseService.Result.Ok -> {
                    _uiState.update { it.copy(authBusy = false) }
                    showToast("Si ce compte existe, un e-mail vient d'être envoyé", SnackbarTone.INFO)
                    onDone()
                }
                is SupabaseService.Result.Err -> {
                    _uiState.update { it.copy(authBusy = false) }
                    showToast(r.message, SnackbarTone.ERROR)
                }
            }
        }
    }

    fun signOut() {
        syncPushJob?.cancel()
        _uiState.update { it.copy(account = null, sharedGoals = emptyList(), sharedError = "", pendingJoinSlug = null, syncBusy = false, syncError = "") }
        viewModelScope.launch {
            prefs.saveAccount(null)
            prefs.saveSharedGoals(emptyList())
        }
        closeSheet()
        showToast("Déconnecté", SnackbarTone.INFO)
    }

    fun refreshSharedGoals() {
        if (!supabase.isConfigured || _uiState.value.account == null) return
        viewModelScope.launch {
            _uiState.update { it.copy(sharedLoading = true) }
            when (val r = withAuthRetry { tok -> supabase.fetchSharedGoals(tok) }) {
                is SupabaseService.Result.Ok -> {
                    _uiState.update { it.copy(sharedGoals = r.data, sharedError = "", sharedLoading = false) }
                    prefs.saveSharedGoals(r.data)
                }
                is SupabaseService.Result.Err -> {
                    _uiState.update { it.copy(sharedError = r.message, sharedLoading = false) }
                }
            }
        }
    }

    fun sharedMyTasks(): List<SharedTaskEntry> {
        val uid = _uiState.value.account?.userId ?: return emptyList()
        val out = mutableListOf<SharedTaskEntry>()
        _uiState.value.sharedGoals.forEach { g ->
            if (g.status == "done") return@forEach
            g.tasks.forEach { t ->
                if (t.status == "validated") return@forEach
                when {
                    t.assigneeId == uid -> out.add(
                        SharedTaskEntry(g, t, if (t.status == "submitted") (if (g.role == "admin") "val" else "wait") else "mine")
                    )
                    g.role == "admin" && t.status == "submitted" -> out.add(SharedTaskEntry(g, t, "val"))
                }
            }
        }
        return out
    }

    fun shareExistingGoal(goalId: String) {
        val g = _uiState.value.goals.firstOrNull { it.id == goalId } ?: return
        val presetTasks = _uiState.value.tasks
            .filter { it.goalId == goalId && !it.done }
            .map { it.title to it.dur }
        openSheet(
            ActiveSheet.SharedNew(
                presetName = g.name,
                presetDue = g.due,
                presetColor = g.color,
                presetTasks = presetTasks
            )
        )
    }

    fun createSharedGoal(name: String, desc: String, due: String?, capacity: Int, color: String, tasks: List<Pair<String, Int?>>) {
        if (_uiState.value.account == null) { openSheet(ActiveSheet.Login); return }
        if (name.isBlank()) { showToast("Donne un nom à l'objectif", SnackbarTone.WARNING); return }
        if (_uiState.value.sharedBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(sharedBusy = true) }
            val params = buildJsonObject {
                put("p_name", JsonPrimitive(name.trim()))
                put("p_description", JsonPrimitive(desc))
                put("p_color", JsonPrimitive(color))
                put("p_due", due?.let { JsonPrimitive(it) } ?: JsonNull)
                put("p_capacity", JsonPrimitive(capacity))
                put("p_tasks", buildJsonArray {
                    tasks.forEach { (ti, dur) ->
                        add(buildJsonObject {
                            put("title", JsonPrimitive(ti))
                            put("dur", dur?.let { JsonPrimitive(it) } ?: JsonNull)
                        })
                    }
                })
                put("p_display_name", JsonPrimitive(shortFirstName().ifBlank { "Membre" }))
            }
            when (val r = withAuthRetry { tok -> supabase.callSharedGoalRpc(tok, "sg_create", params) }) {
                is SupabaseService.Result.Ok -> {
                    _uiState.update { it.copy(sharedBusy = false) }
                    val created = r.data
                    if (created != null) {
                        upsertSharedGoal(created)
                        openSheet(ActiveSheet.SharedDetail(created.id))
                    } else {
                        refreshSharedGoals()
                        closeSheet()
                    }
                    showToast("Objectif partagé créé", SnackbarTone.SUCCESS)
                }
                is SupabaseService.Result.Err -> {
                    _uiState.update { it.copy(sharedBusy = false) }
                    if (r.unauthorized) openSheet(ActiveSheet.Login)
                    showToast(r.message, SnackbarTone.ERROR)
                }
            }
        }
    }

    fun previewJoinSharedGoal(rawLink: String) {
        val slug = PtaskLogic.slugFrom(rawLink)
        if (slug.isEmpty()) { showToast("Lien ou code non reconnu", SnackbarTone.WARNING); return }
        val existing = _uiState.value.sharedGoals.firstOrNull { it.slug == slug }
        if (existing != null) {
            openSheet(ActiveSheet.SharedDetail(existing.id))
            showToast("Tu fais déjà partie de cet objectif", SnackbarTone.INFO)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(sharedBusy = true) }
            when (val r = supabase.fetchPublicSharedGoal(slug)) {
                is SupabaseService.Result.Ok -> {
                    _uiState.update { it.copy(sharedBusy = false) }
                    openSheet(ActiveSheet.SharedJoinPreview(r.data))
                }
                is SupabaseService.Result.Err -> {
                    _uiState.update { it.copy(sharedBusy = false) }
                    showToast(r.message, SnackbarTone.ERROR)
                }
            }
        }
    }

    fun joinSharedGoal(slug: String) {
        if (_uiState.value.account == null) {
            _uiState.update { it.copy(pendingJoinSlug = slug) }
            showToast("Connecte-toi pour rejoindre cet objectif", SnackbarTone.INFO)
            openSheet(ActiveSheet.Login)
            return
        }
        if (_uiState.value.sharedBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(sharedBusy = true) }
            val params = buildJsonObject {
                put("p_slug", JsonPrimitive(slug))
                put("p_display_name", JsonPrimitive(shortFirstName().ifBlank { "Membre" }))
            }
            when (val r = withAuthRetry { tok -> supabase.callSharedGoalRpc(tok, "sg_join", params) }) {
                is SupabaseService.Result.Ok -> {
                    _uiState.update { it.copy(sharedBusy = false, pendingJoinSlug = null) }
                    val joined = r.data
                    if (joined != null) {
                        upsertSharedGoal(joined)
                        openSheet(ActiveSheet.SharedDetail(joined.id))
                    } else {
                        refreshSharedGoals()
                        closeSheet()
                    }
                    showToast("Bienvenue dans l'objectif", SnackbarTone.SUCCESS)
                }
                is SupabaseService.Result.Err -> {
                    _uiState.update { it.copy(sharedBusy = false) }
                    if (r.unauthorized) {
                        _uiState.update { it.copy(pendingJoinSlug = slug) }
                        openSheet(ActiveSheet.Login)
                    }
                    showToast(r.message, SnackbarTone.ERROR)
                }
            }
        }
    }

    fun sharedGoalAction(fn: String, params: kotlinx.serialization.json.JsonObject, toastMsg: String? = null) {
        if (_uiState.value.account == null) { showToast("Connecte-toi à ton compte Ptask d'abord", SnackbarTone.WARNING); return }
        viewModelScope.launch {
            _uiState.update { it.copy(sharedBusy = true) }
            when (val r = withAuthRetry { tok -> supabase.callSharedGoalRpc(tok, fn, params) }) {
                is SupabaseService.Result.Ok -> {
                    _uiState.update { it.copy(sharedBusy = false) }
                    val updated = r.data
                    if (updated != null) upsertSharedGoal(updated) else refreshSharedGoals()
                    if (toastMsg != null) showToast(toastMsg, SnackbarTone.SUCCESS)
                }
                is SupabaseService.Result.Err -> {
                    _uiState.update { it.copy(sharedBusy = false) }
                    showToast(r.message, SnackbarTone.ERROR)
                }
            }
        }
    }

    fun sharedGoalVoidAction(
        fn: String,
        params: kotlinx.serialization.json.JsonObject,
        goalIdToRemove: String? = null,
        toastMsg: String? = null,
        onSuccess: (() -> Unit)? = null
    ) {
        if (_uiState.value.account == null) { showToast("Connecte-toi à ton compte Ptask d'abord", SnackbarTone.WARNING); return }
        viewModelScope.launch {
            _uiState.update { it.copy(sharedBusy = true) }
            when (val r = withAuthRetry { tok -> supabase.callVoidRpc(tok, fn, params) }) {
                is SupabaseService.Result.Ok -> {
                    _uiState.update { it.copy(sharedBusy = false) }
                    if (goalIdToRemove != null) {
                        val updated = _uiState.value.sharedGoals.filterNot { it.id == goalIdToRemove }
                        _uiState.update { it.copy(sharedGoals = updated) }
                        prefs.saveSharedGoals(updated)
                    } else {
                        refreshSharedGoals()
                    }
                    if (toastMsg != null) showToast(toastMsg, SnackbarTone.SUCCESS)
                    onSuccess?.invoke()
                }
                is SupabaseService.Result.Err -> {
                    _uiState.update { it.copy(sharedBusy = false) }
                    showToast(r.message, SnackbarTone.ERROR)
                }
            }
        }
    }

    private fun upsertSharedGoal(goal: SharedGoal) {
        val cur = _uiState.value.sharedGoals.toMutableList()
        val idx = cur.indexOfFirst { it.id == goal.id }
        val wasOpen = idx >= 0 && cur[idx].status == "open"
        if (idx >= 0) cur[idx] = goal else cur.add(0, goal)
        _uiState.update { it.copy(sharedGoals = cur) }
        viewModelScope.launch { prefs.saveSharedGoals(cur) }
        if (wasOpen && goal.status == "done") {
            showToast("Objectif réalisé ! Partage le lien de félicitations", SnackbarTone.SUCCESS)
        }
    }

    // ---- Optional AI Assistant (user-provided API key in Settings) ----
    fun newAiChat() {
        val c = ChatConversation(PtaskLogic.uid(), "Nouvelle conversation", System.currentTimeMillis(), emptyList())
        val updated = listOf(c) + _uiState.value.chats
        _uiState.update { it.copy(chats = updated, curChatId = c.id) }
        viewModelScope.launch { prefs.saveChats(updated, c.id) }
    }

    fun selectAiChat(id: String) {
        _uiState.update { it.copy(curChatId = id) }
        viewModelScope.launch { prefs.saveChats(_uiState.value.chats, id) }
    }

    fun deleteAiChat(id: String) {
        val list = _uiState.value.chats.filterNot { it.id == id }
        val next = if (_uiState.value.curChatId == id) list.firstOrNull()?.id else _uiState.value.curChatId
        _uiState.update { it.copy(chats = list, curChatId = next) }
        viewModelScope.launch { prefs.saveChats(list, next) }
    }

    fun sendAiMessage(text: String) {
        val s = _uiState.value
        val key = s.settings.aiKey
        if (key.isBlank()) { openSheet(ActiveSheet.AiSetup); return }
        if (s.aiPending || text.isBlank()) return

        val curList = s.chats.toMutableList()
        var cur = curList.firstOrNull { it.id == s.curChatId }
        if (cur == null) {
            cur = ChatConversation(PtaskLogic.uid(), text.take(40), System.currentTimeMillis(), emptyList())
            curList.add(0, cur)
        }
        val userMsg = ChatMessage("user", text.trim().take(2000), System.currentTimeMillis())
        val updatedChat = cur.copy(
            title = if (cur.messages.none { it.role == "user" }) text.trim().take(40) else cur.title,
            messages = cur.messages + userMsg
        )
        val cIdx = curList.indexOfFirst { it.id == updatedChat.id }
        if (cIdx >= 0) curList[cIdx] = updatedChat else curList.add(0, updatedChat)
        _uiState.update { it.copy(chats = curList, curChatId = updatedChat.id, aiPending = true) }
        viewModelScope.launch {
            prefs.saveChats(curList, updatedChat.id)
            val st = _uiState.value
            val result = assistant.send(
                apiKey = key,
                model = st.settings.aiModel,
                history = updatedChat.messages,
                tasks = st.tasks,
                groups = st.groups,
                goals = st.goals,
                habits = st.habits,
                reviews = st.reviews,
                onToolCall = { call -> executeAiTool(call) }
            )
            val latest = _uiState.value.chats.toMutableList()
            val idx = latest.indexOfFirst { it.id == updatedChat.id }
            val extra = mutableListOf<ChatMessage>()
            result.onSuccess { (sysMsgs, reply) ->
                extra.addAll(sysMsgs)
                extra.add(ChatMessage("ai", reply, System.currentTimeMillis()))
            }.onFailure { err ->
                extra.add(ChatMessage("ai", err.message ?: "Impossible de joindre l’assistant.", System.currentTimeMillis(), isError = true))
            }
            if (idx >= 0) latest[idx] = latest[idx].copy(messages = latest[idx].messages + extra)
            _uiState.update { it.copy(chats = latest, aiPending = false) }
            prefs.saveChats(latest, updatedChat.id)
        }
    }

    private fun executeAiTool(call: GeminiAssistantService.ToolCall): GeminiAssistantService.ToolExecutionResult {
        val a = call.args
        val s = _uiState.value
        val t = PtaskLogic.today()
        fun str(k: String) = a[k]?.jsonPrimitive?.contentOrNull?.trim()
        fun findTask(ref: String?) = ref?.lowercase()?.let { q ->
            s.tasks.firstOrNull { it.id == ref }
                ?: s.tasks.firstOrNull { it.title.lowercase() == q }
                ?: s.tasks.firstOrNull { it.title.lowercase().contains(q) }
        }
        fun dateVal(d: String?): String? = when (d?.lowercase()) {
            null, "" -> null
            "aujourd'hui", "aujourd’hui", "today" -> t
            "demain", "tomorrow" -> PtaskLogic.addDays(t, 1)
            "hier", "yesterday" -> PtaskLogic.addDays(t, -1)
            else -> d.takeIf { PtaskLogic.okDate(it) }
        }

        return when (call.name) {
            "add_task" -> {
                val title = str("title") ?: return GeminiAssistantService.ToolExecutionResult(false, "Titre manquant.")
                val grp = str("group")?.let { gn -> s.groups.firstOrNull { it.name.contains(gn, true) }?.id }
                val gl = str("goal")?.let { gn -> s.goals.firstOrNull { it.name.contains(gn, true) }?.id }
                val due = dateVal(str("date"))
                val time = str("time")?.takeIf { PtaskLogic.okTime(it) }
                val dur = a["minutes"]?.jsonPrimitive?.intOrNull?.takeIf { it in 1..1440 }
                val prio = (a["priority"]?.jsonPrimitive?.intOrNull ?: 0).coerceIn(0, 2)
                val task = TaskItem(PtaskLogic.uid(), title.take(200), str("notes").orEmpty().take(2000), grp, gl, prio, due, time, dur, createdAt = t)
                persistTasks(listOf(task) + _uiState.value.tasks)
                GeminiAssistantService.ToolExecutionResult(true, "Tâche créée : « ${task.title} »")
            }
            "update_task" -> {
                val x = findTask(str("task")) ?: return GeminiAssistantService.ToolExecutionResult(false, "Tâche introuvable.")
                val updated = x.copy(
                    title = str("title")?.take(200) ?: x.title,
                    due = if (a.containsKey("date")) dateVal(str("date")) else x.due,
                    time = if (a.containsKey("time")) str("time")?.takeIf { PtaskLogic.okTime(it) } else x.time,
                    dur = if (a.containsKey("minutes")) a["minutes"]?.jsonPrimitive?.intOrNull?.takeIf { it in 1..1440 } else x.dur,
                    notes = if (a.containsKey("notes")) str("notes").orEmpty().take(2000) else x.notes
                )
                persistTasks(_uiState.value.tasks.map { if (it.id == x.id) updated else it })
                GeminiAssistantService.ToolExecutionResult(true, "Tâche mise à jour : « ${updated.title} »")
            }
            "complete_task" -> {
                val x = findTask(str("task")) ?: return GeminiAssistantService.ToolExecutionResult(false, "Tâche introuvable.")
                if (!x.done) toggleTaskDone(x.id, showFeedback = false)
                GeminiAssistantService.ToolExecutionResult(true, "Terminé : « ${x.title} »")
            }
            "delete_task" -> {
                val x = findTask(str("task")) ?: return GeminiAssistantService.ToolExecutionResult(false, "Tâche introuvable.")
                deleteTask(x.id)
                GeminiAssistantService.ToolExecutionResult(true, "Supprimé : « ${x.title} »")
            }
            "add_subtask" -> {
                val x = findTask(str("task")) ?: return GeminiAssistantService.ToolExecutionResult(false, "Tâche introuvable.")
                val title = str("title") ?: return GeminiAssistantService.ToolExecutionResult(false, "Titre manquant.")
                addInlineSubTask(x.id, title)
                GeminiAssistantService.ToolExecutionResult(true, "Sous-tâche ajoutée : $title")
            }
            "complete_subtask" -> {
                val x = findTask(str("task")) ?: return GeminiAssistantService.ToolExecutionResult(false, "Tâche introuvable.")
                val q = str("subtask")?.lowercase() ?: return GeminiAssistantService.ToolExecutionResult(false, "Sous-tâche manquante.")
                val sub = x.subtasks.firstOrNull { it.title.lowercase().contains(q) }
                    ?: return GeminiAssistantService.ToolExecutionResult(false, "Sous-tâche introuvable.")
                if (!sub.done) toggleSubTask(x.id, sub.id)
                GeminiAssistantService.ToolExecutionResult(true, "Sous-tâche faite : ${sub.title}")
            }
            "add_habit" -> {
                val nm = str("name") ?: return GeminiAssistantService.ToolExecutionResult(false, "Nom manquant.")
                val h = HabitItem(PtaskLogic.uid(), nm.take(80), "target", PtaskConstants.COLORS[0], remind = str("reminder_time")?.takeIf { PtaskLogic.okTime(it) })
                persistHabits(listOf(h) + _uiState.value.habits)
                GeminiAssistantService.ToolExecutionResult(true, "Habitude créée : « ${h.name} »")
            }
            "note_habit_today" -> {
                val q = str("habit")?.lowercase() ?: return GeminiAssistantService.ToolExecutionResult(false, "Habitude manquante.")
                val h = s.habits.firstOrNull { it.name.lowercase().contains(q) }
                    ?: return GeminiAssistantService.ToolExecutionResult(false, "Habitude introuvable.")
                if (h.days[t] != true) toggleHabitDay(h.id, t)
                GeminiAssistantService.ToolExecutionResult(true, "Noté : « ${h.name} » faite aujourd’hui")
            }
            "add_goal" -> {
                val nm = str("name") ?: return GeminiAssistantService.ToolExecutionResult(false, "Nom manquant.")
                val g = GoalItem(PtaskLogic.uid(), nm.take(80), PtaskConstants.COLORS[0], "target", dateVal(str("due")))
                persistGoals(listOf(g) + _uiState.value.goals)
                GeminiAssistantService.ToolExecutionResult(true, "Objectif créé : « ${g.name} »")
            }
            "save_review" -> {
                val mood = a["mood"]?.jsonPrimitive?.intOrNull?.takeIf { it in 1..3 }
                val note = str("note")
                if (mood == null && note == null) return GeminiAssistantService.ToolExecutionResult(false, "Rien à enregistrer.")
                saveReviewPatch(t) { r -> r.copy(mood = mood ?: r.mood, note = note ?: r.note) }
                GeminiAssistantService.ToolExecutionResult(true, "Bilan du jour enregistré.")
            }
            else -> GeminiAssistantService.ToolExecutionResult(false, "Action inconnue : ${call.name}")
        }
    }
}

class PtaskViewModelFactory(
    private val app: Application,
    private val container: AppContainer
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        @Suppress("UNCHECKED_CAST")
        return PtaskViewModel(app, container) as T
    }
}
