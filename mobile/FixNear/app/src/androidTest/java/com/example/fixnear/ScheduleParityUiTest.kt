package com.example.fixnear

import android.content.Intent
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.fixnear.data.dto.schedule.ManagerScheduleItem
import com.example.fixnear.features.customer.repair.CreateRepairRequestActivity
import com.example.fixnear.features.customer.repair.CustomerRepairDetailActivity
import com.example.fixnear.features.manager.repair.ManagerRepairDetailActivity
import com.example.fixnear.features.manager.schedule.ManagerScheduleAdapter
import com.example.fixnear.features.shared.warranty.WarrantyPoliciesActivity
import com.google.gson.JsonParser
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Layout samples only: never submit a request or notify real users. */
@RunWith(AndroidJUnit4::class)
class ScheduleParityUiTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val context
        get() = inst.targetContext

    private fun views(v: View): List<View> =
        listOf(v) +
            if (v is ViewGroup) (0 until v.childCount).flatMap { views(v.getChildAt(it)) }
            else emptyList()

    private fun capture(name: String) {
        inst.waitForIdleSync()
        SystemClock.sleep(300)
        assertEquals(
            "System overlay must not cover the app preview",
            context.packageName,
            inst.uiAutomation.rootInActiveWindow?.packageName?.toString(),
        )
        val bitmap = inst.uiAutomation.takeScreenshot()
        File(context.getExternalFilesDir("schedule-parity"), name + ".png").outputStream().use {
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
    }

    @Test
    fun managerDetailChangesActionsWithLifecycleAndHasFullSections() {
        ActivityScenario.launch<ManagerRepairDetailActivity>(
                Intent(context, ManagerRepairDetailActivity::class.java)
            )
            .use { scenario ->
                scenario.onActivity { a ->
                    val method =
                        a.javaClass
                            .getDeclaredMethod("render", com.google.gson.JsonObject::class.java)
                            .apply { isAccessible = true }
                    fun render(status: Int, extra: String = "") {
                        val sample =
                            JsonParser.parseString(
                                    """{"status":$status,"shopName":"Cửa hàng thử giao diện","customerName":"Khách hàng thử nghiệm","description":"Điện thoại không sạc được","repairMethod":1,"services":[{"serviceName":"Kiểm tra điện thoại"}],"history":[],"images":[],"schedules":[] $extra}"""
                                )
                                .asJsonObject
                        method.invoke(a, sample)
                    }
                    render(1)
                    assertTrue(
                        views(a.window.decorView).filterIsInstance<TextView>().any {
                            it.text.toString() == "Tiếp nhận yêu cầu" && it is android.widget.Button
                        }
                    )
                    render(2)
                    assertTrue(
                        views(a.window.decorView).filterIsInstance<TextView>().any {
                            it.text.toString() == "Phân công kỹ thuật viên" &&
                                it is android.widget.Button
                        }
                    )
                    render(
                        4,
                        """, "assignments":[{"assignmentStatus":2,"technicianId":7,"technicianName":"Kỹ thuật viên thử"}]""",
                    )
                    assertTrue(
                        views(a.window.decorView).filterIsInstance<TextView>().any {
                            it.text.toString() == "Đề xuất lịch hẹn" && it is android.widget.Button
                        }
                    )
                    assertTrue(
                        views(a.window.decorView).any {
                            it.contentDescription == "Mở Dịch vụ và tình trạng thiết bị"
                        }
                    )
                    assertTrue(
                        views(a.window.decorView).any {
                            it.contentDescription == "Quay lại" && it.isShown
                        }
                    )
                }
                capture("manager-request")
            }
    }

    @Test
    fun customerCanRespondToProposedScheduleAndNoDuplicateStatusHistory() {
        ActivityScenario.launch<CustomerRepairDetailActivity>(
                Intent(context, CustomerRepairDetailActivity::class.java)
            )
            .use { scenario ->
                scenario.onActivity { a ->
                    val sample =
                        JsonParser.parseString(
                                """{"status":4,"shopName":"Cửa hàng thử giao diện","repairMethod":1,"description":"Thiết bị không hoạt động","services":[],"images":[],"schedules":[{"repairScheduleId":2,"status":1,"startTime":"2027-01-10T02:00:00","endTime":"2027-01-10T03:00:00","technicianName":"Kỹ thuật viên thử"}],"statusHistory":[]}"""
                            )
                            .asJsonObject
                    a.javaClass
                        .getDeclaredMethod(
                            "showRepairDetail",
                            com.google.gson.JsonObject::class.java,
                        )
                        .apply { isAccessible = true }
                        .invoke(a, sample)
                    val labels = views(a.window.decorView).filterIsInstance<TextView>()
                    assertTrue(labels.any { it.text.toString() == "Xác nhận lịch" && it.isShown })
                    assertTrue(
                        labels.any { it.text.toString() == "Từ chối và ghi lý do" && it.isShown }
                    )
                    assertFalse(labels.any { it.text.toString() == "Lịch sử trạng thái" })
                    assertTrue(
                        "UTC 02:00 must be displayed as Vietnam 09:00",
                        labels.any { it.text.contains("09:00") },
                    )
                }
                scenario.onActivity { a ->
                    views(a.window.decorView)
                        .filterIsInstance<android.widget.ScrollView>()
                        .first()
                        .fullScroll(View.FOCUS_DOWN)
                }
                capture("customer-schedule")
            }
    }

    @Test
    fun scheduleCardUsesNamesWordsAndVietnamTimeWithoutBrokenGlyph() {
        ActivityScenario.launch<WarrantyPoliciesActivity>(
                Intent(context, WarrantyPoliciesActivity::class.java)
            )
            .use { scenario ->
                scenario.onActivity { a ->
                    val adapter = ManagerScheduleAdapter {}
                    val holder = adapter.onCreateViewHolder(a.content, 0)
                    adapter.submitItems(
                        listOf(
                            ManagerScheduleItem(
                                9,
                                3,
                                "Nguyễn Văn An",
                                "Trần Thu Hà",
                                "Điện thoại không sạc",
                                "2026-12-07T00:20:00",
                                "2026-12-07T01:00:00",
                                "3",
                            )
                        )
                    )
                    adapter.onBindViewHolder(holder, 0)
                    a.content.addView(holder.itemView)
                    assertEquals("Đã hoàn thành", holder.binding.tvStatus.text.toString())
                    assertTrue(holder.binding.tvTime.text.contains("07:20"))
                    assertFalse(holder.binding.tvTime.text.contains("→"))
                    assertEquals(
                        "Kỹ thuật viên: Nguyễn Văn An",
                        holder.binding.tvTechnician.text.toString(),
                    )
                }
                capture("schedule-card")
            }
    }

    @Test
    fun warrantySelectedTabKeepsSameTextSizeAndOneLine() {
        ActivityScenario.launch<WarrantyPoliciesActivity>(
                Intent(context, WarrantyPoliciesActivity::class.java)
            )
            .use { scenario ->
                scenario.onActivity { a ->
                    val tabs =
                        views(a.window.decorView).filterIsInstance<android.widget.Button>().filter {
                            it.text.toString() in listOf("Dịch vụ", "Hạng mục", "Linh kiện")
                        }
                    tabs.forEach { it.performClick() }
                    tabs.forEach {
                        assertEquals(
                            14f,
                            it.textSize / a.resources.displayMetrics.scaledDensity,
                            0.1f,
                        )
                        assertEquals(1, it.maxLines)
                    }
                }
                capture("warranty-tabs")
            }
    }

    @Test
    fun bookingFormHasFeeAcknowledgementAndDoesNotCrashOnInflate() {
        ActivityScenario.launch<CreateRepairRequestActivity>(
                Intent(context, CreateRepairRequestActivity::class.java)
            )
            .use { scenario ->
                scenario.onActivity { a ->
                    assertTrue(
                        views(a.window.decorView).filterIsInstance<android.widget.CheckBox>().any {
                            it.text.contains("xác nhận các khoản phí")
                        }
                    )
                }
            }
    }
}
