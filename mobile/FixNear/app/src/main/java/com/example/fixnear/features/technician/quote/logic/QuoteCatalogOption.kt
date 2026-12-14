package com.example.fixnear.features.technician.quote.logic

data class QuoteCatalogOption(val id: Int, val name: String, val price: Double?) {
    override fun toString(): String = name
}
