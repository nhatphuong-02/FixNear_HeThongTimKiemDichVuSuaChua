package com.example.fixnear.data.dto.customer.profile

data class UpdateCustomerProfileRequest(
    val fullName: String,
    val dateOfBirth: String?,
    val gender: Int?,
    val avatarUrl: String?,
)
