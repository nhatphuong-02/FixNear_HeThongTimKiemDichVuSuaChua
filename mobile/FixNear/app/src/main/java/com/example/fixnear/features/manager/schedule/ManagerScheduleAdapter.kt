package com.example.fixnear.features.manager.schedule

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.fixnear.data.dto.schedule.ManagerScheduleItem
import com.example.fixnear.databinding.ItemManagerScheduleBinding
import com.example.fixnear.features.manager.assignment.*
import com.example.fixnear.features.manager.chat.*
import com.example.fixnear.features.manager.home.*
import com.example.fixnear.features.manager.member.*
import com.example.fixnear.features.manager.repair.*
import com.example.fixnear.features.manager.service.*
import com.example.fixnear.features.manager.shop.*

class ManagerScheduleAdapter(private val onClick: (ManagerScheduleItem) -> Unit) :
    RecyclerView.Adapter<ManagerScheduleAdapter.Holder>() {

    private val items = mutableListOf<ManagerScheduleItem>()

    fun submitItems(data: List<ManagerScheduleItem>) {
        items.clear()
        items.addAll(data)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        return Holder(
            ItemManagerScheduleBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        )
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = items[position]
        val b = holder.binding

        b.tvScheduleId.text = "Lịch sửa chữa"

        b.tvStatus.text =
            if (item.status in listOf("1", "Scheduled")) {
                if (item.isCustomerConfirmed) "Đã xác nhận" else "Chờ khách xác nhận"
            } else
                com.example.fixnear.features.customer.schedule.ScheduleDisplay.status(item.status)

        b.tvTime.text =
            "Bắt đầu: " +
                com.example.fixnear.features.customer.schedule.ScheduleDisplay.time(
                    item.startTime
                ) +
                "\nKết thúc: " +
                com.example.fixnear.features.customer.schedule.ScheduleDisplay.time(item.endTime)

        b.tvTechnician.text =
            "Kỹ thuật viên: " + item.technicianName.ifBlank { "Chưa có thông tin" }

        b.tvCustomer.text = "Khách hàng: " + item.customerName.ifBlank { "Chưa có thông tin" }

        b.tvDescription.text = item.description.ifBlank { "Không có mô tả công việc" }

        b.root.setOnClickListener { onClick(item) }
    }

    override fun getItemCount(): Int = items.size

    class Holder(val binding: ItemManagerScheduleBinding) : RecyclerView.ViewHolder(binding.root)
}
