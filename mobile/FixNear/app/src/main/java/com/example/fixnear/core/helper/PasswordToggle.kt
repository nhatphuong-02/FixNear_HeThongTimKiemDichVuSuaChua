package com.example.fixnear.core.helper

import android.text.method.PasswordTransformationMethod
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import com.example.fixnear.R

/** Ẩn hoặc hiển thị mật khẩu. Trả về true nếu mật khẩu đang được hiển thị. */
private fun togglePasswordVisibility(editText: EditText): Boolean {

    val isHidden = editText.transformationMethod is PasswordTransformationMethod

    val cursorPosition = editText.selectionStart

    editText.transformationMethod =
        if (isHidden) {
            null
        } else {
            PasswordTransformationMethod.getInstance()
        }

    editText.setSelection(cursorPosition.coerceIn(0, editText.text.length))

    return isHidden
}

/** Thiết lập nút ẩn/hiện mật khẩu dạng hình ảnh. */
fun setupPasswordToggle(editText: EditText, toggleButton: ImageView) {
    toggleButton.setOnClickListener {
        val isVisible = togglePasswordVisibility(editText)

        toggleButton.setImageResource(
            if (isVisible) {
                R.drawable.ic_eye_off
            } else {
                R.drawable.ic_eye
            }
        )

        toggleButton.contentDescription = if (isVisible) "Ẩn mật khẩu" else "Hiển thị mật khẩu"
    }
}

/** Thiết lập nút ẩn/hiện mật khẩu dạng văn bản. */
fun setupPasswordToggle(editText: EditText, toggleButton: TextView) {
    toggleButton.setOnClickListener {
        val isVisible = togglePasswordVisibility(editText)

        toggleButton.text = if (isVisible) "Ẩn" else "Hiện"

        toggleButton.contentDescription = if (isVisible) "Ẩn mật khẩu" else "Hiển thị mật khẩu"
    }
}
