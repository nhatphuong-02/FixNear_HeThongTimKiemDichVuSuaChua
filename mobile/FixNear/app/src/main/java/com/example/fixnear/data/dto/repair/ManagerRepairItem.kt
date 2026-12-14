package com.example.fixnear.data.dto.repair

import com.example.fixnear.core.constants.repair.*

data class ManagerRepairItem(
    val repairRequestId: Int,
    val customerName: String,
    val description: String,
    val statusCode: String,
    val statusLabel: String,
    val createdAt: String,
)
