package com.greenloop.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.greenloop.data.local.SessionPreferences
import com.greenloop.data.remote.SupabaseApiClient
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.firstOrNull
import java.io.File

@HiltWorker
class ProofUploadWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val supabaseApiClient: SupabaseApiClient,
    private val prefs: SessionPreferences
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val filePath = inputData.getString(KEY_FILE_PATH) ?: return Result.failure()
        val objectKey = inputData.getString(KEY_OBJECT_KEY) ?: return Result.failure()
        val file = File(filePath)
        if (!file.exists()) return Result.success()

        if (!supabaseApiClient.isConfigured) {
            return Result.success()
        }

        val token = prefs.accessToken.firstOrNull() ?: return Result.retry()
        val uploadRes = supabaseApiClient.uploadProofFile("proofs", objectKey, file, token)
        return if (uploadRes.isSuccess) Result.success() else Result.retry()
    }

    companion object {
        const val KEY_FILE_PATH = "file_path"
        const val KEY_OBJECT_KEY = "object_key"

        fun enqueue(context: Context, filePath: String, objectKey: String) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = OneTimeWorkRequestBuilder<ProofUploadWorker>()
                .setConstraints(constraints)
                .setInputData(workDataOf(KEY_FILE_PATH to filePath, KEY_OBJECT_KEY to objectKey))
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                "proof_upload_$objectKey",
                ExistingWorkPolicy.REPLACE,
                req
            )
        }
    }
}
