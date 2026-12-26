package com.example.fixnear.data.dto.operations

import com.google.gson.annotations.SerializedName
import java.math.BigDecimal

/** Hạng mục và linh kiện có cùng cấu trúc; alias phản ánh chính xác hai hợp đồng backend. */
data class ShopCatalogRow(
    @SerializedName(value = "repairItemId", alternate = ["repairPartId"]) val catalogId: Int,
    @SerializedName(value = "itemName", alternate = ["partName"]) val name: String,
    @SerializedName(value = "shopRepairItemId", alternate = ["shopRepairPartId"]) val rowId: Int,
    @SerializedName(value = "price", alternate = ["defaultPrice", "currentPrice"])
    val price: BigDecimal,
    @SerializedName(value = "shopItem", alternate = ["shopPart"])
    val configured: ShopCatalogConfig?,
    val description: String?,
    val unit: String?,
    val isActive: Boolean,
)

data class ShopCatalogConfig(
    @SerializedName(value = "shopRepairItemId", alternate = ["shopRepairPartId"]) val rowId: Int,
    val price: BigDecimal,
    val isActive: Boolean,
)

data class ShopCatalogPage(val data: List<ShopCatalogRow>, val total: Int, val totalPages: Int)

data class AddShopCatalog(
    val price: BigDecimal,
    val repairItemId: Int? = null,
    val repairPartId: Int? = null,
)

data class UpdateShopCatalog(val price: BigDecimal, val isActive: Boolean)
