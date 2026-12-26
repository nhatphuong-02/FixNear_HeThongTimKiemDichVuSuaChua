package com.example.fixnear.data.dto.repair

import com.example.fixnear.core.constants.repair.*

data class TechnicianAssignment(
    val repairAssignmentId: Int,
    val repairRequestId: Int,
    val shopId: Int,
    val shopName: String,
    val customerId: Int,
    val customerName: String,
    val description: String?,
    val repairMethod: Int,
    val preferredDate: String?,
    val preferredTimeFrom: String?,
    val preferredTimeTo: String?,
    val repairStatus: Int,
    val assignmentStatus: Int,
    val assignedAt: String,
    val respondedAt: String?,
    val note: String?,
    val rejectionReason: String?,
    val services: List<AssignmentService>,
)
