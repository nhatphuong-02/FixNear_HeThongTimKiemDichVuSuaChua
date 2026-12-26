package com.example.fixnear.core.ui

import android.content.res.ColorStateList
import android.graphics.Typeface
import android.widget.LinearLayout
import com.example.fixnear.R
import com.google.android.material.button.MaterialButton

/** Hai trang cùng nghiệp vụ; chỉ tô tab đang chọn và giữ vùng chạm tối thiểu 48dp. */
class SectionTabs(screen: FeatureScreen, titles: List<String>, private val changed: (Int) -> Unit) {
    private val buttons =
        titles.map { title ->
            MaterialButton(screen).apply {
                text = title
                textSize = 14f
                isAllCaps = false
                minWidth = 0
                minimumWidth = 0
                insetTop = 0
                insetBottom = 0
                cornerRadius = screen.dp(14)
            }
        }
    var selected = 0
        private set

    init {
        val row =
            LinearLayout(screen).apply {
                background = screen.getDrawable(R.drawable.fixnear_input_dark)
                setPadding(screen.dp(4), screen.dp(4), screen.dp(4), screen.dp(4))
            }
        buttons.forEachIndexed { i, button ->
            row.addView(button, LinearLayout.LayoutParams(0, screen.dp(48), 1f))
            button.setOnClickListener { select(i) }
        }
        screen.content.addView(row, screen.spaced())
        render()
    }

    fun select(index: Int) {
        if (index == selected) return
        selected = index
        render()
        changed(index)
    }

    private fun render() {
        buttons.forEachIndexed { i, button ->
            val active = i == selected
            // Material state styles must not enlarge the selected label.
            androidx.core.widget.TextViewCompat.setAutoSizeTextTypeWithDefaults(button, 0)
            button.textSize = 14f
            button.maxLines = 1
            button.ellipsize = android.text.TextUtils.TruncateAt.END
            button.isSelected = active
            button.backgroundTintList =
                ColorStateList.valueOf(
                    if (active) 0xFF514034.toInt() else android.graphics.Color.TRANSPARENT
                )
            button.setTextColor(if (active) 0xFFD8975B.toInt() else 0xFFE9D9CD.toInt())
            button.typeface =
                Typeface.create("sans-serif", if (active) Typeface.BOLD else Typeface.NORMAL)
        }
    }
}
