package com.example.fixnear.features.shared.operations

import com.google.gson.JsonObject
import java.math.BigDecimal

/** totalAmount là tiền hạng mục; phí snapshot chỉ cộng một lần ở báo giá ban đầu. */
internal fun quoteTotalWithFees(quote: JsonObject): BigDecimal {
    fun amount(key: String) =
        runCatching { quote.get(key)?.takeUnless { it.isJsonNull }?.asBigDecimal }.getOrNull()
            ?: BigDecimal.ZERO
    val supplemental = quote.get("isSupplemental")?.takeUnless { it.isJsonNull }?.asBoolean == true
    return amount("totalAmount") +
        if (supplemental) BigDecimal.ZERO else amount("travelFee") + amount("platformFee")
}
