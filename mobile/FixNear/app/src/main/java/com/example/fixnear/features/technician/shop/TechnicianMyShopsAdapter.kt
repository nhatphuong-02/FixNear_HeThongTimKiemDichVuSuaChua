package com.example.fixnear.features.technician.shop

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.fixnear.data.dto.shop.TechnicianShopSummary
import com.example.fixnear.databinding.ItemTechnicianShopBinding
import com.example.fixnear.features.technician.account.*
import com.example.fixnear.features.technician.help.*
import com.example.fixnear.features.technician.invitation.*
import com.example.fixnear.features.technician.profile.*
import com.example.fixnear.features.technician.schedule.*
import com.example.fixnear.features.technician.security.*
import com.google.android.material.button.MaterialButton
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class TechnicianMyShopsAdapter(private val onContactClick: (TechnicianShopSummary) -> Unit) :
    RecyclerView.Adapter<TechnicianMyShopsAdapter.ShopViewHolder>() {

    private val shops = mutableListOf<TechnicianShopSummary>()

    // =====================================
    // CAP NHAT DANH SACH CUA HANG
    // =====================================

    fun submitList(newShops: List<TechnicianShopSummary>) {

        shops.clear()

        shops.addAll(newShops)

        notifyDataSetChanged()
    }

    // =====================================
    // VIEW HOLDER
    // =====================================

    inner class ShopViewHolder(private val binding: ItemTechnicianShopBinding) :
        RecyclerView.ViewHolder(binding.root) {

        private val imgPlaceholder: ImageView = binding.imgShopPlaceholder

        private val imgShopLogo: ImageView = binding.imgTechnicianShopLogo

        private val tvShopName: TextView = binding.tvTechnicianShopName

        private val tvShopId: TextView = binding.tvTechnicianShopId

        private val tvPrimary: TextView = binding.tvTechnicianShopPrimary

        private val tvPhone: TextView = binding.tvTechnicianShopPhone

        private val tvJoinedAt: TextView = binding.tvTechnicianShopJoinedAt

        private val tvStatus: TextView = binding.tvTechnicianShopStatus

        private val btnContact: MaterialButton = binding.btnContactTechnicianShop

        // =====================================
        // HIEN THI DU LIEU CUA HANG
        // =====================================

        fun bind(shop: TechnicianShopSummary) {

            // Ten cua hang
            tvShopName.text = shop.shopName.ifBlank { "Cửa hàng #${shop.shopId}" }

            // Ma cua hang
            tvShopId.text = "Mã cửa hàng: ${shop.shopId}"

            // Cua hang chinh
            tvPrimary.visibility =
                if (shop.isPrimary) {

                    View.VISIBLE
                } else {

                    View.GONE
                }

            // So dien thoai
            tvPhone.text = shop.phone?.takeIf { it.isNotBlank() } ?: "Chưa cập nhật"

            // Ngay gia nhap
            tvJoinedAt.text = formatJoinedAt(shop.joinedAt)

            // Backend da loc quan he hop tac Active
            tvStatus.text = "Đang hợp tác"

            // Tam thoi su dung icon mac dinh
            imgShopLogo.setImageDrawable(null)

            imgShopLogo.visibility = View.GONE

            imgPlaceholder.visibility = View.VISIBLE

            // Kiem tra so dien thoai lien he
            val hasPhone = !shop.phone.isNullOrBlank()

            btnContact.isEnabled = hasPhone

            btnContact.alpha = if (hasPhone) 1f else 0.55f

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

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ShopViewHolder {

        val view =
            ItemTechnicianShopBinding.inflate(LayoutInflater.from(parent.context), parent, false)

        return ShopViewHolder(view)
    }

    override fun onBindViewHolder(holder: ShopViewHolder, position: Int) {

        holder.bind(shops[position])
    }

    override fun getItemCount(): Int {

        return shops.size
    }

    // =====================================
    // DINH DANG NGAY GIA NHAP
    // =====================================

    private fun formatJoinedAt(value: String?): String {

        if (value.isNullOrBlank()) {

            return "Chưa cập nhật"
        }

        return try {

            val inputFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)

            inputFormat.timeZone = TimeZone.getTimeZone("UTC")

            inputFormat.isLenient = false

            val date = inputFormat.parse(value.take(19))

            val outputFormat = SimpleDateFormat("dd/MM/yyyy", Locale("vi", "VN"))

            outputFormat.timeZone = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")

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
