package com.example.fixnear.data.dto.profile

data class PersonalProfile(
    val userId: Int,
    val fullName: String,
    val email: String?,
    val phone: String?,
    val roleType: Int,
    val avatarUrl: String?,
    val dateOfBirth: String?,
    val gender: Boolean?,
    val isPartner: Boolean,
    val isTechnicianVerified: Boolean = false,
)

data class PersonalProfileUpdate(val fullName: String, val dateOfBirth: String?, val gender: Int?)
