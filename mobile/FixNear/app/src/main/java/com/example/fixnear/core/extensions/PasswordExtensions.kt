package com.example.fixnear.core.extensions

import com.example.fixnear.core.validation.PasswordValidator

/** Kiểm tra mật khẩu có đủ độ mạnh hay không. */
fun String.isStrongPassword(): Boolean {
    return PasswordValidator.isStrong(this)
}

/** Lấy thông báo lỗi của mật khẩu. Trả về null nếu mật khẩu hợp lệ. */
fun String.passwordValidationError(): String? {
    return PasswordValidator.validate(this)
}
