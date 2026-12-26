package com.example.fixnear

import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PushAndFormTest {
    @Test
    fun genericNotificationUsesCorrectChannelAndImmutableTapIntent() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        if (Build.VERSION.SDK_INT >= 33)
            instrumentation.uiAutomation.grantRuntimePermission(
                context.packageName,
                android.Manifest.permission.POST_NOTIFICATIONS,
            )
        val manager = context.getSystemService(NotificationManager::class.java)
        try {
            com.example.fixnear.core.push.PushNotifications.show(context, 987654, 42)
            val deadline = android.os.SystemClock.uptimeMillis() + 3000
            while (
                manager.activeNotifications.none { it.id == 987654 } &&
                    android.os.SystemClock.uptimeMillis() < deadline
            ) android.os.SystemClock.sleep(100)
            val posted = manager.activeNotifications.first { it.id == 987654 }.notification
            assertEquals(
                "Bạn có thông báo mới.",
                posted.extras.getCharSequence(Notification.EXTRA_TEXT).toString(),
            )
            if (Build.VERSION.SDK_INT >= 26) assertEquals("fixnear_updates", posted.channelId)
            assertNotNull(posted.contentIntent)
            if (Build.VERSION.SDK_INT >= 31) assertTrue(posted.contentIntent.isImmutable)
        } finally {
            manager.cancel("fixnear_987654", 987654)
        }
    }

    @Test
    fun recreationKeepsNonSecretRegistrationFieldsAndClearsPasswords() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        fun inputs(view: View): List<EditText> =
            when (view) {
                is EditText -> listOf(view)
                is ViewGroup -> (0 until view.childCount).flatMap { inputs(view.getChildAt(it)) }
                else -> emptyList()
            }
        ActivityScenario.launch<com.example.fixnear.features.auth.register.RoleRegisterActivity>(
                Intent(
                        context,
                        com.example.fixnear.features.auth.register.RoleRegisterActivity::class.java,
                    )
                    .putExtra("ROLE_TYPE", 2)
            )
            .use { scenario ->
                scenario.onActivity { activity ->
                    val fields = inputs(activity.window.decorView)
                    fields[0].setText("Tên kiểm thử")
                    fields[1].setText("preview@example.invalid")
                    fields[3].setText("Secret123")
                    fields[4].setText("Secret123")
                }
                scenario.recreate()
                scenario.onActivity { activity ->
                    val fields = inputs(activity.window.decorView)
                    assertEquals("Tên kiểm thử", fields[0].text.toString())
                    assertEquals("preview@example.invalid", fields[1].text.toString())
                    assertTrue(fields[3].text.isEmpty())
                    assertTrue(fields[4].text.isEmpty())
                }
            }
    }
}
