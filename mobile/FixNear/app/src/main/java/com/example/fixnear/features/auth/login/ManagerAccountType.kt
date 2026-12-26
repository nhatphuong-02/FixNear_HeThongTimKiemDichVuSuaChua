package com.example.fixnear.features.auth.login

/** Không mặc định cấp giao diện quản lý khi phản hồi phân quyền thiếu hoặc không hợp lệ. */
enum class ManagerAccountType {
    Partner,
    Manager;

    companion object {
        fun parse(value: String?): ManagerAccountType? = entries.firstOrNull { it.name == value }
    }
}
