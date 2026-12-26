package com.example.fixnear.features.shared.notification

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.lifecycleScope
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.core.push.PushCoordinator
import com.example.fixnear.core.ui.FeatureScreen
import kotlinx.coroutines.launch

class PushSettingsActivity : FeatureScreen() {
    private val permission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                PushCoordinator.setEnabled(this, true)
                message("Đã cấp quyền. Đang đăng ký thiết bị nhận thông báo.")
            } else message("Bạn chưa cấp quyền thông báo. Có thể bật lại trong cài đặt hệ thống.")
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        heading(
            "Thông báo nền",
            "Nhận cập nhật lịch hẹn và công việc ngay cả khi bạn không mở FixNear.",
        )
        cardText(
            card(),
            "Bạn chủ động chọn cách nhận tin",
            "Nội dung trên màn hình khóa chỉ báo có thông báo mới. Đăng nhập để xem chi tiết hồ sơ.",
        )
        action("Bật thông báo nền", primary = true) {
            if (!PushCoordinator.configured(this)) {
                message(
                    "Thông báo nền chưa sẵn sàng ở phiên bản này. Bạn vẫn có thể xem thông báo trong app."
                )
                return@action
            }
            if (Build.VERSION.SDK_INT >= 33)
                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            else {
                PushCoordinator.setEnabled(this, true)
                message("Đã bật thông báo nền.")
            }
        }
        action("Tắt thông báo trên thiết bị này") {
            PushCoordinator.setEnabled(this, false)
            lifecycleScope.launch {
                try {
                    PushCoordinator.detach(this@PushSettingsActivity)
                } finally {
                    message("Đã tắt thông báo nền trên thiết bị này.")
                }
            }
        }
        action("Mở cài đặt thông báo hệ thống") {
            startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            )
        }
        val devices =
            android.widget.LinearLayout(this).apply {
                orientation = android.widget.LinearLayout.VERTICAL
            }
        content.addView(devices)
        action("Thiết bị đang nhận thông báo") {
            request({ RetrofitClient.pushApi.devices() }) { rows ->
                devices.removeAllViews()
                rows.forEach { d ->
                    val panel = card(devices)
                    cardText(
                        panel,
                        "Thiết bị ${d.platform}",
                        "Hoạt động gần nhất: ${d.lastSeenAt?.let{com.example.fixnear.features.shared.warranty.time(it)} ?: "Vừa đăng ký"}",
                    )
                    action("Ngừng gửi đến thiết bị này", panel) {
                        command({ RetrofitClient.pushApi.unregister(d.id) }) {
                            if (
                                d.id ==
                                    com.example.fixnear.core.session
                                        .SessionManager(this)
                                        .getPushDeviceId()
                            )
                                PushCoordinator.setEnabled(this, false)
                            panel.visibility = android.view.View.GONE
                            message("Đã ngừng gửi thông báo đến thiết bị.")
                        }
                    }
                }
                if (rows.isEmpty()) message("Chưa có thiết bị đăng ký nhận thông báo.")
            }
        }
    }

    override fun onResume() {
        super.onResume()
        state.text =
            if (!PushCoordinator.configured(this))
                "Bản cài chưa có cấu hình Firebase. Quyền thông báo của điện thoại chưa đủ để nhận tin nền."
            else if (
                PushCoordinator.enabled(this) &&
                    com.example.fixnear.core.session.SessionManager(this).getPushDeviceId() <= 0
            )
                "Đang chờ đăng ký thiết bị với máy chủ. Kiểm tra kết nối mạng và mở lại trang này."
            else if (
                PushCoordinator.enabled(this) &&
                    NotificationManagerCompat.from(this).areNotificationsEnabled()
            )
                "Đang bật nhận thông báo trên thiết bị này."
            else "Thông báo nền đang tắt. Thông báo trong app vẫn hoạt động."
    }
}
