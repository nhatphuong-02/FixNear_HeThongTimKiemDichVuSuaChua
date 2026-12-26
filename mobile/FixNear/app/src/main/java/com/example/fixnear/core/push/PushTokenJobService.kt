package com.example.fixnear.core.push

import android.app.job.JobParameters
import android.app.job.JobService
import kotlinx.coroutines.*

class PushTokenJobService : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var work: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        work = scope.launch { jobFinished(params, !PushCoordinator.sync(applicationContext)) }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        work?.cancel()
        return true
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
