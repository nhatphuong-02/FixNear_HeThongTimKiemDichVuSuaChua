package com.example.fixnear.features.customer.review

import android.os.Bundle
import android.widget.LinearLayout
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.core.ui.FeatureScreen
import com.example.fixnear.features.shared.warranty.time

/** Đánh giá đã gửi của chính khách hàng; không hiển thị ID hay cho gửi trùng lần nữa. */
class MyReviewsActivity : FeatureScreen() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        heading("Đánh giá của tôi", "Các đánh giá bạn đã gửi và phản hồi từ cửa hàng.")
        val repair = intent.getIntExtra("REPAIR_REQUEST_ID", 0).takeIf { it > 0 }
        val rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(rows)
        fun load() {
            request({
                val api = RetrofitClient.customerBillingReviewApi
                val first = api.myReviews(repair)
                if (!first.isSuccessful) return@request first
                val page = first.body() ?: return@request first
                val all = page.data.toMutableList()
                var next = 2
                while (all.size < page.total) {
                    val response = api.myReviews(repair, next++)
                    if (!response.isSuccessful) return@request response
                    val values = response.body()?.data.orEmpty()
                    if (values.isEmpty()) break
                    all.addAll(values)
                }
                retrofit2.Response.success(page.copy(data = all))
            }) { result ->
                rows.removeAllViews()
                state.text =
                    if (result.data.isEmpty()) "Bạn chưa có đánh giá nào."
                    else "Đã gửi " + result.total + " đánh giá"
                result.data.forEach { review ->
                    val panel = card(rows)
                    cardText(
                        panel,
                        if (review.reviewType == 2) review.technicianName ?: "Kỹ thuật viên"
                        else review.shopName,
                        (if (review.reviewType == 2) "Đánh giá kỹ thuật viên"
                        else "Đánh giá cửa hàng") + " · " + review.rating + "/5 sao",
                    )
                    if (review.serviceNames.isNotEmpty())
                        cardText(panel, "Dịch vụ sửa chữa", review.serviceNames.joinToString(" · "))
                    cardText(
                        panel,
                        time(review.createdAt),
                        review.comment?.takeIf { it.isNotBlank() } ?: "Không có bình luận.",
                    )
                    review.replies.forEach { reply ->
                        cardText(
                            panel,
                            "Phản hồi của cửa hàng · " + time(reply.createdAt),
                            reply.replyContent,
                        )
                    }
                }
            }
        }
        action("Làm mới") { load() }
        load()
    }
}
