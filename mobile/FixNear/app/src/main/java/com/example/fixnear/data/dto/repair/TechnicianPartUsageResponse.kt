package com.example.fixnear.data.dto.repair

import com.example.fixnear.core.constants.repair.*

data class TechnicianPartUsageResponse(
    val message: String?,
    val data: List<TechnicianPartUsage>,
    val approvedParts: List<TechnicianApprovedPart>,
    val totalUsedAmount: Double,
)
