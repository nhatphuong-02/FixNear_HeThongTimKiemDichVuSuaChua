package com.example.fixnear.features.customer.review

import android.content.Intent
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.fixnear.core.network.*
import kotlinx.coroutines.launch

/** Kiểm tra trước khi điều hướng để đơn đã đánh giá không mở lại form tạo. */
internal fun AppCompatActivity.openCustomerReview(repair: Int, knownReviewed: Boolean? = null) {
    fun open(reviewed: Boolean) {
        startActivity(
            Intent(
                    this,
                    if (reviewed) MyReviewsActivity::class.java
                    else CustomerReviewActivity::class.java,
                )
                .putExtra("REPAIR_REQUEST_ID", repair)
        )
    }
    if (knownReviewed != null) {
        open(knownReviewed)
        return
    }
    lifecycleScope.launch {
        when (
            val result = apiRequest { RetrofitClient.customerBillingReviewApi.myReviews(repair) }
        ) {
            is ApiResult.Success -> open(result.data.total > 0)
            is ApiResult.Failure ->
                android.widget.Toast.makeText(
                        this@openCustomerReview,
                        result.message,
                        android.widget.Toast.LENGTH_LONG,
                    )
                    .show()
        }
    }
}
