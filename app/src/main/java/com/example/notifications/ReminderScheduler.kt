package com.example.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.annotation.DrawableRes
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.HabitItem
import com.example.data.PtaskLogic
import com.example.data.PtaskSettings
import com.example.data.TaskItem
import java.util.Calendar
import kotlin.math.roundToInt

enum class NotificationKind(
    val id: String,
    @DrawableRes val smallIconRes: Int,
    val subText: String,
    val actionLabel: String,
    val accentHex: String,
    val targetRoute: String,
    val isFullScreen: Boolean = false
) {
    TASK(
        id = "task",
        smallIconRes = R.drawable.ic_notif_task,
        subText = "Rappel de tâche",
        actionLabel = "Voir mes tâches",
        accentHex = "#65558F",
        targetRoute = "tasks",
        isFullScreen = false
    ),
    TASK_HIGH(
        id = "task_high",
        smallIconRes = R.drawable.ic_notif_urgent,
        subText = "Priorité haute",
        actionLabel = "Lancer Focus",
        accentHex = "#D32F2F",
        targetRoute = "tasks",
        isFullScreen = true
    ),
    HABIT(
        id = "habit",
        smallIconRes = R.drawable.ic_notif_habit,
        subText = "Habitude du jour",
        actionLabel = "Mes habitudes",
        accentHex = "#2B8C6E",
        targetRoute = "habits",
        isFullScreen = false
    ),
    STREAK(
        id = "streak",
        smallIconRes = R.drawable.ic_notif_streak,
        subText = "Série en danger",
        actionLabel = "Sauver ma série",
        accentHex = "#D99A00",
        targetRoute = "habits",
        isFullScreen = false
    ),
    EVENING(
        id = "evening",
        smallIconRes = R.drawable.ic_notif_ritual,
        subText = "Rituel du soir",
        actionLabel = "Mon bilan",
        accentHex = "#3F51B5",
        targetRoute = "evening",
        isFullScreen = true
    ),
    RITUAL(
        id = "ritual",
        smallIconRes = R.drawable.ic_notif_ritual,
        subText = "Rituel du dimanche",
        actionLabel = "Commencer",
        accentHex = "#4F378B",
        targetRoute = "ritual",
        isFullScreen = true
    ),
    FOCUS(
        id = "focus",
        smallIconRes = R.drawable.ic_notif_focus,
        subText = "Minuteur de concentration",
        actionLabel = "Ouvrir Ptask",
        accentHex = "#65558F",
        targetRoute = "tasks",
        isFullScreen = false
    );

    companion object {
        fun fromId(id: String?): NotificationKind = entries.firstOrNull { it.id == id } ?: TASK
    }
}

object ReminderScheduler {
    const val CHANNEL_REMINDERS = "ptask_reminders"
    const val CHANNEL_FOCUS = "ptask_focus"
    const val CHANNEL_URGENT_REMINDERS = "ptask_urgent_reminders"

    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_BODY = "extra_body"
    const val EXTRA_DETAIL = "extra_detail"
    const val EXTRA_TASK_ID = "extra_task_id"
    const val EXTRA_NOTIF_ID = "extra_notif_id"
    const val EXTRA_CHANNEL = "extra_channel"
    const val EXTRA_KIND = "extra_kind"
    const val EXTRA_TARGET_ROUTE = "ptask_target_route"

    const val REQ_FOCUS_END = 90001
    const val REQ_STREAK = 90002
    const val REQ_SUNDAY = 90003
    const val REQ_EVENING = 90004
    private const val REQ_BASE_TASK = 10000
    private const val REQ_BASE_HABIT = 30000
    private const val REQ_SNOOZE_MASK = 0x40000

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val rem = NotificationChannel(
                CHANNEL_REMINDERS,
                context.getString(R.string.notif_channel_reminders),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notif_channel_reminders_desc)
                enableLights(true)
                lightColor = Color.parseColor("#65558F")
            }
            val foc = NotificationChannel(
                CHANNEL_FOCUS,
                context.getString(R.string.notif_channel_focus),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notif_channel_focus_desc)
                enableLights(true)
                lightColor = Color.parseColor("#65558F")
            }
            val urgent = NotificationChannel(
                CHANNEL_URGENT_REMINDERS,
                context.getString(R.string.notif_channel_urgent),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notif_channel_urgent_desc)
                enableLights(true)
                lightColor = Color.parseColor("#D32F2F")
                enableVibration(true)
                vibrationPattern = longArrayOf(0L, 180L, 80L, 220L)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannel(rem)
            nm.createNotificationChannel(foc)
            nm.createNotificationChannel(urgent)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }

    fun canUseFullScreenIntent(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return false
            nm.canUseFullScreenIntent()
        } else {
            true
        }
    }

    fun openFullScreenIntentSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            Intent(
                Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        runCatching {
            context.startActivity(intent)
        }.onFailure {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    fun buildOpenMainIntent(context: Context, targetRoute: String): Intent {
        return Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_TARGET_ROUTE, targetRoute)
        }
    }

    fun buildFullScreenIntent(
        context: Context,
        notifId: Int,
        kind: NotificationKind,
        title: String,
        body: String,
        detail: String = "",
        taskId: String? = null
    ): Intent {
        return Intent(context, FullScreenReminderActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_NOTIF_ID, notifId)
            putExtra(EXTRA_KIND, kind.id)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_BODY, body)
            putExtra(EXTRA_DETAIL, detail)
            if (!taskId.isNullOrBlank()) putExtra(EXTRA_TASK_ID, taskId)
        }
    }

    fun launchFullScreenNow(
        context: Context,
        notifId: Int,
        kind: NotificationKind,
        title: String,
        body: String,
        detail: String = "",
        taskId: String? = null
    ) {
        if (!kind.isFullScreen) return
        runCatching {
            context.startActivity(buildFullScreenIntent(context, notifId, kind, title, body, detail, taskId))
        }
    }

    fun cancelNotification(context: Context, notifId: Int) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(notifId)
        }
    }

    fun showNotification(
        context: Context,
        notifId: Int,
        channelId: String,
        title: String,
        body: String,
        kind: NotificationKind = NotificationKind.TASK,
        detail: String = "",
        taskId: String? = null
    ) {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return

        val mainRoute = when {
            kind == NotificationKind.TASK_HIGH && !taskId.isNullOrBlank() -> "task_edit:$taskId"
            else -> kind.targetRoute
        }
        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_TARGET_ROUTE, mainRoute)
        }
        val pi = PendingIntent.getActivity(
            context,
            notifId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val actionPi = if (kind == NotificationKind.TASK_HIGH && !taskId.isNullOrBlank()) {
            val focusIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_TARGET_ROUTE, "task_focus:$taskId")
            }
            PendingIntent.getActivity(
                context,
                notifId + 17,
                focusIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else {
            pi
        }

        val accentColor = runCatching { Color.parseColor(kind.accentHex) }.getOrDefault(0xFF65558F.toInt())
        val largeIcon = renderBadgeBitmap(context, kind.smallIconRes, accentColor)
        val expandedText = if (detail.isNotBlank() && body != detail && !body.contains(detail)) {
            "$body\n$detail"
        } else {
            body
        }
        val style = NotificationCompat.BigTextStyle()
            .setBigContentTitle(title)
            .bigText(expandedText)
            .setSummaryText(kind.subText)

        val isHighOrFocus = kind.isFullScreen || channelId == CHANNEL_FOCUS || channelId == CHANNEL_URGENT_REMINDERS
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(kind.smallIconRes)
            .setColor(accentColor)
            .setSubText(kind.subText)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(style)
            .setCategory(if (isHighOrFocus) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(
                when {
                    kind.isFullScreen -> NotificationCompat.PRIORITY_MAX
                    isHighOrFocus -> NotificationCompat.PRIORITY_HIGH
                    else -> NotificationCompat.PRIORITY_DEFAULT
                }
            )
            .setAutoCancel(true)
            .setContentIntent(pi)
            .addAction(0, kind.actionLabel, actionPi)

        if (kind.isFullScreen) {
            val fullScreenIntent = buildFullScreenIntent(context, notifId, kind, title, body, detail, taskId)
            val fullScreenPi = PendingIntent.getActivity(
                context,
                notifId + 29,
                fullScreenIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.setFullScreenIntent(fullScreenPi, true)
        }

        if (largeIcon != null) {
            builder.setLargeIcon(largeIcon)
        }

        runCatching {
            NotificationManagerCompat.from(context).notify(notifId, builder.build())
        }
    }

    fun scheduleSnooze(
        context: Context,
        notifId: Int,
        kind: NotificationKind,
        title: String,
        body: String,
        detail: String,
        taskId: String?,
        minutes: Int
    ) {
        ensureChannels(context)
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val snoozeReq = (notifId and 0x3FFFF) or REQ_SNOOZE_MASK
        val triggerMs = System.currentTimeMillis() + minutes.coerceAtLeast(1) * 60_000L
        scheduleAlarm(
            context = context,
            am = am,
            reqCode = snoozeReq,
            triggerMs = triggerMs,
            title = title,
            body = body,
            channel = if (kind.isFullScreen) CHANNEL_URGENT_REMINDERS else CHANNEL_REMINDERS,
            kind = kind,
            detail = detail,
            taskId = taskId
        )
    }

    private fun renderBadgeBitmap(context: Context, @DrawableRes iconRes: Int, bgColor: Int): Bitmap? {
        val drawable = ContextCompat.getDrawable(context, iconRes)?.mutate() ?: return null
        val density = context.resources.displayMetrics.density
        val sizePx = (48f * density).roundToInt().coerceAtLeast(64)
        val radius = sizePx * 0.28f
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
        canvas.drawRoundRect(RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat()), radius, radius, paint)

        val inset = (sizePx * 0.24f).roundToInt()
        drawable.setTint(Color.WHITE)
        drawable.setBounds(inset, inset, sizePx - inset, sizePx - inset)
        drawable.draw(canvas)
        return bmp
    }

    fun scheduleFocusEnd(context: Context, triggerAtMs: Long, taskTitle: String) {
        ensureChannels(context)
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_TITLE, context.getString(R.string.notif_focus_done_title))
            putExtra(EXTRA_BODY, taskTitle.ifBlank { context.getString(R.string.notif_focus_done_body) })
            putExtra(EXTRA_NOTIF_ID, REQ_FOCUS_END)
            putExtra(EXTRA_CHANNEL, CHANNEL_FOCUS)
            putExtra(EXTRA_KIND, NotificationKind.FOCUS.id)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            REQ_FOCUS_END,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (triggerAtMs > System.currentTimeMillis() + 1000L) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
        }
    }

    fun cancelFocusEnd(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(
            context,
            REQ_FOCUS_END,
            Intent(context, ReminderReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) am.cancel(pi)
    }

    fun rescheduleAll(
        context: Context,
        tasks: List<TaskItem>,
        habits: List<HabitItem>,
        settings: PtaskSettings
    ) {
        ensureChannels(context)
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val now = System.currentTimeMillis()

        // Always clear recurring streak, evening & sunday alerts first
        cancelAlarm(context, am, REQ_STREAK)
        cancelAlarm(context, am, REQ_SUNDAY)
        cancelAlarm(context, am, REQ_EVENING)

        if (!settings.notif || !hasNotificationPermission(context)) return

        // Schedule upcoming task reminders (cap to 25 nearest to stay lightweight)
        tasks.asSequence()
            .filter { !it.done && it.due != null && it.remind != null && PtaskLogic.okTime(it.remind) }
            .mapNotNull { t ->
                val trigger = millisFor(t.due!!, t.remind!!)
                if (trigger > now + 5_000L) Triple(t, trigger, REQ_BASE_TASK + (t.id.hashCode() and 0x3FFF)) else null
            }
            .sortedBy { it.second }
            .take(25)
            .forEach { (task, trigger, reqCode) ->
                val detail = listOfNotNull(
                    task.time?.let { "Prévu à $it" },
                    task.dur?.let { PtaskLogic.fmtDur(it) }
                ).joinToString(" · ")
                val isHigh = task.priority == 2
                val title = if (isHigh) task.title else "À ne pas oublier"
                val body = when {
                    isHigh && detail.isNotEmpty() -> detail
                    isHigh -> "Tâche haute priorité à traiter maintenant."
                    detail.isNotEmpty() -> "${task.title} ($detail)"
                    else -> task.title
                }
                scheduleAlarm(
                    context = context,
                    am = am,
                    reqCode = reqCode,
                    triggerMs = trigger,
                    title = title,
                    body = body,
                    channel = if (isHigh) CHANNEL_URGENT_REMINDERS else CHANNEL_REMINDERS,
                    kind = if (isHigh) NotificationKind.TASK_HIGH else NotificationKind.TASK,
                    detail = detail,
                    taskId = task.id
                )
            }

        // Schedule next occurrence for each habit with a reminder
        val today = PtaskLogic.today()
        habits.asSequence()
            .filter { it.remind != null && PtaskLogic.okTime(it.remind) }
            .take(25)
            .forEach { h ->
                val nextDay = (0..7).map { PtaskLogic.addDays(today, it) }.firstOrNull { d ->
                    PtaskLogic.isSched(h, d) && millisFor(d, h.remind!!) > now + 5_000L
                }
                if (nextDay != null) {
                    val reqCode = REQ_BASE_HABIT + (h.id.hashCode() and 0x3FFF)
                    scheduleAlarm(
                        context = context,
                        am = am,
                        reqCode = reqCode,
                        triggerMs = millisFor(nextDay, h.remind!!),
                        title = h.name,
                        body = "Prends un instant pour valider ton habitude du jour.",
                        channel = CHANNEL_REMINDERS,
                        kind = NotificationKind.HABIT
                    )
                }
            }

        // Streak risk daily check
        if (settings.streakAlert && PtaskLogic.okTime(settings.streakTime)) {
            val trig = nextTimeMillis(settings.streakTime)
            scheduleAlarm(
                context = context,
                am = am,
                reqCode = REQ_STREAK,
                triggerMs = trig,
                title = "Protège tes séries",
                body = "Pense à valider tes habitudes du jour pour garder tes séries actives.",
                channel = CHANNEL_REMINDERS,
                kind = NotificationKind.STREAK
            )
        }

        // Evening ritual daily alert (full-screen)
        if (settings.eveningAlert && PtaskLogic.okTime(settings.eveningTime)) {
            scheduleAlarm(
                context = context,
                am = am,
                reqCode = REQ_EVENING,
                triggerMs = nextTimeMillis(settings.eveningTime),
                title = "Rituel du soir",
                body = "Prends 2 minutes pour clôturer ta journée en douceur et poser ton intention pour demain.",
                channel = CHANNEL_URGENT_REMINDERS,
                kind = NotificationKind.EVENING
            )
        }

        // Sunday ritual weekly alert (full-screen)
        if (settings.sundayAlert && PtaskLogic.okTime(settings.sundayTime)) {
            val sunday = if (PtaskLogic.dow(today) == 0 && millisFor(today, settings.sundayTime) > now + 5_000L) {
                today
            } else {
                PtaskLogic.nextDow(0)
            }
            scheduleAlarm(
                context = context,
                am = am,
                reqCode = REQ_SUNDAY,
                triggerMs = millisFor(sunday, settings.sundayTime),
                title = "Rituel du dimanche",
                body = "Fais le point sur tes retards, équilibre ta semaine et choisis ton top 3 de lundi.",
                channel = CHANNEL_URGENT_REMINDERS,
                kind = NotificationKind.RITUAL
            )
        }
    }

    private fun scheduleAlarm(
        context: Context,
        am: AlarmManager,
        reqCode: Int,
        triggerMs: Long,
        title: String,
        body: String,
        channel: String,
        kind: NotificationKind,
        detail: String = "",
        taskId: String? = null
    ) {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_BODY, body)
            putExtra(EXTRA_NOTIF_ID, reqCode)
            putExtra(EXTRA_CHANNEL, channel)
            putExtra(EXTRA_KIND, kind.id)
            if (detail.isNotBlank()) putExtra(EXTRA_DETAIL, detail)
            if (!taskId.isNullOrBlank()) putExtra(EXTRA_TASK_ID, taskId)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
    }

    private fun cancelAlarm(context: Context, am: AlarmManager, reqCode: Int) {
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            Intent(context, ReminderReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) am.cancel(pi)
    }

    private fun millisFor(dateStr: String, hhmm: String): Long {
        val cal = PtaskLogic.parseCal(dateStr)
        val mins = PtaskLogic.tmin(hhmm)
        cal.set(Calendar.HOUR_OF_DAY, mins / 60)
        cal.set(Calendar.MINUTE, mins % 60)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private fun nextTimeMillis(hhmm: String): Long {
        val today = PtaskLogic.today()
        val t = millisFor(today, hhmm)
        return if (t > System.currentTimeMillis() + 5_000L) t else millisFor(PtaskLogic.addDays(today, 1), hhmm)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(ReminderScheduler.EXTRA_TITLE) ?: return
        val body = intent.getStringExtra(ReminderScheduler.EXTRA_BODY).orEmpty()
        val id = intent.getIntExtra(ReminderScheduler.EXTRA_NOTIF_ID, 1)
        val channel = intent.getStringExtra(ReminderScheduler.EXTRA_CHANNEL) ?: ReminderScheduler.CHANNEL_REMINDERS
        val kind = NotificationKind.fromId(intent.getStringExtra(ReminderScheduler.EXTRA_KIND))
        val detail = intent.getStringExtra(ReminderScheduler.EXTRA_DETAIL).orEmpty()
        val taskId = intent.getStringExtra(ReminderScheduler.EXTRA_TASK_ID)
        ReminderScheduler.showNotification(
            context = context,
            notifId = id,
            channelId = channel,
            title = title,
            body = body,
            kind = kind,
            detail = detail,
            taskId = taskId
        )
    }
}
