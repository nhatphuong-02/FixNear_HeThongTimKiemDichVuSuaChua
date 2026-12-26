package com.example.fixnear.data.dto.notification

data class PushDeviceInput(val token: String, val platform: String = "android")

data class PushDevice(val id: Int, val platform: String, val lastSeenAt: String?)

data class NotificationDetail(
    val userNotificationId: Int,
    val title: String?,
    val body: String?,
    val refType: Int?,
    val refId: Int?,
    val shopId: Int?,
    val repairRequestId: Int?,
    val assignmentId: Int?,
    val isRead: Boolean,
    val createdAt: String?,
)
