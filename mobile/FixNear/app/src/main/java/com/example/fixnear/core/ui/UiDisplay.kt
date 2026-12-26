package com.example.fixnear.core.ui

/** Chỉ xử lý nhãn hiển thị. Phân quyền thực sự vẫn do API thực hiện cho từng tài khoản. */
object UiDisplay {
    fun isRoleCaption(value: String): Boolean {
        val raw = value.trim()
        val upper = raw.uppercase(java.util.Locale.ROOT)
        val text = upper.removeSuffix(" FIXNEAR")
        val role =
            text in setOf("KHÁCH HÀNG", "QUẢN LÝ", "CHỦ CỬA HÀNG", "KỸ THUẬT VIÊN", "NHÂN VIÊN")
        return (role && (raw == upper || upper.endsWith(" FIXNEAR"))) ||
            text.startsWith("QUYỀN:") ||
            text.startsWith("CHƯA XÁC ĐỊNH QUYỀN") ||
            text.startsWith("ĐANG XÁC ĐỊNH QUYỀN")
    }

    fun text(value: String): String =
        value
            .replace(Regex("(?m)^.*Mã liên kết[^\\n]*"), "")
            .replace(Regex("#[0-9]+"), "")
            .replace(Regex("WT-[0-9a-fA-F-]{16,}"), "Phiếu bảo hành")
            .replace(
                Regex(
                    "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"
                ),
                "",
            )
            .trim()
}
