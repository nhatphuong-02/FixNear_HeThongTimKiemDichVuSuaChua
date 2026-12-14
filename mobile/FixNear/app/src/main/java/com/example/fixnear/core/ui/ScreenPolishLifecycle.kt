package com.example.fixnear.core.ui

import android.app.Activity
import android.app.Application
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.fixnear.R

/**
 * Áp dụng một lần sau inflate; IME chỉ ẩn thanh tab, không che ô nhập hoặc đổi padding hệ thống.
 */
class ScreenPolishLifecycle : Application.ActivityLifecycleCallbacks {
    override fun onActivityCreated(activity: Activity, state: Bundle?) = Unit

    override fun onActivityStarted(activity: Activity) {
        // Global presentation only: this callback has no ownership of an Activity binding.
        // Walk navigation markers without using this traversal to access business inputs.
        val root = activity.window.decorView as? ViewGroup ?: return
        fun descendants(view: View): Sequence<View> = sequence {
            yield(view)
            if (view is ViewGroup)
                for (i in 0 until view.childCount) yieldAll(descendants(view.getChildAt(i)))
        }
        val views = descendants(root).toList()
        val navigation =
            listOf(
                    R.id.bottomNavigation,
                    R.id.tabAssignmentSection,
                    R.id.tabReviewsSection,
                    R.id.tabScheduleSection,
                    R.id.tabFeedbackSection,
                )
                .firstNotNullOfOrNull { id -> views.firstOrNull { it.id == id } }
                ?: (views.firstOrNull { it.id == R.id.navHome }?.parent as? View)
        fun compactNavigation() {
            val bar = navigation ?: return
            val icon = (20 * bar.resources.displayMetrics.density).toInt()
            fun compact(view: View) {
                if (
                    view is android.widget.ImageView &&
                        (view.layoutParams.width != icon || view.layoutParams.height != icon)
                ) {
                    view.layoutParams =
                        view.layoutParams.apply {
                            width = icon
                            height = icon
                        }
                }
                if (view is TextView) {
                    if (
                        kotlin.math.abs(
                            view.textSize / view.resources.displayMetrics.scaledDensity - 11f
                        ) > 0.1f
                    )
                        view.textSize = 11f
                    val drawables = view.compoundDrawablesRelative
                    if (
                        drawables.filterNotNull().any {
                            it.bounds.width() != icon || it.bounds.height() != icon
                        }
                    ) {
                        drawables.filterNotNull().forEach { it.setBounds(0, 0, icon, icon) }
                        view.setCompoundDrawablesRelative(
                            drawables[0],
                            drawables[1],
                            drawables[2],
                            drawables[3],
                        )
                    }
                }
                if (view is ViewGroup)
                    for (i in 0 until view.childCount) compact(view.getChildAt(i))
            }
            compact(bar)
            val height = (64 * bar.resources.displayMetrics.density).toInt()
            if (bar.layoutParams.height != height)
                bar.layoutParams = bar.layoutParams.apply { this.height = height }
        }
        compactNavigation()
        val decor = activity.window.decorView
        var largestHeight = activity.resources.displayMetrics.heightPixels
        var reportedIme = false
        fun updateNavigation() {
            val frame = android.graphics.Rect()
            decor.getWindowVisibleDisplayFrame(frame)
            largestHeight = maxOf(largestHeight, decor.height)
            val keyboard =
                reportedIme ||
                    largestHeight - frame.bottom > 180 * activity.resources.displayMetrics.density
            navigation?.visibility = if (keyboard) View.GONE else View.VISIBLE
        }
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            reportedIme = insets.isVisible(WindowInsetsCompat.Type.ime())
            updateNavigation()
            insets
        }
        ViewCompat.requestApplyInsets(root)
        // Một số máy OEM không báo IME insets khi bật bàn phím: dùng khung hiển thị làm fallback.
        decor.viewTreeObserver.addOnGlobalLayoutListener {
            updateNavigation()
            fun clean(v: View) {
                if (
                    v is BrandTextView &&
                        activity !is com.example.fixnear.features.auth.login.LoginActivity &&
                        !activity.javaClass.simpleName.contains("Splash")
                )
                    v.textSize = BrandTextView.HEADER_SIZE_SP
                if (v is TextView && v !is android.widget.EditText && v !is BrandTextView) {
                    val raw = v.text.toString()
                    val display = UiDisplay.text(raw)
                    if (display != raw) v.text = display
                    // Chỉ ẩn ô caption quyền, tuyệt đối không lọc theo tên tab/nút nghiệp vụ.
                    val roleCaption = raw.contains("xác định quyền", ignoreCase = true)
                    if (roleCaption && UiDisplay.isRoleCaption(raw)) v.visibility = View.GONE
                }
                if (v is ViewGroup) for (i in 0 until v.childCount) clean(v.getChildAt(i))
            }
            clean(root)
            compactNavigation()
        }
        fun polish(view: View) {
            if (
                view is BrandTextView &&
                    activity !is com.example.fixnear.features.auth.login.LoginActivity &&
                    !activity.javaClass.simpleName.contains("Splash")
            )
                view.textSize = BrandTextView.HEADER_SIZE_SP
            val isBack =
                view.id != View.NO_ID &&
                    runCatching {
                            view.resources.getResourceEntryName(view.id).startsWith("btnBack")
                        }
                        .getOrDefault(false)
            if (isBack) {
                view.background = null
                view.contentDescription = "Quay lại"
                if (view is android.widget.ImageView) view.setImageResource(R.drawable.fn_ic_back)
            }
            if (view is TextView && view !is BrandTextView) {
                // Dùng font hệ thống có đủ dấu tiếng Việt; không ép cỡ chữ theo mật độ máy thử.
                val style = view.typeface?.style ?: Typeface.NORMAL
                view.typeface = Typeface.create("sans-serif", style)
                view.includeFontPadding = true
                if (
                    isBack ||
                        view.id == R.id.btnBack ||
                        (view is android.widget.Button && view.text.toString().trim() == "‹")
                ) {
                    view.text = ""
                    view.contentDescription = "Quay lại"
                    view.setCompoundDrawablesWithIntrinsicBounds(R.drawable.fn_ic_back, 0, 0, 0)
                    val padding = (12 * view.resources.displayMetrics.density).toInt()
                    view.setPadding(padding, padding, padding, padding)
                    view.background = null
                }
            }
            if (view is ViewGroup) for (i in 0 until view.childCount) polish(view.getChildAt(i))
        }
        polish(root)
    }

    override fun onActivityResumed(activity: Activity) = Unit

    override fun onActivityPaused(activity: Activity) = Unit

    override fun onActivityStopped(activity: Activity) = Unit

    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

    override fun onActivityDestroyed(activity: Activity) = Unit
}
