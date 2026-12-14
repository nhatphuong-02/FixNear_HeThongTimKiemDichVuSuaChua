package com.example.fixnear.features.auth.register

import android.content.Intent
import android.os.Bundle
import com.example.fixnear.core.ui.FeatureScreen

class ChooseRegisterRoleActivity : FeatureScreen() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        heading(
            "Bạn muốn dùng FixNear như thế nào?",
            "Chọn tài khoản phù hợp. Mỗi vai trò có không gian làm việc riêng.",
        )
        listOf(
                Triple(1, "Khách hàng", "Tìm dịch vụ, đặt lịch, theo dõi sửa chữa và bảo hành."),
                Triple(
                    2,
                    "Chủ cửa hàng",
                    "Đăng ký tài khoản đối tác, tạo hồ sơ cửa hàng và quản lý hoạt động.",
                ),
                Triple(
                    3,
                    "Kỹ thuật viên",
                    "Xây dựng hồ sơ chuyên môn, nhận công việc và xử lý sửa chữa.",
                ),
            )
            .forEach { (role, title, body) ->
                val panel = card()
                cardText(panel, title, body)
                action("Tiếp tục với $title", panel, true) {
                    startActivity(
                        Intent(
                                this,
                                if (role == 1) RegisterActivity::class.java
                                else RoleRegisterActivity::class.java,
                            )
                            .putExtra("ROLE_TYPE", role)
                    )
                }
            }
        content.addView(
            label(
                "Tài khoản quản lý được chủ cửa hàng tạo và kích hoạt. Bạn không cần đăng ký vai trò quản lý riêng.",
                14f,
            ),
            spaced(),
        )
    }
}
