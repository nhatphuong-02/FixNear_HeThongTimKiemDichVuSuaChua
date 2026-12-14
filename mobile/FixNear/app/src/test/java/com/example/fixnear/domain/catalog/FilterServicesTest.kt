package com.example.fixnear.domain.catalog

import com.example.fixnear.data.dto.catalog.CustomerServiceItem
import com.example.fixnear.features.customer.catalog.logic.*
import org.junit.Assert.*
import org.junit.Test

class FilterServicesTest {
    private val services =
        listOf(
            CustomerServiceItem(1, 10, "Điện lạnh", "Sửa điều hòa", "Vệ sinh tại nhà"),
            CustomerServiceItem(2, 20, "Điện gia dụng", "Sửa máy giặt", null),
            CustomerServiceItem(3, 10, "Điện lạnh", "Sửa tủ lạnh", "Thay linh kiện"),
        )

    @Test
    fun blankQueryReturnsAllServices() {
        assertEquals(services, filterServices(services, null, "  "))
    }

    @Test
    fun unaccentedVietnameseFindsAccentedService() {
        assertEquals(listOf(services[0]), filterServices(services, null, "sua dieu hoa"))
    }

    @Test
    fun categoryAndSearchMustBothMatch() {
        assertTrue(filterServices(services, 20, "dieu hoa").isEmpty())
        assertEquals(listOf(services[1]), filterServices(services, 20, "may giat"))
    }

    @Test
    fun searchesDescriptionAndIgnoresCaseAndExtraSpaces() {
        assertEquals(listOf(services[0]), filterServices(services, null, "  TAI   NHA "))
    }

    @Test
    fun categoryMatchesVietnameseD() {
        assertEquals(services, filterServices(services, null, "dien"))
    }

    @Test
    fun missingCategoryOrKeywordReturnsEmpty() {
        assertTrue(filterServices(services, 999, "").isEmpty())
        assertTrue(filterServices(services, null, "xe may").isEmpty())
        assertTrue(filterServices(emptyList(), null, "sua").isEmpty())
    }
}
