package com.example

import com.example.data.*
import org.junit.Assert.*
import org.junit.Test

class PtaskLogicTest {

    @Test
    fun parseQuick_extractsDateTimeDurationAndPriority() {
        val parsed = PtaskLogic.parseQuick("Appeler Paul demain 14h30 45min !!")
        assertTrue(parsed.hit)
        assertEquals("Appeler Paul", parsed.title)
        assertEquals(PtaskLogic.addDays(PtaskLogic.today(), 1), parsed.due)
        assertEquals("14:30", parsed.time)
        assertEquals(45, parsed.dur)
        assertEquals(2, parsed.priority)
    }

    @Test
    fun parseQuick_preservesTitleWhenOnlyKeywordsWouldLeaveEmpty() {
        val parsed = PtaskLogic.parseQuick("demain")
        assertEquals("demain", parsed.title)
    }

    @Test
    fun stateOf_and_loadOf_computeCorrectThresholds() {
        assertEquals(LoadState.OK, PtaskLogic.stateOf(3, 120, 6, 480))
        assertEquals(LoadState.WARN, PtaskLogic.stateOf(5, 120, 6, 480))
        assertEquals(LoadState.OVER, PtaskLogic.stateOf(7, 120, 6, 480))
        assertEquals(LoadState.OVER, PtaskLogic.stateOf(2, 500, 6, 480))

        val today = PtaskLogic.today()
        val settings = PtaskSettings(maxDaily = 2, capMin = 120)
        val tasks = listOf(
            TaskItem("1", "A", due = today, dur = 60),
            TaskItem("2", "B", due = today, dur = 60),
            TaskItem("3", "C", due = today, dur = 30),
            TaskItem("4", "D", due = today, dur = 30, done = true)
        )
        val load = PtaskLogic.loadOf(tasks, today, settings)
        assertEquals(3, load.count)
        assertEquals(150, load.minutes)
        assertEquals(LoadState.OVER, load.state)
    }

    @Test
    fun suggestLighten_skipsEssentialsAndPrefersLowPriority() {
        val today = PtaskLogic.today()
        val settings = PtaskSettings(maxDaily = 2, capMin = 480)
        val tasks = listOf(
            TaskItem("1", "Essentielle", due = today, priority = 0, focusDate = today),
            TaskItem("2", "Haute", due = today, priority = 2),
            TaskItem("3", "Basse", due = today, priority = 0)
        )
        val ids = PtaskLogic.suggestLighten(tasks, settings)
        assertEquals(listOf("3"), ids)
    }

    @Test
    fun streakOf_and_adh_skipUnscheduledDays() {
        // 2026-01-05 is Monday (dow = 1), 2026-01-04 Sunday (0), 2026-01-03 Saturday (6)
        val weekdays = listOf(1, 2, 3, 4, 5)
        val habit = HabitItem(
            id = "h1",
            name = "Sport",
            freq = weekdays,
            days = mapOf(
                "2026-01-02" to true, // Fri
                "2026-01-05" to true  // Mon (today)
            )
        )
        assertEquals(2, PtaskLogic.streakOf(habit, refToday = "2026-01-05"))
        // If Mon isn't checked yet, streak should still count Fri
        val habitTodayUnchecked = habit.copy(days = mapOf("2026-01-02" to true))
        assertEquals(1, PtaskLogic.streakOf(habitTodayUnchecked, refToday = "2026-01-05"))

        val window = listOf("2026-01-02", "2026-01-03", "2026-01-04", "2026-01-05")
        assertEquals(100, PtaskLogic.adh(habit, window))
        assertEquals(50, PtaskLogic.adh(habitTodayUnchecked, window))
    }

    @Test
    fun stepDate_handlesDailyWeekdaysWeeklyAndMonthlyClamping() {
        assertEquals("2026-01-06", PtaskLogic.stepDate("2026-01-05", "daily"))
        // Friday 2026-01-02 -> Monday 2026-01-05
        assertEquals("2026-01-05", PtaskLogic.stepDate("2026-01-02", "weekdays"))
        assertEquals("2026-01-12", PtaskLogic.stepDate("2026-01-05", "weekly"))
        // Jan 31 -> Feb 28 (2026 is not leap year)
        assertEquals("2026-02-28", PtaskLogic.stepDate("2026-01-31", "monthly"))
    }

    @Test
    fun slugFrom_parsesDeepLinksUrlsAndRawSlugs() {
        assertEquals("mon-objectif-42", PtaskLogic.slugFrom("ptask://join?s=mon-objectif-42"))
        assertEquals("mon-equipe", PtaskLogic.slugFrom("ptask://join/mon-equipe"))
        assertEquals("projet-abc", PtaskLogic.slugFrom("https://example.com/p.html?s=PROJET-ABC"))
        assertEquals("equipe-1", PtaskLogic.slugFrom("https://example.com/?join=equipe-1"))
        assertEquals("equipe-99", PtaskLogic.slugFrom("https://example.com/join/EQUIPE-99"))
        assertEquals("test-slug", PtaskLogic.slugFrom("  test-slug  "))
        assertEquals("", PtaskLogic.slugFrom("ab"))
        assertEquals("", PtaskLogic.slugFrom("not a valid slug!!"))
    }

    @Test
    fun normalizeAiModel_migratesLegacyAndBlankModels() {
        assertEquals(PtaskConstants.DEFAULT_AI_MODEL, PtaskConstants.normalizeAiModel(null))
        assertEquals(PtaskConstants.DEFAULT_AI_MODEL, PtaskConstants.normalizeAiModel(""))
        assertEquals(PtaskConstants.DEFAULT_AI_MODEL, PtaskConstants.normalizeAiModel("gemini-2.0-flash"))
        assertEquals(PtaskConstants.DEFAULT_AI_MODEL, PtaskConstants.normalizeAiModel("gemini-2.5-flash"))
        assertEquals(PtaskConstants.DEFAULT_AI_MODEL, PtaskConstants.normalizeAiModel("gemini-1.5-pro"))
        assertEquals("gemini-3.8-flash", PtaskConstants.normalizeAiModel("gemini-3.8-flash"))
        assertEquals("gemini-4-hydrogen", PtaskConstants.normalizeAiModel("gemini-4-hydrogen"))
    }

    @Test
    fun buildTimelineBlocks_assignsSeparateLanesForOverlaps() {
        val ds = "2026-05-10"
        val tasks = listOf(
            TaskItem("a", "Réunion A", due = ds, time = "09:00", dur = 60),
            TaskItem("b", "Réunion B", due = ds, time = "09:30", dur = 60),
            TaskItem("c", "Après", due = ds, time = "11:00", dur = 30)
        )
        val blocks = PtaskLogic.buildTimelineBlocks(tasks, ds)
        assertEquals(3, blocks.size)
        val a = blocks.first { it.task.id == "a" }
        val b = blocks.first { it.task.id == "b" }
        val c = blocks.first { it.task.id == "c" }
        assertEquals(2, a.laneCount)
        assertEquals(2, b.laneCount)
        assertNotEquals(a.lane, b.lane)
        assertEquals(1, c.laneCount)
        assertEquals(0, c.lane)
    }

    @Test
    fun timeAndDurationFormatting() {
        assertEquals(570, PtaskLogic.tmin("09:30"))
        assertEquals("09:30", PtaskLogic.hhmm(570))
        assertEquals("1h30", PtaskLogic.fmtDur(90))
        assertEquals("2 h", PtaskLogic.fmtDur(120))
        assertEquals("25 min", PtaskLogic.fmtDur(25))
    }

    @Test
    fun computeRowDiff_detectsOnlyChangedAddedAndDeletedRows() {
        val existing = listOf(
            GroupEntity("1", "Travail", "#65558F"),
            GroupEntity("2", "Perso", "#2B8C6E"),
            GroupEntity("3", "Obsolète", "#B3261E")
        )
        val desired = listOf(
            GroupEntity("1", "Travail", "#65558F"), // unchanged
            GroupEntity("2", "Maison", "#2B8C6E"),  // updated
            GroupEntity("4", "Sport", "#D99A00")    // added
        )
        val diff = computeRowDiff(existing, desired) { it.id }
        assertEquals(
            listOf(
                GroupEntity("2", "Maison", "#2B8C6E"),
                GroupEntity("4", "Sport", "#D99A00")
            ),
            diff.toUpsert
        )
        assertEquals(listOf("3"), diff.toDelete)
    }

    @Test
    fun computeRowDiff_returnsEmptyDiffWhenIdentical() {
        val rows = listOf(
            GroupEntity("1", "Travail", "#65558F"),
            GroupEntity("2", "Perso", "#2B8C6E")
        )
        val diff = computeRowDiff(rows, rows) { it.id }
        assertTrue(diff.toUpsert.isEmpty())
        assertTrue(diff.toDelete.isEmpty())
    }

    @Test
    fun moodFor_resolvesSemanticKeysLegacyEmojisAndNumericFallbacks() {
        assertEquals("great", PtaskConstants.moodFor("great")?.key)
        assertEquals("great", PtaskConstants.moodFor("\uD83E\uDD29")?.key)
        assertEquals("very_hard", PtaskConstants.moodFor("\uD83D\uDE23")?.key)
        assertEquals("good", PtaskConstants.moodFor(null, fallbackMood = 3)?.key)
        assertNull(PtaskConstants.moodFor(null, fallbackMood = 0))
    }

    @Test
    fun mergeCloudList_handlesTwoDevicesOfflineEditsAndDeletes() {
        val local = listOf(
            TaskItem("offline_only", "Créée hors ligne"),
            TaskItem("edited_locally", "Titre modifié localement"),
            TaskItem("clean_shared", "Ancienne version"),
            TaskItem("deleted_remotely", "À supprimer"),
            TaskItem("deleted_locally", "Supprimée localement")
        )
        val cloud = listOf(
            TaskItem("edited_locally", "Ancien titre cloud"),
            TaskItem("clean_shared", "Nouvelle version cloud"),
            TaskItem("deleted_locally", "Encore sur cloud"),
            TaskItem("from_other_device", "Ajoutée sur l'autre appareil")
        )
        val res = PtaskLogic.mergeCloudList(
            local = local,
            cloudActive = cloud,
            cloudDeletedKeys = setOf("deleted_remotely"),
            dirtyKeys = setOf("edited_locally"),
            pendingDeleteKeys = setOf("deleted_locally"),
            allowLocalUpload = true,
            keyOf = { it.id }
        )
        assertEquals(
            listOf(
                "offline_only",
                "edited_locally",
                "clean_shared",
                "from_other_device"
            ),
            res.merged.map { it.id }
        )
        assertEquals("Titre modifié localement", res.merged.first { it.id == "edited_locally" }.title)
        assertEquals("Nouvelle version cloud", res.merged.first { it.id == "clean_shared" }.title)
        assertEquals(listOf("offline_only", "edited_locally"), res.toUpload.map { it.id })
    }

    @Test
    fun mergeCloudList_replacesLocalCacheOnAccountSwitch() {
        val local = listOf(TaskItem("old_user_task", "Autre compte"))
        val cloud = listOf(TaskItem("new_user_task", "Mon compte"))
        val res = PtaskLogic.mergeCloudList(
            local = local,
            cloudActive = cloud,
            cloudDeletedKeys = emptySet(),
            dirtyKeys = setOf("old_user_task"),
            pendingDeleteKeys = emptySet(),
            allowLocalUpload = false,
            keyOf = { it.id }
        )
        assertEquals(listOf("new_user_task"), res.merged.map { it.id })
        assertTrue(res.toUpload.isEmpty())
    }

    @Test
    fun applyCloudSettings_preservesLocalDevicePreferences() {
        val local = PtaskSettings(
            theme = "light",
            aiKey = "secret-key",
            aiModel = "gemini-3.8-flash",
            focusKeepAwake = false,
            onboarded = true
        )
        val patch = CloudSettingsPatch(
            theme = "dark",
            seed = "#00658F",
            notif = true,
            maxDaily = 8,
            capMin = 360,
            workStart = "09:00",
            workEnd = "19:00",
            streakAlert = false,
            streakTime = "21:00",
            sundayAlert = true,
            sundayTime = "17:00"
        )
        val updated = PtaskLogic.applyCloudSettings(local, patch)
        assertEquals("dark", updated.theme)
        assertEquals("#00658F", updated.seed)
        assertEquals(8, updated.maxDaily)
        assertEquals("secret-key", updated.aiKey)
        assertEquals("gemini-3.8-flash", updated.aiModel)
        assertFalse(updated.focusKeepAwake)
        assertTrue(updated.onboarded)
    }
}
