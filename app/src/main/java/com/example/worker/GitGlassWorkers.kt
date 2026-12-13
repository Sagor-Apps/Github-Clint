package com.example.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import com.example.GitGlassApplication
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

object NotificationChannels {
    const val INBOX_CHANNEL = "gitglass_inbox"
    const val ACTIONS_CHANNEL = "gitglass_actions"

    fun createAll(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(
                NotificationChannel(INBOX_CHANNEL, "GitHub Inbox", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Unread mentions, review requests, and repository updates"
                }
            )
            nm.createNotificationChannel(
                NotificationChannel(ACTIONS_CHANNEL, "GitHub Actions", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Workflow run completions and artifact downloads"
                }
            )
        }
    }
}

class NotificationSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as? GitGlassApplication)?.container ?: return Result.success()
        if (container.tokenStore.activeAccount.value == null) return Result.success()

        // Retry offline queue first
        runCatching { container.gitHubRepository.processOfflineQueue() }

        val settings = container.settingsStore.settings.first()
        val res = container.gitHubOpsRepository.getNotifications(all = false, participating = false)
        res.onSuccess { list ->
            val filtered = list.filter { item ->
                item.unread && (
                    (item.reason == "mention" && settings.notifyMentions) ||
                        (item.reason == "review_requested" && settings.notifyReviews) ||
                        (item.reason == "ci_activity" && settings.notifyActions) ||
                        true
                    )
            }
            if (filtered.isNotEmpty() && hasNotifyPermission(applicationContext)) {
                val nm = NotificationManagerCompat.from(applicationContext)
                filtered.take(3).forEachIndexed { idx, item ->
                    val intent = Intent(applicationContext, MainActivity::class.java).apply {
                        action = Intent.ACTION_VIEW
                        data = Uri.parse("gitglass://inbox")
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                    val pi = PendingIntent.getActivity(
                        applicationContext,
                        1000 + idx,
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    val notif = NotificationCompat.Builder(applicationContext, NotificationChannels.INBOX_CHANNEL)
                        .setSmallIcon(R.mipmap.ic_launcher_round)
                        .setContentTitle(item.repoFullName)
                        .setContentText(item.title)
                        .setGroup("gitglass_inbox_group")
                        .setAutoCancel(true)
                        .setContentIntent(pi)
                        .build()
                    nm.notify(2000 + idx, notif)
                }
            }
        }
        return Result.success()
    }
}

class RunMonitorWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as? GitGlassApplication)?.container ?: return Result.success()
        val owner = inputData.getString("owner") ?: return Result.failure()
        val repo = inputData.getString("repo") ?: return Result.failure()
        val runId = inputData.getLong("runId", -1L)
        if (runId <= 0L) return Result.failure()

        repeat(45) {
            val detail = container.gitHubOpsRepository.getRunDetail(owner, repo, runId).getOrNull()
            if (detail != null && detail.run.status == "completed") {
                if (hasNotifyPermission(applicationContext)) {
                    val url = "https://github.com/$owner/$repo/actions/runs/$runId"
                    val intent = Intent(applicationContext, MainActivity::class.java).apply {
                        action = Intent.ACTION_VIEW
                        data = Uri.parse(url)
                    }
                    val pi = PendingIntent.getActivity(
                        applicationContext,
                        runId.toInt(),
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    val conclusion = detail.run.conclusion ?: "finished"
                    val notif = NotificationCompat.Builder(applicationContext, NotificationChannels.ACTIONS_CHANNEL)
                        .setSmallIcon(R.mipmap.ic_launcher_round)
                        .setContentTitle("$owner/$repo · ${detail.run.name}")
                        .setContentText("Run #${detail.run.runNumber} $conclusion")
                        .setAutoCancel(true)
                        .setContentIntent(pi)
                        .build()
                    NotificationManagerCompat.from(applicationContext).notify(runId.toInt(), notif)
                }
                return Result.success()
            }
            delay(15_000L)
        }
        return Result.success()
    }
}

private fun hasNotifyPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    } else true
}

object WorkScheduler {
    private fun workManager(context: Context): WorkManager {
        if (!WorkManager.isInitialized()) {
            runCatching {
                WorkManager.initialize(context.applicationContext, Configuration.Builder().build())
            }
        }
        return WorkManager.getInstance(context)
    }

    fun scheduleInboxSync(context: Context, intervalMinutes: Int) {
        val mins = intervalMinutes.coerceAtLeast(15).toLong()
        val req = PeriodicWorkRequestBuilder<NotificationSyncWorker>(mins, TimeUnit.MINUTES)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()
        workManager(context).enqueueUniquePeriodicWork(
            "gitglass_inbox_sync",
            ExistingPeriodicWorkPolicy.UPDATE,
            req
        )
    }

    fun monitorActionRun(context: Context, owner: String, repo: String, runId: Long) {
        val data = workDataOf("owner" to owner, "repo" to repo, "runId" to runId)
        val req = OneTimeWorkRequestBuilder<RunMonitorWorker>()
            .setInputData(data)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()
        workManager(context).enqueueUniqueWork(
            "run_monitor_$runId",
            ExistingWorkPolicy.REPLACE,
            req
        )
    }
}
