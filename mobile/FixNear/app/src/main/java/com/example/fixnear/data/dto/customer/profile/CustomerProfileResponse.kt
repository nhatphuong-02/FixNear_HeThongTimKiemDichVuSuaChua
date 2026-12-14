package com.example.fixnear.data.dto.customer.profile

data class CustomerProfileResponse(
    val customerId: Int,
    val userId: Int,
    val avatarUrl: String?,
    val fullName: String,
    val phone: String?,
    val email: String?,
    val dateOfBirth: String?,
    val gender: Int?,
    val roleType: Int?,
    val defaultAddressId: Int?,
    val provinceId: Int? = null,
    val wardId: Int? = null,
    val addressLine: String? = null,
    val recipientName: String? = null,
    val recipientPhone: String? = null,
)
