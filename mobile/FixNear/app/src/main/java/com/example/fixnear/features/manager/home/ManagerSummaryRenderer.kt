package com.example.fixnear.features.manager.home

import android.graphics.Color
import android.graphics.Typeface
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.example.fixnear.data.payload.manager.*
import com.example.fixnear.databinding.ActivityManagerHomeBinding
import com.example.fixnear.features.technician.assignment.logic.repairStatusLabel
import com.google.gson.JsonObject

internal class ManagerSummaryRenderer(
    private val binding: ActivityManagerHomeBinding,
    private val openRepairDetail: (Int) -> Unit,
) {
    private val ACTIVE = Color.parseColor("#D8975B")

    fun findCountView(card: View): TextView? {
        return collectTextViews(card).firstOrNull { tv ->
            val text = tv.text.toString().trim()

            text == "—" || text == "–" || text == "-"
        }
    }

    fun updateCountView(textView: TextView?, value: Int) {
        textView ?: return

        textView.text = value.toString()
        textView.setTextColor(ACTIVE)
        textView.setTypeface(null, Typeface.BOLD)
    }

    fun collectTextViews(parent: View): List<TextView> {
        val result = mutableListOf<TextView>()

        fun visit(view: View) {
            if (view is TextView) {
                result.add(view)
            }

            if (view is ViewGroup) {
                for (i in 0 until view.childCount) {
                    visit(view.getChildAt(i))
                }
            }
        }

        visit(parent)
        return result
    }

    // ============================================
    // HOẠT ĐỘNG GẦN ĐÂY
    // ============================================

    fun updateRecentActivity(items: List<JsonObject>) {
        val allViews = collectTextViews(binding.pageHome)

        val title =
            allViews.firstOrNull {
                it.tag == "fixnear_recent_title" ||
                    it.text.toString().contains("Chưa có dữ liệu hoạt động", ignoreCase = true) ||
                    it.text.toString().contains("Chưa có yêu cầu sửa chữa", ignoreCase = true)
            }

        val subtitle =
            allViews.firstOrNull {
                it.tag == "fixnear_recent_subtitle" ||
                    it.text.toString().contains("Danh sách yêu cầu sẽ", ignoreCase = true) ||
                    it.text.toString().contains("Các yêu cầu mới sẽ", ignoreCase = true)
            }

        if (items.isEmpty()) {

            title?.apply {
                text = "Chưa có yêu cầu sửa chữa"
                tag = "fixnear_recent_title"
            }

            subtitle?.apply {
                text = "Các yêu cầu mới sẽ xuất hiện ở đây."
                tag = "fixnear_recent_subtitle"
            }

            return
        }

        val latest =
            items.maxWithOrNull(
                compareBy<JsonObject> { it.textValue("createdAt", "requestedAt") }
                    .thenBy { it.intValue("repairRequestId", "id") }
            ) ?: return

        val id = latest.intValue("repairRequestId", "id")

        val status = latest.intValue("status", "repairStatus")

        val description = latest.textValue("description", "issueDescription")

        title?.apply {
            text = "Yêu cầu #$id • ${repairStatusLabel(status)}"
            tag = "fixnear_recent_title"
        }

        subtitle?.apply {
            text = description.ifBlank { "Nhấn để xem chi tiết yêu cầu." }.take(110)

            tag = "fixnear_recent_subtitle"
        }

        val recentCard = title?.parent as? ViewGroup

        recentCard?.setOnClickListener { openRepairDetail(id) }
    }
}
