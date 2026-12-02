package com.example.fixnear.ui.account

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.fixnear.R
import com.example.fixnear.ui.assignment.TechnicianShopSummary
import com.google.android.material.button.MaterialButton
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class TechnicianMyShopsAdapter(

    private val onContactClick: (TechnicianShopSummary) -> Unit

) : RecyclerView.Adapter<
        TechnicianMyShopsAdapter.ShopViewHolder>() {

    private val shops =
        mutableListOf<TechnicianShopSummary>()

    // =====================================
    // CAP NHAT DANH SACH CUA HANG
    // =====================================

    fun submitList(
        newShops: List<TechnicianShopSummary>
    ) {

        shops.clear()

        shops.addAll(newShops)

        notifyDataSetChanged()
    }

    // =====================================
    // VIEW HOLDER
    // =====================================

    inner class ShopViewHolder(
        itemView: View
    ) : RecyclerView.ViewHolder(itemView) {

        private val imgPlaceholder: ImageView =
            itemView.findViewById(
                R.id.imgShopPlaceholder
            )

        private val imgShopLogo: ImageView =
            itemView.findViewById(
                R.id.imgTechnicianShopLogo
            )

        private val tvShopName: TextView =
            itemView.findViewById(
                R.id.tvTechnicianShopName
            )

        private val tvShopId: TextView =
            itemView.findViewById(
                R.id.tvTechnicianShopId
            )

        private val tvPrimary: TextView =
            itemView.findViewById(
                R.id.tvTechnicianShopPrimary
            )

        private val tvPhone: TextView =
            itemView.findViewById(
                R.id.tvTechnicianShopPhone
            )

        private val tvJoinedAt: TextView =
            itemView.findViewById(
                R.id.tvTechnicianShopJoinedAt
            )

        private val tvStatus: TextView =
            itemView.findViewById(
                R.id.tvTechnicianShopStatus
            )

        private val btnContact: MaterialButton =
            itemView.findViewById(
                R.id.btnContactTechnicianShop
            )

        // =====================================
        // HIEN THI DU LIEU CUA HANG
        // =====================================

        fun bind(shop: TechnicianShopSummary) {

            // Ten cua hang
            tvShopName.text =
                shop.shopName.ifBlank {
                    "Cửa hàng #${shop.shopId}"
                }

            // Ma cua hang
            tvShopId.text =
                "Mã cửa hàng: ${shop.shopId}"

            // Cua hang chinh
            tvPrimary.visibility =
                if (shop.isPrimary) {

                    View.VISIBLE

                } else {

                    View.GONE
                }

            // So dien thoai
            tvPhone.text =
                shop.phone
                    ?.takeIf { it.isNotBlank() }
                    ?: "Chưa cập nhật"

            // Ngay gia nhap
            tvJoinedAt.text =
                formatJoinedAt(shop.joinedAt)

            // Backend da loc quan he hop tac Active
            tvStatus.text =
                "Đang hợp tác"

            // Tam thoi su dung icon mac dinh
            imgShopLogo.setImageDrawable(null)

            imgShopLogo.visibility =
                View.GONE

            imgPlaceholder.visibility =
                View.VISIBLE

            // Kiem tra so dien thoai lien he
            val hasPhone =
                !shop.phone.isNullOrBlank()

            btnContact.isEnabled =
                hasPhone

            btnContact.alpha =
                if (hasPhone) 1f else 0.55f

            btnContact.text =
                if (hasPhone) {

                    "Liên hệ cửa hàng"

                } else {

                    "Chưa có số điện thoại"
                }

            // Xu ly nut lien he
            btnContact.setOnClickListener {

                if (!shop.phone.isNullOrBlank()) {

                    onContactClick(shop)
                }
            }
        }
    }

    // =====================================
    // TAO ITEM RECYCLERVIEW
    // =====================================

    override fun onCreateViewHolder(

        parent: ViewGroup,

        viewType: Int

    ): ShopViewHolder {

        val view = LayoutInflater
            .from(parent.context)
            .inflate(
                R.layout.item_technician_shop,
                parent,
                false
            )

        return ShopViewHolder(view)
    }

    override fun onBindViewHolder(

        holder: ShopViewHolder,

        position: Int

    ) {

        holder.bind(shops[position])
    }

    override fun getItemCount(): Int {

        return shops.size
    }

    // =====================================
    // DINH DANG NGAY GIA NHAP
    // =====================================

    private fun formatJoinedAt(
        value: String?
    ): String {

        if (value.isNullOrBlank()) {

            return "Chưa cập nhật"
        }

        return try {

            val inputFormat = SimpleDateFormat(

                "yyyy-MM-dd'T'HH:mm:ss",

                Locale.US
            )

            inputFormat.timeZone =
                TimeZone.getTimeZone("UTC")

            inputFormat.isLenient =
                false

            val date = inputFormat.parse(
                value.take(19)
            )

            val outputFormat = SimpleDateFormat(

                "dd/MM/yyyy",

                Locale("vi", "VN")
            )

            outputFormat.timeZone =
                TimeZone.getTimeZone(
                    "Asia/Ho_Chi_Minh"
                )

            if (date != null) {

                outputFormat.format(date)

            } else {

                value
            }

        } catch (_: Exception) {

            value
        }
    }
}