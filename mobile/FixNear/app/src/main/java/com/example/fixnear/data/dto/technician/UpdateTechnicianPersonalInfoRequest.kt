package com.example.fixnear.data.dto.technician

data class UpdateTechnicianPersonalInfoRequest(
    val fullName: String,
    val dateOfBirth: String?,
    val gender: Boolean?,
)
