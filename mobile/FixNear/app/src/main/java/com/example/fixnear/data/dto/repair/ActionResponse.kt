package com.example.fixnear.data.dto.repair

import com.example.fixnear.core.constants.repair.*

data class ActionResponse(
    val message: String?,
    val repairRequestId: Int?,
    val status: Int?,
    val repairReportId: Int?,
    val repairPartUsageId: Int?,
    val quoteId: Int?,
    val totalAmount: Double?,
)
