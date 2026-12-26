package com.example.fixnear

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.fixnear.core.session.SessionManager
import com.example.fixnear.features.customer.home.HomeActivity
import com.example.fixnear.features.manager.home.ManagerHomeActivity
import com.example.fixnear.features.partner.home.PartnerHomeActivity
import com.example.fixnear.features.technician.assignment.AssignmentActivity
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Kiểm tra màn hình thật trên emulator, không tạo đơn hoặc thay đổi dữ liệu backend. */
@RunWith(AndroidJUnit4::class)
class ActorScreenSmokeTest {
    @Test
    fun allActorEntryScreensInflateAndCapture() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val preferences = context.getSharedPreferences("FixNearSession", Context.MODE_PRIVATE)
        val previous = preferences.all.toMap()
        try {
            val screens =
                listOf(
                    Triple("customer", HomeActivity::class.java, 1),
                    Triple("manager", ManagerHomeActivity::class.java, 2),
                    Triple("partner", PartnerHomeActivity::class.java, 2),
                    Triple("technician", AssignmentActivity::class.java, 3),
                    Triple(
                        "customer-catalog",
                        com.example.fixnear.features.customer.catalog.CustomerCatalogActivity::class
                            .java,
                        1,
                    ),
                    Triple(
                        "customer-requests",
                        com.example.fixnear.features.customer.repair
                                .CustomerRepairRequestsActivity::class
                            .java,
                        1,
                    ),
                    Triple(
                        "technician-account",
                        com.example.fixnear.features.technician.account
                                .TechnicianAccountActivity::class
                            .java,
                        3,
                    ),
                    Triple(
                        "partner-requests",
                        com.example.fixnear.features.partner.requests.PartnerRequestsActivity::class
                            .java,
                        2,
                    ),
                )
            for ((name, activity, role) in screens) {
                // Token cố ý không hợp lệ: chỉ kiểm tra hiển thị/loading/error, không mạo danh tài
                // khoản thật.
                SessionManager(context)
                    .saveLogin(-1, "Bản xem trước", role, "ui-preview-invalid-token")
                ActivityScenario.launch<Activity>(Intent(context, activity)).use { scenario ->
                    instrumentation.waitForIdleSync()
                    SystemClock.sleep(1500)
                    scenario.onActivity { assertTrue(it.window.decorView.isShown) }
                    // Android có thể chưa chuyển xong cửa sổ accessibility sau khi Activity resume.
                    val deadline = SystemClock.uptimeMillis() + 10000
                    var activePackage =
                        instrumentation.uiAutomation.rootInActiveWindow?.packageName?.toString()
                    while (
                        activePackage != context.packageName &&
                            SystemClock.uptimeMillis() < deadline
                    ) {
                        SystemClock.sleep(250)
                        activePackage =
                            instrumentation.uiAutomation.rootInActiveWindow?.packageName?.toString()
                    }
                    assertTrue(
                        "Expected app window for $name, found $activePackage",
                        activePackage == context.packageName,
                    )
                    val screenshot = instrumentation.uiAutomation.takeScreenshot()
                    val file = File(context.getExternalFilesDir("ui-previews"), "$name.png")
                    file.outputStream().use {
                        screenshot.compress(Bitmap.CompressFormat.PNG, 100, it)
                    }
                    screenshot.recycle()
                }
            }
        } finally {
            val editor = preferences.edit().clear()
            previous.forEach { (key, value) ->
                when (value) {
                    is String -> editor.putString(key, value)
                    is Int -> editor.putInt(key, value)
                    is Long -> editor.putLong(key, value)
                    is Boolean -> editor.putBoolean(key, value)
                    is Float -> editor.putFloat(key, value)
                    is Set<*> -> editor.putStringSet(key, value.filterIsInstance<String>().toSet())
                }
            }
            editor.commit()
        }
    }
}
