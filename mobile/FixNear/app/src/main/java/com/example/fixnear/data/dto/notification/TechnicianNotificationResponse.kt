package com.example.fixnear.data.dto.notification

data class TechnicianNotificationResponse(
    val page: Int,
    val pageSize: Int,
    val total: Int,
    val totalPages: Int,
    val data: List<TechnicianNotification> = emptyList(),
)
