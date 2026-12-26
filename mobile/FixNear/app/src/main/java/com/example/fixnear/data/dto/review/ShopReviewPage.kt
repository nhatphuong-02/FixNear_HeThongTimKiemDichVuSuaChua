package com.example.fixnear.data.dto.review

data class ShopReviewPage(
    val shopId: Int,
    val reviewType: Int,
    val totalCount: Int,
    val page: Int,
    val pageSize: Int,
    val reviews: List<ShopReview>,
)
