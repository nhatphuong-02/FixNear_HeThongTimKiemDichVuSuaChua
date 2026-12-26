package com.example.fixnear.data.dto.shop

import com.example.fixnear.core.constants.shop.*

data class ShopPublicAddress(
    val addressLine: String?,
    val wardName: String?,
    val provinceName: String?,
    val latitude: Double?,
    val longitude: Double?,
)
