package com.example.fixnear

import android.content.Intent
import android.graphics.Bitmap
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.fixnear.features.customer.repair.CustomerRepairDetailActivity
import com.example.fixnear.features.customer.review.CustomerReviewActivity
import com.example.fixnear.features.customer.review.MyReviewsActivity
import com.example.fixnear.features.shared.account.PersonalInfoActivity
import com.example.fixnear.features.shared.operations.ComplaintsActivity
import com.google.gson.JsonParser
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RepairExperienceUiTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context
        get() = instrumentation.targetContext

    private fun views(v: View): List<View> =
        listOf(v) +
            if (v is ViewGroup) (0 until v.childCount).flatMap { views(v.getChildAt(it)) }
            else emptyList()

    private fun capture(name: String) {
        instrumentation.waitForIdleSync()
        SystemClock.sleep(400)
        val bitmap = instrumentation.uiAutomation.takeScreenshot()
        File(context.getExternalFilesDir("repair-experience"), "$name.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
    }

    @Test
    fun personalEditorHasWorkingBackAndKeepsBottomNavigation() {
        // Đi theo luồng thật: tài khoản -> sửa hồ sơ -> quay lại tài khoản.
        ActivityScenario.launch<com.example.fixnear.features.shared.account.AccountCenterActivity>(
                Intent(
                    context,
                    com.example.fixnear.features.shared.account.AccountCenterActivity::class.java,
                )
            )
            .use { parent ->
                val monitor =
                    instrumentation.addMonitor(PersonalInfoActivity::class.java.name, null, false)
                var editor: android.app.Activity? = null
                try {
                    parent.onActivity {
                        it.startActivity(Intent(it, PersonalInfoActivity::class.java))
                    }
                    editor = monitor.waitForActivityWithTimeout(10000)
                    assertNotNull(editor)
                    instrumentation.runOnMainSync {
                        val activity = editor!!
                        assertTrue(activity.findViewById<View>(R.id.bottomNavigation).isShown)
                        val back =
                            views(activity.window.decorView).first {
                                it.contentDescription == "Quay lại"
                            }
                        assertTrue(back.isShown)
                        back.performClick()
                    }
                    val deadline = SystemClock.uptimeMillis() + 5000
                    while (
                        (!editor!!.isFinishing ||
                            parent.state != androidx.lifecycle.Lifecycle.State.RESUMED) &&
                            SystemClock.uptimeMillis() < deadline
                    ) SystemClock.sleep(100)
                    assertTrue(editor!!.isFinishing || editor!!.isDestroyed)
                    assertEquals(androidx.lifecycle.Lifecycle.State.RESUMED, parent.state)
                } finally {
                    instrumentation.removeMonitor(monitor)
                    instrumentation.runOnMainSync {
                        if (editor?.isFinishing == false) editor?.finish()
                    }
                }
            }
    }

    @Test
    fun detailHasVerticalMilestonesExpandableGroupsAndRoutesExistingReview() {
        ActivityScenario.launch<CustomerRepairDetailActivity>(
                Intent(context, CustomerRepairDetailActivity::class.java)
            )
            .use { scenario ->
                val reviewMonitor =
                    instrumentation.addMonitor(MyReviewsActivity::class.java.name, null, true)
                val formMonitor =
                    instrumentation.addMonitor(CustomerReviewActivity::class.java.name, null, true)
                try {
                    scenario.onActivity { a ->
                        val sample =
                            JsonParser.parseString(
                                    """{
                        "hasReviews":true,"status":10,"repairMethod":1,"shopName":"Cửa hàng minh họa",
                        "description":"Thiết bị không sạc được","services":[{"serviceName":"Kiểm tra cổng sạc"}],
                        "statusHistory":[{"newStatus":2,"createdAt":"2026-12-13T08:00:00","reason":"Đã tiếp nhận"},{"newStatus":10,"createdAt":"2026-12-13T10:00:00","reason":"Đã xác nhận thanh toán"}]
                    }"""
                                )
                                .asJsonObject
                        a.javaClass
                            .getDeclaredMethod(
                                "showRepairDetail",
                                com.google.gson.JsonObject::class.java,
                            )
                            .apply { isAccessible = true }
                            .invoke(a, sample)
                        a.findViewById<TextView>(R.id.tvState).text =
                            "Dữ liệu mẫu kiểm thử giao diện"
                        val all = views(a.window.decorView)
                        assertTrue(all.first { it.contentDescription == "Quay lại" }.isShown)
                        assertEquals(
                            9,
                            all.filterIsInstance<TextView>().count {
                                it.text.toString() == "Đã xong"
                            },
                        )
                        assertFalse(all.filterIsInstance<TextView>().any { it.text.contains("→") })
                        val description =
                            all.filterIsInstance<TextView>().first {
                                it.text.toString() == "Thiết bị không sạc được"
                            }
                        assertFalse(description.isShown)
                        all.first { it.contentDescription == "Mở Dịch vụ và tình trạng thiết bị" }
                            .performClick()
                        assertTrue(description.isShown)
                        all.first {
                                it.contentDescription == "Thu gọn Dịch vụ và tình trạng thiết bị"
                            }
                            .performClick()
                        assertFalse(description.isShown)
                        a.javaClass
                            .getDeclaredField("repairRequestId")
                            .apply { isAccessible = true }
                            .setInt(a, 1)
                        assertEquals(
                            "Đánh giá của tôi",
                            a.findViewById<TextView>(R.id.btnReview).text.toString(),
                        )
                        a.findViewById<View>(R.id.btnReview).performClick()
                    }
                    instrumentation.waitForIdleSync()
                    assertEquals(1, reviewMonitor.hits)
                    assertEquals(0, formMonitor.hits)
                    capture("repair-progress")
                    scenario.onActivity { a ->
                        views(a.window.decorView)
                            .filterIsInstance<android.widget.ScrollView>()
                            .first()
                            .fullScroll(View.FOCUS_DOWN)
                    }
                    capture("repair-groups")
                } finally {
                    instrumentation.removeMonitor(reviewMonitor)
                    instrumentation.removeMonitor(formMonitor)
                }
            }
    }

    @Test
    fun myComplaintsNeverHasNextPageButton() {
        ActivityScenario.launch<ComplaintsActivity>(Intent(context, ComplaintsActivity::class.java))
            .use { scenario ->
                scenario.onActivity { a ->
                    assertFalse(
                        views(a.window.decorView).filterIsInstance<TextView>().any {
                            it.text.toString() == "Trang tiếp theo"
                        }
                    )
                }
                capture("complaints")
            }
    }

    @Test
    fun myReviewsIsAReadOnlyDestinationWithBack() {
        ActivityScenario.launch<MyReviewsActivity>(Intent(context, MyReviewsActivity::class.java))
            .use { scenario ->
                scenario.onActivity { a ->
                    val all = views(a.window.decorView)
                    assertTrue(all.any { it.contentDescription == "Quay lại" && it.isShown })
                    assertFalse(
                        all.filterIsInstance<TextView>().any {
                            it.text.toString() == "Gửi đánh giá"
                        }
                    )
                }
            }
    }
}
