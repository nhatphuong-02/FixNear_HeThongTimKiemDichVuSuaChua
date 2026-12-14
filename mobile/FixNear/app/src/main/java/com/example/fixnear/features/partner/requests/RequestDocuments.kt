package com.example.fixnear.features.partner.requests

internal data class RequestDocument(val type: String, val label: String)

/** Phân theo loại hồ sơ backend, không suy quyền từ tên nhãn hiển thị. */
internal fun requestDocuments(kind: Int): List<RequestDocument> {
    val types =
        when (kind) {
            2,
            5 -> listOf("identity", "qualification", "experience", "other")
            1 -> listOf("business_license", "identity", "shop_photo", "authorization", "other")
            3 ->
                listOf(
                    "identity",
                    "business_license",
                    "shop_photo",
                    "transfer_agreement",
                    "authorization",
                    "other",
                )
            4 -> listOf("identity", "business_license", "shop_photo", "authorization", "other")
            else -> listOf("other")
        }
    val labels =
        mapOf(
            "identity" to "Giấy tờ định danh",
            "qualification" to "Bằng cấp",
            "experience" to "Kinh nghiệm",
            "business_license" to "Giấy phép kinh doanh",
            "shop_photo" to "Ảnh cửa hàng",
            "transfer_agreement" to "Thỏa thuận chuyển nhượng",
            "authorization" to "Giấy ủy quyền",
            "other" to "Giấy tờ khác",
        )
    return types.map { RequestDocument(it, labels.getValue(it)) }
}
