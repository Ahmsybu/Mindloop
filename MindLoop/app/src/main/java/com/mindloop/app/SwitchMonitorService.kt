package com.mindloop.app

import android.accessibilityservice.AccessibilityService
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import java.util.ArrayDeque

class SwitchMonitorService : AccessibilityService() {
    private val switchTimes = ArrayDeque<Long>()
    private var lastPackage: String? = null
    private var lastReminderAt = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        ensureChannel(this)
        lastReminderAt = getSharedPreferences(PREFS, MODE_PRIVATE)
            .getLong(KEY_LAST_REMINDER, 0L)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return

        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName || pkg == "com.android.systemui") return

        // Ignore keyboards, transient system surfaces, and packages that are not launchable apps.
        val launchIntent = try { packageManager.getLaunchIntentForPackage(pkg) } catch (_: Exception) { null }
        if (launchIntent == null) return

        if (lastPackage == pkg) return
        val previousPackage = lastPackage
        lastPackage = pkg

        // The first observed app establishes a baseline; only subsequent changes are switches.
        if (previousPackage == null) return
        val now = event.eventTime
        switchTimes.addLast(now)
        val windowMs = 2 * 60 * 1000L
        while (switchTimes.isNotEmpty() && now - switchTimes.peekFirst() > windowMs) {
            switchTimes.removeFirst()
        }

        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        val threshold = prefs.getInt(KEY_THRESHOLD, 5)
        val cooldownMs = 30 * 60 * 1000L
        val wallNow = System.currentTimeMillis()

        if (switchTimes.size >= threshold && wallNow - lastReminderAt >= cooldownMs) {
            lastReminderAt = wallNow
            switchTimes.clear()
            prefs.edit().putLong(KEY_LAST_REMINDER, wallNow).apply()
            showReminder(this, prefs.getString(KEY_NOTE, "").orEmpty())
        }
    }

    override fun onInterrupt() {
        // No interactive accessibility feedback is provided.
    }

    override fun onUnbind(intent: Intent?): Boolean {
        switchTimes.clear()
        lastPackage = null
        return super.onUnbind(intent)
    }

    companion object {
        const val PREFS = "mindloop_settings"
        const val KEY_NOTE = "daily_note"
        const val KEY_THRESHOLD = "switch_threshold"
        const val KEY_LAST_REMINDER = "last_reminder"
        private const val CHANNEL_ID = "mindloop_reminders"
        private const val NOTIFICATION_ID = 4102

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= 26) {
                val manager = context.getSystemService(NotificationManager::class.java)
                val channel = NotificationChannel(
                    CHANNEL_ID, "MindLoop reminders", NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Gentle reminders based on rapid app switching"
                }
                manager.createNotificationChannel(channel)
            }
        }

        fun showReminder(context: Context, note: String) {
            ensureChannel(context)
            val manager = context.getSystemService(NotificationManager::class.java)
            val openApp = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val body = note.ifBlank { "Take a moment. What did you intend to do?" }
            val builder = if (Build.VERSION.SDK_INT >= 26) {
                Notification.Builder(context, CHANNEL_ID)
            } else {
                @Suppress("DEPRECATION")
                Notification.Builder(context)
            }
            val notification = builder
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("A moment to reset")
                .setContentText(body.take(100))
                .setStyle(Notification.BigTextStyle().bigText(body))
                .setContentIntent(openApp)
                .setAutoCancel(true)
                .setCategory(Notification.CATEGORY_REMINDER)
                .build()
            try {
                manager.notify(NOTIFICATION_ID, notification)
            } catch (_: SecurityException) {
                // Notifications may be disabled by the user or Android version.
            }
        }
    }
}
