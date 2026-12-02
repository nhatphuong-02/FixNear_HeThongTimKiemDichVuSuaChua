package com.example.fixnear.ui.account

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.fixnear.R
import com.example.fixnear.data.model.technician.TechnicianSchedule
import com.google.android.material.button.MaterialButton
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class TechnicianScheduleAdapter(
    private val onDetailClick: (TechnicianSchedule) -> Unit
) : RecyclerView.Adapter<TechnicianScheduleAdapter.ScheduleViewHolder>() {

    private val items = mutableListOf<TechnicianSchedule>()

    fun submitList(newItems: List<TechnicianSchedule>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    inner class ScheduleViewHolder(
        itemView: View
    ) : RecyclerView.ViewHolder(itemView) {

        private val tvTime: TextView =
            itemView.findViewById(R.id.tvScheduleTime)

        private val tvStatus: TextView =
            itemView.findViewById(R.id.tvScheduleStatus)

        private val tvRequestId: TextView =
            itemView.findViewById(R.id.tvScheduleRequestId)

        private val tvShopName: TextView =
            itemView.findViewById(R.id.tvScheduleShopName)

        private val tvDescription: TextView =
            itemView.findViewById(R.id.tvScheduleDescription)

        private val btnDetail: MaterialButton =
            itemView.findViewById(R.id.btnScheduleDetail)

        fun bind(item: TechnicianSchedule) {

            tvTime.text =
                "${formatTime(item.startTime)} - " +
                        formatTime(item.endTime)

            tvRequestId.text =
                "Yêu cầu #${item.repairRequestId}"

            tvShopName.text = item.shopName.ifBlank {
                "Cửa hàng #${item.shopId}"
            }

            tvDescription.text =
                item.description?.takeIf {
                    it.isNotBlank()
                } ?: "Không có mô tả"

            tvStatus.text = if (item.isCurrent) {
                "Lịch hiện tại"
            } else {
                "Lịch cũ"
            }

            btnDetail.setOnClickListener {
                onDetailClick(item)
            }
        }
    }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): ScheduleViewHolder {

        val view = LayoutInflater.from(parent.context)
            .inflate(
                R.layout.item_technician_schedule,
                parent,
                false
            )

        return ScheduleViewHolder(view)
    }

    override fun onBindViewHolder(
        holder: ScheduleViewHolder,
        position: Int
    ) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    companion object {

        fun parseServerDate(value: String): Date? {

            val match = Regex(
                """^(\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2})(?:\.\d+)?(Z|[+-]\d{2}:\d{2})?$"""
            ).matchEntire(value.trim()) ?: return null

            val datePart = match.groupValues[1]
            val offset = match.groupValues[2]

            return try {

                val pattern = if (offset.isNotEmpty()) {
                    "yyyy-MM-dd'T'HH:mm:ssXXX"
                } else {
                    "yyyy-MM-dd'T'HH:mm:ss"
                }

                SimpleDateFormat(
                    pattern,
                    Locale.US
                ).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                    isLenient = false
                }.parse(datePart + offset)

            } catch (_: Exception) {
                null
            }
        }

        private fun formatTime(value: String): String {

            val date = parseServerDate(value)
                ?: return value

            return SimpleDateFormat(
                "HH:mm dd/MM",
                Locale("vi", "VN")
            ).apply {

                timeZone = TimeZone.getTimeZone(
                    "Asia/Ho_Chi_Minh"
                )

            }.format(date)
        }
    }
}