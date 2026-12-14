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
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Chỉ kiểm tra inflate, điều hướng và nhánh chưa đăng nhập; không gửi OTP hay ghi backend. */
@RunWith(AndroidJUnit4::class)
class ExpandedFeatureSmokeTest {
    @Test
    fun newNativeScreensOpenWithoutCrash() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val prefs = context.getSharedPreferences("FixNearSession", Context.MODE_PRIVATE)
        val original = prefs.all.toMap()
        val screens =
            listOf(
                "login-new" to
                    Intent(
                        context,
                        com.example.fixnear.features.auth.login.LoginActivity::class.java,
                    ),
                "register-roles-new" to
                    Intent(
                        context,
                        com.example.fixnear.features.auth.register.ChooseRegisterRoleActivity::class
                            .java,
                    ),
                "register-customer-new" to
                    Intent(
                        context,
                        com.example.fixnear.features.auth.register.RegisterActivity::class.java,
                    ),
                "register-partner-new" to
                    Intent(
                            context,
                            com.example.fixnear.features.auth.register.RoleRegisterActivity::class
                                .java,
                        )
                        .putExtra("ROLE_TYPE", 2),
                "register-technician-new" to
                    Intent(
                            context,
                            com.example.fixnear.features.auth.register.RoleRegisterActivity::class
                                .java,
                        )
                        .putExtra("ROLE_TYPE", 3),
                "verify-email-new" to
                    Intent(
                            context,
                            com.example.fixnear.features.auth.register.VerifyEmailActivity::class
                                .java,
                        )
                        .putExtra("email", "preview@example.invalid"),
                "account-new" to
                    Intent(
                        context,
                        com.example.fixnear.features.shared.account.AccountCenterActivity::class
                            .java,
                    ),
                "personal-info-new" to
                    Intent(
                        context,
                        com.example.fixnear.features.shared.account.PersonalInfoActivity::class.java,
                    ),
                "security-new" to
                    Intent(
                        context,
                        com.example.fixnear.features.shared.account.AccountSecurityActivity::class
                            .java,
                    ),
                "change-email-new" to
                    Intent(
                            context,
                            com.example.fixnear.features.shared.account
                                    .AccountSecurityActivity::class
                                .java,
                        )
                        .putExtra("kind", "email"),
                "diagnosis-new" to
                    Intent(
                        context,
                        com.example.fixnear.features.shared.assistant.DiagnosisActivity::class.java,
                    ),
                "assistant-new" to
                    Intent(
                        context,
                        com.example.fixnear.features.shared.assistant.AssistantActivity::class.java,
                    ),
                "warranty-new" to
                    Intent(
                        context,
                        com.example.fixnear.features.shared.warranty.WarrantyCenterActivity::class
                            .java,
                    ),
                "warranty-claim-new" to
                    Intent(
                            context,
                            com.example.fixnear.features.shared.warranty
                                    .WarrantyActionActivity::class
                                .java,
                        )
                        .putExtra("action", "claim")
                        .putExtra("id", 1),
                "workflows-new" to
                    Intent(
                        context,
                        com.example.fixnear.features.shared.operations.WorkflowHubActivity::class
                            .java,
                    ),
                "complaints-new" to
                    Intent(
                        context,
                        com.example.fixnear.features.shared.operations.ComplaintsActivity::class
                            .java,
                    ),
                "complaint-form-new" to
                    Intent(
                            context,
                            com.example.fixnear.features.shared.operations.ComplaintsActivity::class
                                .java,
                        )
                        .putExtra("REPAIR_REQUEST_ID", 1),
                "address-form-new" to
                    Intent(
                            context,
                            com.example.fixnear.features.shared.account
                                    .CustomerAddressesActivity::class
                                .java,
                        )
                        .putExtra("edit", true),
                "notifications-new" to
                    Intent(
                        context,
                        com.example.fixnear.features.shared.notification
                                .NotificationCenterActivity::class
                            .java,
                    ),
                "push-settings-new" to
                    Intent(
                        context,
                        com.example.fixnear.features.shared.notification.PushSettingsActivity::class
                            .java,
                    ),
                "quote-versions-new" to
                    Intent(
                            context,
                            com.example.fixnear.features.shared.operations.QuoteReadActivity::class
                                .java,
                        )
                        .putExtra("QUOTE_ID", 1)
                        .putExtra("versions", true),
                "shop-catalog-new" to
                    Intent(
                            context,
                            com.example.fixnear.features.shared.operations
                                    .ShopCatalogActivity::class
                                .java,
                        )
                        .putExtra("SHOP_ID", 1),
                "bank-form-new" to
                    Intent(
                            context,
                            com.example.fixnear.features.shared.operations
                                    .StoreFinanceActivity::class
                                .java,
                        )
                        .putExtra("SHOP_ID", 1)
                        .putExtra("mode", "bank"),
                "revenue-new" to
                    Intent(
                            context,
                            com.example.fixnear.features.shared.operations
                                    .StoreFinanceActivity::class
                                .java,
                        )
                        .putExtra("SHOP_ID", 1),
                "warranty-assignment-new" to
                    Intent(
                            context,
                            com.example.fixnear.features.shared.warranty
                                    .WarrantyActionActivity::class
                                .java,
                        )
                        .putExtra("id", 1)
                        .putExtra("action", "assign")
                        .putExtra("shop", 1),
                "assistant-conversation-new" to
                    Intent(
                            context,
                            com.example.fixnear.features.shared.assistant.AssistantActivity::class
                                .java,
                        )
                        .putExtra("id", 1),
            )
        try {
            SessionManager(context).saveLogin(-1, "Bản xem trước", 1, "ui-preview-invalid-token")
            screens.forEach { (name, intent) ->
                ActivityScenario.launch<Activity>(intent).use { scenario ->
                    instrumentation.waitForIdleSync()
                    SystemClock.sleep(1200)
                    scenario.onActivity { assertTrue(it.window.decorView.isShown) }
                    val deadline = SystemClock.uptimeMillis() + 10000
                    while (
                        instrumentation.uiAutomation.rootInActiveWindow?.packageName?.toString() !=
                            context.packageName && SystemClock.uptimeMillis() < deadline
                    ) SystemClock.sleep(250)
                    val screenshot = instrumentation.uiAutomation.takeScreenshot()
                    val file = java.io.File(context.getExternalFilesDir("ui-previews"), "$name.png")
                    file.outputStream().use {
                        screenshot.compress(Bitmap.CompressFormat.PNG, 100, it)
                    }
                    screenshot.recycle()
                    assertTrue(
                        "App window for $name",
                        instrumentation.uiAutomation.rootInActiveWindow?.packageName?.toString() ==
                            context.packageName,
                    )
                }
            }
        } finally {
            val editor = prefs.edit().clear()
            original.forEach { (key, value) ->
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
