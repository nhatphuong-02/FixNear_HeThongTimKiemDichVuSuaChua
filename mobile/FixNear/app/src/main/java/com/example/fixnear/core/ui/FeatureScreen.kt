package com.example.fixnear.core.ui

import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.fixnear.R
import com.example.fixnear.core.network.ApiResult
import com.example.fixnear.core.network.apiRequest
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.launch
import retrofit2.Response

/** Khung màn hình dùng chung: nội dung cuộn, khoảng cách, trạng thái và thao tác nhất quán. */
open class FeatureScreen : AppCompatActivity() {
    lateinit var content: LinearLayout
    lateinit var state: TextView
    private lateinit var titleView: TextView
    private lateinit var backControl: ImageButton
    private var working = false
    var refreshOnReturn: (() -> Unit)? = null
    private var resumedOnce = false
    private var refreshPending = false
    private var restoredFields: Bundle? = null
    private var values = Bundle()

    fun savedValue(key: String): String? = values.getString(key)

    fun rememberValue(key: String, value: String?) {
        values.putString(key, value)
    }

    fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    fun color(id: Int) = getColor(id)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        restoredFields = savedInstanceState?.getBundle("featureFields")
        values = savedInstanceState?.getBundle("featureValues") ?: Bundle()
        val root =
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(color(R.color.background_dark))
                fitsSystemWindows = true
            }
        val header =
            LinearLayout(this).apply {
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(dp(12), 0, dp(20), 0)
            }
        header.addView(
            ImageButton(this).apply {
                backControl = this
                setImageResource(R.drawable.fn_ic_back)
                contentDescription = "Quay lại"
                background = null
                setPadding(dp(12), dp(12), dp(12), dp(12))
                setOnClickListener { onBackPressedDispatcher.onBackPressed() }
            },
            LinearLayout.LayoutParams(dp(48), dp(48)),
        )
        header.addView(BrandTextView(this), LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(header, LinearLayout.LayoutParams(-1, dp(64)))
        val scroll =
            ScrollView(this).apply {
                isFillViewport = true
                clipToPadding = false
            }
        content =
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(20), dp(16), dp(20), dp(32))
            }
        titleView = label("", 24f, true)
        content.addView(titleView)
        state =
            label("", 14f).apply { accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }
        content.addView(state, spaced())
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    fun refreshShortcut(reload: () -> Unit) {
        val header = backControl.parent as LinearLayout
        header.addView(
            ImageButton(this).apply {
                setImageResource(R.drawable.fn_ic_refresh)
                contentDescription = getString(R.string.document_refresh)
                background = null
                setPadding(dp(12), dp(12), dp(12), dp(12))
                setOnClickListener { reload() }
            },
            LinearLayout.LayoutParams(dp(48), dp(48)),
        )
    }

    fun notificationShortcut() {
        val header = backControl.parent as LinearLayout
        header.addView(
            ImageButton(this).apply {
                setImageResource(R.drawable.fn_ic_notification)
                contentDescription = "Thông báo"
                background = null
                setPadding(dp(12), dp(12), dp(12), dp(12))
                setOnClickListener {
                    startActivity(
                        android.content.Intent(
                            this@FeatureScreen,
                            com.example.fixnear.features.shared.notification
                                    .NotificationCenterActivity::class
                                .java,
                        )
                    )
                }
            },
            LinearLayout.LayoutParams(dp(48), dp(48)),
        )
    }

    fun useActorNavigation(showBack: Boolean = false, partner: Boolean? = null) {
        backControl.visibility = if (showBack) View.VISIBLE else View.GONE
        val scroll = content.parent as ScrollView
        ActorNavigation.attach(this, scroll.parent as LinearLayout, partner)
    }

    fun heading(title: String, subtitle: String) {
        titleView.text = title
        state.text = subtitle
    }

    fun spaced(height: Int = -2) =
        LinearLayout.LayoutParams(-1, height).apply { topMargin = dp(12) }

    fun label(value: String, size: Float = 15f, bold: Boolean = false, light: Boolean = true) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color(if (light) R.color.text_primary_dark else R.color.text_primary_card))
            if (bold) setTypeface(typeface, Typeface.BOLD)
            typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
            includeFontPadding = true
            setLineSpacing(dp(2).toFloat(), 1f)
        }

    fun section(title: String, parent: LinearLayout = content) {
        parent.addView(label(title, 19f, true), spaced().apply { topMargin = dp(24) })
    }

    fun card(parent: LinearLayout = content): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
            background =
                GradientDrawable().apply {
                    setColor(color(R.color.card_cream))
                    cornerRadius = dp(24).toFloat()
                }
            parent.addView(this, spaced())
        }

    fun cardText(parent: LinearLayout, title: String, body: String = "") {
        parent.addView(label(title, 18f, true, false))
        if (body.isNotBlank())
            parent.addView(
                label(body, 14f, light = false).apply {
                    setTextColor(color(R.color.text_secondary_card))
                },
                spaced(),
            )
    }

    fun action(
        title: String,
        parent: LinearLayout = content,
        primary: Boolean = false,
        onClick: () -> Unit,
    ): MaterialButton =
        MaterialButton(this).apply {
            text = title.replace("→", "").trim()
            textSize = 14f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = true
            setPadding(dp(16), dp(10), dp(16), dp(10))
            maxLines = 2
            minimumWidth = 0
            minWidth = 0
            isAllCaps = false
            minHeight = dp(52)
            cornerRadius = dp(16)
            insetTop = 0
            insetBottom = 0
            backgroundTintList =
                ColorStateList.valueOf(
                    color(if (primary) R.color.accent_gold else R.color.card_cream_variant)
                )
            setTextColor(color(R.color.text_primary_card))
            parent.addView(this, spaced())
            setOnClickListener { onClick() }
        }

    fun field(
        title: String,
        parent: LinearLayout = content,
        input: Int = InputType.TYPE_CLASS_TEXT,
        multiline: Boolean = false,
    ): EditText {
        parent.addView(label(title, 13f, true), spaced())
        return EditText(this).apply {
            id = (title.hashCode() and 0x00ffffff).coerceAtLeast(1)
            inputType = input
            textSize = 16f
            minHeight = dp(if (multiline) 112 else 56)
            setTextColor(color(R.color.input_text))
            setHintTextColor(color(R.color.input_hint))
            setPadding(dp(16), dp(12), dp(16), dp(12))
            setSingleLine(!multiline)
            if (multiline) gravity = android.view.Gravity.TOP
            background =
                GradientDrawable().apply {
                    setColor(color(R.color.input_background))
                    cornerRadius = dp(16).toFloat()
                    setStroke(dp(1), color(R.color.accent_brown))
                }
            parent.addView(this, spaced())
            if (input and InputType.TYPE_TEXT_VARIATION_PASSWORD != 0) {
                transformationMethod =
                    android.text.method.PasswordTransformationMethod.getInstance()
                val target = this
                parent.addView(
                    CheckBox(this@FeatureScreen).apply {
                        text = "Hiện mật khẩu"
                        setTextColor(color(R.color.text_secondary_dark))
                        setOnCheckedChangeListener { _, checked ->
                            val cursor = target.selectionStart
                            target.transformationMethod =
                                if (checked) null
                                else android.text.method.PasswordTransformationMethod.getInstance()
                            target.setSelection(cursor.coerceIn(0, target.length()))
                        }
                    }
                )
            }
            isSaveEnabled =
                input and InputType.TYPE_TEXT_VARIATION_PASSWORD == 0 &&
                    !title.contains("Mã xác nhận")
        }
    }

    fun check(title: String, parent: LinearLayout = content) =
        CheckBox(this).apply {
            text = title
            textSize = 14f
            minHeight = dp(48)
            setTextColor(color(R.color.text_primary_dark))
            buttonTintList = ColorStateList.valueOf(color(R.color.accent_gold))
            parent.addView(this, spaced())
        }

    fun selector(title: String, choices: List<String>, parent: LinearLayout = content): Spinner {
        parent.addView(label(title, 13f, true), spaced())
        return Spinner(this).apply {
            isSaveEnabled = false // Các danh sách phụ thuộc dữ liệu tự khôi phục theo ID nghiệp vụ.
            background = getDrawable(R.drawable.fixnear_input_dark)
            id = (title.hashCode() and 0x00ffffff).coerceAtLeast(1)
            adapter =
                ArrayAdapter(this@FeatureScreen, R.layout.item_role_location, choices).apply {
                    setDropDownViewResource(R.layout.item_role_location_dropdown)
                }
            minimumHeight = dp(52)
            parent.addView(this, spaced())
        }
    }

    fun message(text: String) {
        val display = UiDisplay.text(text)
        state.text = display
        Toast.makeText(this, display, Toast.LENGTH_LONG).show()
    }

    fun command(call: suspend () -> Response<*>, done: () -> Unit) =
        request({
            val response = call()
            if (response.isSuccessful) Response.success(Unit)
            else
                Response.error<Unit>(
                    response.code(),
                    response.errorBody() ?: okhttp3.ResponseBody.create(null, ""),
                )
        }) {
            done()
        }

    /** Các danh mục chỉ đọc tải độc lập, không bị giao dịch form đang chạy làm mất lượt tải. */
    fun <T : Any> loadOptions(call: suspend () -> Response<T>, done: (T) -> Unit) {
        lifecycleScope.launch {
            when (val result = apiRequest(call)) {
                is ApiResult.Success -> done(result.data)
                is ApiResult.Failure -> message(result.message)
            }
        }
    }

    /** Chặn nhấn lặp trong một giao dịch; lỗi giữ form và cho phép thử lại. */
    fun <T : Any> request(call: suspend () -> Response<T>, done: (T) -> Unit) {
        if (working) return
        working = true
        state.text = "Đang xử lý…"
        lifecycleScope.launch {
            val result =
                try {
                    apiRequest(call)
                } finally {
                    working = false
                }
            when (result) {
                is ApiResult.Success -> {
                    state.text = ""
                    done(result.data)
                    restoreForm()
                }
                is ApiResult.Failure -> message(result.message)
            }
            if (refreshPending && !working) {
                refreshPending = false
                refreshOnReturn?.invoke()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (resumedOnce && refreshOnReturn != null) {
            if (working) refreshPending = true else refreshOnReturn?.invoke()
        }
        resumedOnce = true
    }

    private fun visitFields(view: View, action: (EditText) -> Unit) {
        if (view is EditText && view.isSaveEnabled) action(view)
        if (view is android.view.ViewGroup)
            for (i in 0 until view.childCount) visitFields(view.getChildAt(i), action)
    }

    private fun restoreForm() {
        val values = restoredFields ?: return
        visitFields(content) { field ->
            values.getString(field.id.toString())?.let { field.setText(it) }
        }
        restoredFields = null
    }

    override fun onPostCreate(savedInstanceState: Bundle?) {
        super.onPostCreate(savedInstanceState)
        if (restoredFields != null && content.childCount > 3) restoreForm()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        val values = Bundle()
        visitFields(content) { values.putString(it.id.toString(), it.text.toString()) }
        outState.putBundle("featureFields", values)
        outState.putBundle("featureValues", this.values)
        super.onSaveInstanceState(outState)
    }
}
