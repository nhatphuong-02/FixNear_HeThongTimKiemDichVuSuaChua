package com.example.fixnear.core.ui

import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import androidx.lifecycle.lifecycleScope
import com.example.fixnear.R
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.data.dto.location.ProvinceOption
import com.example.fixnear.data.dto.location.WardOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Tỉnh/phường phụ thuộc nhau; hủy truy vấn cũ khi người dùng đổi tỉnh. */
class AddressFields(
    private val screen: FeatureScreen,
    parent: LinearLayout = screen.content,
    initialProvince: Int = 0,
    initialWard: Int = 0,
) {
    private val province = screen.selector("Tỉnh / thành phố", listOf("Đang tải…"), parent)
    private val ward = screen.selector("Phường / xã", listOf("Chọn tỉnh trước"), parent)
    val line = screen.field("Số nhà, tên đường", parent)
    var provinceId = 0
        private set

    var wardId = 0
        private set

    private var provinces = emptyList<ProvinceOption>()
    private var wards = emptyList<WardOption>()
    private var job: Job? = null

    init {
        val restoreProvince =
            screen.savedValue("address.province")?.toIntOrNull() ?: initialProvince
        val restoreWard = screen.savedValue("address.ward")?.toIntOrNull() ?: initialWard
        fun bind(spinner: android.widget.Spinner, values: List<String>) {
            spinner.adapter = ArrayAdapter(screen, R.layout.item_role_location, values)
        }
        province.onItemSelectedListener =
            object : AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(p: AdapterView<*>?) = Unit

                override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                    job?.cancel()
                    provinceId = provinces.getOrNull(pos - 1)?.provinceId ?: 0
                    screen.rememberValue("address.province", provinceId.toString())
                    wardId = 0
                    wards = emptyList()
                    bind(ward, listOf("Chọn phường / xã"))
                    val selected = provinceId
                    if (selected > 0)
                        job =
                            screen.lifecycleScope.launch {
                                try {
                                    val rows = RetrofitClient.locationApi.getWards(selected)
                                    if (provinceId == selected) {
                                        wards = rows
                                        bind(
                                            ward,
                                            listOf("Chọn phường / xã") + rows.map { it.wardName },
                                        )
                                        ward.setSelection(
                                            (rows.indexOfFirst { it.wardId == restoreWard } + 1)
                                                .coerceAtLeast(0)
                                        )
                                    }
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Exception) {
                                    screen.message(
                                        "Chưa tải được phường/xã. Chọn lại tỉnh để thử lại."
                                    )
                                }
                            }
                }
            }
        ward.onItemSelectedListener =
            object : AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(p: AdapterView<*>?) = Unit

                override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                    wardId = wards.getOrNull(pos - 1)?.wardId ?: 0
                    screen.rememberValue("address.ward", wardId.toString())
                }
            }
        screen.lifecycleScope.launch {
            try {
                provinces = RetrofitClient.locationApi.getProvinces()
                bind(province, listOf("Chọn tỉnh / thành phố") + provinces.map { it.provinceName })
                province.setSelection(
                    (provinces.indexOfFirst { it.provinceId == restoreProvince } + 1).coerceAtLeast(
                        0
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                screen.message("Chưa tải được địa giới. Quay lại và mở lại biểu mẫu để thử lại.")
            }
        }
    }

    fun valid() = provinceId > 0 && wardId > 0 && line.text.toString().trim().length in 3..500
}
