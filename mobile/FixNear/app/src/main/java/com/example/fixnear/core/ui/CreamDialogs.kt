package com.example.fixnear.core.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.text.method.PasswordTransformationMethod
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import com.example.fixnear.R

/** Áp dụng cả custom view tạo từ Activity dark theme, tránh chữ trắng trên popup kem. */
object CreamDialogs {
    fun builder(context: Context): AlertDialog.Builder =
        object : AlertDialog.Builder(context, R.style.Theme_FixNear_CreamDialog) {
            override fun create(): AlertDialog {
                val dialog = super.create()
                var styled = false
                dialog.window?.decorView?.viewTreeObserver?.addOnGlobalLayoutListener {
                    // Áp dụng sau inflate, độc lập với listener onShow của từng form.
                    if (!styled && dialog.getButton(AlertDialog.BUTTON_POSITIVE) != null) {
                        styled = true
                        listOf(
                                Triple(
                                    AlertDialog.BUTTON_POSITIVE,
                                    0xFFD8975B.toInt(),
                                    0xFF251A14.toInt(),
                                ),
                                Triple(
                                    AlertDialog.BUTTON_NEGATIVE,
                                    0xFFF2E2D6.toInt(),
                                    0xFF874332.toInt(),
                                ),
                                Triple(
                                    AlertDialog.BUTTON_NEUTRAL,
                                    0xFFDDE4D5.toInt(),
                                    0xFF35452F.toInt(),
                                ),
                            )
                            .forEach { (which, fill, ink) ->
                                dialog.getButton(which)?.apply {
                                    backgroundTintList = ColorStateList.valueOf(fill)
                                    setTextColor(ink)
                                    (layoutParams as? ViewGroup.MarginLayoutParams)?.let {
                                        it.marginStart =
                                            (8 * resources.displayMetrics.density).toInt()
                                        layoutParams = it
                                    }
                                }
                            }
                    }
                }
                return dialog
            }

            override fun setView(view: View?): AlertDialog.Builder {
                if (view != null) style(view)
                return super.setView(view)
            }
        }

    private fun style(view: View) {
        val context = view.context
        // Form dọc cần khoảng thở, giữ margin lớn hơn đã có ở từng màn hình.
        val parent = view.parent as? LinearLayout
        if (parent?.orientation == LinearLayout.VERTICAL && parent.indexOfChild(view) > 0) {
            (view.layoutParams as? LinearLayout.LayoutParams)?.let { params ->
                params.topMargin =
                    maxOf(params.topMargin, (12 * context.resources.displayMetrics.density).toInt())
                view.layoutParams = params
            }
        }
        if (view is TextView) view.setTextColor(context.getColor(R.color.text_primary_card))
        if (view is EditText) {
            view.setHintTextColor(context.getColor(R.color.text_secondary_card))
            view.background =
                GradientDrawable().apply {
                    setColor(context.getColor(R.color.card_cream_variant))
                    cornerRadius = 12 * context.resources.displayMetrics.density
                }
            val padding = (12 * context.resources.displayMetrics.density).toInt()
            view.setPadding(padding, padding, padding, padding)
            if (view.inputType and InputType.TYPE_TEXT_VARIATION_PASSWORD != 0) {
                view.transformationMethod = PasswordTransformationMethod.getInstance()
                view.isSaveEnabled = false
                (view.parent as? LinearLayout)?.let { parent ->
                    parent.addView(
                        CheckBox(context).apply {
                            text = "Hiện mật khẩu"
                            setTextColor(context.getColor(R.color.text_primary_card))
                            buttonTintList =
                                ColorStateList.valueOf(context.getColor(R.color.accent_brown))
                            setOnCheckedChangeListener { _, checked ->
                                view.transformationMethod =
                                    if (checked) null
                                    else PasswordTransformationMethod.getInstance()
                            }
                        },
                        parent.indexOfChild(view) + 1,
                    )
                }
            }
        }
        if (view is ViewGroup) {
            // Snapshot danh sách con vì ô mật khẩu có thể bổ sung checkbox ẩn/hiện.
            val children = (0 until view.childCount).map { view.getChildAt(it) }
            children.forEach(::style)
        }
    }
}
