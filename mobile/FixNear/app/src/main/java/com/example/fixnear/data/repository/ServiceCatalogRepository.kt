package com.example.fixnear.data.repository

import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.data.dto.catalog.TechnicianServiceCatalogResponse
import retrofit2.Response

/** /api/services/search nhận tối đa 50 dòng. Đọc đủ trang trước khi mở bộ chọn. */
object ServiceCatalogRepository {
    const val PAGE_SIZE = 50

    suspend fun all(): Response<TechnicianServiceCatalogResponse> {
        val first = RetrofitClient.technicianApi.getProfessionalServices(pageSize = PAGE_SIZE)
        if (!first.isSuccessful) return first
        val initial = first.body() ?: return first
        val rows = initial.data.toMutableList()
        for (page in 2..initial.totalPages) {
            val next =
                RetrofitClient.technicianApi.getProfessionalServices(
                    page = page,
                    pageSize = PAGE_SIZE,
                )
            if (!next.isSuccessful)
                return next // Không trình bày danh mục thiếu như đã tải thành công.
            rows.addAll(next.body()?.data.orEmpty())
        }
        return Response.success(initial.copy(data = rows.distinctBy { it.serviceId }))
    }
}
