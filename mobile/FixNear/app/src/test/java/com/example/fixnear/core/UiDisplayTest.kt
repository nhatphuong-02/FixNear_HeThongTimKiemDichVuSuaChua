package com.example.fixnear.core

import com.example.fixnear.core.ui.UiDisplay
import org.junit.Assert.*
import org.junit.Test

class UiDisplayTest {
    @Test
    fun databaseIdentitiesAreRemovedFromLabels() {
        assertFalse(UiDisplay.text("Yêu cầu #123").contains("123"))
        assertEquals("Phiếu bảo hành", UiDisplay.text("WT-62dfbaff4beb4e94b1cf09e4ed190597"))
        assertEquals("", UiDisplay.text("Mã liên kết #12"))
    }

    @Test
    fun addressesMoneyAndDatesStayReadable() {
        val value = "75 Trần Hưng Đạo · 250.000 đ · 13/12/2026"
        assertEquals(value, UiDisplay.text(value))
    }
}
