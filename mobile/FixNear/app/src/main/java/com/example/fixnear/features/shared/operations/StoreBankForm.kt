package com.example.fixnear.features.shared.operations

import android.text.InputType
import android.view.View
import android.widget.AdapterView
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.core.ui.FeatureScreen
import com.example.fixnear.data.dto.operations.BankInput

/** Cùng danh sách ngân hàng với workspace.js; vẫn cho nhập BIN của ngân hàng khác. */
internal fun FeatureScreen.bankForm(shop: Int) {
    heading(
        "Tài khoản nhận tiền",
        "Chủ cửa hàng thiết lập thông tin nhận chuyển khoản cho hóa đơn mới.",
    )
    val banks =
        listOf(
            "" to "Ngân hàng khác / nhập BIN",
            "970422" to "MB Bank",
            "970436" to "Vietcombank",
            "970415" to "VietinBank",
            "970407" to "Techcombank",
            "970418" to "BIDV",
            "970416" to "ACB",
            "970403" to "Sacombank",
            "970425" to "ABBank",
            "970432" to "VPBank",
            "970423" to "TPBank",
            "970405" to "Agribank",
            "970448" to "OCB",
            "970441" to "VIB",
            "970437" to "HDBank",
        )
    val bank = selector("Ngân hàng", banks.map { it.second })
    val bin = field("Mã BIN (6 chữ số)", input = InputType.TYPE_CLASS_NUMBER)
    bank.onItemSelectedListener =
        object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit

            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                if (pos > 0) bin.setText(banks[pos].first)
            }
        }
    val account = field("Số tài khoản (6–19 chữ số)", input = InputType.TYPE_CLASS_NUMBER)
    val name = field("Tên chủ tài khoản")
    fun load() {
        request({ RetrofitClient.operationsApi.bank(shop) }) { snapshot ->
            bin.setText(snapshot.bankBin)
            account.setText(snapshot.bankAccountNo)
            name.setText(snapshot.bankAccountName)
            bank.setSelection(banks.indexOfFirst { it.first == snapshot.bankBin }.coerceAtLeast(0))
        }
    }
    action("Lưu tài khoản nhận tiền", primary = true) {
        if (
            !bin.text.toString().matches(Regex("[0-9]{6}")) ||
                !account.text.toString().matches(Regex("[0-9]{6,19}")) ||
                name.text.toString().trim().length !in 1..100
        ) {
            message("Kiểm tra ngân hàng, số tài khoản và tên chủ tài khoản.")
            return@action
        }
        request({
            RetrofitClient.operationsApi.bank(
                shop,
                BankInput(bin.text.toString(), account.text.toString(), name.text.toString().trim()),
            )
        }) {
            message("Đã lưu tài khoản nhận tiền.")
        }
    }
    load()
}
