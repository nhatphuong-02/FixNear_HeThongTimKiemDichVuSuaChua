package com.example.fixnear

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.fixnear.core.session.SessionManager
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Kiểm tra các lỗi người dùng báo; không gửi OTP, tin AI hay ghi dữ liệu nghiệp vụ. */
@RunWith(AndroidJUnit4::class)
class PolishRegressionTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context
        get() = instrumentation.targetContext

    private fun views(v: View): List<View> =
        listOf(v) +
            if (v is ViewGroup) (0 until v.childCount).flatMap { views(v.getChildAt(it)) }
            else emptyList()

    private fun capture(name: String) {
        instrumentation.waitForIdleSync()
        SystemClock.sleep(500)
        val bitmap = instrumentation.uiAutomation.takeScreenshot()
        File(context.getExternalFilesDir("polish-previews"), "$name.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
    }

    @Test
    fun loginSwitchesInputMethodAndKeepsOriginalForm() {
        ActivityScenario.launch<Activity>(
                Intent(context, com.example.fixnear.features.auth.login.LoginActivity::class.java)
            )
            .use { scenario ->
                scenario.onActivity { activity ->
                    assertNotNull(activity.findViewById<View>(R.id.btnTogglePassword))
                    activity.findViewById<Spinner>(R.id.loginMode).setSelection(1)
                }
                instrumentation.waitForIdleSync()
                scenario.onActivity { activity ->
                    assertEquals(
                        android.text.InputType.TYPE_CLASS_PHONE,
                        activity.findViewById<EditText>(R.id.edtEmail).inputType,
                    )
                    assertFalse(
                        views(activity.window.decorView).filterIsInstance<TextView>().any {
                            it.text.toString() == "DỊCH VỤ SỬA CHỮA"
                        }
                    )
                }
                capture("login-phone")
            }
    }

    @Test
    fun keyboardHidesCatalogBottomNavigationAndRestoresIt() {
        ActivityScenario.launch<Activity>(
                Intent(
                    context,
                    com.example.fixnear.features.customer.catalog.CustomerCatalogActivity::class
                        .java,
                )
            )
            .use { scenario ->
                scenario.onActivity { activity ->
                    val field =
                        views(activity.window.decorView).filterIsInstance<EditText>().first()
                    field.requestFocus()
                    (activity.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                        .showSoftInput(field, InputMethodManager.SHOW_IMPLICIT)
                }
                var visible = false
                val deadline = SystemClock.uptimeMillis() + 10000
                while (!visible && SystemClock.uptimeMillis() < deadline) {
                    scenario.onActivity { activity ->
                        visible =
                            ViewCompat.getRootWindowInsets(activity.window.decorView)
                                ?.isVisible(WindowInsetsCompat.Type.ime()) == true
                    }
                    SystemClock.sleep(100)
                }
                assertTrue("Keyboard must be visible for this regression", visible)
                scenario.onActivity { activity ->
                    assertEquals(
                        View.GONE,
                        activity.findViewById<View>(R.id.bottomNavigation).visibility,
                    )
                }
                capture("catalog-keyboard")
                scenario.onActivity { activity ->
                    (activity.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                        .hideSoftInputFromWindow(activity.window.decorView.windowToken, 0)
                }
                SystemClock.sleep(800)
                scenario.onActivity { activity ->
                    assertEquals(
                        View.VISIBLE,
                        activity.findViewById<View>(R.id.bottomNavigation).visibility,
                    )
                }
            }
    }

    @Test
    fun assistantHasVisibleComposerAndCollapsedFilters() {
        ActivityScenario.launch<Activity>(
                Intent(
                        context,
                        com.example.fixnear.features.shared.assistant.AssistantActivity::class.java,
                    )
                    .putExtra("id", 1)
            )
            .use { scenario ->
                scenario.onActivity { activity ->
                    val all = views(activity.window.decorView)
                    val editor =
                        all.filterIsInstance<EditText>().first {
                            it.hint?.toString() == "Bạn cần hỗ trợ điều gì?"
                        }
                    assertTrue(editor.isShown)
                    val filter = all.filterIsInstance<Spinner>().first()
                    assertFalse("Advanced filters start collapsed", filter.isShown)
                    // Tin mẫu chỉ để chụp bố cục bong bóng; không gọi AI hay lưu hội thoại thật.
                    @Suppress("UNCHECKED_CAST")
                    val history =
                        activity.javaClass
                            .getDeclaredField("history")
                            .apply { isAccessible = true }
                            .get(activity)
                            as MutableList<com.example.fixnear.data.dto.assistant.AssistantMessage>
                    history.clear()
                    history.add(
                        com.example.fixnear.data.dto.assistant.AssistantMessage(
                            1,
                            1,
                            "Tôi cần kiểm tra điện thoại sạc không vào.",
                            "2026-12-13T09:00:00Z",
                            null,
                        )
                    )
                    history.add(
                        com.example.fixnear.data.dto.assistant.AssistantMessage(
                            2,
                            2,
                            "Bạn có thể mô tả thêm tình trạng máy và thời điểm gặp sự cố để mình hỗ trợ tìm dịch vụ phù hợp.",
                            "2026-12-13T09:00:01Z",
                            null,
                        )
                    )
                    activity.javaClass
                        .getDeclaredMethod("render")
                        .apply { isAccessible = true }
                        .invoke(activity)
                    (activity as com.example.fixnear.core.ui.FeatureScreen).state.text =
                        "Bản xem trước · Tin nhắn mẫu kiểm tra bố cục"
                }
                // Token mẫu có chủ ý gây 401; đợi toast biến mất để ảnh không che ô soạn tin.
                SystemClock.sleep(4000)
                capture("assistant-chat")
            }
    }

    @Test
    fun technicianCanSwipeListPastFirstCard() {
        val prefs = context.getSharedPreferences("FixNearSession", Context.MODE_PRIVATE)
        val original = prefs.all.toMap()
        try {
            SessionManager(context).saveLogin(-1, "Kiểm tra cuộn", 3, "ui-preview-invalid-token")
            ActivityScenario.launch<Activity>(
                    Intent(
                        context,
                        com.example.fixnear.features.technician.assignment.AssignmentActivity::class
                            .java,
                    )
                )
                .use { scenario ->
                    SystemClock.sleep(1500)
                    var scroll: androidx.core.widget.NestedScrollView? = null
                    scenario.onActivity { activity ->
                        scroll =
                            views(activity.window.decorView)
                                .filterIsInstance<androidx.core.widget.NestedScrollView>()
                                .first()
                        val list =
                            activity.findViewById<androidx.recyclerview.widget.RecyclerView>(
                                R.id.rvAssignments
                            )
                        list.visibility = View.VISIBLE
                        list.adapter =
                            object :
                                androidx.recyclerview.widget.RecyclerView.Adapter<
                                    androidx.recyclerview.widget.RecyclerView.ViewHolder
                                >() {
                                override fun getItemCount() = 20

                                override fun onCreateViewHolder(
                                    parent: ViewGroup,
                                    type: Int,
                                ): androidx.recyclerview.widget.RecyclerView.ViewHolder =
                                    object :
                                        androidx.recyclerview.widget.RecyclerView.ViewHolder(
                                            TextView(parent.context).apply {
                                                layoutParams = ViewGroup.LayoutParams(-1, 240)
                                                setPadding(24, 24, 24, 24)
                                            }
                                        ) {}

                                override fun onBindViewHolder(
                                    holder: androidx.recyclerview.widget.RecyclerView.ViewHolder,
                                    position: Int,
                                ) {
                                    (holder.itemView as TextView).text =
                                        "Công việc kiểm tra cuộn ${position + 1}"
                                }
                            }
                    }
                    instrumentation.waitForIdleSync()
                    scenario.onActivity { scroll!!.smoothScrollTo(0, 1100) }
                    SystemClock.sleep(800)
                    var before = 0
                    var x = 0f
                    var y = 0f
                    scenario.onActivity {
                        before = scroll!!.scrollY
                        val point = IntArray(2)
                        scroll!!.getLocationOnScreen(point)
                        x = point[0] + scroll!!.width / 2f
                        y = point[1] + scroll!!.height * .8f
                    }
                    val down = SystemClock.uptimeMillis()
                    fun touch(action: Int, currentY: Float) {
                        val event =
                            android.view.MotionEvent.obtain(
                                down,
                                SystemClock.uptimeMillis(),
                                action,
                                x,
                                currentY,
                                0,
                            )
                        instrumentation.uiAutomation.injectInputEvent(event, true)
                        event.recycle()
                    }
                    touch(android.view.MotionEvent.ACTION_DOWN, y)
                    for (step in 1..12) {
                        SystemClock.sleep(20)
                        touch(android.view.MotionEvent.ACTION_MOVE, y - step * 30)
                    }
                    touch(android.view.MotionEvent.ACTION_UP, y - 360)
                    SystemClock.sleep(500)
                    scenario.onActivity {
                        assertTrue(
                            "Swipe over job cards must scroll parent",
                            scroll!!.scrollY > before + 100,
                        )
                    }
                    capture("technician-scroll")
                }
        } finally {
            val editor = prefs.edit().clear()
            original.forEach { (key, value) ->
                when (value) {
                    is String -> editor.putString(key, value)
                    is Int -> editor.putInt(key, value)
                    is Boolean -> editor.putBoolean(key, value)
                    is Long -> editor.putLong(key, value)
                    is Float -> editor.putFloat(key, value)
                    is Set<*> -> editor.putStringSet(key, value.filterIsInstance<String>().toSet())
                }
            }
            editor.commit()
        }
    }

    @Test
    fun repairDetailShowsReadableCardsWithoutChatAction() {
        ActivityScenario.launch<Activity>(
                Intent(
                    context,
                    com.example.fixnear.features.customer.repair.CustomerRepairDetailActivity::class
                        .java,
                )
            )
            .use { scenario ->
                scenario.onActivity { activity ->
                    // Chỉ dữ liệu mẫu trong bộ nhớ để kiểm tra bố cục, không tạo đơn trong DB.
                    val sample =
                        com.google.gson.JsonParser.parseString(
                                """{
                    "status":8,"repairMethod":1,"shopName":"FixNear · Cửa hàng mẫu",
                    "description":"Điện thoại sạc không vào","preferredDate":"2026-12-15",
                    "address":{"addressLine":"75 Trần Hưng Đạo","wardName":"Hải Châu","provinceName":"Đà Nẵng"},
                    "services":[{"serviceName":"Kiểm tra cổng sạc điện thoại"}]
                }"""
                            )
                            .asJsonObject
                    activity.javaClass
                        .getDeclaredMethod(
                            "showRepairDetail",
                            com.google.gson.JsonObject::class.java,
                        )
                        .apply { isAccessible = true }
                        .invoke(activity, sample)
                    activity.findViewById<TextView>(R.id.tvState).text =
                        "Bản xem trước · Dữ liệu mẫu kiểm tra bố cục"
                    val all = views(activity.window.decorView).filterIsInstance<TextView>()
                    assertTrue(all.any { it.text.toString().contains("Điện thoại sạc không vào") })
                    assertFalse(all.any { it.text.toString().contains("Nhắn tin với cửa hàng") })
                }
                capture("repair-detail-sample")
            }
    }

    @Test
    fun partnerStoreRegistrationIsAFullPage() {
        ActivityScenario.launch<Activity>(
                Intent(
                    context,
                    com.example.fixnear.features.partner.shop.PartnerShopFormActivity::class.java,
                )
            )
            .use { scenario ->
                scenario.onActivity { activity ->
                    val inputs = views(activity.window.decorView).filterIsInstance<EditText>()
                    assertTrue(inputs.size >= 8)
                    assertTrue(
                        views(activity.window.decorView).filterIsInstance<TextView>().any {
                            it.text.toString() == "Đăng ký cửa hàng"
                        }
                    )
                }
                capture("partner-store-form")
            }
    }
}
