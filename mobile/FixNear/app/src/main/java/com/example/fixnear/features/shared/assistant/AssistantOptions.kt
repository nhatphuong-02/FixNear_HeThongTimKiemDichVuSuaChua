package com.example.fixnear.features.shared.assistant

/** Chỉ đưa vào bộ lọc các nhóm tra cứu backend hỗ trợ cho vai trò hiện tại. */
internal fun assistantOptions(role: Int): List<Pair<String, String>> {
    val base =
        listOf(
            "auto" to "Tự nhận diện",
            "none" to "Tư vấn thông thường",
            "repairs" to "Yêu cầu sửa chữa",
            "schedules" to "Lịch sửa chữa",
            "quotes" to "Báo giá",
            "warrantyRequests" to "Yêu cầu bảo hành",
            "warrantySchedules" to "Lịch bảo hành",
        )
    return base +
        when (role) {
            1 -> listOf("invoices" to "Hóa đơn", "warranties" to "Phiếu bảo hành")
            3 ->
                listOf(
                    "tasks" to "Công việc cần làm",
                    "assignments" to "Phân công",
                    "partnerRequests" to "Hồ sơ xác minh",
                    "repairItems" to "Hạng mục sửa chữa",
                    "repairParts" to "Linh kiện",
                )
            2 ->
                listOf(
                    "tasks" to "Công việc cần xử lý",
                    "invoices" to "Hóa đơn",
                    "warranties" to "Phiếu bảo hành",
                    "shops" to "Cửa hàng",
                    "revenue" to "Doanh thu",
                    "settlements" to "Đối soát",
                    "complaints" to "Khiếu nại",
                    "proposals" to "Đề xuất danh mục",
                    "availableTechnicians" to "Kỹ thuật viên trống lịch",
                    "travelFees" to "Phí di chuyển",
                    "platformFee" to "Phí nền tảng",
                    "policies" to "Chính sách bảo hành",
                )
            else -> emptyList()
        }
}
