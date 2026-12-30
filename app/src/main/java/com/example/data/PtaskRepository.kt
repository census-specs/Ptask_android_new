package com.example.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal data class RowDiff<T, K>(
    val toUpsert: List<T>,
    val toDelete: List<K>
)

internal fun <T, K> computeRowDiff(
    existing: List<T>,
    desired: List<T>,
    keyOf: (T) -> K
): RowDiff<T, K> {
    val existingMap = existing.associateBy(keyOf)
    val desiredKeys = desired.map(keyOf).toSet()
    val toUpsert = desired.filter { item -> existingMap[keyOf(item)] != item }
    val toDelete = existingMap.keys.filter { key -> key !in desiredKeys }
    return RowDiff(toUpsert = toUpsert, toDelete = toDelete)
}

class PtaskRepository(
    private val db: PtaskDatabase,
    val prefs: PtaskPreferences
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    val groupsFlow: Flow<List<GroupItem>> = db.groupDao().observeAll().map { list ->
        list.map { GroupItem(it.id, it.name, it.color) }
    }

    val goalsFlow: Flow<List<GoalItem>> = db.goalDao().observeAll().map { list ->
        list.map { GoalItem(it.id, it.name, it.color, it.icon, it.due) }
    }

    val tasksFlow: Flow<List<TaskItem>> = db.taskDao().observeAll().map { list ->
        list.map { e ->
            val subs = runCatching { json.decodeFromString<List<SubTask>>(e.subtasksJson) }.getOrDefault(emptyList())
            TaskItem(
                id = e.id, title = e.title, notes = e.notes,
                groupId = e.groupId, goalId = e.goalId,
                priority = e.priority, due = e.due, time = e.time,
                dur = e.dur, remind = e.remind, notified = e.notified,
                repeat = e.repeat, focusDate = e.focusDate, spawned = e.spawned,
                done = e.done, doneAt = e.doneAt, createdAt = e.createdAt,
                spent = e.spent, subtasks = subs
            )
        }
    }

    val habitsFlow: Flow<List<HabitItem>> = db.habitDao().observeAll().map { list ->
        list.map { e ->
            val days = runCatching { json.decodeFromString<Map<String, Boolean>>(e.daysJson) }.getOrDefault(emptyMap())
            val freq = runCatching { json.decodeFromString<List<Int>>(e.freqJson) }.getOrDefault(listOf(0, 1, 2, 3, 4, 5, 6))
            HabitItem(
                id = e.id, name = e.name, icon = e.icon, color = e.color,
                days = days, freq = freq.ifEmpty { listOf(0, 1, 2, 3, 4, 5, 6) },
                goalId = e.goalId, remind = e.remind
            )
        }
    }

    val reviewsFlow: Flow<Map<String, DayReview>> = db.reviewDao().observeAll().map { list ->
        list.associate { e ->
            e.day to DayReview(e.note, e.mood, e.focus, e.intent, e.wk, e.emoji)
        }
    }

    private suspend fun <T, K> applyDiff(
        existing: List<T>,
        desired: List<T>,
        keyOf: (T) -> K,
        upsert: suspend (List<T>) -> Unit,
        deleteByKeys: suspend (List<K>) -> Unit
    ) {
        val diff = computeRowDiff(existing, desired, keyOf)
        if (diff.toDelete.isNotEmpty()) {
            diff.toDelete.chunked(400).forEach { deleteByKeys(it) }
        }
        if (diff.toUpsert.isNotEmpty()) {
            upsert(diff.toUpsert)
        }
    }

    suspend fun saveGroups(items: List<GroupItem>) {
        val desired = items.map { GroupEntity(it.id, it.name, it.color) }
        db.withTransaction {
            val dao = db.groupDao()
            applyDiff(dao.getAll(), desired, { it.id }, dao::upsertAll, dao::deleteByIds)
        }
    }

    suspend fun saveGoals(items: List<GoalItem>) {
        val desired = items.map { GoalEntity(it.id, it.name, it.color, it.icon, it.due) }
        db.withTransaction {
            val dao = db.goalDao()
            applyDiff(dao.getAll(), desired, { it.id }, dao::upsertAll, dao::deleteByIds)
        }
    }

    suspend fun saveTasks(items: List<TaskItem>) {
        val desired = items.mapIndexed { idx, t ->
            TaskEntity(
                id = t.id, title = t.title, notes = t.notes,
                groupId = t.groupId, goalId = t.goalId, priority = t.priority,
                due = t.due, time = t.time, dur = t.dur,
                remind = t.remind, notified = t.notified, repeat = t.repeat,
                focusDate = t.focusDate, spawned = t.spawned,
                done = t.done, doneAt = t.doneAt, createdAt = t.createdAt,
                spent = t.spent, subtasksJson = json.encodeToString(t.subtasks),
                orderIndex = idx
            )
        }
        db.withTransaction {
            val dao = db.taskDao()
            applyDiff(dao.getAll(), desired, { it.id }, dao::upsertAll, dao::deleteByIds)
        }
    }

    suspend fun saveHabits(items: List<HabitItem>) {
        val desired = items.mapIndexed { idx, h ->
            HabitEntity(
                id = h.id, name = h.name, icon = h.icon, color = h.color,
                daysJson = json.encodeToString(h.days),
                freqJson = json.encodeToString(h.freq),
                goalId = h.goalId, remind = h.remind,
                orderIndex = idx
            )
        }
        db.withTransaction {
            val dao = db.habitDao()
            applyDiff(dao.getAll(), desired, { it.id }, dao::upsertAll, dao::deleteByIds)
        }
    }

    suspend fun saveReviews(reviews: Map<String, DayReview>) {
        val desired = reviews.entries.map { (d, r) ->
            ReviewEntity(d, r.note, r.mood, r.focus, r.intent, r.wk, r.emoji)
        }
        db.withTransaction {
            val dao = db.reviewDao()
            applyDiff(dao.getAll(), desired, { it.day }, dao::upsertAll, dao::deleteByIds)
        }
    }

    fun exportBackupJson(
        groups: List<GroupItem>,
        goals: List<GoalItem>,
        tasks: List<TaskItem>,
        habits: List<HabitItem>,
        reviews: Map<String, DayReview>,
        settings: PtaskSettings
    ): String {
        val backup = PtaskBackup(
            groups = groups,
            goals = goals,
            tasks = tasks,
            habits = habits,
            reviews = reviews,
            theme = settings.theme,
            seed = settings.seed,
            notif = settings.notif,
            maxDaily = settings.maxDaily,
            capMin = settings.capMin,
            workStart = settings.workStart,
            workEnd = settings.workEnd,
            streakAlert = settings.streakAlert,
            streakTime = settings.streakTime,
            sundayAlert = settings.sundayAlert,
            sundayTime = settings.sundayTime,
            eveningAlert = settings.eveningAlert,
            eveningTime = settings.eveningTime
        )
        return Json { prettyPrint = true; encodeDefaults = true }.encodeToString(backup)
    }

    fun parseBackupJson(raw: String): PtaskBackup? = runCatching {
        val b = json.decodeFromString<PtaskBackup>(raw)
        val gIds = b.groups.map { it.id }.toSet()
        val oIds = b.goals.map { it.id }.toSet()
        b.copy(
            groups = b.groups.map { it.copy(name = it.name.take(60), color = if (PtaskLogic.okColor(it.color)) it.color else PtaskConstants.COLORS[0]) },
            goals = b.goals.map { it.copy(name = it.name.take(80), color = if (PtaskLogic.okColor(it.color)) it.color else PtaskConstants.COLORS[0]) },
            tasks = b.tasks.map {
                it.copy(
                    title = it.title.take(200),
                    notes = it.notes.take(2000),
                    groupId = it.groupId?.takeIf { id -> gIds.contains(id) },
                    goalId = it.goalId?.takeIf { id -> oIds.contains(id) },
                    priority = it.priority.coerceIn(0, 2)
                )
            },
            habits = b.habits.map {
                it.copy(
                    name = it.name.take(80),
                    color = if (PtaskLogic.okColor(it.color)) it.color else PtaskConstants.COLORS[0],
                    goalId = it.goalId?.takeIf { id -> oIds.contains(id) },
                    freq = it.freq.filter { d -> d in 0..6 }.distinct().ifEmpty { listOf(0, 1, 2, 3, 4, 5, 6) }
                )
            },
            seed = if (PtaskLogic.okColor(b.seed)) b.seed else "#65558F",
            maxDaily = b.maxDaily.coerceIn(1, 20),
            capMin = b.capMin.coerceIn(60, 960),
            workStart = if (PtaskLogic.okTime(b.workStart)) b.workStart else "08:00",
            workEnd = if (PtaskLogic.okTime(b.workEnd) && PtaskLogic.tmin(b.workEnd) > PtaskLogic.tmin(if (PtaskLogic.okTime(b.workStart)) b.workStart else "08:00")) b.workEnd else "18:00",
            eveningTime = if (PtaskLogic.okTime(b.eveningTime)) b.eveningTime else "19:30"
        )
    }.getOrNull()

    suspend fun clearAllData() {
        db.withTransaction {
            db.groupDao().clear()
            db.goalDao().clear()
            db.taskDao().clear()
            db.habitDao().clear()
            db.reviewDao().clear()
        }
        prefs.clearAll()
    }
}
