package com.example.fixnear.core.validation

object PasswordValidator {

    const val MIN_LENGTH = 8

    // Kiểm tra độ dài tối thiểu
    fun hasMinLength(password: String): Boolean {
        return password.length >= MIN_LENGTH
    }

    // Kiểm tra chữ hoa
    fun hasUppercase(password: String): Boolean {
        return password.any { it.isUpperCase() }
    }

    // Kiểm tra chữ thường
    fun hasLowercase(password: String): Boolean {
        return password.any { it.isLowerCase() }
    }

    // Kiểm tra chữ số
    fun hasDigit(password: String): Boolean {
        return password.any { it.isDigit() }
    }

    // Kiểm tra ký tự đặc biệt
    fun hasSpecialCharacter(password: String): Boolean {
        return password.any { !it.isLetterOrDigit() && !it.isWhitespace() && !it.isISOControl() }
    }

    // Kiểm tra khoảng trắng
    fun hasWhitespace(password: String): Boolean {
        return password.any { it.isWhitespace() }
    }

    // Kiểm tra mật khẩu có đáp ứng đầy đủ điều kiện
    fun isStrong(password: String): Boolean {
        return validate(password) == null
    }

    // Trả về thông báo lỗi hoặc null nếu mật khẩu hợp lệ
    fun validate(password: String): String? {
        return when {
            password.isBlank() -> "Vui lòng nhập mật khẩu"

            !hasMinLength(password) -> "Mật khẩu phải có ít nhất 8 ký tự"

            hasWhitespace(password) -> "Mật khẩu không được chứa khoảng trắng"

            !hasUppercase(password) -> "Mật khẩu phải có ít nhất một chữ hoa"

            !hasLowercase(password) -> "Mật khẩu phải có ít nhất một chữ thường"

            !hasDigit(password) -> "Mật khẩu phải có ít nhất một chữ số"

            !hasSpecialCharacter(password) -> "Mật khẩu phải có ít nhất một ký tự đặc biệt"

            else -> null
        }
    }
}
