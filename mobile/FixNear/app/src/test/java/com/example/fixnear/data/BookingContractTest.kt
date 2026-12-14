package com.example.fixnear.data

import com.example.fixnear.data.dto.repair.CreateRepairRequest
import com.example.fixnear.features.customer.schedule.ScheduleDisplay
import com.google.gson.Gson
import java.math.BigDecimal
import org.junit.Assert.*
import org.junit.Test

class BookingContractTest {
    @Test
    fun confirmedFeesAreIncludedAsExactNumbers() {
        val json =
            Gson()
                .toJsonTree(
                    CreateRepairRequest(
                        1,
                        2,
                        1,
                        3,
                        "Thiết bị không hoạt động",
                        "2026-12-20",
                        "09:00:00",
                        "10:00:00",
                        BigDecimal("50000.50"),
                        BigDecimal("10000"),
                    )
                )
                .asJsonObject
        assertEquals(BigDecimal("50000.50"), json.get("expectedTravelFee").asBigDecimal)
        assertEquals(BigDecimal("10000"), json.get("expectedPlatformFee").asBigDecimal)
        assertEquals("09:00:00", json.get("preferredTimeFrom").asString)
    }

    @Test
    fun scheduleStatusesMatchServerEnumAndNeverShowCodes() {
        assertEquals("Đã đề xuất", ScheduleDisplay.status("1"))
        assertEquals("Đã đổi lịch", ScheduleDisplay.status("2"))
        assertEquals("Đã hoàn thành", ScheduleDisplay.status("3"))
        assertEquals("Đã hủy", ScheduleDisplay.status("4"))
        assertEquals("Đang cập nhật", ScheduleDisplay.status("999"))
    }
}
