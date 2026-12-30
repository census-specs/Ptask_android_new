package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object PtaskLogic {
    private val FR = Locale.FRANCE
    private val COLOR_REGEX = Regex("^#[0-9a-fA-F]{6}$")
    private val DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    private val TIME_REGEX = Regex("^\\d{2}:\\d{2}$")
    private val EMAIL_REGEX = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

    fun uid(): String = UUID.randomUUID().toString().replace("-", "").take(10)

    fun okColor(c: String?): Boolean = c != null && COLOR_REGEX.matches(c)
    fun okDate(d: String?): Boolean = d != null && DATE_REGEX.matches(d)
    fun okTime(t: String?): Boolean = t != null && TIME_REGEX.matches(t)
    fun okEmail(e: String): Boolean = EMAIL_REGEX.matches(e.trim())

    fun pad(n: Int): String = n.toString().padStart(2, '0')

    fun today(): String = dateToStr(Calendar.getInstance())

    fun dateToStr(cal: Calendar): String =
        "${cal.get(Calendar.YEAR)}-${pad(cal.get(Calendar.MONTH) + 1)}-${pad(cal.get(Calendar.DAY_OF_MONTH))}"

    fun parseCal(ds: String): Calendar {
        val parts = ds.split("-")
        return Calendar.getInstance().apply {
            clear()
            if (parts.size == 3) {
                set(parts[0].toIntOrNull() ?: 2026, (parts[1].toIntOrNull() ?: 1) - 1, parts[2].toIntOrNull() ?: 1, 12, 0, 0)
            }
        }
    }

    fun addDays(ds: String, n: Int): String = parseCal(ds).apply { add(Calendar.DAY_OF_MONTH, n) }.let { dateToStr(it) }

    /** 0 = Dim, 1 = Lun, ..., 6 = Sam */
    fun dow(ds: String): Int = parseCal(ds).get(Calendar.DAY_OF_WEEK) - 1

    fun daysBetween(fromDs: String, toDs: String): Int {
        val d1 = parseCal(fromDs).timeInMillis
        val d2 = parseCal(toDs).timeInMillis
        return ((d2 - d1) / 86_400_000.0).roundToInt()
    }

    fun fmtDate(ds: String?): String {
        if (ds.isNullOrBlank()) return ""
        val t = today()
        if (ds == t) return "Aujourd'hui"
        if (ds == addDays(t, 1)) return "Demain"
        if (ds == addDays(t, -1)) return "Hier"
        val fmt = SimpleDateFormat("d MMM", FR)
        return fmt.format(parseCal(ds).time)
    }

    fun fmtLong(ds: String): String {
        val t = today()
        val fmt = SimpleDateFormat("EEEE d MMM", FR)
        val base = fmt.format(parseCal(ds).time)
        return when (ds) {
            t -> "Aujourd'hui · $base"
            addDays(t, 1) -> "Demain · $base"
            else -> base
        }
    }

    fun fmtTodayHeader(): String {
        val fmt = SimpleDateFormat("EEEE d MMMM", FR)
        return fmt.format(Date())
    }

    fun fmtMonthYear(year: Int, month0: Int): String {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month0, 1, 12, 0, 0)
        }
        return SimpleDateFormat("MMMM yyyy", FR).format(cal.time)
    }

    fun fmtFullFrenchDate(ds: String): String {
        val fmt = SimpleDateFormat("d MMMM yyyy", FR)
        return fmt.format(parseCal(ds).time)
    }

    fun fmtShortDate(ts: Long): String = SimpleDateFormat("d MMM", FR).format(Date(ts))
    fun fmtClockTime(ts: Long): String = SimpleDateFormat("HH:mm", FR).format(Date(ts))

    fun fmtDur(m: Int?): String {
        if (m == null || m <= 0) return ""
        val h = m / 60
        val r = m % 60
        return if (h > 0) {
            if (r > 0) "${h}h${pad(r)}" else "$h h"
        } else "$r min"
    }

    fun dueLabel(ds: String): String {
        val d = daysBetween(today(), ds)
        return when {
            d < 0 -> "Échéance dépassée de ${-d} j"
            d == 0 -> "Échéance aujourd'hui"
            d == 1 -> "Échéance demain"
            else -> "J-$d"
        }
    }

    fun tmin(hhmm: String): Int {
        if (!okTime(hhmm)) return 0
        return hhmm.substring(0, 2).toInt() * 60 + hhmm.substring(3, 5).toInt()
    }

    fun hhmm(minutes: Int): String {
        val clamped = minutes.coerceIn(0, 1439)
        return "${pad(clamped / 60)}:${pad(clamped % 60)}"
    }

    fun nowMinutes(): Int {
        val c = Calendar.getInstance()
        return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
    }

    fun nowHour(): Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)

    fun nowHhmm(): String = hhmm(nowMinutes())

    fun nextDow(targetDow: Int): String {
        var s = addDays(today(), 1)
        var g = 0
        while (dow(s) != targetDow && g++ < 8) {
            s = addDays(s, 1)
        }
        return s
    }

    fun stepDate(ds: String, rep: String): String {
        val cal = parseCal(ds)
        when (rep) {
            "daily" -> cal.add(Calendar.DAY_OF_MONTH, 1)
            "weekdays" -> {
                do {
                    cal.add(Calendar.DAY_OF_MONTH, 1)
                } while (cal.get(Calendar.DAY_OF_WEEK) == Calendar.SATURDAY || cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY)
            }
            "weekly" -> cal.add(Calendar.DAY_OF_MONTH, 7)
            "monthly" -> {
                val day = cal.get(Calendar.DAY_OF_MONTH)
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.add(Calendar.MONTH, 1)
                val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                cal.set(Calendar.DAY_OF_MONTH, min(day, maxDay))
            }
            else -> cal.add(Calendar.DAY_OF_MONTH, 1)
        }
        return dateToStr(cal)
    }

    fun nextOcc(t: TaskItem): String {
        var n = t.due ?: today()
        val td = today()
        var g = 0
        do {
            n = stepDate(n, t.repeat)
        } while (n <= td && ++g < 400)
        return n
    }

    fun last7(refToday: String = today()): List<String> = (6 downTo 0).map { addDays(refToday, -it) }

    fun next7(refToday: String = today()): List<String> = (0..6).map { addDays(refToday, it) }

    fun curMonday(refToday: String = today()): String {
        val d = dow(refToday)
        return addDays(refToday, if (d == 0) -6 else 1 - d)
    }

    fun weekStart(refToday: String = today()): String =
        if (dow(refToday) == 1) refToday else nextDow(1)

    fun isSched(h: HabitItem, ds: String): Boolean =
        (h.freq.ifEmpty { listOf(0, 1, 2, 3, 4, 5, 6) }).contains(dow(ds))

    fun streakOf(h: HabitItem, refToday: String = today()): Int {
        var s = 0
        var cur = refToday
        for (i in 0 until 1000) {
            if (h.days[cur] == true) s++
            else if (!isSched(h, cur)) {
                // non prévu : on saute
            } else if (cur == refToday) {
                // aujourd'hui pas encore fait
            } else break
            cur = addDays(cur, -1)
        }
        return s
    }

    fun adh(h: HabitItem, days: List<String> = last7()): Int {
        val sd = days.filter { isSched(h, it) }
        return if (sd.isEmpty()) 0 else (sd.count { h.days[it] == true }.toDouble() / sd.size * 100).roundToInt()
    }

    fun bestRun(h: HabitItem, days: List<String>, refToday: String = today()): Int {
        var run = 0
        var mx = 0
        days.forEach { d ->
            if (!isSched(h, d)) return@forEach
            if (h.days[d] == true) {
                run++
                if (run > mx) mx = run
            } else if (d < refToday) {
                run = 0
            }
        }
        return mx
    }

    fun freqLabel(h: HabitItem): String {
        val f = h.freq
        if (f.size >= 7) return "Tous les jours"
        return PtaskConstants.FREQ_ORDER.filter { f.contains(it) }.joinToString(" · ") { PtaskConstants.DOW_SHORT[it] }
    }

    fun stateOf(n: Int, m: Int, maxDaily: Int, capMin: Int): LoadState {
        val r = max(n.toDouble() / max(1, maxDaily), m.toDouble() / max(1, capMin))
        return when {
            r > 1.0 -> LoadState.OVER
            r >= 0.8 -> LoadState.WARN
            else -> LoadState.OK
        }
    }

    fun ratioOf(n: Int, m: Int, maxDaily: Int, capMin: Int): Double =
        max(n.toDouble() / max(1, maxDaily), m.toDouble() / max(1, capMin))

    fun openOn(tasks: List<TaskItem>, ds: String, refToday: String = today()): List<TaskItem> =
        tasks.filter { !it.done && it.due != null && (if (ds == refToday) it.due <= ds else it.due == ds) }

    fun loadOf(tasks: List<TaskItem>, ds: String, settings: PtaskSettings, excludeId: String? = null): DayLoad {
        val l = openOn(tasks, ds).filter { it.id != excludeId }
        val n = l.size
        val m = l.sumOf { it.dur ?: 0 }
        return DayLoad(n, m, stateOf(n, m, settings.maxDaily, settings.capMin))
    }

    fun overdue(tasks: List<TaskItem>, refToday: String = today()): List<TaskItem> =
        tasks.filter { !it.done && it.due != null && it.due < refToday }

    fun byTimeComparator(): Comparator<TaskItem> = Comparator { a, b ->
        val ta = a.time ?: "99:99"
        val tb = b.time ?: "99:99"
        val c = ta.compareTo(tb)
        if (c != 0) c else b.priority.compareTo(a.priority)
    }

    fun byDueComparator(): Comparator<TaskItem> = Comparator { a, b ->
        val da = a.due ?: "9999"
        val db = b.due ?: "9999"
        val c = da.compareTo(db)
        if (c != 0) c else b.priority.compareTo(a.priority)
    }

    fun suggestLighten(tasks: List<TaskItem>, settings: PtaskSettings): List<String> {
        val t = today()
        val cand = tasks.filter { !it.done && it.due != null && it.due <= t && it.focusDate != t }
            .sortedWith(compareBy<TaskItem> { it.priority }.thenByDescending { it.dur ?: 0 })
        val all = openOn(tasks, t)
        var n = all.size
        var m = all.sumOf { it.dur ?: 0 }
        val ids = mutableListOf<String>()
        for (x in cand) {
            if (n <= settings.maxDaily && m <= settings.capMin) break
            ids.add(x.id)
            n--
            m -= (x.dur ?: 0)
        }
        return ids
    }

    fun goalStats(g: GoalItem, tasks: List<TaskItem>, habits: List<HabitItem>): GoalStats {
        val ts = tasks.filter { it.goalId == g.id }
        val done = ts.count { it.done }
        val hs = habits.filter { it.goalId == g.id }
        val next = ts.filter { !it.done }.sortedWith(byDueComparator()).firstOrNull()
        val pct = if (ts.isEmpty()) 0 else (done.toDouble() / ts.size * 100).roundToInt()
        return GoalStats(ts, done, hs, next, pct)
    }

    fun reviewDone(reviews: Map<String, DayReview>, ds: String): Boolean {
        val r = reviews[ds] ?: return false
        return r.note.isNotBlank() || r.mood > 0
    }

    const val EVENING_HOUR = 18

    fun eveningOpen(reviews: Map<String, DayReview>, refToday: String = today()): Boolean =
        reviewDone(reviews, refToday) || nowHour() >= EVENING_HOUR

    fun ritualOpen(refToday: String = today()): Boolean = dow(refToday) == 0

    fun ritualDue(reviews: Map<String, DayReview>): Boolean =
        dow(today()) == 0 && reviews[weekStart()]?.wk != true

    fun untilEvening(): String {
        val m = EVENING_HOUR * 60 - nowMinutes()
        if (m <= 0) return ""
        return if (m >= 60) {
            val h = m / 60
            val r = m % 60
            if (r > 0) "$h h ${pad(r)}" else "$h h"
        } else "$m min"
    }

    fun untilSunday(): String {
        val d = (7 - dow(today())) % 7
        return if (d == 1) "demain" else "dans $d jours"
    }

    fun streakRisk(habits: List<HabitItem>, settings: PtaskSettings): List<StreakRiskItem> {
        if (!settings.streakAlert || nowMinutes() < tmin(settings.streakTime)) return emptyList()
        val t = today()
        return habits.filter { isSched(it, t) && it.days[t] != true }
            .map { StreakRiskItem(it, streakOf(it, t)) }
            .filter { it.streak >= 3 }
            .sortedByDescending { it.streak }
    }

    // ---- Timeline helpers ----
    fun busyOf(tasks: List<TaskItem>, ds: String, skip: Set<String> = emptySet()): MutableList<IntArray> =
        tasks.filter { it.due == ds && it.time != null && !skip.contains(it.id) }
            .map { intArrayOf(tmin(it.time!!), tmin(it.time!!) + (it.dur ?: 30)) }
            .sortedBy { it[0] }
            .toMutableList()

    fun findSlot(busy: List<IntArray>, dur: Int, from: Int, to: Int): Int {
        var c = ceil(from / 5.0).toInt() * 5
        for (b in busy) {
            if (b[1] + 5 <= c) continue
            if (c + dur + 5 <= b[0]) break
            c = max(c, ceil((b[1] + 5) / 5.0).toInt() * 5)
        }
        return if (c + dur <= to) c else -1
    }

    fun trayOf(tasks: List<TaskItem>, ds: String): List<TaskItem> {
        val t = today()
        return tasks.filter { !it.done && ((it.due == ds && it.time == null) || (ds == t && it.due != null && it.due < t)) }
            .sortedWith(compareByDescending<TaskItem> { it.focusDate == ds }.thenByDescending { it.priority })
    }

    fun dayStart(ds: String, settings: PtaskSettings): Int {
        val ws = tmin(settings.workStart)
        if (ds != today()) return ws
        return max(ws, ceil(nowMinutes() / 15.0).toInt() * 15)
    }

    fun suggestSlots(tasks: List<TaskItem>, ds: String, task: TaskItem, settings: PtaskSettings): List<String> {
        val d = task.dur ?: 30
        val busy = busyOf(tasks, ds, setOf(task.id))
        val end = tmin(settings.workEnd)
        val out = mutableListOf<String>()
        var from = dayStart(ds, settings)
        repeat(4) {
            val s = findSlot(busy, d, from, end)
            if (s < 0) return out
            out.add(hhmm(s))
            from = s + d + 30
        }
        return out
    }

    data class TimelineBlock(val task: TaskItem, val startMin: Int, val endMin: Int, val lane: Int, val laneCount: Int)

    fun buildTimelineBlocks(tasks: List<TaskItem>, ds: String): List<TimelineBlock> {
        data class Mut(val task: TaskItem, val s: Int, val e: Int, var lane: Int = 0, var n: Int = 1)
        val items = tasks.filter { it.due == ds && it.time != null }
            .map { Mut(it, tmin(it.time!!), tmin(it.time!!) + max(it.dur ?: 30, 30)) }
            .sortedWith(compareBy<Mut> { it.s }.thenBy { it.e })
        val cluster = mutableListOf<Mut>()
        val laneEnd = mutableListOf<Int>()
        var cEnd = 0
        fun flush() {
            val n = max(1, laneEnd.size)
            cluster.forEach { it.n = n }
            cluster.clear()
            laneEnd.clear()
        }
        for (i in items) {
            if (cluster.isNotEmpty() && i.s >= cEnd) flush()
            var l = laneEnd.indexOfFirst { it <= i.s }
            if (l < 0) {
                l = laneEnd.size
                laneEnd.add(0)
            }
            laneEnd[l] = i.e
            i.lane = l
            cluster.add(i)
            cEnd = if (cluster.size == 1) i.e else max(cEnd, i.e)
        }
        if (cluster.isNotEmpty()) flush()
        return items.map { TimelineBlock(it.task, it.s, it.e, it.lane, it.n) }
    }

    // ---- Quick-Add Parser: « Appeler Paul demain 14h30 45min !! » ----
    private val DAY_MAP = mapOf(
        "dimanche" to 0, "lundi" to 1, "mardi" to 2,
        "mercredi" to 3, "jeudi" to 4, "vendredi" to 5, "samedi" to 6
    )

    fun parseQuick(raw: String): ParsedQuickAdd {
        var s = " $raw "
        var due: String? = null
        var hasDue = false
        var time: String? = null
        var dur: Int? = null
        var pr = 0
        var hit = false

        Regex("\\s(!{1,2})(?=\\s)").find(s)?.let { m ->
            pr = m.groupValues[1].length
            s = s.replaceFirst(m.value, " ")
            hit = true
        }
        Regex("\\s(?:à|a)?\\s?(\\d{1,2})h(\\d{2})?(?=\\s)", RegexOption.IGNORE_CASE).find(s)?.let { m ->
            val h = m.groupValues[1].toIntOrNull() ?: 99
            val mn = m.groupValues[2].ifEmpty { "00" }.toIntOrNull() ?: 99
            if (h < 24 && mn < 60) {
                time = "${pad(h)}:${pad(mn)}"
                s = s.replaceFirst(m.value, " ")
                hit = true
            }
        }
        Regex("\\s(\\d{1,3})\\s?min(?=\\s)", RegexOption.IGNORE_CASE).find(s)?.let { m ->
            val v = m.groupValues[1].toIntOrNull() ?: 0
            if (v > 0) {
                dur = v
                s = s.replaceFirst(m.value, " ")
                hit = true
            }
        }
        val rAfter = Regex("\\s(apr[eè]s-demain)(?=\\s)", RegexOption.IGNORE_CASE).find(s)
        val rTom = Regex("\\s(demain)(?=\\s)", RegexOption.IGNORE_CASE).find(s)
        val rToday = Regex("\\s(aujourd['’]hui|auj)(?=\\s)", RegexOption.IGNORE_CASE).find(s)
        val rDay = Regex("\\s(dimanche|lundi|mardi|mercredi|jeudi|vendredi|samedi)(?=\\s)", RegexOption.IGNORE_CASE).find(s)
        when {
            rAfter != null -> { due = addDays(today(), 2); hasDue = true; s = s.replaceFirst(rAfter.value, " "); hit = true }
            rTom != null -> { due = addDays(today(), 1); hasDue = true; s = s.replaceFirst(rTom.value, " "); hit = true }
            rToday != null -> { due = today(); hasDue = true; s = s.replaceFirst(rToday.value, " "); hit = true }
            rDay != null -> {
                due = nextDow(DAY_MAP[rDay.groupValues[1].lowercase(FR)] ?: 1)
                hasDue = true
                s = s.replaceFirst(rDay.value, " ")
                hit = true
            }
        }
        val title = s.replace(Regex("\\s+"), " ").trim()
        if (title.isEmpty()) return ParsedQuickAdd(title = raw.trim())
        return ParsedQuickAdd(title, due, hasDue, time, dur, pr, hit)
    }

    fun slugFrom(txt: String): String {
        val clean = txt.trim()
        Regex("[?&](?:s|join)=([a-z0-9-]{3,60})", RegexOption.IGNORE_CASE).find(clean)?.let {
            return it.groupValues[1].lowercase(Locale.ROOT)
        }
        Regex("/join/([a-z0-9-]{3,60})", RegexOption.IGNORE_CASE).find(clean)?.let {
            return it.groupValues[1].lowercase(Locale.ROOT)
        }
        Regex("^ptask://join/([a-z0-9-]{3,60})", RegexOption.IGNORE_CASE).find(clean)?.let {
            return it.groupValues[1].lowercase(Locale.ROOT)
        }
        if (Regex("^[a-z0-9-]{3,60}$", RegexOption.IGNORE_CASE).matches(clean)) {
            return clean.lowercase(Locale.ROOT)
        }
        return ""
    }

    fun mmss(ms: Long): String {
        val s = ceil(max(0L, ms) / 1000.0).toInt()
        return "${pad(s / 60)}:${pad(s % 60)}"
    }

    fun initials(name: String): String =
        name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }

    fun capFirst(s: String): String = if (s.isEmpty()) s else s.replaceFirstChar { it.uppercaseChar() }

    fun loadLabel(load: DayLoad): String = when {
        load.count == 0 && load.minutes == 0 -> "Journée libre"
        load.state == LoadState.OVER -> "Surcharge"
        load.state == LoadState.WARN -> "Bien remplie"
        else -> "Confortable"
    }

    fun loadDetail(load: DayLoad, settings: PtaskSettings): String =
        "${load.count}/${settings.maxDaily} tâches" + (if (load.minutes > 0) " · ${fmtDur(load.minutes)}/${fmtDur(settings.capMin)}" else "")

    data class CloudMergeResult<T>(
        val merged: List<T>,
        val toUpload: List<T>
    )

    data class CloudMapMergeResult<V>(
        val merged: Map<String, V>,
        val toUpload: Map<String, V>
    )

    fun <T, K> mergeCloudList(
        local: List<T>,
        cloudActive: List<T>,
        cloudDeletedKeys: Set<K>,
        dirtyKeys: Set<K>,
        pendingDeleteKeys: Set<K>,
        allowLocalUpload: Boolean,
        keyOf: (T) -> K
    ): CloudMergeResult<T> {
        if (!allowLocalUpload) {
            return CloudMergeResult(merged = cloudActive, toUpload = emptyList())
        }
        val localMap = local.associateBy(keyOf)
        val cloudMap = cloudActive.associateBy(keyOf)
        val merged = mutableListOf<T>()
        val toUpload = mutableListOf<T>()
        val seen = mutableSetOf<K>()

        // 1. Walk local items in order: keep dirty edits & local-only items; adopt cloud edits for clean items; drop remote/pending deletes
        local.forEach { item ->
            val k = keyOf(item)
            if (!seen.add(k)) return@forEach
            when {
                k in pendingDeleteKeys -> Unit
                k in dirtyKeys -> {
                    merged.add(item)
                    toUpload.add(item)
                }
                k in cloudMap -> merged.add(cloudMap.getValue(k))
                k in cloudDeletedKeys -> Unit
                else -> {
                    merged.add(item)
                    toUpload.add(item)
                }
            }
        }

        // 2. Append cloud items not yet present locally (unless queued for local deletion)
        cloudActive.forEach { item ->
            val k = keyOf(item)
            if (k !in pendingDeleteKeys && seen.add(k)) {
                merged.add(item)
            } else if (k in dirtyKeys && k !in localMap && k !in pendingDeleteKeys && seen.add(k)) {
                merged.add(item)
            }
        }

        return CloudMergeResult(merged = merged, toUpload = toUpload)
    }

    fun <V> mergeCloudMap(
        local: Map<String, V>,
        cloudActive: Map<String, V>,
        cloudDeletedKeys: Set<String>,
        dirtyKeys: Set<String>,
        pendingDeleteKeys: Set<String>,
        allowLocalUpload: Boolean
    ): CloudMapMergeResult<V> {
        if (!allowLocalUpload) {
            return CloudMapMergeResult(merged = cloudActive, toUpload = emptyMap())
        }
        val merged = linkedMapOf<String, V>()
        val toUpload = linkedMapOf<String, V>()

        local.forEach { (k, v) ->
            when {
                k in pendingDeleteKeys -> Unit
                k in dirtyKeys -> {
                    merged[k] = v
                    toUpload[k] = v
                }
                k in cloudActive -> merged[k] = cloudActive.getValue(k)
                k in cloudDeletedKeys -> Unit
                else -> {
                    merged[k] = v
                    toUpload[k] = v
                }
            }
        }

        cloudActive.forEach { (k, v) ->
            if (k !in pendingDeleteKeys && k !in dirtyKeys && !merged.containsKey(k)) {
                merged[k] = v
            }
        }

        return CloudMapMergeResult(merged = merged, toUpload = toUpload)
    }

    fun syncedSettingsDiffer(a: PtaskSettings, b: PtaskSettings): Boolean =
        a.theme != b.theme ||
            a.seed != b.seed ||
            a.notif != b.notif ||
            a.maxDaily != b.maxDaily ||
            a.capMin != b.capMin ||
            a.workStart != b.workStart ||
            a.workEnd != b.workEnd ||
            a.streakAlert != b.streakAlert ||
            a.streakTime != b.streakTime ||
            a.sundayAlert != b.sundayAlert ||
            a.sundayTime != b.sundayTime

    fun applyCloudSettings(local: PtaskSettings, patch: CloudSettingsPatch): PtaskSettings =
        local.copy(
            theme = patch.theme,
            seed = patch.seed,
            notif = patch.notif,
            maxDaily = patch.maxDaily,
            capMin = patch.capMin,
            workStart = patch.workStart,
            workEnd = patch.workEnd,
            streakAlert = patch.streakAlert,
            streakTime = patch.streakTime,
            sundayAlert = patch.sundayAlert,
            sundayTime = patch.sundayTime
        )
}
