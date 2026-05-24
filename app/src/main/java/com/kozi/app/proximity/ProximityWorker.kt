package com.kozi.app.proximity

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class ProximityWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {

    // Stub — proximity scan is gated on simplex-go integration.
    override suspend fun doWork(): Result = Result.success()
}
