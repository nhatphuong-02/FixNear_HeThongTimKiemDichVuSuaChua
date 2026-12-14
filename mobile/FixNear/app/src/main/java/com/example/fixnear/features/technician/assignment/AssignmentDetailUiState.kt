package com.example.fixnear.features.technician.assignment

import com.example.fixnear.data.dto.repair.TechnicianAssignment

internal data class AssignmentDetailUiState(
    val assignment: TechnicianAssignment?,
    val repairStatus: Int,
    val fresh: Boolean,
    val surveyLoaded: Boolean,
    val surveyExists: Boolean,
    val busy: Boolean,
)
