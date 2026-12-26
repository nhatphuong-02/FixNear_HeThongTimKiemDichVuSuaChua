package com.example.fixnear.data.repository.customer.catalog

import com.example.fixnear.core.network.ApiResult
import com.example.fixnear.core.network.apiRequest
import com.example.fixnear.data.api.customer.CustomerCatalogApi
import com.example.fixnear.data.dto.catalog.CustomerServiceItem
import com.example.fixnear.data.dto.catalog.ServiceCategoryItem
import com.example.fixnear.data.repository.technician.quote.*

interface CatalogRepository {
    suspend fun categories(): ApiResult<List<ServiceCategoryItem>>

    suspend fun services(): ApiResult<List<CustomerServiceItem>>
}

class RemoteCatalogRepository(private val api: CustomerCatalogApi) : CatalogRepository {
    override suspend fun categories() = apiRequest { api.getCategories() }

    override suspend fun services() = apiRequest { api.getServices() }
}
