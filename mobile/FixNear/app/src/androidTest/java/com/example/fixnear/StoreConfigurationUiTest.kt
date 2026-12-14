package com.example.fixnear

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.fixnear.core.session.SessionManager
import com.example.fixnear.core.ui.BrandTextView
import com.example.fixnear.core.ui.CreamDialogs
import com.example.fixnear.features.auth.login.LoginActivity
import com.example.fixnear.features.manager.schedule.ManagerSchedulesActivity
import com.example.fixnear.features.manager.service.ShopServicesActivity
import com.example.fixnear.features.partner.home.PartnerHomeActivity
import com.example.fixnear.features.shared.operations.WorkflowHubActivity
import com.example.fixnear.features.shared.warranty.WarrantyPoliciesActivity
import java.io.File
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Chỉ kiểm tra bố cục và điều hướng; không tạo cửa hàng, gửi lời mời hoặc sửa cấu hình thật. */
@RunWith(AndroidJUnit4::class)
class StoreConfigurationUiTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context
        get() = instrumentation.targetContext

    private lateinit var original: Map<String, *>

    private fun views(v: View): List<View> =
        listOf(v) +
            if (v is ViewGroup) (0 until v.childCount).flatMap { views(v.getChildAt(it)) }
            else emptyList()

    @Before
    fun prepare() {
        original = context.getSharedPreferences("FixNearSession", Context.MODE_PRIVATE).all.toMap()
        SessionManager(context).saveLogin(-1, "Kiểm tra giao diện", 2, "invalid-ui-fixture")
        SessionManager(context).cachePartner(true)
    }

    @After
    fun restore() {
        val edit =
            context.getSharedPreferences("FixNearSession", Context.MODE_PRIVATE).edit().clear()
        original.forEach { (key, value) ->
            when (value) {
                is String -> edit.putString(key, value)
                is Int -> edit.putInt(key, value)
                is Long -> edit.putLong(key, value)
                is Boolean -> edit.putBoolean(key, value)
                is Float -> edit.putFloat(key, value)
                is Set<*> -> edit.putStringSet(key, value.filterIsInstance<String>().toSet())
            }
        }
        edit.commit()
    }

    private fun capture(name: String) {
        instrumentation.waitForIdleSync()
        SystemClock.sleep(500)
        val bitmap = instrumentation.uiAutomation.takeScreenshot()
        File(context.getExternalFilesDir("store-config"), "$name.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
    }

    private fun checkBrand(a: Activity) {
        views(a.window.decorView).filterIsInstance<BrandTextView>().forEach {
            assertEquals(32f, it.textSize / a.resources.displayMetrics.scaledDensity, 0.1f)
        }
    }

    @Test
    fun partnerHomeUsesSameFourTabsAndHasNoUnscopedWarranty() {
        ActivityScenario.launch<PartnerHomeActivity>(
                Intent(context, PartnerHomeActivity::class.java)
            )
            .use { scenario ->
                scenario.onActivity { a ->
                    val bar = a.findViewById<ViewGroup>(R.id.bottomNavigation)
                    assertEquals(
                        listOf("Cửa hàng", "Hồ sơ", "Vận hành", "Tài khoản"),
                        (0 until bar.childCount).map {
                            (bar.getChildAt(it) as TextView).text.toString()
                        },
                    )
                    assertFalse(
                        views(a.window.decorView).filterIsInstance<TextView>().any {
                            it.text.toString() == "Bảo hành"
                        }
                    )
                    checkBrand(a)
                }
                capture("partner-home")
            }
    }

    @Test
    fun workspaceHasOneStoreHeadingAndNoPartnerDossierShortcut() {
        ActivityScenario.launch<WorkflowHubActivity>(
                Intent(context, WorkflowHubActivity::class.java)
            )
            .use { scenario ->
                scenario.onActivity { a ->
                    val labels =
                        views(a.window.decorView).filterIsInstance<TextView>().map {
                            it.text.toString()
                        }
                    assertFalse(labels.contains("Cửa hàng của bạn"))
                    assertFalse(labels.contains("Hồ sơ đối tác"))
                    assertTrue(labels.contains("Các cửa hàng của bạn"))
                    checkBrand(a)
                }
                capture("store-workspace")
            }
    }

    @Test
    fun managerCalendarUsesSharedNavigation() {
        SessionManager(context).cachePartner(false)
        ActivityScenario.launch<ManagerSchedulesActivity>(
                Intent(context, ManagerSchedulesActivity::class.java)
            )
            .use { scenario ->
                scenario.onActivity { a ->
                    val bar = a.findViewById<ViewGroup>(R.id.bottomNavigation)
                    assertEquals(
                        listOf("Tổng quan", "Lịch hẹn", "Công việc", "Tài khoản"),
                        (0 until bar.childCount).map {
                            (bar.getChildAt(it) as TextView).text.toString()
                        },
                    )
                    assertNull(a.findViewById<View>(R.id.navHome))
                    checkBrand(a)
                }
                capture("manager-calendar")
            }
    }

    @Test
    fun servicesUseCommonTabsAndMatchingAddAction() {
        ActivityScenario.launch<ShopServicesActivity>(
                Intent(context, ShopServicesActivity::class.java)
            )
            .use { scenario ->
                scenario.onActivity { a ->
                    val labels = views(a.window.decorView).filterIsInstance<TextView>()
                    val tab = labels.first { it.text.toString() == "Bảng giá" }
                    assertTrue(tab.isShown)
                    tab.performClick()
                    assertTrue(labels.any { it.text.toString() == "Thêm bảng giá" && it.isShown })
                    checkBrand(a)
                }
                capture("service-prices")
            }
    }

    @Test
    fun warrantyConfigurationHasThreeCatalogTabsAndNoCustomerFilters() {
        ActivityScenario.launch<WarrantyPoliciesActivity>(
                Intent(context, WarrantyPoliciesActivity::class.java)
            )
            .use { scenario ->
                scenario.onActivity { a ->
                    val labels =
                        views(a.window.decorView).filterIsInstance<TextView>().map {
                            it.text.toString()
                        }
                    assertTrue(
                        labels.containsAll(
                            listOf("Cấu hình bảo hành", "Dịch vụ", "Hạng mục", "Linh kiện")
                        )
                    )
                    assertFalse(labels.contains("Hiệu lực phiếu"))
                    assertFalse(labels.contains("Trạng thái yêu cầu"))
                }
                capture("warranty-settings")
            }
    }

    @Test
    fun creamPopupAddsSpaceBetweenAdjacentFields() {
        ActivityScenario.launch<LoginActivity>(Intent(context, LoginActivity::class.java)).use {
            scenario ->
            var dialog: androidx.appcompat.app.AlertDialog? = null
            scenario.onActivity { a ->
                val box = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
                box.addView(EditText(a).apply { hint = "Email người nhận" })
                val reason =
                    EditText(a).apply {
                        hint = "Lý do yêu cầu"
                        minLines = 2
                    }
                box.addView(reason)
                dialog =
                    CreamDialogs.builder(a)
                        .setTitle("Tạo yêu cầu")
                        .setView(box)
                        .setNegativeButton("Hủy", null)
                        .setPositiveButton("Gửi yêu cầu", null)
                        .show()
                assertTrue(
                    (reason.layoutParams as LinearLayout.LayoutParams).topMargin >=
                        (12 * a.resources.displayMetrics.density).toInt()
                )
            }
            capture("spaced-popup")
            scenario.onActivity { dialog?.dismiss() }
        }
    }

    @Test
    fun technicianInvitationDoesNotRenderDatabaseCodes() {
        ActivityScenario.launch<LoginActivity>(Intent(context, LoginActivity::class.java)).use {
            scenario ->
            scenario.onActivity { a ->
                val adapter =
                    com.example.fixnear.features.technician.invitation.TechnicianInvitationAdapter(
                        {},
                        {},
                    )
                val holder = adapter.onCreateViewHolder(LinearLayout(a), 0)
                holder.bind(
                    com.example.fixnear.data.dto.shop.TechnicianInvitation(
                        23,
                        17,
                        "Cửa hàng minh họa",
                        "demo@test.invalid",
                        2,
                        "2026-12-01T08:00:00",
                        "2026-12-08T08:00:00",
                    )
                )
                assertEquals(
                    View.GONE,
                    holder.itemView.findViewById<View>(R.id.tvInvitationId).visibility,
                )
                assertEquals(
                    View.GONE,
                    holder.itemView.findViewById<View>(R.id.tvInvitationShopId).visibility,
                )
            }
        }
    }
}
