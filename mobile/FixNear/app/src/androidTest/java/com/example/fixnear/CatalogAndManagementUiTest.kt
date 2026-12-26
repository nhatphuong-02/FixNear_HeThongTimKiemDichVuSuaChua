package com.example.fixnear

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.fixnear.core.ui.UiDisplay
import com.example.fixnear.data.repository.ServiceCatalogRepository
import com.example.fixnear.features.auth.login.LoginActivity
import com.example.fixnear.features.customer.discovery.NearbyShopsActivity
import com.example.fixnear.features.manager.member.ShopMembersActivity
import com.example.fixnear.features.shared.operations.ShopCatalogActivity
import com.example.fixnear.features.technician.profile.showProfessionalSkillsDialog
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** GET danh mục thật để bắt lỗi pageSize backend; không gửi lời mời hay sửa bảng giá. */
@RunWith(AndroidJUnit4::class)
class CatalogAndManagementUiTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context
        get() = instrumentation.targetContext

    private fun views(view: View): List<View> =
        listOf(view) +
            if (view is ViewGroup) (0 until view.childCount).flatMap { views(view.getChildAt(it)) }
            else emptyList()

    private fun capture(name: String) {
        instrumentation.waitForIdleSync()
        SystemClock.sleep(500)
        val bitmap = instrumentation.uiAutomation.takeScreenshot()
        File(context.getExternalFilesDir("catalog-polish"), "$name.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
    }

    @Test
    fun serviceCatalogLoadsEveryPageWithinBackendLimit() = runBlocking {
        val response = ServiceCatalogRepository.all()
        assertTrue("Public catalog HTTP ${response.code()}", response.isSuccessful)
        val page = response.body()!!
        assertEquals(page.total, page.data.size)
        assertTrue(page.data.isNotEmpty())
        assertTrue(page.data.all { it.serviceId > 0 && it.serviceName.isNotBlank() })
    }

    @Test
    fun nearbyLoadsServicesAndUsesSpacedCreamLocationActions() {
        ActivityScenario.launch<NearbyShopsActivity>(
                Intent(context, NearbyShopsActivity::class.java)
            )
            .use { scenario ->
                var loaded = false
                val deadline = SystemClock.uptimeMillis() + 20000
                while (!loaded && SystemClock.uptimeMillis() < deadline) {
                    scenario.onActivity { activity ->
                        val spinner =
                            views(activity.window.decorView).filterIsInstance<Spinner>().first()
                        loaded =
                            spinner.count > 0 &&
                                !spinner.selectedItem.toString().contains("tải", true)
                    }
                    if (!loaded) SystemClock.sleep(200)
                }
                assertTrue("Service spinner must finish loading", loaded)
                scenario.onActivity { activity ->
                    val all = views(activity.window.decorView)
                    assertTrue(all.filterIsInstance<EditText>().isEmpty())
                    val buttons =
                        all.filterIsInstance<Button>().filter {
                            it.text.toString() in
                                listOf("GPS", "Mặc định", "Địa chỉ", "Nhập tọa độ khác")
                        }
                    assertEquals(4, buttons.size)
                    buttons.forEach {
                        assertEquals(
                            activity.getColor(R.color.card_cream_variant),
                            it.backgroundTintList!!.defaultColor,
                        )
                    }
                    val second = buttons.first { it.text.toString() == "Mặc định" }
                    assertTrue(
                        (second.layoutParams as ViewGroup.MarginLayoutParams).marginStart > 0
                    )
                }
                capture("nearby-loaded")
            }
    }

    @Test
    fun skillsPopupActuallyOpensLoadsChecksAndAppliesSelection() {
        ActivityScenario.launch<LoginActivity>(Intent(context, LoginActivity::class.java)).use {
            scenario ->
            var selected = emptyMap<Int, String>()
            var dialog: androidx.appcompat.app.AlertDialog? = null
            scenario.onActivity {
                dialog = showProfessionalSkillsDialog(it, selected) { value -> selected = value }
            }
            var ready = false
            val deadline = SystemClock.uptimeMillis() + 20000
            while (!ready && SystemClock.uptimeMillis() < deadline) {
                scenario.onActivity {
                    ready =
                        views(dialog!!.window!!.decorView)
                            .filterIsInstance<ListView>()
                            .first()
                            .count > 0 && dialog!!.getButton(-1).isEnabled
                }
                if (!ready) SystemClock.sleep(200)
            }
            assertTrue("Skills popup must load actual services", ready)
            capture("skills-selector")
            scenario.onActivity {
                val list = views(dialog!!.window!!.decorView).filterIsInstance<ListView>().first()
                list.performItemClick(list.getChildAt(0), 0, list.adapter.getItemId(0))
                dialog!!.getButton(-1).performClick()
            }
            assertEquals(1, selected.size)
        }
    }

    @Test
    fun managementPagesHaveTabsBackAndNoRoleCaptions() {
        listOf(ShopCatalogActivity::class.java, ShopMembersActivity::class.java).forEach { type ->
            ActivityScenario.launch<Activity>(Intent(context, type)).use { scenario ->
                scenario.onActivity { activity ->
                    val all = views(activity.window.decorView)
                    assertTrue(all.any { it.contentDescription == "Quay lại" && it.isShown })
                    assertFalse(
                        all.filterIsInstance<TextView>().any {
                            it.isShown && UiDisplay.isRoleCaption(it.text.toString())
                        }
                    )
                    val second =
                        all.filterIsInstance<Button>().first {
                            it.text.toString() ==
                                if (type == ShopCatalogActivity::class.java) "Linh kiện"
                                else "Lịch sử"
                        }
                    if (activity is ShopMembersActivity) {
                        // Chỉ nạp snapshot vào bộ trình bày UI; không tạo/sửa lời mời thật.
                        val snapshot =
                            com.google.gson.JsonParser.parseString(
                                    """{"technicianName":"Kỹ thuật viên minh họa","email":"demo@test.invalid","status":2,"expiresAt":"2026-12-20T08:00:00"}"""
                                )
                                .asJsonObject
                        ShopMembersActivity::class
                            .java
                            .getDeclaredField("invitations")
                            .apply { isAccessible = true }
                            .set(activity, listOf(snapshot))
                    }
                    assertTrue(second.isShown)
                    second.performClick()
                    if (activity is ShopMembersActivity) {
                        assertTrue(
                            views(activity.window.decorView).filterIsInstance<TextView>().any {
                                it.text.toString() == "Đã chấp nhận"
                            }
                        )
                        assertFalse(
                            views(activity.window.decorView).filterIsInstance<TextView>().any {
                                it.text.toString() == "Trạng thái: 2"
                            }
                        )
                    }
                    assertTrue(second.isSelected)
                }
                capture(
                    if (type == ShopCatalogActivity::class.java) "catalog-tabs"
                    else "members-history"
                )
            }
        }
    }
}
