package com.example.fixnear.core.push

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.os.SystemClock
import androidx.core.app.NotificationManagerCompat
import com.example.fixnear.core.network.*
import com.example.fixnear.core.session.SessionManager
import com.example.fixnear.data.dto.notification.PushDeviceInput
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.withTimeoutOrNull

/** Token gắn với phiên hiện tại. JobScheduler thử lại khi có mạng, không dùng vòng lặp nền. */
object PushCoordinator {
    private const val JOB = 7401
    private var lastRequest = 0L
    private var lastUser = 0

    fun configured(context: Context) = FirebaseApp.getApps(context).isNotEmpty()

    fun enabled(context: Context) =
        context
            .getSharedPreferences("FixNearPush", Context.MODE_PRIVATE)
            .getBoolean("enabled", false)

    fun setEnabled(context: Context, value: Boolean) {
        context
            .getSharedPreferences("FixNearPush", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("enabled", value)
            .apply()
        if (configured(context)) FirebaseMessaging.getInstance().isAutoInitEnabled = value
        if (value) authenticated(context, true)
        else context.getSystemService(JobScheduler::class.java).cancel(JOB)
    }

    fun authenticated(context: Context, force: Boolean = false) {
        val uid = SessionManager(context).getUserId()
        if (
            uid <= 0 ||
                !enabled(context) ||
                !configured(context) ||
                !NotificationManagerCompat.from(context).areNotificationsEnabled()
        )
            return
        if (!force && lastUser == uid && SystemClock.elapsedRealtime() - lastRequest < 300000)
            return
        lastRequest = SystemClock.elapsedRealtime()
        lastUser = uid
        FirebaseMessaging.getInstance().isAutoInitEnabled = true
        // SDK 26 phát FID qua onRegistered, kể cả khi thiết bị đã đăng ký trước đó.
        FirebaseMessaging.getInstance().register()
    }

    fun tokenChanged(context: Context, token: String) {
        val session = SessionManager(context)
        if (!enabled(context) || session.getUserId() <= 0) return
        session.cachePushToken(token)
        context
            .getSystemService(JobScheduler::class.java)
            .schedule(
                JobInfo.Builder(JOB, ComponentName(context, PushTokenJobService::class.java))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPersisted(true)
                    .setBackoffCriteria(30000, JobInfo.BACKOFF_POLICY_EXPONENTIAL)
                    .build()
            )
    }

    suspend fun sync(context: Context): Boolean {
        val session = SessionManager(context)
        val uid = session.getUserId()
        val token = session.getPushToken()
        if (uid <= 0 || token == null || !enabled(context)) return true
        return when (
            val result = apiRequest { RetrofitClient.pushApi.register(PushDeviceInput(token)) }
        ) {
            is ApiResult.Success -> {
                session.cachePushDevice(uid, token, result.data.id)
                true
            }
            is ApiResult.Failure -> result.statusCode in listOf(401, 403)
        }
    }

    suspend fun detach(context: Context) {
        context.getSystemService(JobScheduler::class.java).cancel(JOB)
        val session = SessionManager(context)
        val id = session.getPushDeviceId()
        try {
            if (id > 0) withTimeoutOrNull(5000) { RetrofitClient.pushApi.unregister(id) }
        } catch (error: kotlinx.coroutines.CancellationException) {
            throw error
        } catch (_: Exception) {
            /* Token sẽ bị xóa ở SDK; lỗi mạng không cản đăng xuất/tắt thông báo. */
        } finally {
            session.clearPushDevice()
            lastUser = 0
            if (configured(context)) {
                FirebaseMessaging.getInstance().isAutoInitEnabled = false
                FirebaseMessaging.getInstance().unregister()
            }
        }
    }
}
