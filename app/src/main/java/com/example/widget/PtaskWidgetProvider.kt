package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.PtaskDatabase
import com.example.data.PtaskLogic
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class PtaskWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        scope.launch {
            try {
                updateWidgets(context, appWidgetManager, appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, PtaskWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                val pendingResult = goAsync()
                scope.launch {
                    try {
                        updateWidgets(context, manager, ids)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_REFRESH = "com.example.widget.ACTION_REFRESH"
        const val EXTRA_QUICK_ADD = "ptask_quick_add"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        private val ROW_IDS = intArrayOf(R.id.widget_row_0, R.id.widget_row_1, R.id.widget_row_2, R.id.widget_row_3)
        private val STAR_IDS = intArrayOf(R.id.widget_row_0_star, R.id.widget_row_1_star, R.id.widget_row_2_star, R.id.widget_row_3_star)
        private val TITLE_IDS = intArrayOf(R.id.widget_row_0_title, R.id.widget_row_1_title, R.id.widget_row_2_title, R.id.widget_row_3_title)
        private val META_IDS = intArrayOf(R.id.widget_row_0_meta, R.id.widget_row_1_meta, R.id.widget_row_2_meta, R.id.widget_row_3_meta)

        fun refreshAll(context: Context) {
            val appCtx = context.applicationContext
            val manager = AppWidgetManager.getInstance(appCtx)
            val ids = manager.getAppWidgetIds(ComponentName(appCtx, PtaskWidgetProvider::class.java))
            if (ids.isEmpty()) return
            scope.launch {
                updateWidgets(appCtx, manager, ids)
            }
        }

        private suspend fun updateWidgets(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val db = PtaskDatabase.get(context)
            val entities = db.taskDao().getAll()
            val today = PtaskLogic.today()

            val doneToday = entities.count { it.done && it.doneAt == today }
            val openToday = entities.filter { !it.done && it.due != null && it.due <= today }
                .sortedWith(
                    compareByDescending<com.example.data.TaskEntity> { it.focusDate == today }
                        .thenByDescending { it.priority }
                        .thenBy { it.time ?: "99:99" }
                )
            val totalToday = doneToday + openToday.size
            val pct = if (totalToday > 0) (doneToday.toDouble() / totalToday * 100).roundToInt() else 100

            val openAppIntent = PendingIntent.getActivity(
                context,
                1001,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val quickAddIntent = PendingIntent.getActivity(
                context,
                1002,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(EXTRA_QUICK_ADD, true)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val dateLabel = PtaskLogic.capFirst(PtaskLogic.fmtTodayHeader())

            for (id in ids) {
                val views = RemoteViews(context.packageName, R.layout.widget_ptask_today)
                views.setOnClickPendingIntent(R.id.widget_root, openAppIntent)
                views.setOnClickPendingIntent(R.id.widget_add_btn, quickAddIntent)
                views.setTextViewText(R.id.widget_subtitle, dateLabel)
                views.setTextViewText(R.id.widget_count, "$doneToday/$totalToday")
                views.setProgressBar(R.id.widget_progress, 100, if (totalToday == 0) 0 else pct, false)

                if (openToday.isEmpty()) {
                    views.setViewVisibility(R.id.widget_empty, View.VISIBLE)
                    val emptyMsg = if (doneToday > 0) {
                        context.getString(R.string.widget_all_done)
                    } else {
                        context.getString(R.string.widget_empty)
                    }
                    views.setTextViewText(R.id.widget_empty, emptyMsg)
                    ROW_IDS.forEach { views.setViewVisibility(it, View.GONE) }
                    views.setViewVisibility(R.id.widget_more, View.GONE)
                } else {
                    views.setViewVisibility(R.id.widget_empty, View.GONE)
                    for (i in ROW_IDS.indices) {
                        val task = openToday.getOrNull(i)
                        if (task == null) {
                            views.setViewVisibility(ROW_IDS[i], View.GONE)
                        } else {
                            views.setViewVisibility(ROW_IDS[i], View.VISIBLE)
                            views.setViewVisibility(STAR_IDS[i], if (task.focusDate == today) View.VISIBLE else View.GONE)
                            views.setTextViewText(TITLE_IDS[i], task.title)
                            val meta = when {
                                task.time != null -> task.time
                                task.due != null && task.due < today -> context.getString(R.string.widget_overdue_badge)
                                task.dur != null -> PtaskLogic.fmtDur(task.dur)
                                else -> ""
                            }
                            views.setTextViewText(META_IDS[i], meta)
                            views.setViewVisibility(META_IDS[i], if (meta.isEmpty()) View.GONE else View.VISIBLE)
                        }
                    }
                    val extra = openToday.size - ROW_IDS.size
                    if (extra > 0) {
                        views.setViewVisibility(R.id.widget_more, View.VISIBLE)
                        views.setTextViewText(R.id.widget_more, context.getString(R.string.widget_more_tasks, extra))
                    } else {
                        views.setViewVisibility(R.id.widget_more, View.GONE)
                    }
                }
                manager.updateAppWidget(id, views)
            }
        }
    }
}
