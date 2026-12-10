package com.greenloop.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.*
import com.greenloop.camera.ExifStripper
import com.greenloop.data.repository.GreenLoopRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.io.File
import java.util.concurrent.TimeUnit

@HiltWorker
class ProofUploadWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val repository: GreenLoopRepository,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val eventId = inputData.getString(KEY_EVENT_ID) ?: return Result.failure()
        val filePath = inputData.getString(KEY_FILE_PATH) ?: return Result.failure()
        val file = File(filePath)
        if (!file.exists()) return Result.failure()

        // Ensure GPS and EXIF tags are stripped before network upload
        ExifStripper.stripFile(file)

        return try {
            repository.uploadProofFile(eventId, file)
            Result.success()
        } catch (e: Exception) {
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    companion object {
        const val KEY_EVENT_ID = "event_id"
        const val KEY_FILE_PATH = "file_path"

        fun enqueue(context: Context, eventId: String, filePath: String) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = OneTimeWorkRequestBuilder<ProofUploadWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
                .setInputData(workDataOf(KEY_EVENT_ID to eventId, KEY_FILE_PATH to filePath))
                .build()
            WorkManager.getInstance(context).enqueue(request)
        }
    }
}
