package com.example.fixnear.features.customer.discovery

import android.content.Intent
import android.text.InputType
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.fixnear.R
import com.example.fixnear.core.ui.CreamDialogs
import kotlinx.coroutines.launch

/** Tương đương bộ lọc web: dịch vụ, từ khóa, bán kính và ba nguồn vị trí. */
internal class NearbySearchForm(
    private val activity: AppCompatActivity,
    parent: LinearLayout,
    private val initialService: Int,
    gps: () -> Unit,
    defaultAddress: () -> Unit,
    coordinates: (Double, Double) -> Unit,
    ready: () -> Unit,
    failed: (String) -> Unit,
) {
    private val service =
        Spinner(activity).apply { background = activity.getDrawable(R.drawable.fixnear_input_dark) }
    private val radius =
        Spinner(activity).apply { background = activity.getDrawable(R.drawable.fixnear_input_dark) }
    private var services =
        emptyList<com.example.fixnear.data.dto.catalog.TechnicianCatalogService>()
    val serviceId
        get() = services.getOrNull(service.selectedItemPosition)?.serviceId ?: initialService

    val serviceName
        get() = services.getOrNull(service.selectedItemPosition)?.serviceName.orEmpty()

    val radiusKm
        get() =
            listOf(2.0, 5.0, 10.0, 20.0, 50.0, 100.0).getOrElse(radius.selectedItemPosition) {
                10.0
            }

    init {
        fun title(text: String) {
            parent.addView(
                TextView(activity).apply {
                    this.text = text
                    setTextColor(activity.getColor(R.color.text_primary_dark))
                    setPadding(0, 16, 0, 8)
                }
            )
        }
        fun choices(spinner: Spinner, values: List<String>) {
            spinner.adapter =
                ArrayAdapter(activity, R.layout.item_role_location, values).apply {
                    setDropDownViewResource(R.layout.item_role_location_dropdown)
                }
        }
        title("Dịch vụ sửa chữa")
        choices(service, listOf("Đang tải dịch vụ…"))
        parent.addView(service, LinearLayout.LayoutParams(-1, -2))
        title("Bán kính tìm kiếm")
        choices(radius, listOf("2 km", "5 km", "10 km", "20 km", "50 km", "100 km"))
        radius.setSelection(2)
        parent.addView(radius, LinearLayout.LayoutParams(-1, -2))
        title("Vị trí tìm kiếm")
        val row = LinearLayout(activity)
        parent.addView(row, LinearLayout.LayoutParams(-1, -2))
        fun button(text: String, target: LinearLayout = parent, action: () -> Unit) {
            target.addView(
                com.google.android.material.button.MaterialButton(activity).apply {
                    this.text = text
                    textSize = 12f
                    isAllCaps = false
                    backgroundTintList =
                        android.content.res.ColorStateList.valueOf(
                            activity.getColor(R.color.card_cream_variant)
                        )
                    setTextColor(activity.getColor(R.color.text_primary_card))
                    minimumWidth = 0
                    minWidth = 0
                    setPadding(6, 8, 6, 8)
                    setOnClickListener { action() }
                },
                if (target === row)
                    LinearLayout.LayoutParams(0, -2, 1f).apply {
                        if (target.childCount > 0)
                            marginStart = (8 * activity.resources.displayMetrics.density).toInt()
                    }
                else
                    LinearLayout.LayoutParams(-1, -2).apply {
                        topMargin = (8 * activity.resources.displayMetrics.density).toInt()
                    },
            )
        }
        button("GPS", row, gps)
        button("Mặc định", row, defaultAddress)
        button("Địa chỉ", row) {
            activity.startActivity(
                Intent(
                    activity,
                    com.example.fixnear.features.shared.account.CustomerAddressesActivity::class
                        .java,
                )
            )
        }
        button("Nhập tọa độ khác") {
            val box =
                LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(24, 8, 24, 8)
                }
            val lat =
                EditText(activity).apply {
                    hint = "Vĩ độ (-90 đến 90)"
                    inputType =
                        InputType.TYPE_CLASS_NUMBER or
                            InputType.TYPE_NUMBER_FLAG_DECIMAL or
                            InputType.TYPE_NUMBER_FLAG_SIGNED
                }
            val lon =
                EditText(activity).apply {
                    hint = "Kinh độ (-180 đến 180)"
                    inputType = lat.inputType
                }
            box.addView(lat)
            box.addView(lon)
            val dialog =
                CreamDialogs.builder(activity)
                    .setTitle("Vị trí tìm kiếm")
                    .setView(box)
                    .setNegativeButton("Hủy", null)
                    .setPositiveButton("Sử dụng", null)
                    .create()
            dialog.setOnShowListener {
                dialog.getButton(-1).setOnClickListener {
                    val a = lat.text.toString().toDoubleOrNull()
                    val z = lon.text.toString().toDoubleOrNull()
                    if (
                        a == null ||
                            z == null ||
                            !a.isFinite() ||
                            !z.isFinite() ||
                            a !in -90.0..90.0 ||
                            z !in -180.0..180.0
                    )
                        lat.error = "Nhập tọa độ hợp lệ"
                    else {
                        coordinates(a, z)
                        dialog.dismiss()
                    }
                }
            }
            dialog.show()
        }
        activity.lifecycleScope.launch {
            try {
                val result = com.example.fixnear.data.repository.ServiceCatalogRepository.all()
                if (result.isSuccessful) {
                    val all = result.body()?.data.orEmpty()
                    services = all
                    choices(service, services.map { it.serviceName })
                    service.setSelection(
                        services.indexOfFirst { it.serviceId == initialService }.coerceAtLeast(0)
                    )
                    service.isEnabled = services.isNotEmpty()
                    if (services.isNotEmpty()) ready()
                    else failed("Chưa có dịch vụ sửa chữa đang hoạt động.")
                } else {
                    choices(service, listOf("Không tải được dịch vụ"))
                    failed(
                        "Không tải được danh sách dịch vụ. Vui lòng kiểm tra kết nối và mở lại trang."
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                choices(service, listOf("Chưa tải được dịch vụ"))
                failed("Không thể kết nối để tải dịch vụ.")
            }
        }
    }
}
