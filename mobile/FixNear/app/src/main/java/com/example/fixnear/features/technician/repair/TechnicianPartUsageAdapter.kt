package com.example.fixnear.features.technician.repair

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.fixnear.data.dto.repair.TechnicianPartUsage
import com.example.fixnear.databinding.ItemTechnicianPartUsageBinding
import com.example.fixnear.features.shared.chat.ChatUi
import java.text.NumberFormat
import java.util.Locale

/** Lịch sử chỉ đọc; DiffUtil giữ đúng bản ghi khi tải lại hoặc đổi thứ tự. */
internal class TechnicianPartUsageAdapter :
    ListAdapter<TechnicianPartUsage, TechnicianPartUsageAdapter.Holder>(Diff) {
    private val numbers =
        NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN")).apply {
            maximumFractionDigits = 2
        }

    class Holder(val binding: ItemTechnicianPartUsageBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(
            ItemTechnicianPartUsageBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false,
            )
        )

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = getItem(position)
        with(holder.binding) {
            tvUsagePartName.text = item.partName
            // Mã danh mục linh kiện là mã nghiệp vụ, không phải identity của bản ghi sử dụng.
            tvUsagePartCode.text = "Mã linh kiện: ${item.partCode}"
            tvUsageQuantity.text =
                "Số lượng: ${numbers.format(item.quantity)} ${item.unit.orEmpty()}"
            tvUsageUnitPrice.text = "Đơn giá: ${numbers.format(item.unitPriceAtUsage)} đ"
            tvUsageAmount.text = "Thành tiền: ${numbers.format(item.amount)} đ"
            tvUsageNote.text = "Ghi chú: ${item.note.orEmpty()}"
            tvUsageNote.visibility = if (item.note.isNullOrBlank()) View.GONE else View.VISIBLE
            tvUsageDate.text = "Ghi nhận: ${ChatUi.readableDate(item.createdAt)}"
        }
    }

    private object Diff : DiffUtil.ItemCallback<TechnicianPartUsage>() {
        override fun areItemsTheSame(old: TechnicianPartUsage, new: TechnicianPartUsage) =
            old.repairPartUsageId == new.repairPartUsageId

        override fun areContentsTheSame(old: TechnicianPartUsage, new: TechnicianPartUsage) =
            old == new
    }
}
