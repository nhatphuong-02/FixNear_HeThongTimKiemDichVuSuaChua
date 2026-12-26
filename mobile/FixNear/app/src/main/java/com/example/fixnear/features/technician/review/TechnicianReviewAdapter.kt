package com.example.fixnear.features.technician.review

import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.fixnear.data.dto.review.ShopReview
import com.example.fixnear.databinding.ItemTechnicianReviewBinding

class TechnicianReviewAdapter : RecyclerView.Adapter<TechnicianReviewAdapter.ReviewViewHolder>() {

    private val items = mutableListOf<ShopReview>()

    fun submitReviews(reviews: List<ShopReview>, append: Boolean = false) {
        if (!append) {
            items.clear()
        }

        items.addAll(reviews)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ReviewViewHolder {

        val view =
            ItemTechnicianReviewBinding.inflate(LayoutInflater.from(parent.context), parent, false)

        return ReviewViewHolder(view)
    }

    override fun onBindViewHolder(holder: ReviewViewHolder, position: Int) {
        val item = items[position]

        // TEN KHACH HANG
        holder.tvCustomer.text = "Khách hàng"

        // NGAY DANH GIA
        holder.tvDate.text = formatReviewDate(item.createdAt)

        // SO SAO DANH GIA
        val rating = item.rating.coerceIn(0, 5)

        holder.tvStars.text = "★".repeat(rating) + "☆".repeat(5 - rating)

        // NOI DUNG NHAN XET
        holder.tvComment.text =
            item.comment?.takeIf { it.isNotBlank() } ?: "Khách hàng không để lại nhận xét."

        // =====================================
        // ANH DANH GIA
        // =====================================

        val images =
            item.images
                .sortedBy { it.displayOrder }
                .mapNotNull { it.imageUrl?.takeIf { url -> url.isNotBlank() } }
                .distinct()

        val firstImage = images.firstOrNull()

        if (firstImage != null) {

            holder.imgReview.visibility = View.VISIBLE

            Glide.with(holder.itemView).load(firstImage).centerCrop().into(holder.imgReview)

            val openImages =
                View.OnClickListener {
                    val context = holder.itemView.context

                    val intent =
                        Intent(context, TechnicianReviewImagesActivity::class.java).apply {
                            putStringArrayListExtra("imageUrls", ArrayList(images))

                            putExtra("startPosition", 0)
                        }

                    context.startActivity(intent)
                }

            holder.imgReview.setOnClickListener(openImages)

            holder.tvImagesCount.setOnClickListener(openImages)

            holder.imgReview.contentDescription = "Xem ${images.size} ảnh đánh giá"
        } else {

            Glide.with(holder.itemView).clear(holder.imgReview)

            holder.imgReview.visibility = View.GONE

            holder.imgReview.setOnClickListener(null)

            holder.tvImagesCount.setOnClickListener(null)
        }

        // HIEN THI SO ANH

        val remainingImages = images.size - 1

        holder.tvImagesCount.visibility =
            if (remainingImages > 0) {
                View.VISIBLE
            } else {
                View.GONE
            }

        holder.tvImagesCount.text =
            if (remainingImages > 0) {
                "+$remainingImages ảnh khác"
            } else {
                ""
            }
    } // Ket thuc onBindViewHolder

    override fun onViewRecycled(holder: ReviewViewHolder) {

        Glide.with(holder.itemView).clear(holder.imgReview)

        holder.imgReview.setOnClickListener(null)

        holder.tvImagesCount.setOnClickListener(null)

        super.onViewRecycled(holder)
    }

    override fun getItemCount(): Int = items.size

    // Ho tro Android API 24 tro len
    private fun formatReviewDate(dateString: String): String {

        val date = dateString.substringBefore("T").take(10)

        val parts = date.split("-")

        return if (parts.size == 3) {

            val year = parts[0]
            val month = parts[1]
            val day = parts[2]

            "$day/$month/$year"
        } else {

            dateString.take(10)
        }
    }

    class ReviewViewHolder(private val binding: ItemTechnicianReviewBinding) :
        RecyclerView.ViewHolder(binding.root) {

        val tvCustomer: TextView = binding.tvTechnicianReviewCustomer

        val tvDate: TextView = binding.tvTechnicianReviewDate

        val tvStars: TextView = binding.tvTechnicianReviewStars

        val tvComment: TextView = binding.tvTechnicianReviewComment

        val imgReview: ImageView = binding.imgTechnicianReview

        val tvImagesCount: TextView = binding.tvTechnicianReviewImagesCount
    }
}
