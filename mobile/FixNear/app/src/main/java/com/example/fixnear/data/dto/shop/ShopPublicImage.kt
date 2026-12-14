package com.example.fixnear.data.dto.shop

import com.example.fixnear.core.constants.shop.*

data class ShopPublicImage(
    val shopImageId: Int,
    val imageUrl: String?,
    val caption: String?,
    val isPrimary: Boolean,
    val displayOrder: Int,
)
