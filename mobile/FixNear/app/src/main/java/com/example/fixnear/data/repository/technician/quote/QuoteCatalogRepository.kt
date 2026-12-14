package com.example.fixnear.data.repository.technician.quote

import com.example.fixnear.core.network.ApiResult
import com.example.fixnear.core.network.apiRequest
import com.example.fixnear.data.api.technician.TechnicianApi
import com.example.fixnear.data.dto.common.PagedResponse
import com.example.fixnear.data.repository.customer.catalog.*
import com.example.fixnear.features.technician.quote.logic.QuoteCatalogOption
import retrofit2.Response

class QuoteCatalogRepository(private val api: TechnicianApi) {
    suspend fun load(shopId: Int, itemType: Int): ApiResult<List<QuoteCatalogOption>> =
        when (itemType) {
            1 ->
                loadCatalogPages({ api.getShopServices(shopId, page = it, pageSize = 50) }) {
                    service ->
                    QuoteCatalogOption(
                        service.serviceId,
                        service.serviceName,
                        service.currentPrice?.price,
                    )
                }
            2 ->
                loadCatalogPages({ api.getRepairItems(shopId, page = it, pageSize = 50) }) { item ->
                    if (item.isActive)
                        QuoteCatalogOption(item.repairItemId, item.itemName, item.price)
                    else null
                }
            3 ->
                loadCatalogPages({ api.getRepairParts(shopId, page = it, pageSize = 50) }) { part ->
                    if (part.isActive)
                        QuoteCatalogOption(part.repairPartId, part.partName, part.price)
                    else null
                }
            else -> ApiResult.Failure("Loại hạng mục báo giá không hợp lệ.")
        }
}

/**
 * Stops on empty pages even when the server's totalPages is stale. Never returns partial success.
 */
internal suspend fun <T, R : Any> loadCatalogPages(
    fetch: suspend (Int) -> Response<PagedResponse<T>>,
    transform: (T) -> R?,
): ApiResult<List<R>> {
    val items = mutableListOf<R>()
    var page = 1
    do {
        when (val result = apiRequest { fetch(page) }) {
            is ApiResult.Failure -> return result
            is ApiResult.Success -> {
                val body = result.data
                items.addAll(body.data.mapNotNull(transform))
                if (body.data.isEmpty() || page >= body.totalPages) return ApiResult.Success(items)
            }
        }
        page++
    } while (true)
}
