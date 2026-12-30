package com.example.data

import kotlinx.serialization.Serializable

enum class PtaskView(val id: String, val label: String) {
    TASKS("tasks", "Tâches"),
    CALENDAR("calendar", "Agenda"),
    HABITS("habits", "Habitudes"),
    GOALS("goals", "Objectifs"),
    STATS("stats", "Bilan")
}

enum class TaskFilter(val id: String, val label: String) {
    TODAY("today", "Aujourd'hui"),
    DAY("day", "Journée"),
    WEEK("week", "7 jours"),
    ALL("all", "Toutes")
}

enum class RepeatMode(val id: String, val label: String) {
    NONE("none", "Aucune"),
    DAILY("daily", "Chaque jour"),
    WEEKDAYS("weekdays", "Jours ouvrés"),
    WEEKLY("weekly", "Chaque semaine"),
    MONTHLY("monthly", "Chaque mois");

    companion object {
        fun fromId(id: String?): RepeatMode = entries.firstOrNull { it.id == id } ?: NONE
    }
}

enum class LoadState { OK, WARN, OVER }

@Serializable
data class GroupItem(
    val id: String,
    val name: String,
    val color: String = "#65558F"
)

@Serializable
data class GoalItem(
    val id: String,
    val name: String,
    val color: String = "#65558F",
    val icon: String = "target",
    val due: String? = null
)

@Serializable
data class SubTask(
    val id: String,
    val title: String,
    val done: Boolean = false
)

@Serializable
data class TaskItem(
    val id: String,
    val title: String,
    val notes: String = "",
    val groupId: String? = null,
    val goalId: String? = null,
    val priority: Int = 0, // 0 = Basse, 1 = Moyenne, 2 = Haute
    val due: String? = null,
    val time: String? = null,
    val dur: Int? = null,
    val remind: String? = null,
    val notified: String? = null,
    val repeat: String = "none",
    val focusDate: String? = null,
    val spawned: String? = null,
    val done: Boolean = false,
    val doneAt: String? = null,
    val createdAt: String = "",
    val spent: Int? = null,
    val subtasks: List<SubTask> = emptyList()
)

@Serializable
data class HabitItem(
    val id: String,
    val name: String,
    val icon: String = "target",
    val color: String = "#65558F",
    val days: Map<String, Boolean> = emptyMap(),
    val freq: List<Int> = listOf(0, 1, 2, 3, 4, 5, 6), // 0=Dim..6=Sam (Calendar.DAY_OF_WEEK - 1)
    val goalId: String? = null,
    val remind: String? = null
)

@Serializable
data class DayReview(
    val note: String = "",
    val mood: Int = 0, // 0 none, 1 hard, 2 neutral, 3 good
    val focus: Int = 0, // minutes of focus logged this day
    val intent: String = "",
    val wk: Boolean = false,
    val emoji: String = ""
)

@Serializable
data class FocusSession(
    val taskId: String,
    val len: Int = 25,
    val mode: String = "work", // "work" or "break"
    val elapsedMs: Long = 0L,
    val startMs: Long = 0L,
    val running: Boolean = false,
    val loggedMin: Int = 0,
    val state: String = "ready", // "ready", "run", "done"
    val createdAtMs: Long = 0L,
    val resultMin: Int = 0,
    val customTitle: String? = null,
    val prevInterruptionFilter: Int? = null
)

@Serializable
data class ChatMessage(
    val role: String, // "user" or "ai"
    val text: String,
    val ts: Long = 0L,
    val isSys: Boolean = false,
    val isError: Boolean = false
)

@Serializable
data class ChatConversation(
    val id: String,
    val title: String,
    val ts: Long = 0L,
    val messages: List<ChatMessage> = emptyList()
)

@Serializable
data class AccountProfile(
    val userId: String = "",
    val firstName: String = "",
    val lastName: String = "",
    val username: String = "",
    val email: String = "",
    val phone: String = "",
    val accessToken: String = "",
    val refreshToken: String = "",
    val expiresAtMs: Long = 0L
)

@Serializable
data class SharedMember(
    val userId: String = "",
    val name: String = "",
    val role: String = "member",
    val validated: Int = 0
)

@Serializable
data class SharedTask(
    val id: String,
    val title: String,
    val notes: String = "",
    val dur: Int? = null,
    val assigneeId: String? = null,
    val assigneeName: String? = null,
    val status: String = "todo", // "todo", "submitted", "validated"
    val note: String = ""
)

@Serializable
data class SharedGoal(
    val id: String,
    val slug: String,
    val name: String,
    val description: String = "",
    val color: String = "#65558F",
    val due: String? = null,
    val capacity: Int = 2,
    val status: String = "open", // "open", "done"
    val doneAt: String? = null,
    val role: String = "member", // "admin", "member"
    val members: List<SharedMember> = emptyList(),
    val tasks: List<SharedTask> = emptyList()
)

@Serializable
data class PtaskSettings(
    val theme: String = "light",
    val seed: String = "#65558F",
    val notif: Boolean = false,
    val lastBackup: String? = null,
    val username: String = "",
    val onboarded: Boolean = false,
    val seenVersion: String = "",
    val maxDaily: Int = 6,
    val capMin: Int = 480,
    val workStart: String = "08:00",
    val workEnd: String = "18:00",
    val streakAlert: Boolean = true,
    val streakTime: String = "20:00",
    val sundayAlert: Boolean = true,
    val sundayTime: String = "18:00",
    val eveningAlert: Boolean = true,
    val eveningTime: String = "19:30",
    val aiKey: String = "",
    val aiModel: String = PtaskConstants.DEFAULT_AI_MODEL,
    val focusKeepAwake: Boolean = true,
    val focusAutoDnd: Boolean = true
)

@Serializable
data class PtaskBackup(
    val groups: List<GroupItem> = emptyList(),
    val goals: List<GoalItem> = emptyList(),
    val tasks: List<TaskItem> = emptyList(),
    val habits: List<HabitItem> = emptyList(),
    val reviews: Map<String, DayReview> = emptyMap(),
    val theme: String = "light",
    val seed: String = "#65558F",
    val notif: Boolean = false,
    val maxDaily: Int = 6,
    val capMin: Int = 480,
    val workStart: String = "08:00",
    val workEnd: String = "18:00",
    val streakAlert: Boolean = true,
    val streakTime: String = "20:00",
    val sundayAlert: Boolean = true,
    val sundayTime: String = "18:00",
    val eveningAlert: Boolean = true,
    val eveningTime: String = "19:30"
)

data class DayLoad(
    val count: Int,
    val minutes: Int,
    val state: LoadState
)

data class GoalStats(
    val tasks: List<TaskItem>,
    val doneCount: Int,
    val habits: List<HabitItem>,
    val nextTask: TaskItem?,
    val pct: Int
)

data class ParsedQuickAdd(
    val title: String,
    val due: String? = null,
    val hasDueOverride: Boolean = false,
    val time: String? = null,
    val dur: Int? = null,
    val priority: Int = 0,
    val hit: Boolean = false
)

data class StreakRiskItem(
    val habit: HabitItem,
    val streak: Int
)

data class SharedTaskEntry(
    val goal: SharedGoal,
    val task: SharedTask,
    val kind: String // "mine", "val", "wait"
)

@Serializable
data class PersonalSyncQueue(
    val syncedUserId: String? = null,
    val lastSyncMs: Long = 0L,
    val dirtyGroups: Set<String> = emptySet(),
    val deletedGroups: Set<String> = emptySet(),
    val dirtyGoals: Set<String> = emptySet(),
    val deletedGoals: Set<String> = emptySet(),
    val dirtyTasks: Set<String> = emptySet(),
    val deletedTasks: Set<String> = emptySet(),
    val dirtyHabits: Set<String> = emptySet(),
    val deletedHabits: Set<String> = emptySet(),
    val dirtyReviews: Set<String> = emptySet(),
    val deletedReviews: Set<String> = emptySet(),
    val dirtySettings: Boolean = false
)

data class CloudSettingsPatch(
    val theme: String,
    val seed: String,
    val notif: Boolean,
    val maxDaily: Int,
    val capMin: Int,
    val workStart: String,
    val workEnd: String,
    val streakAlert: Boolean,
    val streakTime: String,
    val sundayAlert: Boolean,
    val sundayTime: String
)

data class PersonalCloudSnapshot(
    val groups: List<GroupItem> = emptyList(),
    val deletedGroupIds: Set<String> = emptySet(),
    val goals: List<GoalItem> = emptyList(),
    val deletedGoalIds: Set<String> = emptySet(),
    val tasks: List<TaskItem> = emptyList(),
    val deletedTaskIds: Set<String> = emptySet(),
    val habits: List<HabitItem> = emptyList(),
    val deletedHabitIds: Set<String> = emptySet(),
    val reviews: Map<String, DayReview> = emptyMap(),
    val deletedReviewDays: Set<String> = emptySet(),
    val settings: CloudSettingsPatch? = null
)
