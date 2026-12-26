package com.example.fixnear.data.api.customer

import com.example.fixnear.data.api.auth.*
import com.example.fixnear.data.api.manager.*
import com.example.fixnear.data.api.shared.*
import com.example.fixnear.data.api.technician.*
import com.example.fixnear.data.dto.catalog.CustomerServiceItem
import com.example.fixnear.data.dto.catalog.ServiceCategoryItem
import retrofit2.Response
import retrofit2.http.GET

interface CustomerCatalogApi {

    @GET("api/service-categories") suspend fun getCategories(): Response<List<ServiceCategoryItem>>

    @GET("api/services") suspend fun getServices(): Response<List<CustomerServiceItem>>
}
