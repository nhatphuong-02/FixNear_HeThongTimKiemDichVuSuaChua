package com.example.fixnear.features.customer.repair

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.core.view.ViewCompat
import com.example.fixnear.R

/** Nhóm nội dung thu gọn mặc định, header dùng vector nên không phụ thuộc glyph của máy. */
internal class RepairDetailSections(
    private val context: Context,
    private val parent: LinearLayout,
    private val expanded: MutableSet<String> = linkedSetOf(),
) {
    private fun dp(value: Int) = RepairUi.dp(context, value)

    private fun text(value: String, bold: Boolean = false, size: Float = 14f) =
        TextView(context).apply {
            text = value
            textSize = size
            typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
            setTextColor(context.getColor(R.color.text_primary_card))
            setLineSpacing(dp(3).toFloat(), 1f)
        }

    private fun panel(): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(12), dp(18), dp(12))
            background =
                GradientDrawable().apply {
                    setColor(context.getColor(R.color.card_cream))
                    cornerRadius = dp(20).toFloat()
                }
            this@RepairDetailSections.parent.addView(
                this,
                LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) },
            )
        }

    fun add(title: String, lines: List<String>) =
        body(title) { content ->
            if (lines.isEmpty()) content.addView(text("Chưa có thông tin."))
            lines.forEach { line ->
                content.addView(
                    text(line).apply { setTextIsSelectable(true) },
                    LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) },
                )
            }
        }

    fun body(title: String, populate: (LinearLayout) -> Unit) {
        val panel = panel()
        val header =
            LinearLayout(context).apply {
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = dp(44)
                isClickable = true
                isFocusable = true
            }
        header.addView(text(title, true, 16f), LinearLayout.LayoutParams(0, -2, 1f))
        val arrow =
            ImageView(context).apply {
                setImageResource(R.drawable.ic_profile_chevron)
                rotation = 90f
            }
        header.addView(arrow, LinearLayout.LayoutParams(dp(24), dp(24)))
        panel.addView(header)
        val body =
            LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, 0, 0, dp(8))
            }
        populate(body)
        panel.addView(body)
        fun render() {
            val open = title in expanded
            body.visibility = if (open) View.VISIBLE else View.GONE
            arrow.rotation = if (open) 270f else 90f
            header.contentDescription = (if (open) "Thu gọn " else "Mở ") + title
            ViewCompat.setStateDescription(header, if (open) "Đã mở" else "Đã thu gọn")
        }
        header.setOnClickListener {
            if (!expanded.add(title)) expanded.remove(title)
            render()
        }
        render()
    }

    fun progress(steps: List<RepairProgressStep>) {
        val panel = panel()
        panel.addView(
            text("Tiến trình sửa chữa", true, 18f),
            LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(16) },
        )
        steps.forEachIndexed { index, step ->
            val row = LinearLayout(context).apply { minimumHeight = dp(74) }
            val axis =
                LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                }
            val fill =
                when (step.phase) {
                    "done" -> 0xFF398653.toInt()
                    "current" -> 0xFFD8975B.toInt()
                    "stopped" -> 0xFF9C493B.toInt()
                    else -> 0xFFD3C9C0.toInt()
                }
            val dot =
                TextView(context).apply {
                    text = (index + 1).toString()
                    textSize = 13f
                    gravity = Gravity.CENTER
                    setTextColor(
                        if (step.phase in listOf("done", "stopped")) 0xFFFFFFFF.toInt()
                        else 0xFF251A14.toInt()
                    )
                    background =
                        GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(fill)
                        }
                }
            axis.addView(dot, LinearLayout.LayoutParams(dp(30), dp(30)))
            if (index < steps.lastIndex)
                axis.addView(
                    View(context).apply { setBackgroundColor(fill) },
                    LinearLayout.LayoutParams(dp(2), 0, 1f),
                )
            row.addView(axis, LinearLayout.LayoutParams(dp(32), -1))
            val detail =
                LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(12), 0, 0, dp(18))
                }
            detail.addView(text(step.title, true, 15f))
            val caption =
                when (step.phase) {
                    "done" -> "Đã xong"
                    "current" -> "Hiện tại"
                    "stopped" -> "Đã kết thúc"
                    else -> "Chưa thực hiện"
                }
            detail.addView(
                text(caption, size = 12f).apply {
                    setTextColor(fill.takeIf { step.phase != "pending" } ?: 0xFF806D5F.toInt())
                }
            )
            if (step.timestamp.isNotBlank())
                detail.addView(text(RepairUi.date(step.timestamp), size = 12f))
            row.addView(detail, LinearLayout.LayoutParams(0, -2, 1f))
            panel.addView(row)
        }
    }
}
