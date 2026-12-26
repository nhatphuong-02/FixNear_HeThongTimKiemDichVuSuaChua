package com.example.fixnear.data.dto.schedule

data class TechnicianSchedule(
    val repairScheduleId: Int,
    val repairRequestId: Int,
    val shopId: Int,
    val shopName: String,
    val description: String?,
    val startTime: String,
    val endTime: String,
    val status: Int,
    val isCurrent: Boolean,
)
