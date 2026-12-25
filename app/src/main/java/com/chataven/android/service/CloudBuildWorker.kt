package com.chataven.android.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.chataven.android.R
import com.chataven.android.data.local.CloudBuildDao
import com.chataven.android.data.remote.GitHubApiClient
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.delay

@HiltWorker
class CloudBuildWorker @AssistedInject constructor(
    @Assisted private val appContext: Context,
    @Assisted params: WorkerParameters,
    private val gitHubApi: GitHubApiClient,
    private val cloudBuildDao: CloudBuildDao
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val repo = inputData.getString(KEY_REPO) ?: return Result.failure()
        val runId = inputData.getLong(KEY_RUN_ID, -1L)
        if (runId <= 0L) return Result.failure()

        repeat(45) {
            val res = gitHubApi.fetchRunStatus(repo, runId)
            res.onSuccess { updated ->
                cloudBuildDao.upsertBuild(updated)
                if (updated.status == "completed") {
                    val title = if (updated.conclusion == "success") {
                        "Debug APK Build Passed"
                    } else {
                        "Debug APK Build Failed"
                    }
                    postBuildNotification(
                        title = title,
                        body = "${updated.repoFullName} (${updated.branch}) - ${updated.conclusion ?: "done"}"
                    )
                    return Result.success()
                }
            }.onFailure {
                // Keep build record alive; retry cleanly on transient disconnect/offline
                return Result.retry()
            }
            delay(10_000L)
        }
        return Result.retry()
    }

    private fun postBuildNotification(title: String, body: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                appContext, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val notif = NotificationCompat.Builder(appContext, NotificationChannels.CHANNEL_CI_BUILD)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(appContext).notify(4200, notif)
    }

    companion object {
        const val KEY_REPO = "repo_full_name"
        const val KEY_RUN_ID = "run_id"

        fun enqueue(context: Context, repoFullName: String, runId: Long) {
            val data = Data.Builder()
                .putString(KEY_REPO, repoFullName)
                .putLong(KEY_RUN_ID, runId)
                .build()
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = OneTimeWorkRequestBuilder<CloudBuildWorker>()
                .setInputData(data)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                "chataven_ci_$runId",
                ExistingWorkPolicy.REPLACE,
                req
            )
        }
    }
}
