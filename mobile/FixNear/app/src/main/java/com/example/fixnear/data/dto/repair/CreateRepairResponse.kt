package com.example.fixnear.data.dto.repair

import com.example.fixnear.core.constants.repair.*

data class CreateRepairResponse(
    val message: String,
    val repairRequestId: Int,
    val status: Int,
    val statusName: String,
)
