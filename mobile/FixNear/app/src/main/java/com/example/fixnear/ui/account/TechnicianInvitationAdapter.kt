package com.example.fixnear.ui.account

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.fixnear.R
import com.example.fixnear.ui.assignment.TechnicianInvitation
import com.example.fixnear.ui.assignment.TechnicianInvitationStatus
import com.google.android.material.button.MaterialButton
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class TechnicianInvitationAdapter(

    private val onAcceptClick: (TechnicianInvitation) -> Unit,

    private val onRejectClick: (TechnicianInvitation) -> Unit

) : RecyclerView.Adapter<
        TechnicianInvitationAdapter.InvitationViewHolder>() {

    private val invitations =
        mutableListOf<TechnicianInvitation>()

    private var processingInvitationId: Int? = null

    // =====================================
    // CAP NHAT DANH SACH
    // =====================================

    fun submitList(
        newInvitations: List<TechnicianInvitation>
    ) {

        invitations.clear()

        invitations.addAll(newInvitations)

        notifyDataSetChanged()
    }

    // =====================================
    // TRANG THAI DANG PHAN HOI
    // =====================================

    fun setProcessingInvitation(
        invitationId: Int?
    ) {

        processingInvitationId = invitationId

        notifyDataSetChanged()
    }

    // =====================================
    // VIEW HOLDER
    // =====================================

    inner class InvitationViewHolder(
        itemView: View
    ) : RecyclerView.ViewHolder(itemView) {

        private val tvShopName: TextView =
            itemView.findViewById(
                R.id.tvInvitationShopName
            )

        private val tvShopId: TextView =
            itemView.findViewById(
                R.id.tvInvitationShopId
            )

        private val tvStatus: TextView =
            itemView.findViewById(
                R.id.tvInvitationStatus
            )

        private val tvInvitationId: TextView =
            itemView.findViewById(
                R.id.tvInvitationId
            )

        private val tvEmail: TextView =
            itemView.findViewById(
                R.id.tvInvitationEmail
            )

        private val tvCreatedAt: TextView =
            itemView.findViewById(
                R.id.tvInvitationCreatedAt
            )

        private val tvExpiresAt: TextView =
            itemView.findViewById(
                R.id.tvInvitationExpiresAt
            )

        private val tvRespondedAt: TextView =
            itemView.findViewById(
                R.id.tvInvitationRespondedAt
            )

        private val layoutRespondedAt: View =
            itemView.findViewById(
                R.id.layoutInvitationRespondedAt
            )

        private val tvStatusMessage: TextView =
            itemView.findViewById(
                R.id.tvInvitationStatusMessage
            )

        private val layoutActions: View =
            itemView.findViewById(
                R.id.layoutInvitationActions
            )

        private val btnAccept: MaterialButton =
            itemView.findViewById(
                R.id.btnAcceptInvitation
            )

        private val btnReject: MaterialButton =
            itemView.findViewById(
                R.id.btnRejectInvitation
            )

        private val progressAction: View =
            itemView.findViewById(
                R.id.progressInvitationAction
            )

        // =====================================
        // HIEN THI THONG TIN LOI MOI
        // =====================================

        fun bind(invitation: TechnicianInvitation) {

            tvShopName.text =
                invitation.shopName.ifBlank {
                    "Cửa hàng #${invitation.shopId}"
                }

            tvShopId.text =
                "Mã cửa hàng: ${invitation.shopId}"

            tvInvitationId.text =
                "Mã lời mời: ${invitation.invitationId}"

            tvEmail.text =
                invitation.email.ifBlank {
                    "Chưa cập nhật"
                }

            tvCreatedAt.text =
                formatDateTime(invitation.createdAt)

            tvExpiresAt.text =
                formatDateTime(invitation.expiresAt)

            val hasRespondedAt =
                !invitation.respondedAt.isNullOrBlank()

            layoutRespondedAt.visibility =
                if (hasRespondedAt) {
                    View.VISIBLE
                } else {
                    View.GONE
                }

            tvRespondedAt.text =
                formatDateTime(invitation.respondedAt)

            // Kiem tra trang thai va thoi han
            val effectiveStatus =
                getEffectiveStatus(invitation)

            bindStatus(effectiveStatus)

            val canRespond =
                canRespond(invitation)

            val isProcessing =
                processingInvitationId ==
                        invitation.invitationId

            val hasProcessingAction =
                processingInvitationId != null

            // Chi hien nut khi loi moi con hop le
            layoutActions.visibility =
                if (canRespond) {
                    View.VISIBLE
                } else {
                    View.GONE
                }

            // Khoa tat ca nut khi dang phan hoi
            btnAccept.isEnabled =
                canRespond && !hasProcessingAction

            btnReject.isEnabled =
                canRespond && !hasProcessingAction

            progressAction.visibility =
                if (isProcessing) {
                    View.VISIBLE
                } else {
                    View.GONE
                }

            // Xu ly chap nhan
            btnAccept.setOnClickListener {

                if (processingInvitationId == null &&
                    canRespond(invitation)
                ) {

                    onAcceptClick(invitation)

                } else {

                    notifyDataSetChanged()
                }
            }

            // Xu ly tu choi
            btnReject.setOnClickListener {

                if (processingInvitationId == null &&
                    canRespond(invitation)
                ) {

                    onRejectClick(invitation)

                } else {

                    notifyDataSetChanged()
                }
            }
        }

        // =====================================
        // HIEN THI TRANG THAI
        // =====================================

        private fun bindStatus(status: Int) {

            tvStatusMessage.visibility =
                View.VISIBLE

            when (status) {

                TechnicianInvitationStatus.PENDING -> {

                    tvStatus.text =
                        "Chờ phản hồi"

                    tvStatus.setTextColor(
                        getColor(R.color.accent_gold_dark)
                    )

                    tvStatusMessage.text =
                        "Cửa hàng đang chờ bạn phản hồi " +
                                "lời mời hợp tác."
                }

                TechnicianInvitationStatus.ACCEPTED -> {

                    tvStatus.text =
                        "Đã chấp nhận"

                    tvStatus.setTextColor(
                        getColor(R.color.status_completed)
                    )

                    tvStatusMessage.text =
                        "Bạn đã chấp nhận lời mời " +
                                "hợp tác với cửa hàng."
                }

                TechnicianInvitationStatus.REJECTED -> {

                    tvStatus.text =
                        "Đã từ chối"

                    tvStatus.setTextColor(
                        Color.parseColor("#B91C1C")
                    )

                    tvStatusMessage.text =
                        "Bạn đã từ chối lời mời hợp tác này."
                }

                TechnicianInvitationStatus.EXPIRED -> {

                    tvStatus.text =
                        "Đã hết hạn"

                    tvStatus.setTextColor(
                        getColor(R.color.text_secondary_card)
                    )

                    tvStatusMessage.text =
                        "Lời mời đã quá thời hạn phản hồi."
                }

                TechnicianInvitationStatus.CANCELLED -> {

                    tvStatus.text =
                        "Đã hủy"

                    tvStatus.setTextColor(
                        getColor(R.color.text_secondary_card)
                    )

                    tvStatusMessage.text =
                        "Lời mời hợp tác đã bị hủy."
                }

                else -> {

                    tvStatus.text =
                        "Không xác định"

                    tvStatus.setTextColor(
                        getColor(R.color.text_secondary_card)
                    )

                    tvStatusMessage.text =
                        "Không thể xác định trạng thái lời mời."
                }
            }
        }

        private fun getColor(colorRes: Int): Int {

            return ContextCompat.getColor(
                itemView.context,
                colorRes
            )
        }
    }

    // =====================================
    // RECYCLERVIEW
    // =====================================

    override fun onCreateViewHolder(

        parent: ViewGroup,

        viewType: Int

    ): InvitationViewHolder {

        val view = LayoutInflater
            .from(parent.context)
            .inflate(
                R.layout.item_technician_invitation,
                parent,
                false
            )

        return InvitationViewHolder(view)
    }

    override fun onBindViewHolder(

        holder: InvitationViewHolder,

        position: Int

    ) {

        holder.bind(invitations[position])
    }

    override fun getItemCount(): Int {

        return invitations.size
    }

    // =====================================
    // HAM DUNG CHUNG VOI ACTIVITY
    // =====================================

    companion object {

        // Kiem tra trang thai thuc te de hien thi
        fun getEffectiveStatus(
            invitation: TechnicianInvitation
        ): Int {

            if (invitation.status ==
                TechnicianInvitationStatus.PENDING
            ) {

                val expiresAt =
                    parseServerDate(invitation.expiresAt)

                if (expiresAt != null &&
                    expiresAt.time <= System.currentTimeMillis()
                ) {

                    return TechnicianInvitationStatus.EXPIRED
                }
            }

            return invitation.status
        }

        // Kiem tra co duoc phep phan hoi
        fun canRespond(
            invitation: TechnicianInvitation
        ): Boolean {

            if (invitation.status !=
                TechnicianInvitationStatus.PENDING
            ) {

                return false
            }

            val expiresAt =
                parseServerDate(invitation.expiresAt)
                    ?: return false

            return expiresAt.time >
                    System.currentTimeMillis()
        }

        // =====================================
        // CHUYEN DOI THOI GIAN BACKEND
        // =====================================

        private fun parseServerDate(
            value: String?
        ): Date? {

            if (value.isNullOrBlank()) {

                return null
            }

            val normalized = value.trim()

            val match = Regex(
                """^(\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2})(?:\.\d+)?(Z|[+-]\d{2}:\d{2})?$"""
            ).matchEntire(normalized)
                ?: return null

            val datePart =
                match.groupValues[1]

            val offset =
                match.groupValues[2]

            return try {

                val hasOffset =
                    offset.isNotEmpty()

                val inputFormat = SimpleDateFormat(

                    if (hasOffset) {
                        "yyyy-MM-dd'T'HH:mm:ssXXX"
                    } else {
                        "yyyy-MM-dd'T'HH:mm:ss"
                    },

                    Locale.US
                )

                inputFormat.timeZone =
                    TimeZone.getTimeZone("UTC")

                inputFormat.isLenient = false

                inputFormat.parse(
                    datePart + offset
                )

            } catch (_: Exception) {

                null
            }
        }

        // =====================================
        // DINH DANG THOI GIAN VIET NAM
        // =====================================

        fun formatDateTime(
            value: String?
        ): String {

            if (value.isNullOrBlank()) {

                return "Chưa cập nhật"
            }

            val date =
                parseServerDate(value)
                    ?: return value

            return try {

                val outputFormat = SimpleDateFormat(

                    "dd/MM/yyyy - HH:mm",

                    Locale("vi", "VN")
                )

                outputFormat.timeZone =
                    TimeZone.getTimeZone(
                        "Asia/Ho_Chi_Minh"
                    )

                outputFormat.format(date)

            } catch (_: Exception) {

                value
            }
        }
    }
}