package com.example.fixnear.features.manager.service

import android.app.Dialog
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.Gravity
import android.view.WindowManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.AppCompatButton
import com.example.fixnear.R

internal class ShopServiceComponents(
    private val activity: AppCompatActivity,
    private val isLoading: () -> Boolean,
) {
    private val caramel = 0xFFD8975B.toInt()
    private val cream = 0xFFFFF8F1.toInt()
    private val brown = 0xFF66442F.toInt()
    private val dark = 0xFF251A14.toInt()
    private val muted = 0xFF8B7160.toInt()
    private val inactive = 0xFFC7B9AF.toInt()

    private fun dp(value: Int) = (value * activity.resources.displayMetrics.density).toInt()

    fun createDataCard(title: String, details: String): LinearLayout {

        val card =
            LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(18), dp(16), dp(18), dp(16))

                background =
                    GradientDrawable().apply {
                        setColor(cream)
                        cornerRadius = dp(16).toFloat()
                    }
            }

        val titleView =
            TextView(activity).apply {
                text = title
                textSize = 16f
                setTextColor(dark)
                setTypeface(null, Typeface.BOLD)
            }

        val detailsView =
            TextView(activity).apply {
                text = details
                textSize = 13f
                setTextColor(muted)
                setLineSpacing(dp(4).toFloat(), 1f)
            }

        card.addView(titleView)

        card.addView(detailsView, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(9) })

        card.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) }

        return card
    }

    // =====================================================
    // POPUP DÙNG CHUNG
    // =====================================================

    fun createDialogContent(): LinearLayout {
        return LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(22), dp(22), dp(22))
            setBackgroundResource(R.drawable.fixnear_dialog_bg)
        }
    }

    fun addTitle(container: LinearLayout, title: String, subtitle: String) {
        container.addView(
            TextView(activity).apply {
                text = title
                textSize = 21f
                setTextColor(dark)
                setTypeface(null, Typeface.BOLD)
            }
        )

        container.addView(
            TextView(activity).apply {
                text = subtitle
                textSize = 13f
                setTextColor(muted)
            },
            LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(7)
                bottomMargin = dp(8)
            },
        )
    }

    fun addInput(
        container: LinearLayout,
        label: String,
        hintText: String,
        numeric: Boolean = false,
        decimal: Boolean = false,
    ): EditText {

        container.addView(
            TextView(activity).apply {
                text = label
                textSize = 13f
                setTextColor(brown)
                setTypeface(null, Typeface.BOLD)
            },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(15) },
        )

        val field =
            EditText(activity).apply {
                hint = hintText
                textSize = 14f
                setSingleLine(true)

                inputType =
                    when {
                        decimal -> InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL

                        numeric -> InputType.TYPE_CLASS_NUMBER

                        else -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                    }

                setTextColor(cream)
                setHintTextColor(inactive)
                setBackgroundResource(R.drawable.fixnear_auth_input)
                setPadding(dp(14), 0, dp(14), 0)
            }

        container.addView(field, LinearLayout.LayoutParams(-1, dp(50)).apply { topMargin = dp(7) })

        return field
    }

    fun addButtons(container: LinearLayout, dialog: Dialog, saveText: String, onSave: () -> Unit) {
        val row =
            LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

        val cancel =
            AppCompatButton(activity).apply {
                text = "Hủy"
                isAllCaps = false
                setTextColor(brown)
                setBackgroundResource(R.drawable.fixnear_manager_cream_card)
                backgroundTintList = null
            }

        val save =
            AppCompatButton(activity).apply {
                text = saveText
                isAllCaps = false
                setTextColor(0xFFFFFFFF.toInt())
                setBackgroundResource(R.drawable.fixnear_register_button)
                backgroundTintList = null
            }

        row.addView(cancel, LinearLayout.LayoutParams(0, dp(52), 1f))

        row.addView(save, LinearLayout.LayoutParams(0, dp(52), 1f).apply { marginStart = dp(10) })

        container.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(18) })

        cancel.setOnClickListener { dialog.dismiss() }

        save.setOnClickListener {
            if (isLoading()) return@setOnClickListener
            onSave()
        }
    }

    fun showDialog(container: LinearLayout, dialog: Dialog, tall: Boolean = false) {
        val scrollView = ScrollView(activity).apply { addView(container) }

        dialog.setContentView(scrollView)
        dialog.show()

        dialog.window?.apply {
            setBackgroundDrawableResource(android.R.color.transparent)

            setLayout(
                (activity.resources.displayMetrics.widthPixels * 0.90f).toInt(),
                if (tall) {
                    (activity.resources.displayMetrics.heightPixels * 0.82f).toInt()
                } else {
                    WindowManager.LayoutParams.WRAP_CONTENT
                },
            )

            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
    }

    // =====================================================
    // THÊM DỊCH VỤ
    // =====================================================

}
