package com.example.fixnear

import android.content.Intent
import android.widget.FrameLayout
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.fixnear.data.dto.repair.TechnicianPartUsage
import com.example.fixnear.data.dto.review.ShopReview
import com.example.fixnear.data.dto.review.ShopReviewImage
import com.example.fixnear.databinding.ActivityTechnicianRepairProgressBinding
import com.example.fixnear.databinding.ItemTechnicianPartUsageBinding
import com.example.fixnear.databinding.ItemTechnicianReviewBinding
import com.example.fixnear.features.technician.repair.RepairProgressActivity
import com.example.fixnear.features.technician.repair.TechnicianPartUsageAdapter
import com.example.fixnear.features.technician.review.TechnicianReviewAdapter
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Kiểm tra dữ liệu khi tái sử dụng holder; không tạo yêu cầu hay ghi nhận linh kiện thật. */
@RunWith(AndroidJUnit4::class)
class ViewBindingMigrationUiTest {
    private val context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun skillsPopupKeepsApplyEnabledWhenCatalogReturnsImmediately() {
        val type = com.example.fixnear.features.auth.login.LoginActivity::class.java
        ActivityScenario.launch<com.example.fixnear.features.auth.login.LoginActivity>(
                Intent(context, type)
            )
            .use { scenario ->
                var chosen = emptyMap<Int, String>()
                lateinit var dialog: androidx.appcompat.app.AlertDialog
                scenario.onActivity { activity ->
                    dialog =
                        com.example.fixnear.features.technician.profile
                            .showProfessionalSkillsDialog(
                                activity,
                                emptyMap(),
                                loadServices = {
                                    retrofit2.Response.success(
                                        com.example.fixnear.data.dto.catalog
                                            .TechnicianServiceCatalogResponse(
                                                1,
                                                50,
                                                1,
                                                1,
                                                listOf(
                                                    com.example.fixnear.data.dto.catalog
                                                        .TechnicianCatalogService(
                                                            17,
                                                            1,
                                                            "Điện thoại",
                                                            "Thay pin",
                                                        )
                                                ),
                                            )
                                    )
                                },
                            ) {
                                chosen = it
                            }
                }
                InstrumentationRegistry.getInstrumentation().waitForIdleSync()
                scenario.onActivity {
                    assertTrue(
                        "Kết quả trả về ngay vẫn phải bật Áp dụng",
                        dialog.getButton(-1).isEnabled,
                    )
                    fun descendants(view: android.view.View): List<android.view.View> =
                        listOf(view) +
                            if (view is android.view.ViewGroup)
                                (0 until view.childCount).flatMap {
                                    descendants(view.getChildAt(it))
                                }
                            else emptyList()
                    val list =
                        descendants(dialog.window!!.decorView)
                            .filterIsInstance<android.widget.ListView>()
                            .first()
                    assertEquals(1, list.count)
                    list.performItemClick(list.getChildAt(0), 0, list.adapter.getItemId(0))
                    dialog.getButton(-1).performClick()
                    assertEquals(mapOf(17 to "Thay pin"), chosen)
                }
            }
    }

    @Test
    fun longPartHistoryCanBeSwipedInsideRepairPage() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        ActivityScenario.launch<RepairProgressActivity>(
                Intent(context, RepairProgressActivity::class.java)
            )
            .use { scenario ->
                val loaded = CountDownLatch(1)
                lateinit var binding: ActivityTechnicianRepairProgressBinding
                val rect = android.graphics.Rect()
                scenario.onActivity { activity ->
                    binding =
                        activity.javaClass
                            .getDeclaredField("binding")
                            .apply { isAccessible = true }
                            .get(activity) as ActivityTechnicianRepairProgressBinding
                    val list = binding.repairPartHistory.layoutPartHistoryItems
                    list.adapter!!.registerAdapterDataObserver(
                        object : androidx.recyclerview.widget.RecyclerView.AdapterDataObserver() {
                            override fun onItemRangeInserted(positionStart: Int, itemCount: Int) {
                                if (list.adapter!!.itemCount == 40) loaded.countDown()
                            }
                        }
                    )
                    activity.javaClass
                        .getDeclaredMethod("renderPartHistory", List::class.java)
                        .apply { isAccessible = true }
                        .invoke(
                            activity,
                            (1..40).map {
                                usage(null)
                                    .copy(
                                        repairPartUsageId = it,
                                        partName = "Linh kiện kiểm tra $it",
                                    )
                            },
                        )
                }
                assertTrue(loaded.await(5, TimeUnit.SECONDS))
                instrumentation.waitForIdleSync()
                scenario.onActivity {
                    val scroll = binding.layoutRepairContent.parent as android.widget.ScrollView
                    scroll.scrollTo(0, binding.repairPartHistory.root.top)
                }
                instrumentation.waitForIdleSync()
                scenario.onActivity {
                    assertTrue(
                        binding.repairPartHistory.layoutPartHistoryItems.getGlobalVisibleRect(rect)
                    )
                }
                assertTrue("Vùng danh sách quá nhỏ để vuốt", rect.height() > 100)
                val down = android.os.SystemClock.uptimeMillis()
                val x = rect.exactCenterX()
                val start = rect.bottom - 25f
                val end = rect.top + 25f
                fun event(action: Int, y: Float) {
                    val touch =
                        android.view.MotionEvent.obtain(
                            down,
                            android.os.SystemClock.uptimeMillis(),
                            action,
                            x,
                            y,
                            0,
                        )
                    instrumentation.sendPointerSync(touch)
                    touch.recycle()
                }
                event(android.view.MotionEvent.ACTION_DOWN, start)
                for (step in 1..12) {
                    android.os.SystemClock.sleep(20)
                    event(android.view.MotionEvent.ACTION_MOVE, start + (end - start) * step / 12)
                }
                event(android.view.MotionEvent.ACTION_UP, end)
                android.os.SystemClock.sleep(500)
                instrumentation.waitForIdleSync()
                val bitmap = instrumentation.uiAutomation.takeScreenshot()
                java.io
                    .File(
                        context.getExternalFilesDir("viewbinding-review"),
                        "part-history-scroll.png",
                    )
                    .outputStream()
                    .use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                bitmap.recycle()
                scenario.onActivity {
                    assertTrue(
                        "Danh sách không nhận thao tác vuốt bên trong trang sửa chữa",
                        binding.repairPartHistory.layoutPartHistoryItems
                            .computeVerticalScrollOffset() > 0,
                    )
                }
            }
    }

    @Test
    fun convertedTechnicianScreensInflateWithAValidRoleWithoutSendingCommands() {
        val prefs =
            context.getSharedPreferences("FixNearSession", android.content.Context.MODE_PRIVATE)
        val original = prefs.all.toMap()
        try {
            com.example.fixnear.core.session
                .SessionManager(context)
                .saveLogin(-1, "Kiểm tra giao diện", 3, "binding-preview-invalid-token")
            val screens =
                listOf(
                    com.example.fixnear.features.technician.shop.TechnicianMyShopsActivity::class
                        .java,
                    com.example.fixnear.features.technician.schedule
                            .TechnicianScheduleActivity::class
                        .java,
                    com.example.fixnear.features.technician.invitation
                            .TechnicianInvitationsActivity::class
                        .java,
                    com.example.fixnear.features.technician.review.TechnicianFeedbackActivity::class
                        .java,
                    com.example.fixnear.features.technician.review
                            .TechnicianReviewImagesActivity::class
                        .java,
                    com.example.fixnear.features.technician.invoice.TechnicianInvoiceActivity::class
                        .java,
                    com.example.fixnear.features.technician.payment.TechnicianPaymentActivity::class
                        .java,
                    com.example.fixnear.features.technician.quote.QuoteDetailActivity::class.java,
                    com.example.fixnear.features.technician.help.TechnicianHelpActivity::class.java,
                    RepairProgressActivity::class.java,
                )
            screens.forEach { screen ->
                val intent = Intent(context, screen)
                if (
                    screen ==
                        com.example.fixnear.features.technician.review
                                .TechnicianReviewImagesActivity::class
                            .java
                ) {
                    intent.putStringArrayListExtra(
                        "imageUrls",
                        arrayListOf(
                            "android.resource://${context.packageName}/${R.drawable.ic_tech_account}"
                        ),
                    )
                }
                ActivityScenario.launch<android.app.Activity>(intent).use { scenario ->
                    scenario.onActivity {
                        assertTrue(
                            "${screen.simpleName} chưa có nội dung",
                            it.window.decorView is android.view.ViewGroup,
                        )
                    }
                }
            }
        } finally {
            prefs
                .edit()
                .clear()
                .apply {
                    original.forEach { (key, value) ->
                        when (value) {
                            is String -> putString(key, value)
                            is Int -> putInt(key, value)
                            is Boolean -> putBoolean(key, value)
                            is Long -> putLong(key, value)
                            is Float -> putFloat(key, value)
                            is Set<*> -> putStringSet(key, value.filterIsInstance<String>().toSet())
                        }
                    }
                }
                .commit()
        }
    }

    @Test
    fun notificationListHasOneScrollingRecyclerInsteadOfAnExpandedScrollView() {
        val type =
            com.example.fixnear.features.shared.notification.NotificationCenterActivity::class.java
        ActivityScenario.launch<
                com.example.fixnear.features.shared.notification.NotificationCenterActivity
            >(
                Intent(context, type)
            )
            .use { scenario ->
                scenario.onActivity { activity ->
                    fun descendants(view: android.view.View): List<android.view.View> =
                        listOf(view) +
                            if (view is android.view.ViewGroup)
                                (0 until view.childCount).flatMap {
                                    descendants(view.getChildAt(it))
                                }
                            else emptyList()
                    val views = descendants(activity.window.decorView)
                    assertEquals(
                        1,
                        views.filterIsInstance<androidx.recyclerview.widget.RecyclerView>().size,
                    )
                    assertTrue(views.none { it is android.widget.ScrollView })
                }
            }
    }

    @Test
    fun notificationPaginationKeepsPendingPagesAndRemovesDuplicateRecords() {
        ActivityScenario.launch<RepairProgressActivity>(
                Intent(context, RepairProgressActivity::class.java)
            )
            .use { scenario ->
                val applied = CountDownLatch(1)
                lateinit var adapter:
                    com.example.fixnear.features.customer.notification.CustomerNotificationAdapter
                var clicked = 0
                scenario.onActivity {
                    adapter =
                        com.example.fixnear.features.customer.notification
                            .CustomerNotificationAdapter { n -> clicked = n.userNotificationId }
                    adapter.registerAdapterDataObserver(
                        object : androidx.recyclerview.widget.RecyclerView.AdapterDataObserver() {
                            override fun onItemRangeInserted(positionStart: Int, itemCount: Int) {
                                if (adapter.itemCount == 2) applied.countDown()
                            }
                        }
                    )
                    adapter.replace(listOf(notification(1, false)))
                    adapter.append(listOf(notification(1, false), notification(2, true)))
                }
                assertTrue(applied.await(5, TimeUnit.SECONDS))
                scenario.onActivity { activity ->
                    assertEquals(2, adapter.itemCount)
                    val holder = adapter.onCreateViewHolder(FrameLayout(activity), 0)
                    adapter.onBindViewHolder(holder, 0)
                    assertEquals(
                        activity.getColor(R.color.accent_gold),
                        holder.binding.btnOpenNotification.backgroundTintList!!.defaultColor,
                    )
                    adapter.onBindViewHolder(holder, 1)
                    assertEquals(
                        activity.getColor(R.color.card_cream_variant),
                        holder.binding.btnOpenNotification.backgroundTintList!!.defaultColor,
                    )
                    holder.binding.btnOpenNotification.performClick()
                    assertEquals(2, clicked)
                    assertEquals("Đã đọc", holder.binding.tvReadStatus.text.toString())
                }
            }
    }

    private fun notification(id: Int, read: Boolean) =
        com.example.fixnear.data.dto.notification.CustomerNotification(
            id,
            id,
            "Thông báo",
            "Nội dung",
            null,
            null,
            null,
            read,
            null,
            "2026-12-15T09:00:00Z",
        )

    @Test
    fun reviewBindingClearsImagesAndCallbacksWhenHolderIsReused() {
        ActivityScenario.launch<RepairProgressActivity>(
                Intent(context, RepairProgressActivity::class.java)
            )
            .use { scenario ->
                scenario.onActivity { activity ->
                    val adapter = TechnicianReviewAdapter()
                    val parent = FrameLayout(activity)
                    val holder = adapter.onCreateViewHolder(parent, 0)
                    val row = ItemTechnicianReviewBinding.bind(holder.itemView)
                    adapter.submitReviews(
                        listOf(
                            ShopReview(
                                1,
                                1,
                                1,
                                1,
                                5,
                                "Sửa tốt",
                                "2026-12-15T09:00:00Z",
                                listOf(ShopReviewImage(1, "https://invalid.test/review.png", 0)),
                            )
                        )
                    )
                    adapter.onBindViewHolder(holder, 0)
                    assertEquals(android.view.View.VISIBLE, row.imgTechnicianReview.visibility)
                    assertTrue(row.imgTechnicianReview.hasOnClickListeners())
                    adapter.submitReviews(
                        listOf(ShopReview(2, 1, 1, 1, 2, null, "2026-12-15T10:00:00Z"))
                    )
                    adapter.onBindViewHolder(holder, 0)
                    assertEquals(android.view.View.GONE, row.imgTechnicianReview.visibility)
                    assertFalse(row.imgTechnicianReview.hasOnClickListeners())
                    assertEquals(
                        "Khách hàng không để lại nhận xét.",
                        row.tvTechnicianReviewComment.text.toString(),
                    )
                    assertEquals("★★☆☆☆", row.tvTechnicianReviewStars.text.toString())
                    adapter.onViewRecycled(holder)
                }
            }
    }

    @Test
    fun partHistoryUsesRecyclerAndDoesNotKeepOldNotesAfterDiff() {
        ActivityScenario.launch<RepairProgressActivity>(
                Intent(context, RepairProgressActivity::class.java)
            )
            .use { scenario ->
                val applied = CountDownLatch(1)
                lateinit var adapter: TechnicianPartUsageAdapter
                lateinit var holder: TechnicianPartUsageAdapter.Holder
                scenario.onActivity { activity ->
                    val root = (activity.window.decorView as android.view.ViewGroup)
                    // Activity không cung cấp binding ra ngoài; test bind cây XML thật của include.
                    fun screen(view: android.view.View): android.view.View? {
                        if (view is android.widget.LinearLayout && view.childCount > 0) {
                            runCatching { ActivityTechnicianRepairProgressBinding.bind(view) }
                                .getOrNull()
                                ?.let {
                                    return view
                                }
                        }
                        if (view is android.view.ViewGroup)
                            for (i in 0 until view.childCount) screen(view.getChildAt(i))?.let {
                                return it
                            }
                        return null
                    }
                    val binding =
                        ActivityTechnicianRepairProgressBinding.bind(checkNotNull(screen(root)))
                    assertTrue(
                        binding.repairPartHistory.layoutPartHistoryItems.layoutManager
                            is androidx.recyclerview.widget.LinearLayoutManager
                    )
                    adapter =
                        binding.repairPartHistory.layoutPartHistoryItems.adapter
                            as TechnicianPartUsageAdapter
                    holder = adapter.onCreateViewHolder(FrameLayout(activity), 0)
                    adapter.submitList(listOf(usage("Ghi chú cũ")))
                    adapter.onBindViewHolder(holder, 0)
                    assertEquals(android.view.View.VISIBLE, holder.binding.tvUsageNote.visibility)
                    adapter.submitList(listOf(usage(null))) { applied.countDown() }
                }
                assertTrue("DiffUtil chưa hoàn tất", applied.await(5, TimeUnit.SECONDS))
                scenario.onActivity {
                    adapter.onBindViewHolder(holder, 0)
                    val row = ItemTechnicianPartUsageBinding.bind(holder.itemView)
                    assertEquals(android.view.View.GONE, row.tvUsageNote.visibility)
                    assertFalse(row.tvUsageNote.text.contains("Ghi chú cũ"))
                }
            }
    }

    private fun usage(note: String?) =
        TechnicianPartUsage(
            1,
            1,
            1,
            "Pin điện thoại",
            "PIN",
            "cái",
            1.0,
            100000.0,
            100000.0,
            note,
            "2026-12-15T09:00:00Z",
        )
}
