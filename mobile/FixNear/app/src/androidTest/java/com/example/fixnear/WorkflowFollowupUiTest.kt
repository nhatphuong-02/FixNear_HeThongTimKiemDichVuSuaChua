package com.example.fixnear

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.text.InputType
import android.text.method.PasswordTransformationMethod
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.fixnear.core.ui.CreamDialogs
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WorkflowFollowupUiTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context
        get() = instrumentation.targetContext

    private fun views(v: View): List<View> =
        listOf(v) +
            if (v is ViewGroup) (0 until v.childCount).flatMap { views(v.getChildAt(it)) }
            else emptyList()

    private fun capture(name: String) {
        instrumentation.waitForIdleSync()
        android.os.SystemClock.sleep(600)
        val bitmap = instrumentation.uiAutomation.takeScreenshot()
        File(context.getExternalFilesDir("followup-previews"), "$name.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
    }

    @Test
    fun creamPopupHasReadableSecretInputAndToggleHiddenByDefault() {
        ActivityScenario.launch<Activity>(
                Intent(context, com.example.fixnear.features.auth.login.LoginActivity::class.java)
            )
            .use { scenario ->
                var dialog: androidx.appcompat.app.AlertDialog? = null
                scenario.onActivity { a ->
                    val content = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
                    val password =
                        EditText(a).apply {
                            inputType =
                                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                            setText("Strong123!")
                        }
                    content.addView(password)
                    dialog =
                        CreamDialogs.builder(a)
                            .setTitle("Mật khẩu tài khoản")
                            .setMessage(
                                "Nội dung popup dùng màu kem, nút xác nhận và hủy có màu riêng."
                            )
                            .setView(content)
                            .setNegativeButton("Hủy", null)
                            .setPositiveButton("Xác nhận", null)
                            .show()
                    assertTrue(password.transformationMethod is PasswordTransformationMethod)
                    assertEquals(a.getColor(R.color.text_primary_card), password.currentTextColor)
                    val toggle = views(content).filterIsInstance<CheckBox>().single()
                    toggle.isChecked = true
                    assertNull(password.transformationMethod)
                    toggle.isChecked = false
                }
                capture("cream-popup")
                scenario.onActivity {
                    assertNotEquals(
                        dialog!!.getButton(-1).backgroundTintList?.defaultColor,
                        dialog!!.getButton(-2).backgroundTintList?.defaultColor,
                    )
                    dialog?.dismiss()
                }
            }
    }

    @Test
    fun personalRootHasNavigationInsteadOfBack() {
        ActivityScenario.launch<Activity>(
                Intent(
                    context,
                    com.example.fixnear.features.shared.account.AccountCenterActivity::class.java,
                )
            )
            .use { scenario ->
                scenario.onActivity { a ->
                    assertTrue(a.findViewById<View>(R.id.bottomNavigation).isShown)
                    assertFalse(
                        views(a.window.decorView).any {
                            it.contentDescription == "Quay lại" && it.isShown
                        }
                    )
                }
                capture("account-navigation")
            }
    }

    @Test
    fun warrantyUsesOneDateRowAndHidesEmptyNextPage() {
        ActivityScenario.launch<Activity>(
                Intent(
                    context,
                    com.example.fixnear.features.shared.warranty.WarrantyCenterActivity::class.java,
                )
            )
            .use { scenario ->
                scenario.onActivity { a ->
                    val all = views(a.window.decorView).filterIsInstance<TextView>()
                    val from = all.first { it.text.startsWith("Từ:") }
                    val to = all.first { it.text.startsWith("Đến:") }
                    assertSame(from.parent, to.parent)
                    assertFalse(all.first { it.text.toString() == "Xem thêm kết quả" }.isShown)
                    assertTrue(all.any { it.text.toString() == "Tra cứu" })
                }
                capture("warranty-filters")
            }
    }

    @Test
    fun nearbyShowsWebFiltersWithoutGpsPromptOnOpen() {
        ActivityScenario.launch<Activity>(
                Intent(
                    context,
                    com.example.fixnear.features.customer.discovery.NearbyShopsActivity::class.java,
                )
            )
            .use { scenario ->
                scenario.onActivity { a ->
                    val all = views(a.window.decorView).filterIsInstance<TextView>()
                    assertTrue(all.any { it.text.toString() == "Bán kính tìm kiếm" })
                    assertTrue(all.any { it.text.toString() == "Nhập tọa độ khác" })
                    assertEquals(2, views(a.window.decorView).filterIsInstance<Spinner>().size)
                }
                capture("nearby-filters")
            }
    }

    @Test
    fun catalogProposalNeverAsksUserForInternalCodeOrManualCategoryLoad() {
        ActivityScenario.launch<Activity>(
                Intent(
                        context,
                        com.example.fixnear.features.shared.operations
                                .CatalogProposalsActivity::class
                            .java,
                    )
                    .putExtra("form", true)
                    .putExtra("SHOP_ID", 1)
            )
            .use { scenario ->
                scenario.onActivity { a ->
                    val all = views(a.window.decorView).filterIsInstance<TextView>()
                    assertFalse(
                        all.any {
                            it.text.toString().startsWith("Mã (") ||
                                it.text.toString() == "Tải nhóm dịch vụ"
                        }
                    )
                }
                capture("catalog-proposal")
            }
    }
}
