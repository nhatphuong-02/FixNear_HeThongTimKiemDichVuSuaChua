package com.example.fixnear.data.dto.technician

import com.example.fixnear.data.dto.review.ShopReview

data class TechnicianReviewPage(
    val technicianId: Int,
    val totalCount: Int,
    val page: Int,
    val pageSize: Int,
    val reviews: List<ShopReview>,
)
