package com.example.fixnear.core.session

import android.content.Context
import android.content.SharedPreferences

class SessionManager(context: Context) {

    companion object {
        private const val PREF_NAME = "FixNearSession"

        private const val KEY_USER_ID = "user_id"
        private const val KEY_FULL_NAME = "full_name"
        private const val KEY_ROLE_TYPE = "role_type"
        private const val KEY_TOKEN = "token"
        private const val KEY_REFRESH = "refresh_token"
    }

    private val preferences: SharedPreferences =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    // Lưu thông tin đăng nhập
    @Synchronized
    fun saveLogin(
        userId: Int,
        fullName: String,
        roleType: Int,
        token: String,
        refreshToken: String? = null,
    ) {
        preferences.edit().apply {
            if (getUserId() != userId) {
                remove("is_partner")
                remove("push_device_id")
                remove("push_token")
            }
            putInt(KEY_USER_ID, userId)
            putString(KEY_FULL_NAME, fullName)
            putInt(KEY_ROLE_TYPE, roleType)
            putString(KEY_TOKEN, token)
            putString(KEY_REFRESH, refreshToken)
            apply()
        }
    }

    // Lấy ID người dùng
    fun getUserId(): Int {
        return preferences.getInt(KEY_USER_ID, -1)
    }

    // Lấy họ tên
    fun getFullName(): String? {
        return preferences.getString(KEY_FULL_NAME, null)
    }

    fun updateFullName(fullName: String) {
        preferences.edit().putString(KEY_FULL_NAME, fullName.trim()).apply()
    }

    // Lấy loại tài khoản

    fun getIsPartner(): Boolean = preferences.getBoolean("is_partner", false)

    fun cachePartner(partner: Boolean) {
        preferences.edit().putBoolean("is_partner", partner).apply()
    }

    fun getRoleType(): Int {
        return preferences.getInt(KEY_ROLE_TYPE, -1)
    }

    // Lấy JWT Token
    fun getToken(): String? {
        return preferences.getString(KEY_TOKEN, null)
    }

    fun getRefreshToken(): String? = preferences.getString(KEY_REFRESH, null)

    fun getPushToken(): String? = preferences.getString("push_token", null)

    fun cachePushToken(token: String) {
        preferences.edit().putString("push_token", token).apply()
    }

    fun getPushDeviceId(): Int = preferences.getInt("push_device_id", 0)

    @Synchronized
    fun cachePushDevice(expectedUser: Int, expectedToken: String, id: Int) {
        if (getUserId() == expectedUser && getPushToken() == expectedToken)
            preferences.edit().putInt("push_device_id", id).apply()
    }

    fun clearPushDevice() {
        preferences.edit().remove("push_device_id").remove("push_token").apply()
    }

    /** Không cho response refresh cũ ghi đè một lần đăng xuất/đăng nhập mới. */
    @Synchronized
    fun rotateSession(
        expectedRefresh: String,
        userId: Int,
        roleType: Int,
        token: String,
        refresh: String,
    ): Boolean {
        if (
            getRefreshToken() != expectedRefresh ||
                getUserId() != userId ||
                getRoleType() != roleType
        )
            return false
        preferences.edit().putString(KEY_TOKEN, token).putString(KEY_REFRESH, refresh).apply()
        return true
    }

    // Kiểm tra đã đăng nhập hay chưa
    fun isLoggedIn(): Boolean {
        return !getToken().isNullOrBlank()
    }

    // Xóa toàn bộ phiên đăng nhập
    @Synchronized
    fun clearSession() {
        preferences.edit().clear().apply()
    }
}
