package com.example.notifications

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.provider.Settings

/**
 * Manages Android Do Not Disturb (interruption filter) during Focus Mode sessions.
 * Requires the user to grant Notification Policy Access once via Android Settings.
 */
object FocusSystemController {
    fun hasDndPermission(context: Context): Boolean {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return false
        return nm.isNotificationPolicyAccessGranted
    }

    fun openDndSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(intent)
        }.onFailure {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    /**
     * Enables priority-only Do Not Disturb if permission is granted.
     * Returns the previous interruption filter to restore later, or null if not changed.
     */
    fun enableDnd(context: Context): Int? {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return null
        if (!nm.isNotificationPolicyAccessGranted) return null
        return runCatching {
            val prev = nm.currentInterruptionFilter
            if (prev == NotificationManager.INTERRUPTION_FILTER_PRIORITY ||
                prev == NotificationManager.INTERRUPTION_FILTER_NONE ||
                prev == NotificationManager.INTERRUPTION_FILTER_ALARMS
            ) {
                // Already in a quiet/DND filter; remember it so we don't override user's choice later
                prev
            } else {
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
                prev
            }
        }.getOrNull()
    }

    /**
     * Restores the previously active interruption filter when a Focus session pauses, stops, or enters break.
     */
    fun restoreDnd(context: Context, previousFilter: Int?) {
        if (previousFilter == null) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (!nm.isNotificationPolicyAccessGranted) return
        runCatching {
            if (nm.currentInterruptionFilter != previousFilter) {
                nm.setInterruptionFilter(previousFilter)
            }
        }
    }
}
