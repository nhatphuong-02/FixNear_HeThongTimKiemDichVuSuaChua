package com.example.fixnear.features.shared.notification

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.fixnear.core.push.*
import com.example.fixnear.core.session.SessionManager

/** PendingIntent chỉ chứa ID. Màn đích luôn đọc lại thông báo bằng JWT hiện tại. */
class NotificationRouteActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.extras?.get("notificationId")?.toString()?.toIntOrNull() ?: 0
        val recipient = intent.extras?.get("userId")?.toString()?.toIntOrNull() ?: 0
        val destination =
            PushRoutePolicy.destination(SessionManager(this).getUserId(), recipient, id)
        when (destination) {
            PushDestination.SignIn ->
                startActivity(
                    Intent(this, com.example.fixnear.features.auth.login.LoginActivity::class.java)
                        .putExtra("PUSH_NOTIFICATION_ID", id)
                        .putExtra("PUSH_USER_ID", recipient)
                )
            PushDestination.WrongAccount -> {
                android.widget.Toast.makeText(
                        this,
                        "Thông báo này thuộc tài khoản khác. Bạn có thể đăng nhập tài khoản nhận thông báo để xem.",
                        android.widget.Toast.LENGTH_LONG,
                    )
                    .show()
                startActivity(Intent(this, NotificationCenterActivity::class.java))
            }
            PushDestination.Detail ->
                startActivity(
                    Intent(this, NotificationCenterActivity::class.java)
                        .putExtra("notificationId", id)
                )
            PushDestination.List ->
                startActivity(Intent(this, NotificationCenterActivity::class.java))
        }
        finish()
    }
}
