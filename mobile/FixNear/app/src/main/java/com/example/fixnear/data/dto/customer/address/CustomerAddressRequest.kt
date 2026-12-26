package com.example.fixnear.data.dto.customer.address

data class CustomerAddressRequest(
    val provinceId: Int,
    val wardId: Int,
    val addressLine: String,
    val recipientName: String,
    val recipientPhone: String,
)
