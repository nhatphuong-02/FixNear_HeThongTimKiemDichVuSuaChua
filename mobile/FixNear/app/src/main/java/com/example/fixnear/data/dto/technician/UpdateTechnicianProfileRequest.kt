package com.example.fixnear.data.dto.technician

data class UpdateTechnicianProfileRequest(
    val experienceYears: Int?,
    val introduction: String?,
    val serviceIds: List<Int>,
)
