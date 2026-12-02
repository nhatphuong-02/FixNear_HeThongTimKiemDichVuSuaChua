package com.example.fixnear.ui.notification

import android.graphics.Typeface
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.fixnear.R
import com.example.fixnear.ui.assignment.TechnicianNotification
import com.google.android.material.card.MaterialCardView

class TechnicianNotificationAdapter(
    private val onItemClick: (TechnicianNotification) -> Unit
) : RecyclerView.Adapter<
        TechnicianNotificationAdapter.NotificationViewHolder>() {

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

    class NotificationViewHolder(
        itemView: View
    ) : RecyclerView.ViewHolder(itemView) {

        val card: MaterialCardView =
            itemView.findViewById(R.id.cardNotification)

        val tvTitle: TextView =
            itemView.findViewById(R.id.tvNotificationTitle)

        val tvBody: TextView =
            itemView.findViewById(R.id.tvNotificationBody)

        val tvTime: TextView =
            itemView.findViewById(R.id.tvNotificationTime)

        val tvReadStatus: TextView =
            itemView.findViewById(R.id.tvNotificationReadStatus)

        val viewUnread: View =
            itemView.findViewById(R.id.viewNotificationUnread)
    }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): NotificationViewHolder {

        val view = LayoutInflater
            .from(parent.context)
            .inflate(
                R.layout.item_technician_notification,
                parent,
                false
            )

        return NotificationViewHolder(view)
    }

    override fun getItemCount(): Int {
        return items.size
    }

    // =====================================
    // HIEN THI THONG BAO
    // =====================================

    override fun onBindViewHolder(
        holder: NotificationViewHolder,
        position: Int
    ) {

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

        holder.tvTime.text =
            formatDate(notification.createdAt)

        // =====================================
        // PHAN BIET DA DOC VA CHUA DOC
        // =====================================

        if (notification.isRead) {

            holder.tvReadStatus.text = "Đã đọc"

            holder.tvReadStatus.setTextColor(
                ContextCompat.getColor(
                    context,
                    R.color.text_secondary_card
                )
            )

            holder.card.strokeColor =
                ContextCompat.getColor(
                    context,
                    R.color.border_card
                )

            holder.tvTitle.setTypeface(
                null,
                Typeface.NORMAL
            )

            holder.viewUnread.visibility = View.GONE

        } else {

            holder.tvReadStatus.text = "Chưa đọc"

            holder.tvReadStatus.setTextColor(
                ContextCompat.getColor(
                    context,
                    R.color.accent_gold
                )
            )

            holder.card.strokeColor =
                ContextCompat.getColor(
                    context,
                    R.color.accent_gold
                )

            holder.tvTitle.setTypeface(
                null,
                Typeface.BOLD
            )

            holder.viewUnread.visibility = View.VISIBLE
        }

        // =====================================
        // BAM VAO THONG BAO
        // =====================================

        holder.card.setOnClickListener {
            onItemClick(notification)
        }
    }

    // =====================================
    // DINH DANG THOI GIAN
    // =====================================

    private fun formatDate(value: String?): String {

        if (value.isNullOrBlank()) return "--"

        val parts = value.take(10).split("-")

        if (parts.size != 3) return value

        val date =
            "${parts[2]}/${parts[1]}/${parts[0]}"

        val time = value
            .substringAfter("T", "")
            .take(5)

        return if (time.isNotBlank()) {
            "$date $time"
        } else {
            date
        }
    }
}