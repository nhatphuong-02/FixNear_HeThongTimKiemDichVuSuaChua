package com.example.fixnear.ui.assignment
data class TechnicianNotificationResponse(
    val page: Int,
    val pageSize: Int,
    val total: Int,
    val totalPages: Int,
    val data: List<TechnicianNotification> = emptyList()
)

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
    val createdAt: String?
)

data class TechnicianUnreadCountResponse(
    val unreadCount: Int
)

data class TechnicianMarkReadResponse(
    val message: String?,
    val userNotificationId: Int
)

data class TechnicianMarkAllReadResponse(
    val message: String?,
    val updatedCount: Int
)
