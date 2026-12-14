package com.example.fixnear.data.dto.notification

data class TechnicianNotification(
    val userNotificationId: Int,
    val notificationId: Int,
    val title: String,
    val body: String?,
    val refType: Int?,
    val refId: Int?,
    val templateCode: String?,
    val isRead: Boolean,
    val readAt: String?,
    val createdAt: String?,
)
