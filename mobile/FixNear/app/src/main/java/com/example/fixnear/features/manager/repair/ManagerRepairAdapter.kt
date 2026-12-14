package com.example.fixnear.features.manager.repair

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.fixnear.data.dto.repair.ManagerRepairItem
import com.example.fixnear.databinding.ItemManagerRepairRequestBinding
import com.example.fixnear.features.manager.assignment.*
import com.example.fixnear.features.manager.chat.*
import com.example.fixnear.features.manager.home.*
import com.example.fixnear.features.manager.member.*
import com.example.fixnear.features.manager.schedule.*
import com.example.fixnear.features.manager.service.*
import com.example.fixnear.features.manager.shop.*

class ManagerRepairAdapter(private val onClick: (ManagerRepairItem) -> Unit) :
    RecyclerView.Adapter<ManagerRepairAdapter.Holder>() {

    private val items = mutableListOf<ManagerRepairItem>()

    fun submitItems(data: List<ManagerRepairItem>) {
        items.clear()
        items.addAll(data)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding =
            ItemManagerRepairRequestBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false,
            )

        return Holder(binding)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = items[position]
        val b = holder.binding

        b.tvRequestId.text = "Yêu cầu #${item.repairRequestId}"

        b.tvCustomerName.text = item.customerName.ifBlank { "Khách hàng chưa xác định" }

        b.tvIssueDescription.text = item.description.ifBlank { "Chưa có mô tả" }

        b.tvStatus.text = item.statusLabel
        b.tvCreatedAt.text = item.createdAt

        b.root.setOnClickListener { onClick(item) }
    }

    override fun getItemCount(): Int = items.size

    class Holder(val binding: ItemManagerRepairRequestBinding) :
        RecyclerView.ViewHolder(binding.root)
}
