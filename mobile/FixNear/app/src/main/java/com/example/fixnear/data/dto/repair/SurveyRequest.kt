package com.example.fixnear.data.dto.repair

import com.example.fixnear.core.constants.repair.*

data class SurveyRequest(val diagnosis: String, val recommendation: String? = null)
