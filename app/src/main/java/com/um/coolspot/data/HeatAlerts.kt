package com.um.coolspot.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.um.coolspot.R
import java.util.concurrent.TimeUnit

/**
 * Background heat warnings. While enabled, the phone quietly re-checks campus weather every couple of
 * hours and, when the heat index reaches Danger, posts a notification so you can plan around it. All
 * scheduling is handled by WorkManager, so it survives reboots and respects battery saver.
 */
object HeatAlerts {

    private const val WORK = "heat-alerts"
    private const val CHANNEL = "heat-warnings"
    private const val WARNING_ID = 42
    private const val STATUS_ID = 43

    fun setEnabled(context: Context, enabled: Boolean) {
        createChannel(context)
        val work = WorkManager.getInstance(context)
        if (enabled) {
            val request = PeriodicWorkRequestBuilder<HeatAlertWorker>(2, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            work.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE, request)
            // Check once right away, and confirm the setting took effect.
            work.enqueue(OneTimeWorkRequestBuilder<HeatAlertWorker>().build())
            post(context, STATUS_ID, "Heat alerts on", "We'll warn you when the campus heat reaches Danger.", quiet = true)
        } else {
            work.cancelUniqueWork(WORK)
            NotificationManagerCompat.from(context).cancel(STATUS_ID)
        }
    }

    /** Fetches weather and warns if it is dangerously hot. Returns true if a warning was posted. */
    suspend fun check(context: Context): Boolean {
        val report = runCatching { WeatherRepository().fetch() }.getOrNull() ?: return false
        val level = HeatLevel.from(report.current.heatIndex)
        if (level != HeatLevel.DANGER && level != HeatLevel.EXTREME_DANGER) return false
        post(context, WARNING_ID, "${level.label} heat on campus", level.advice)
        return true
    }

    private fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL, "Heat warnings", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Warns you when the campus heat reaches a dangerous level."
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun post(context: Context, id: Int, title: String, body: String, quiet: Boolean = false) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_pin)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(if (quiet) NotificationCompat.PRIORITY_LOW else NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        runCatching { manager.notify(id, notification) }
    }
}

class HeatAlertWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        HeatAlerts.check(applicationContext)
        return Result.success()
    }
}
