package com.example.fixnear

import android.content.Intent
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.fixnear.data.dto.billing.*
import com.example.fixnear.data.dto.quote.*
import com.example.fixnear.features.manager.repair.ManagerRepairDetailActivity
import com.example.fixnear.features.shared.operations.BillingActivity
import com.example.fixnear.features.shared.operations.QuoteReadActivity
import com.example.fixnear.features.technician.repair.RepairProgressActivity
import java.io.File
import java.math.BigDecimal
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Dữ liệu mẫu chỉ render; không tiếp nhận yêu cầu hoặc xác nhận thanh toán thật. */
@RunWith(AndroidJUnit4::class)
class LayoutAndDocumentUiTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val context
        get() = inst.targetContext

    private fun views(v: View): List<View> =
        listOf(v) +
            if (v is ViewGroup) (0 until v.childCount).flatMap { views(v.getChildAt(it)) }
            else emptyList()

    private fun capture(name: String) {
        inst.waitForIdleSync()
        // Accessibility kết nối bất đồng bộ ở lần chụp đầu tiên của runner.
        // Chờ đúng cửa sổ app; không chấp nhận ảnh launcher hoặc hộp thoại hệ thống.
        val deadline = SystemClock.uptimeMillis() + 10000
        while (
            inst.uiAutomation.rootInActiveWindow?.packageName?.toString() != context.packageName &&
                SystemClock.uptimeMillis() < deadline
        ) {
            SystemClock.sleep(200)
        }
        assertEquals(
            context.packageName,
            inst.uiAutomation.rootInActiveWindow?.packageName?.toString(),
        )
        val bitmap = inst.uiAutomation.takeScreenshot()
        File(context.getExternalFilesDir("layout-documents"), name + ".png").outputStream().use {
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
    }

    private fun n(value: Int) = BigDecimal(value)

    @Test
    fun invoiceUsesGroupedLinesAndDoesNotRenderGeneratedIdentityTitles() {
        ActivityScenario.launch<BillingActivity>(Intent(context, BillingActivity::class.java))
            .use { scenario ->
                scenario.onActivity { a ->
                    val b =
                        BillingRecord(
                            1,
                            "INV-20261213-87c2cc651c25440a8de0ffbdaf985344",
                            n(495000),
                            n(10000),
                            n(5000),
                            1,
                            null,
                            null,
                            null,
                            listOf(
                                BillLine(
                                    "BG-43f367715c8b4a85 - Hạng mục 15",
                                    n(1),
                                    n(200000),
                                    n(200000),
                                ),
                                BillLine("Thay pin điện thoại", n(1), n(100000), n(100000)),
                                BillLine("Kiểm tra nguồn", n(1), n(180000), n(180000)),
                            ),
                        )
                    a.javaClass
                        .getDeclaredMethod("render", BillingRecord::class.java)
                        .apply { isAccessible = true }
                        .invoke(a, b)
                    assertEquals(
                        3,
                        a.findViewById<LinearLayout>(R.id.documentGroupLines).childCount,
                    )
                    assertFalse(
                        views(a.window.decorView).filterIsInstance<TextView>().any {
                            it.text.contains("INV-") || it.text.contains("BG-")
                        }
                    )
                    assertTrue(
                        views(a.window.decorView).any { it.contentDescription == "Tải lại dữ liệu" }
                    )
                }
                capture("invoice-grouped")
            }
    }

    @Test
    fun managerQuoteUsesSameDocumentSectionsAndPreservesWarranty() {
        ActivityScenario.launch<QuoteReadActivity>(Intent(context, QuoteReadActivity::class.java))
            .use { scenario ->
                scenario.onActivity { a ->
                    val q =
                        QuoteReadRecord(
                            1,
                            "BG-43f367715c8b4a85",
                            1,
                            n(480000),
                            n(10000),
                            n(5000),
                            false,
                            null,
                            listOf(
                                QuoteReadLine(
                                    "Thay pin điện thoại",
                                    n(1),
                                    n(200000),
                                    n(200000),
                                    90,
                                    "Lỗi linh kiện",
                                )
                            ),
                            emptyList(),
                        )
                    val rows = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
                    a.content.addView(rows)
                    a.javaClass
                        .getDeclaredMethod(
                            "render",
                            QuoteReadRecord::class.java,
                            LinearLayout::class.java,
                        )
                        .apply { isAccessible = true }
                        .invoke(a, q, rows)
                    assertEquals(
                        1,
                        a.findViewById<LinearLayout>(R.id.documentGroupLines).childCount,
                    )
                    assertTrue(
                        a.findViewById<TextView>(R.id.documentLineWarranty).text.contains("90 ngày")
                    )
                }
                capture("quote-grouped")
            }
    }

    @Test
    fun acceptanceDialogKeepsVisibleDarkTextOnOrangeButton() {
        ActivityScenario.launch<ManagerRepairDetailActivity>(
                Intent(context, ManagerRepairDetailActivity::class.java)
            )
            .use { scenario ->
                scenario.onActivity { a ->
                    a.javaClass
                        .getDeclaredMethod("decide", Boolean::class.javaPrimitiveType)
                        .apply { isAccessible = true }
                        .invoke(a, true)
                }
                inst.waitForIdleSync()
                SystemClock.sleep(400)
                val root = inst.uiAutomation.rootInActiveWindow
                assertTrue(
                    root.findAccessibilityNodeInfosByText("Tiếp nhận").any {
                        it.text?.toString() == "Tiếp nhận" &&
                            it.className?.toString()?.endsWith("Button") == true &&
                            it.isVisibleToUser
                    }
                )
                capture("acceptance-popup")
                // Không nhấn nút xác nhận; đóng popup sau khi chụp nhãn thật.
                inst.uiAutomation.performGlobalAction(
                    android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK
                )
            }
    }

    @Test
    fun technicianRepairIncludesPreserveAllInputAndHistoryIds() {
        ActivityScenario.launch<RepairProgressActivity>(
                Intent(context, RepairProgressActivity::class.java)
            )
            .use { scenario ->
                scenario.onActivity { a ->
                    listOf(
                            R.id.spinnerRepairPart,
                            R.id.edtRepairPartQuantity,
                            R.id.edtRepairPartNote,
                            R.id.layoutPartHistoryItems,
                            R.id.edtRepairResult,
                            R.id.btnCompleteRepair,
                        )
                        .forEach { assertNotNull(a.findViewById<View>(it)) }
                    assertFalse(a.findViewById<Button>(R.id.btnRecordRepairPart).isEnabled)
                    views(a.window.decorView)
                        .filterIsInstance<ScrollView>()
                        .first()
                        .smoothScrollTo(0, 650)
                }
                capture("technician-parts")
            }
    }
}
