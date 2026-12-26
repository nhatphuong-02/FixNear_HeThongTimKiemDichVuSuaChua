package com.example.fixnear.data.dto.repair

import com.example.fixnear.core.constants.repair.*

data class CreateRepairRequest(
    val shopId: Int,
    val serviceId: Int,
    val repairMethod: Int,
    val addressId: Int?,
    val description: String,
    val preferredDate: String,
    val preferredTimeFrom: String,
    val preferredTimeTo: String,
    val expectedTravelFee: java.math.BigDecimal,
    val expectedPlatformFee: java.math.BigDecimal,
)
