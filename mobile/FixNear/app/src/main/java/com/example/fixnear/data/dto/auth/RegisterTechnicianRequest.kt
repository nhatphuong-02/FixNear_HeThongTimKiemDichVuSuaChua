package com.example.fixnear.data.dto.auth

data class RegisterTechnicianRequest(
    val fullName: String,
    val email: String,
    val phone: String?,
    val password: String,
    val experienceYears: Int?,
    val introduction: String?,
    val serviceIds: List<Int> = emptyList(),
)
