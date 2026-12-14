package com.example.fixnear

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.fixnear.core.session.SessionManager
import com.google.gson.JsonParser
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Dùng bốn tài khoản riêng do test harness cấp; chỉ GET hồ sơ, không sửa dữ liệu hay gửi OTP. */
@RunWith(AndroidJUnit4::class)
class LiveProfileScreensTest {
    @Test
    fun allFourActorsLoadSameProfileAndEditScreensFromRealApi() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val source = File(context.filesDir, "ui-fixtures/accounts.json")
        assumeTrue("Provision explicit UI fixtures before running this test", source.exists())
        val previous =
            context.getSharedPreferences("FixNearSession", Context.MODE_PRIVATE).all.toMap()
        fun views(view: View): List<View> =
            listOf(view) +
                if (view is ViewGroup)
                    (0 until view.childCount).flatMap { views(view.getChildAt(it)) }
                else emptyList()
        try {
            val accounts = JsonParser.parseString(source.readText()).asJsonArray
            accounts.forEach { json ->
                val p = json.asJsonObject
                val key = p.get("key").asString
                val name = p.get("fullName").asString
                SessionManager(context)
                    .saveLogin(
                        p.get("userId").asInt,
                        name,
                        p.get("roleType").asInt,
                        p.get("token").asString,
                        p.get("refreshToken").asString,
                    )
                val screens =
                    listOf<Pair<String, Class<out Activity>>>(
                        "profile" to
                            com.example.fixnear.features.shared.account.AccountCenterActivity::class
                                .java,
                        "edit" to
                            com.example.fixnear.features.shared.account.PersonalInfoActivity::class
                                .java,
                    )
                screens.forEach { (kind, type) ->
                    ActivityScenario.launch<Activity>(Intent(context, type)).use { scenario ->
                        var loaded = false
                        val deadline = SystemClock.uptimeMillis() + 15000
                        while (!loaded && SystemClock.uptimeMillis() < deadline) {
                            scenario.onActivity { activity ->
                                val all = views(activity.window.decorView)
                                val hasServerEmail =
                                    all.filterIsInstance<TextView>().any {
                                        it.text.contains("@mobile-test.invalid")
                                    }
                                val hasName =
                                    if (kind == "edit")
                                        all.filterIsInstance<EditText>().any {
                                            it.text.toString() == name
                                        }
                                    else
                                        all.filterIsInstance<TextView>().any {
                                            it.text.toString() == name
                                        }
                                loaded = hasServerEmail && hasName
                            }
                            if (!loaded) SystemClock.sleep(200)
                        }
                        assertTrue("API profile must load for $key/$kind", loaded)
                        if (kind == "profile")
                            scenario.onActivity { a ->
                                val labels =
                                    views(a.window.decorView)
                                        .filterIsInstance<TextView>()
                                        .filter { it.isShown }
                                        .map { it.text.toString() }
                                if (key == "partner") {
                                    org.junit.Assert.assertFalse(
                                        labels.contains("Vận hành cửa hàng")
                                    )
                                    org.junit.Assert.assertFalse(
                                        labels.contains("Bảo hành & lịch hẹn")
                                    )
                                }
                                if (key == "manager")
                                    org.junit.Assert.assertFalse(labels.contains("Hồ sơ & yêu cầu"))
                                views(a.window.decorView)
                                    .filterIsInstance<com.example.fixnear.core.ui.BrandTextView>()
                                    .forEach {
                                        org.junit.Assert.assertEquals(
                                            32f,
                                            it.textSize / a.resources.displayMetrics.scaledDensity,
                                            0.1f,
                                        )
                                    }
                            }

                        if (kind == "edit")
                            scenario.onActivity { a ->
                                assertTrue(
                                    views(a.window.decorView).any {
                                        it.contentDescription == "Quay lại" && it.isShown
                                    }
                                )
                            }
                        instrumentation.waitForIdleSync()
                        SystemClock.sleep(500)
                        val windowDeadline = SystemClock.uptimeMillis() + 10000
                        while (
                            instrumentation.uiAutomation.rootInActiveWindow
                                ?.packageName
                                ?.toString() != context.packageName &&
                                SystemClock.uptimeMillis() < windowDeadline
                        ) SystemClock.sleep(200)
                        assertTrue(
                            "App window must be visible for $key/$kind",
                            instrumentation.uiAutomation.rootInActiveWindow
                                ?.packageName
                                ?.toString() == context.packageName,
                        )
                        val screenshot = instrumentation.uiAutomation.takeScreenshot()
                        File(context.getExternalFilesDir("ui-previews"), "$kind-$key-live.png")
                            .outputStream()
                            .use { screenshot.compress(Bitmap.CompressFormat.PNG, 100, it) }
                        screenshot.recycle()
                    }
                }
                if (key == "technician") {
                    ActivityScenario.launch<Activity>(
                            Intent(
                                context,
                                com.example.fixnear.features.technician.profile
                                        .TechnicianProfessionalProfileActivity::class
                                    .java,
                            )
                        )
                        .use { scenario ->
                            var loaded = false
                            val until = SystemClock.uptimeMillis() + 15000
                            while (!loaded && SystemClock.uptimeMillis() < until) {
                                scenario.onActivity { a ->
                                    loaded =
                                        views(a.window.decorView).filterIsInstance<TextView>().any {
                                            it.text.toString() == name
                                        }
                                }
                                if (!loaded) SystemClock.sleep(200)
                            }
                            assertTrue("Professional profile must load from API", loaded)
                            scenario.onActivity { a ->
                                val inputs = views(a.window.decorView).filterIsInstance<EditText>()
                                assertTrue(inputs.size >= 2)
                                inputs.forEach {
                                    org.junit.Assert.assertEquals(
                                        a.getColor(com.example.fixnear.R.color.text_primary_card),
                                        it.currentTextColor,
                                    )
                                }
                                assertTrue(
                                    "Catalog is not rendered as a permanent checkbox list",
                                    views(a.window.decorView)
                                        .filterIsInstance<android.widget.CheckBox>()
                                        .isEmpty(),
                                )
                            }
                            instrumentation.waitForIdleSync()
                            SystemClock.sleep(500)
                            val shot = instrumentation.uiAutomation.takeScreenshot()
                            File(
                                    context.getExternalFilesDir("ui-previews"),
                                    "professional-technician-live.png",
                                )
                                .outputStream()
                                .use { shot.compress(Bitmap.CompressFormat.PNG, 100, it) }
                            shot.recycle()
                        }
                }
            }
        } finally {
            val editor =
                context.getSharedPreferences("FixNearSession", Context.MODE_PRIVATE).edit().clear()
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
            source.delete()
        }
    }
}
