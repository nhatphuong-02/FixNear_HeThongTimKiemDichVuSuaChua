package com.example.fixnear.features.technician.notification

import android.graphics.Typeface
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.fixnear.R
import com.example.fixnear.data.dto.notification.TechnicianNotification
import com.example.fixnear.databinding.ItemTechnicianNotificationBinding
import com.example.fixnear.features.shared.chat.ChatUi
import com.google.android.material.card.MaterialCardView

class TechnicianNotificationAdapter(private val onItemClick: (TechnicianNotification) -> Unit) :
    RecyclerView.Adapter<TechnicianNotificationAdapter.NotificationViewHolder>() {

    private val items = mutableListOf<TechnicianNotification>()

    // =====================================
    // CAP NHAT DANH SACH
    // =====================================

    fun submitList(newItems: List<TechnicianNotification>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    // =====================================
    // VIEW HOLDER
    // =====================================

    class NotificationViewHolder(private val binding: ItemTechnicianNotificationBinding) :
        RecyclerView.ViewHolder(binding.root) {

        val card: MaterialCardView = binding.root

        val tvTitle: TextView = binding.tvNotificationTitle

        val tvBody: TextView = binding.tvNotificationBody

        val tvTime: TextView = binding.tvNotificationTime

        val tvReadStatus: TextView = binding.tvNotificationReadStatus

        val viewUnread: View = binding.viewNotificationUnread
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): NotificationViewHolder {

        val view =
            ItemTechnicianNotificationBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false,
            )

        return NotificationViewHolder(view)
    }

    override fun getItemCount(): Int {
        return items.size
    }

    // =====================================
    // HIEN THI THONG BAO
    // =====================================

    override fun onBindViewHolder(holder: NotificationViewHolder, position: Int) {

        val notification = items[position]
        val context = holder.itemView.context

        holder.tvTitle.text = notification.title

        holder.tvBody.text = notification.body.orEmpty()

        holder.tvBody.visibility =
            if (notification.body.isNullOrBlank()) {
                View.GONE
            } else {
                View.VISIBLE
            }

        holder.tvTime.text = formatDate(notification.createdAt)

        // =====================================
        // PHAN BIET DA DOC VA CHUA DOC
        // =====================================

        if (notification.isRead) {

            holder.tvReadStatus.text = "Đã đọc"

            holder.tvReadStatus.setTextColor(
                ContextCompat.getColor(context, R.color.text_secondary_card)
            )

            holder.card.strokeColor = ContextCompat.getColor(context, R.color.border_card)

            holder.tvTitle.setTypeface(null, Typeface.NORMAL)

            holder.viewUnread.visibility = View.GONE
        } else {

            holder.tvReadStatus.text = "Chưa đọc"

            holder.tvReadStatus.setTextColor(ContextCompat.getColor(context, R.color.accent_gold))

            holder.card.strokeColor = ContextCompat.getColor(context, R.color.accent_gold)

            holder.tvTitle.setTypeface(null, Typeface.BOLD)

            holder.viewUnread.visibility = View.VISIBLE
        }

        // =====================================
        // BAM VAO THONG BAO
        // =====================================

        holder.card.setOnClickListener { onItemClick(notification) }
    }

    // =====================================
    // DINH DANG THOI GIAN
    // =====================================

    private fun formatDate(value: String?): String {

        if (value.isNullOrBlank()) return "--"

        return ChatUi.readableDate(value)
    }
}
