package com.example.fixnear.features.technician.quote.logic

import com.example.fixnear.data.dto.quote.CreateQuoteDetailRequest
import com.example.fixnear.data.dto.quote.CreateQuoteRequest
import java.math.BigDecimal
import java.math.RoundingMode

sealed interface QuoteDraftValidation {
    data class Valid(val request: CreateQuoteRequest) : QuoteDraftValidation

    data class Invalid(val message: String) : QuoteDraftValidation
}

/** Client estimates support the editor; the backend remains responsible for final prices. */
object QuoteDraftPolicy {
    fun estimatedTotal(items: List<QuoteDraftItem>): BigDecimal? {
        var total = BigDecimal.ZERO
        for (item in items) {
            val price = item.unitPrice ?: return null
            if (!price.isFinite() || price < 0 || !item.quantity.isFinite() || item.quantity <= 0)
                return null
            total =
                total.add(
                    BigDecimal.valueOf(price)
                        .multiply(BigDecimal.valueOf(item.quantity))
                        .setScale(2, RoundingMode.HALF_UP)
                )
        }
        return total
    }

    fun validate(
        repairRequestId: Int,
        validUntil: String?,
        items: List<QuoteDraftItem>,
    ): QuoteDraftValidation {
        if (items.isEmpty())
            return QuoteDraftValidation.Invalid("Báo giá phải có ít nhất một hạng mục")
        val total = estimatedTotal(items)
        if (total == null || total >= BigDecimal("10000000000000000"))
            return QuoteDraftValidation.Invalid("Tổng tiền dự kiến không hợp lệ")
        if (
            repairRequestId <= 0 ||
                items.any {
                    it.referenceId <= 0 ||
                        it.itemType !in 1..3 ||
                        !it.quantity.isFinite() ||
                        it.quantity <= 0 ||
                        it.quantity >= 10000000000000000.0 ||
                        (it.description?.length ?: 0) > 500
                }
        )
            return QuoteDraftValidation.Invalid("Có hạng mục báo giá không hợp lệ")
        return QuoteDraftValidation.Valid(
            CreateQuoteRequest(
                repairRequestId = repairRequestId,
                validUntil = validUntil,
                details =
                    items.map { item ->
                        CreateQuoteDetailRequest(
                            itemType = item.itemType,
                            serviceRefId = item.referenceId.takeIf { item.itemType == 1 },
                            repairItemRefId = item.referenceId.takeIf { item.itemType == 2 },
                            repairPartRefId = item.referenceId.takeIf { item.itemType == 3 },
                            description = item.description,
                            quantity = item.quantity,
                        )
                    },
            )
        )
    }
}
