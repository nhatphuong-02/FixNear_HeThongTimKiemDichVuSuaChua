package com.example.fixnear.features.customer.catalog.logic

import com.example.fixnear.data.dto.catalog.CustomerServiceItem
import java.text.Normalizer
import java.util.Locale

/** Accent-insensitive Vietnamese search; category and keyword filters are combined. */
fun filterServices(
    services: List<CustomerServiceItem>,
    categoryId: Int?,
    query: String,
): List<CustomerServiceItem> {
    val terms = normalize(query).split(Regex("\\s+")).filter(String::isNotEmpty)
    return services.filter { service ->
        (categoryId == null || service.categoryId == categoryId) &&
            normalize(
                    "${service.serviceName} ${service.categoryName} ${service.description.orEmpty()}"
                )
                .let { text -> terms.all(text::contains) }
    }
}

private fun normalize(value: String): String =
    Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .replace('đ', 'd')
        .trim()
