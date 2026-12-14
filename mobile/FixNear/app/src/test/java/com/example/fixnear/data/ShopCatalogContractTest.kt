package com.example.fixnear.data

import com.example.fixnear.data.dto.operations.ShopCatalogRow
import com.google.gson.Gson
import org.junit.Assert.*
import org.junit.Test

class ShopCatalogContractTest {
    @Test
    fun repairItemContractKeepsShopRowAndDecimalPrice() {
        val row =
            Gson()
                .fromJson(
                    """{"repairItemId":12,"itemName":"Vệ sinh máy","defaultPrice":123.45,"shopItem":{"shopRepairItemId":31,"price":130.25,"isActive":true}}""",
                    ShopCatalogRow::class.java,
                )
        assertEquals(12, row.catalogId)
        assertEquals(31, row.configured!!.rowId)
        assertEquals("130.25", row.configured.price.toPlainString())
        assertEquals("123.45", row.price.toPlainString())
    }

    @Test
    fun repairPartContractUsesPartIdentifiers() {
        val row =
            Gson()
                .fromJson(
                    """{"repairPartId":7,"partName":"Cầu chì","shopRepairPartId":41,"price":99.50,"isActive":false}""",
                    ShopCatalogRow::class.java,
                )
        assertEquals(7, row.catalogId)
        assertEquals(41, row.rowId)
        assertEquals("Cầu chì", row.name)
        assertEquals("99.50", row.price.toPlainString())
        assertFalse(row.isActive)
    }
}
