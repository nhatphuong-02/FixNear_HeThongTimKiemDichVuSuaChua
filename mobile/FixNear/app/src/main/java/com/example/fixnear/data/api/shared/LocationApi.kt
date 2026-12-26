package com.example.fixnear.data.api.shared

import com.example.fixnear.data.api.auth.*
import com.example.fixnear.data.api.customer.*
import com.example.fixnear.data.api.manager.*
import com.example.fixnear.data.api.technician.*
import com.example.fixnear.data.dto.location.ProvinceOption
import com.example.fixnear.data.dto.location.WardOption
import retrofit2.http.GET
import retrofit2.http.Query

interface LocationApi {

    @GET("api/locations/provinces") suspend fun getProvinces(): List<ProvinceOption>

    @GET("api/locations/wards")
    suspend fun getWards(@Query("provinceId") provinceId: Int): List<WardOption>
}
