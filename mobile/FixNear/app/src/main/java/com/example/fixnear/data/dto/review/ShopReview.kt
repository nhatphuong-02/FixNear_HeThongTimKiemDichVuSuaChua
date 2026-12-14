package com.example.fixnear.data.dto.review

data class ShopReview(
    val reviewId: Int,
    val shopId: Int,
    val reviewType: Int,
    val technicianId: Int?,
    val rating: Int,
    val comment: String?,
    val createdAt: String,
    val images: List<ShopReviewImage> = emptyList(),
)
