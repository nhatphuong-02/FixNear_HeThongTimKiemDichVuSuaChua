package com.example.fixnear

import android.app.Activity
import android.content.Intent
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.fixnear.core.session.SessionManager
import com.example.fixnear.databinding.ItemQuoteDetailBinding
import com.example.fixnear.features.technician.quote.QuoteDetailActivity
import com.example.fixnear.features.technician.quote.QuoteDetailAdapter
import com.example.fixnear.features.technician.quote.logic.QuoteDraftItem
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Render dữ liệu mẫu và GET công khai thật; không gửi báo giá, hủy lịch hoặc ghi nhận linh kiện.
 */
@RunWith(AndroidJUnit4::class)
class WorkflowParityUiTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context
        get() = instrumentation.targetContext

    private val prefs
        get() = context.getSharedPreferences("FixNearSession", android.content.Context.MODE_PRIVATE)

    private lateinit var saved: Map<String, *>

    @Before
    fun prepare() {
        saved = prefs.all.toMap()
        SessionManager(context).saveLogin(-1, "Kiểm tra", 2, "invalid-preview-token")
        SessionManager(context).cachePartner(false)
    }

    @After
    fun restore() {
        prefs
            .edit()
            .clear()
            .apply {
                saved.forEach { (key, value) ->
                    when (value) {
                        is String -> putString(key, value)
                        is Int -> putInt(key, value)
                        is Long -> putLong(key, value)
                        is Boolean -> putBoolean(key, value)
                        is Float -> putFloat(key, value)
                        is Set<*> -> putStringSet(key, value.filterIsInstance<String>().toSet())
                    }
                }
            }
            .commit()
    }

    private fun views(view: View): List<View> =
        listOf(view) +
            if (view is ViewGroup) (0 until view.childCount).flatMap { views(view.getChildAt(it)) }
            else emptyList()

    private val quote
        get() =
            JsonParser.parseString(
                    """{"quoteId":1,"quoteNumber":"BG-test","totalAmount":580000,"travelFee":20000,"platformFee":15000,"isSupplemental":false,"status":2,"customerResponse":null,"details":[{"itemName":"Thay pin iPhone","description":"Dịch vụ","quantity":1,"unitPrice":580000,"amount":580000}]}"""
                )
                .asJsonObject

    @Test
    fun overdueAppointmentHasActionToCancelAndProposeNewTime() {
        val type =
            com.example.fixnear.features.manager.repair.ManagerRepairDetailActivity::class.java
        ActivityScenario.launch<
                com.example.fixnear.features.manager.repair.ManagerRepairDetailActivity
            >(
                Intent(context, type).putExtra("SHOP_ID", 1)
            )
            .use { scenario ->
                scenario.onActivity { a ->
                    val data =
                        JsonParser.parseString(
                                """{"status":4,"assignments":[{"assignmentStatus":2,"technicianId":1}],"schedules":[{"repairScheduleId":3,"isCurrent":true,"status":1,"endTime":"2020-01-01T09:00:00Z"}]}"""
                            )
                            .asJsonObject
                    a.javaClass
                        .getDeclaredMethod("render", JsonObject::class.java)
                        .apply { isAccessible = true }
                        .invoke(a, data)
                    assertTrue(
                        views(a.window.decorView).filterIsInstance<TextView>().any {
                            it.text.toString() == "Hủy lịch quá hạn và hẹn lại"
                        }
                    )
                }
            }
    }

    @Test
    fun managerQuoteActionOpensCorrectQuoteWithoutSendingIt() {
        val type =
            com.example.fixnear.features.manager.repair.ManagerRepairDetailActivity::class.java
        ActivityScenario.launch<
                com.example.fixnear.features.manager.repair.ManagerRepairDetailActivity
            >(
                Intent(context, type).putExtra("SHOP_ID", 1)
            )
            .use { scenario ->
                val target =
                    com.example.fixnear.features.shared.operations.QuoteReadActivity::class.java
                val monitor = instrumentation.addMonitor(target.name, null, false)
                try {
                    scenario.onActivity { a ->
                        val data =
                            JsonParser.parseString(
                                    """{"status":5,"quotes":[{"quoteId":7,"status":1,"isSupplemental":false}]}"""
                                )
                                .asJsonObject
                        a.javaClass
                            .getDeclaredMethod("render", JsonObject::class.java)
                            .apply { isAccessible = true }
                            .invoke(a, data)
                        views(a.window.decorView)
                            .filterIsInstance<TextView>()
                            .first { it.text.toString() == "Xem chi tiết và gửi báo giá" }
                            .performClick()
                    }
                    val opened = instrumentation.waitForMonitorWithTimeout(monitor, 5000)
                    assertNotNull(opened)
                    assertEquals(7, opened!!.intent.getIntExtra("QUOTE_ID", 0))
                    instrumentation.runOnMainSync { opened.finish() }
                } finally {
                    instrumentation.removeMonitor(monitor)
                }
            }
    }

    @Test
    fun navigationScaleIsIdenticalAcrossRootPagesOfAllActors() {
        val pages =
            listOf(
                Triple(
                    1,
                    false,
                    com.example.fixnear.features.customer.home.HomeActivity::class.java,
                ),
                Triple(
                    1,
                    false,
                    com.example.fixnear.features.customer.catalog.CustomerCatalogActivity::class
                        .java,
                ),
                Triple(
                    2,
                    false,
                    com.example.fixnear.features.manager.home.ManagerHomeActivity::class.java,
                ),
                Triple(
                    2,
                    false,
                    com.example.fixnear.features.manager.schedule.ManagerSchedulesActivity::class
                        .java,
                ),
                Triple(
                    2,
                    true,
                    com.example.fixnear.features.partner.home.PartnerHomeActivity::class.java,
                ),
                Triple(
                    2,
                    true,
                    com.example.fixnear.features.shared.operations.WorkflowHubActivity::class.java,
                ),
                Triple(
                    3,
                    false,
                    com.example.fixnear.features.technician.assignment.AssignmentActivity::class
                        .java,
                ),
                Triple(
                    3,
                    false,
                    com.example.fixnear.features.technician.schedule
                            .TechnicianScheduleActivity::class
                        .java,
                ),
                Triple(
                    3,
                    false,
                    com.example.fixnear.features.technician.review.TechnicianReviewsActivity::class
                        .java,
                ),
                Triple(
                    3,
                    false,
                    com.example.fixnear.features.shared.account.AccountCenterActivity::class.java,
                ),
            )
        pages.forEach { (role, partner, type) ->
            SessionManager(context).saveLogin(-1, "Kiểm tra", role, "invalid-preview-token")
            SessionManager(context).cachePartner(partner)
            ActivityScenario.launch<Activity>(Intent(context, type).putExtra("SHOP_ID", 1)).use {
                scenario ->
                instrumentation.waitForIdleSync()
                SystemClock.sleep(300)
                scenario.onActivity { a ->
                    val ids =
                        setOf(
                            R.id.bottomNavigation,
                            R.id.tabAssignmentSection,
                            R.id.tabScheduleSection,
                            R.id.tabReviewsSection,
                            R.id.tabFeedbackSection,
                        )
                    val bar = views(a.window.decorView).firstOrNull { it.id in ids }
                    assertNotNull("Navigation ${type.simpleName}", bar)
                    val density = a.resources.displayMetrics.density
                    assertEquals(type.simpleName, 64f, bar!!.layoutParams.height / density, 1f)
                    views(bar).forEach { view ->
                        if (view is android.widget.ImageView)
                            assertEquals(
                                type.simpleName,
                                20f,
                                view.layoutParams.width / density,
                                1f,
                            )
                        if (view is TextView) {
                            assertEquals(
                                type.simpleName,
                                11f,
                                view.textSize / a.resources.displayMetrics.scaledDensity,
                                0.5f,
                            )
                            view.compoundDrawables.filterNotNull().forEach { drawable ->
                                assertEquals(
                                    type.simpleName,
                                    20f,
                                    drawable.bounds.width() / density,
                                    1f,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun technicianShowsServerLineAmount() {
        ActivityScenario.launch<QuoteDetailActivity>(
                Intent(context, QuoteDetailActivity::class.java)
            )
            .use { scenario ->
                scenario.onActivity { a ->
                    val adapter = QuoteDetailAdapter(readOnly = true, onRemove = {})
                    adapter.submitList(
                        listOf(
                            QuoteDraftItem(
                                1,
                                7,
                                "Thay pin iPhone",
                                1.0,
                                180000.0,
                                serverAmount = 180000.0,
                            )
                        )
                    )
                    val holder = adapter.onCreateViewHolder(FrameLayout(a), 0)
                    adapter.onBindViewHolder(holder, 0)
                    assertTrue(
                        ItemQuoteDetailBinding.bind(holder.itemView)
                            .tvQuoteItemAmount
                            .text
                            .contains("180.000")
                    )
                }
            }
    }

    @Test
    fun customerListAndDetailBothIncludeTravelAndPlatformFees() {
        val types =
            listOf(
                com.example.fixnear.features.customer.quote.CustomerQuotesActivity::class.java to
                    "addQuote",
                com.example.fixnear.features.customer.quote.CustomerQuoteDetailActivity::class
                    .java to "render",
            )
        SessionManager(context).saveLogin(-1, "Kiểm tra", 1, "invalid-preview-token")
        types.forEach { (type, method) ->
            ActivityScenario.launch<Activity>(Intent(context, type)).use { scenario ->
                scenario.onActivity { a ->
                    a.javaClass
                        .getDeclaredMethod(method, JsonObject::class.java)
                        .apply { isAccessible = true }
                        .invoke(a, quote)
                    assertTrue(
                        type.simpleName,
                        views(a.window.decorView).filterIsInstance<TextView>().any {
                            it.text.contains("615.000")
                        },
                    )
                }
            }
        }
    }

    @Test
    fun selectedBatteryServiceComesFirstAndBookingUsesThatSelection() {
        val type = com.example.fixnear.features.customer.shop.ShopDetailActivity::class.java
        ActivityScenario.launch<com.example.fixnear.features.customer.shop.ShopDetailActivity>(
                Intent(context, type)
                    .putExtra("SHOP_ID", 1)
                    .putExtra("SERVICE_ID", 7)
                    .putExtra("SERVICE_NAME", "Thay pin iPhone")
            )
            .use { scenario ->
                var ready = false
                val deadline = SystemClock.uptimeMillis() + 20000
                while (!ready && SystemClock.uptimeMillis() < deadline) {
                    scenario.onActivity { a ->
                        val field =
                            a.javaClass.getDeclaredField("binding").apply { isAccessible = true }
                        val b =
                            field.get(a)
                                as com.example.fixnear.databinding.ActivityShopDetailBinding
                        ready =
                            (b.rvServices.adapter?.itemCount ?: 0) >= 2 && b.btnBooking.isEnabled
                        if (ready) {
                            val adapter =
                                b.rvServices.adapter
                                    as
                                    com.example.fixnear.features.customer.shop.ShopServiceCardAdapter
                            assertEquals(7, adapter.getSelectedItem()!!.serviceId)
                            val holder = adapter.onCreateViewHolder(b.rvServices, 0)
                            adapter.onBindViewHolder(holder, 0)
                            assertEquals(
                                "Thay pin iPhone",
                                holder.binding.tvServiceName.text.toString(),
                            )
                        }
                    }
                    if (!ready) SystemClock.sleep(200)
                }
                assertTrue("Không tải đủ hai dịch vụ của cửa hàng", ready)
            }
    }

    @Test
    fun shortcutsHideConfigurationAndOpenRoleFunctions() {
        val type = com.example.fixnear.features.manager.home.ManagerHomeActivity::class.java
        ActivityScenario.launch<com.example.fixnear.features.manager.home.ManagerHomeActivity>(
                Intent(context, type).putExtra("SHOP_ID", 1)
            )
            .use { scenario ->
                val target =
                    com.example.fixnear.features.shared.operations.RoleFunctionsActivity::class.java
                val monitor = instrumentation.addMonitor(target.name, null, false)
                try {
                    scenario.onActivity { a ->
                        val all = views(a.window.decorView)
                        assertFalse(
                            all.filterIsInstance<TextView>().any {
                                it.isShown && it.text.contains("Cấu hình")
                            }
                        )
                        all.filterIsInstance<TextView>()
                            .first { it.isShown && it.text.toString() == "Tất cả" }
                            .performClick()
                    }
                    val opened = instrumentation.waitForMonitorWithTimeout(monitor, 5000)
                    assertNotNull(opened)
                    instrumentation.runOnMainSync { opened!!.finish() }
                } finally {
                    instrumentation.removeMonitor(monitor)
                }
            }
    }

    @Test
    fun managerWorkspaceDoesNotReopenItsOwnDashboard() {
        ActivityScenario.launch<
                com.example.fixnear.features.shared.operations.ShopWorkspaceActivity
            >(
                Intent(
                        context,
                        com.example.fixnear.features.shared.operations.ShopWorkspaceActivity::class
                            .java,
                    )
                    .putExtra("SHOP_ID", 1)
            )
            .use { scenario ->
                scenario.onActivity { a ->
                    assertFalse(
                        views(a.window.decorView).filterIsInstance<TextView>().any {
                            it.text.contains("Mở bảng điều hành")
                        }
                    )
                }
            }
    }
}
