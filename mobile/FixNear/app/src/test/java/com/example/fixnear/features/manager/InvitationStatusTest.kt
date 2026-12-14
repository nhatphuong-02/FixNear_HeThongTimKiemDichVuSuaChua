package com.example.fixnear.features.manager

import com.example.fixnear.core.ui.UiDisplay
import com.example.fixnear.features.manager.member.invitationStatusLabel
import org.junit.Assert.*
import org.junit.Test

class InvitationStatusTest {
    @Test
    fun backendInvitationEnumValuesHaveUserFacingLabels() {
        assertEquals("Chờ phản hồi", invitationStatusLabel("1"))
        assertEquals("Đã chấp nhận", invitationStatusLabel("2"))
        assertEquals("Đã từ chối", invitationStatusLabel("3"))
        assertEquals("Đã hết hạn", invitationStatusLabel("4"))
        assertEquals("Đã hủy", invitationStatusLabel("5"))
        assertEquals("Đang cập nhật", invitationStatusLabel("999"))
        assertEquals("Đã chấp nhận", invitationStatusLabel("Accepted"))
    }

    @Test
    fun hideRoleCaptionsWithoutHidingBusinessPageNames() {
        listOf(
                "Chưa xác định quyền",
                "Đang xác định quyền...",
                "KỸ THUẬT VIÊN FIXNEAR",
                "Quyền: Quản lý",
                "KHÁCH HÀNG",
            )
            .forEach { assertTrue(UiDisplay.isRoleCaption(it)) }
        listOf("Kỹ thuật viên cửa hàng", "Mời kỹ thuật viên", "Hồ sơ chuyên môn").forEach {
            assertFalse(UiDisplay.isRoleCaption(it))
        }
    }
}
