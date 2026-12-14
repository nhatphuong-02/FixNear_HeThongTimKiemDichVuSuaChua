package com.example.fixnear.features.technician.schedule

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.fixnear.data.dto.schedule.TechnicianSchedule
import com.example.fixnear.databinding.ItemTechnicianScheduleBinding
import com.example.fixnear.features.technician.account.*
import com.example.fixnear.features.technician.help.*
import com.example.fixnear.features.technician.invitation.*
import com.example.fixnear.features.technician.profile.*
import com.example.fixnear.features.technician.security.*
import com.example.fixnear.features.technician.shop.*
import com.google.android.material.button.MaterialButton
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class TechnicianScheduleAdapter(private val onDetailClick: (TechnicianSchedule) -> Unit) :
    RecyclerView.Adapter<TechnicianScheduleAdapter.ScheduleViewHolder>() {

    private val items = mutableListOf<TechnicianSchedule>()

    fun submitList(newItems: List<TechnicianSchedule>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    inner class ScheduleViewHolder(private val binding: ItemTechnicianScheduleBinding) :
        RecyclerView.ViewHolder(binding.root) {

        private val tvTime: TextView = binding.tvScheduleTime

        private val tvStatus: TextView = binding.tvScheduleStatus

        private val tvRequestId: TextView = binding.tvScheduleRequestId

        private val tvShopName: TextView = binding.tvScheduleShopName

        private val tvDescription: TextView = binding.tvScheduleDescription

        private val btnDetail: MaterialButton = binding.btnScheduleDetail

        fun bind(item: TechnicianSchedule) {

            tvTime.text = "${formatTime(item.startTime)} - " + formatTime(item.endTime)

            tvRequestId.text = "Yêu cầu #${item.repairRequestId}"

            tvShopName.text = item.shopName.ifBlank { "Cửa hàng #${item.shopId}" }

            tvDescription.text = item.description?.takeIf { it.isNotBlank() } ?: "Không có mô tả"

            tvStatus.text =
                if (item.isCurrent) {
                    "Lịch hiện tại"
                } else {
                    "Lịch cũ"
                }

            btnDetail.setOnClickListener { onDetailClick(item) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ScheduleViewHolder {

        val view =
            ItemTechnicianScheduleBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false,
            )

        return ScheduleViewHolder(view)
    }

    override fun onBindViewHolder(holder: ScheduleViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    companion object {

        fun parseServerDate(value: String): Date? {

            val match =
                Regex("""^(\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2})(?:\.\d+)?(Z|[+-]\d{2}:\d{2})?$""")
                    .matchEntire(value.trim()) ?: return null

            val datePart = match.groupValues[1]
            val offset = match.groupValues[2]

            return try {

                val pattern =
                    if (offset.isNotEmpty()) {
                        "yyyy-MM-dd'T'HH:mm:ssXXX"
                    } else {
                        "yyyy-MM-dd'T'HH:mm:ss"
                    }

                SimpleDateFormat(pattern, Locale.US)
                    .apply {
                        timeZone = TimeZone.getTimeZone("UTC")
                        isLenient = false
                    }
                    .parse(datePart + offset)
            } catch (_: Exception) {
                null
            }
        }

        private fun formatTime(value: String): String {

            val date = parseServerDate(value) ?: return value

            return SimpleDateFormat("HH:mm dd/MM", Locale("vi", "VN"))
                .apply { timeZone = TimeZone.getTimeZone("Asia/Ho_Chi_Minh") }
                .format(date)
        }
    }
}
