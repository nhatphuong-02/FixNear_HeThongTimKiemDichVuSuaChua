package com.example.fixnear.features.technician.quote.logic

data class QuoteDraftItem(
    val itemType: Int,
    val referenceId: Int,
    val name: String,
    val quantity: Double,
    val unitPrice: Double?,
    val description: String? = null,
    val serverAmount: Double? = null,
) {
    val estimatedAmount: Double?
        get() {
            val price = unitPrice ?: return null

            if (!price.isFinite() || price < 0.0) {
                return null
            }

            if (!quantity.isFinite() || quantity <= 0.0) {
                return null
            }

            val amount = price * quantity

            return amount.takeIf { it.isFinite() }
        }
}
