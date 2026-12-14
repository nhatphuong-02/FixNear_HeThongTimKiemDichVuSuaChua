package com.example.fixnear.data.dto.notification

data class NotificationPage(
    val page: Int,
    val pageSize: Int,
    val total: Int,
    val totalPages: Int,
    val data: List<CustomerNotification>,
)
