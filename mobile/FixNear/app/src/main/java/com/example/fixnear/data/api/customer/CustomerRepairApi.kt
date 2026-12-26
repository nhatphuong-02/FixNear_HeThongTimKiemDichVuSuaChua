package com.example.fixnear.data.api.customer

import com.example.fixnear.data.api.auth.*
import com.example.fixnear.data.api.manager.*
import com.example.fixnear.data.api.shared.*
import com.example.fixnear.data.api.technician.*
import com.example.fixnear.data.dto.repair.CreateRepairRequest
import com.example.fixnear.data.dto.repair.CreateRepairResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

interface CustomerRepairApi {
    @POST("api/customers/me/repair-requests")
    suspend fun createRepairRequest(
        @Header("Authorization") token: String,
        @Body request: CreateRepairRequest,
    ): Response<CreateRepairResponse>
}
