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
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.*
import java.util.Calendar
import kotlin.math.roundToInt

enum class NotificationKind(
    val id: String,
    @DrawableRes val smallIconRes: Int,
    val subText: String,
    val actionLabel: String,
    val accentHex: String,
    val targetRoute: String
) {
    TASK(
        id = "task",
        smallIconRes = R.drawable.ic_notif_task,
        subText = "Rappel de tâche",
        actionLabel = "Voir mes tâches",
        accentHex = "#65558F",
        targetRoute = "tasks"
    ),
    HABIT(
        id = "habit",
        smallIconRes = R.drawable.ic_notif_habit,
        subText = "Habitude du jour",
        actionLabel = "Mes habitudes",
        accentHex = "#2B8C6E",
        targetRoute = "habits"
    ),
    STREAK(
        id = "streak",
        smallIconRes = R.drawable.ic_notif_streak,
        subText = "Série en danger",
        actionLabel = "Sauver ma série",
        accentHex = "#D99A00",
        targetRoute = "habits"
    ),
    RITUAL(
        id = "ritual",
        smallIconRes = R.drawable.ic_notif_ritual,
        subText = "Rituel du dimanche",
        actionLabel = "Commencer",
        accentHex = "#4F378B",
        targetRoute = "ritual"
    ),
    FOCUS(
        id = "focus",
        smallIconRes = R.drawable.ic_notif_focus,
        subText = "Minuteur de concentration",
        actionLabel = "Ouvrir Ptask",
        accentHex = "#65558F",
        targetRoute = "tasks"
    );

    companion object {
        fun fromId(id: String?): NotificationKind = entries.firstOrNull { it.id == id } ?: TASK
    }
}

object ReminderScheduler {
    const val CHANNEL_REMINDERS = "ptask_reminders"
    const val CHANNEL_FOCUS = "ptask_focus"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_BODY = "extra_body"
    const val EXTRA_NOTIF_ID = "extra_notif_id"
    const val EXTRA_CHANNEL = "extra_channel"
    const val EXTRA_KIND = "extra_kind"
    const val EXTRA_TARGET_ROUTE = "ptask_target_route"

    private const val REQ_FOCUS_END = 90001
    private const val REQ_STREAK = 90002
    private const val REQ_SUNDAY = 90003
    private const val REQ_BASE_TASK = 10000
    private const val REQ_BASE_HABIT = 30000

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
            nm.createNotificationChannel(rem)
            nm.createNotificationChannel(foc)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }

    fun showNotification(
        context: Context,
        notifId: Int,
        channelId: String,
        title: String,
        body: String,
        kind: NotificationKind = NotificationKind.TASK
    ) {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_TARGET_ROUTE, kind.targetRoute)
        }
        val pi = PendingIntent.getActivity(
            context,
            notifId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val accentColor = runCatching { Color.parseColor(kind.accentHex) }.getOrDefault(0xFF65558F.toInt())
        val largeIcon = renderBadgeBitmap(context, kind.smallIconRes, accentColor)
        val style = NotificationCompat.BigTextStyle()
            .setBigContentTitle(title)
            .bigText(body)
            .setSummaryText(kind.subText)

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(kind.smallIconRes)
            .setColor(accentColor)
            .setSubText(kind.subText)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(style)
            .setCategory(if (channelId == CHANNEL_FOCUS) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(if (channelId == CHANNEL_FOCUS) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .addAction(0, kind.actionLabel, pi)

        if (largeIcon != null) {
            builder.setLargeIcon(largeIcon)
        }

        runCatching {
            NotificationManagerCompat.from(context).notify(notifId, builder.build())
        }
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

        // Always clear recurring streak & sunday alerts first
        cancelAlarm(context, am, REQ_STREAK)
        cancelAlarm(context, am, REQ_SUNDAY)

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
                val body = if (detail.isNotEmpty()) "${task.title} ($detail)" else task.title
                scheduleAlarm(
                    context = context,
                    am = am,
                    reqCode = reqCode,
                    triggerMs = trigger,
                    title = "À ne pas oublier",
                    body = body,
                    channel = CHANNEL_REMINDERS,
                    kind = NotificationKind.TASK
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

        // Sunday ritual alert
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
                title = "Prépare ta semaine",
                body = "C'est le moment de faire le point sur tes retards et choisir ton top 3 de lundi.",
                channel = CHANNEL_REMINDERS,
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
        kind: NotificationKind
    ) {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_BODY, body)
            putExtra(EXTRA_NOTIF_ID, reqCode)
            putExtra(EXTRA_CHANNEL, channel)
            putExtra(EXTRA_KIND, kind.id)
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
        ReminderScheduler.showNotification(context, id, channel, title, body, kind)
    }
}
