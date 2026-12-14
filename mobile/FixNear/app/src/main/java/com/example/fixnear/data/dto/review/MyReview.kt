package com.example.fixnear.data.dto.review

data class MyReviewsPage(
    val total: Int,
    val page: Int,
    val pageSize: Int,
    val data: List<MyReview>,
)

data class MyReview(
    val reviewId: Int,
    val repairRequestId: Int,
    val reviewType: Int,
    val rating: Int,
    val comment: String?,
    val createdAt: String,
    val shopName: String,
    val technicianName: String?,
    val serviceNames: List<String>,
    val replies: List<MyReviewReply>,
)

data class MyReviewReply(val replyContent: String, val createdAt: String)
