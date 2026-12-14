package com.example.fixnear.features.technician.assignment.logic

internal fun repairStatusLabel(status: Int): String {
    return when (status) {
        1 -> "Chờ tiếp nhận"
        2 -> "Đã tiếp nhận"
        3 -> "Đã từ chối"
        4 -> "Đã phân công"
        5 -> "Đang khảo sát"
        6 -> "Đã báo giá"
        7 -> "Khách đã duyệt giá"
        8 -> "Đang sửa chữa"
        9 -> "Đã sửa xong"
        10 -> "Đã thanh toán"
        11 -> "Đã hủy"
        else -> "Chưa rõ trạng thái"
    }
}

    // ============================================
    // TÌM TEXTVIEW HIỂN THỊ SỐ ĐẾM
    // ============================================
