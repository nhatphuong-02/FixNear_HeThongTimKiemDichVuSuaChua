package com.example.fixnear.features.shared.operations

import android.os.Bundle
import android.widget.ImageView
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.example.fixnear.core.network.*
import com.example.fixnear.core.session.SessionManager
import com.example.fixnear.core.ui.FeatureScreen
import com.example.fixnear.data.dto.billing.*
import kotlinx.coroutines.launch

/** Hóa đơn dùng chung, tách quyền yêu cầu thanh toán và xác nhận thực nhận theo backend. */
open class BillingActivity : FeatureScreen() {
    private val api
        get() = RetrofitClient.billingApi

    private val role
        get() = SessionManager(this).getRoleType()

    private val repair
        get() = intent.getIntExtra("REPAIR_REQUEST_ID", 0)

    private val shop
        get() = intent.getIntExtra("SHOP_ID", 0)

    private var loading = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        heading(
            "Hóa đơn & thanh toán",
            "Kiểm tra chi tiết tiền sửa chữa, phí và trạng thái thanh toán.",
        )
        refreshShortcut { load() }
        load()
    }

    private fun load() {
        if (loading) return
        while (content.childCount > 2) content.removeViewAt(2)
        loading = true
        lifecycleScope.launch {
            try {
                when (
                    val r = apiRequest {
                        if (role == 2) api.manager(shop, repair) else api.customer(repair)
                    }
                ) {
                    is ApiResult.Failure ->
                        if (r.statusCode == 404 && role == 1)
                            state.text = "Cửa hàng chưa phát hành hóa đơn cho đơn này."
                        else message(r.message)
                    is ApiResult.Success -> {
                        val reference = r.data.data
                        if (reference == null) {
                            state.text = "Chưa phát hành hóa đơn."
                            if (role == 2) prepareInvoice()
                            return@launch
                        }
                        val bill =
                            if (role == 2) reference
                            else
                                when (
                                    val detail = apiRequest { api.invoice(reference.invoiceId) }
                                ) {
                                    is ApiResult.Success -> detail.data.data ?: reference
                                    is ApiResult.Failure -> {
                                        message(detail.message)
                                        return@launch
                                    }
                                }
                        render(bill)
                        var payment = reference.payment
                        if (payment == null && reference.paymentId != null)
                            when (val p = apiRequest { api.payment(reference.paymentId) }) {
                                is ApiResult.Success -> payment = p.data.data
                                is ApiResult.Failure -> {
                                    message(p.message)
                                    return@launch
                                }
                            }
                        payment?.let { renderPayment(it) }
                        if (role == 1 && bill.status != 2 && payment == null) {
                            action("Thanh toán tiền mặt", primary = true) {
                                confirm("Gửi yêu cầu thanh toán tiền mặt?") {
                                    request({
                                        api.createPayment(CreatePayment(bill.invoiceId, 1))
                                    }) {
                                        load()
                                    }
                                }
                            }
                            action("Thanh toán chuyển khoản") {
                                confirm("Gửi yêu cầu thanh toán chuyển khoản?") {
                                    request({
                                        api.createPayment(CreatePayment(bill.invoiceId, 3))
                                    }) {
                                        load()
                                    }
                                }
                            }
                        }
                        if (role == 1 && bill.status != 2)
                            action("Thông tin chuyển khoản & mã QR") {
                                request({ api.transfer(bill.invoiceId) }) { info ->
                                    val panel = card()
                                    cardText(
                                        panel,
                                        "Chuyển khoản đúng nội dung",
                                        "${info.bankAccountName}\n${info.bankAccountNo} · BIN ${info.bankBin}\n${money(info.totalAmount)}\nNội dung: ${info.paymentReference}",
                                    )
                                    panel.addView(
                                        ImageView(this@BillingActivity).apply {
                                            contentDescription = "QR thanh toán hóa đơn"
                                            adjustViewBounds = true
                                            Glide.with(this@BillingActivity)
                                                .load(info.qrUrl)
                                                .into(this)
                                        },
                                        android.widget.LinearLayout.LayoutParams(-1, dp(280)),
                                    )
                                }
                            }
                    }
                }
            } finally {
                loading = false
            }
        }
    }

    private fun render(b: BillingRecord) {
        DocumentDetailsRenderer(this).invoice(b, content)
    }

    private fun renderPayment(p: PaymentRecord) {
        cardText(
            card(),
            "Thông tin thanh toán",
            "${if(p.paymentMethod==1) "Tiền mặt" else "Chuyển khoản"} · ${money(p.amount)}\n${if(p.status==2) "Đã xác nhận" else "Chờ xác nhận thực nhận"}",
        )
        if (role == 2 && p.status == 1) {
            val code =
                if (p.paymentMethod != 1) field("Mã giao dịch ngân hàng (5–100 ký tự)") else null
            action("Xác nhận đã nhận tiền", primary = true) {
                if (code != null && code.text.toString().trim().length !in 5..100) {
                    code.error = "Nhập đúng mã giao dịch ngân hàng"
                    return@action
                }
                confirm(
                    "Xác nhận cửa hàng đã thực nhận ${money(p.amount)}? Phiếu bảo hành được phát hành theo giao dịch này."
                ) {
                    request({
                        if (p.paymentMethod == 1) api.confirmCash(p.paymentId)
                        else
                            api.confirmTransfer(
                                p.paymentId,
                                ConfirmTransfer(code!!.text.toString().trim()),
                            )
                    }) {
                        load()
                    }
                }
            }
        }
    }

    private fun prepareInvoice() {
        action("Nghiệm thu công việc đã hoàn thành", primary = true) {
            confirm("Xác nhận nghiệm thu công việc sửa chữa?") {
                request({ api.accept(shop, repair) }) {
                    message("Đã nghiệm thu. Chọn báo giá để lập hóa đơn.")
                }
            }
        }
        var quotes = emptyList<QuoteChoice>()
        var page = 1
        val choice = selector("Báo giá gốc đã được khách chấp nhận", listOf("Chọn báo giá"))
        loadOptions({
            val response = api.quotes(shop, repair, 1)
            val snapshot = response.body()
            if (response.isSuccessful && snapshot != null) {
                val all = snapshot.data.toMutableList()
                for (next in 2..snapshot.totalPages) {
                    val more = api.quotes(shop, repair, next)
                    if (!more.isSuccessful) return@loadOptions more
                    all.addAll(more.body()?.data.orEmpty())
                }
                retrofit2.Response.success(snapshot.copy(data = all))
            } else response
        }) { r ->
            quotes = quotes + r.data.filter { it.status == 3 && !it.isSupplemental }
            choice.adapter =
                android.widget.ArrayAdapter(
                    this,
                    com.example.fixnear.R.layout.item_role_location,
                    listOf("Chọn báo giá") +
                        quotes.map {
                            "Báo giá gốc · ${money(it.totalAmount + (it.travelFee ?: java.math.BigDecimal.ZERO) + (it.platformFee ?: java.math.BigDecimal.ZERO))}"
                        },
                )
            if (page < r.totalPages) page++ else state.text = "Đã tải hết báo giá."
        }
        action("Phát hành hóa đơn", primary = true) {
            val quote = quotes.getOrNull(choice.selectedItemPosition - 1)
            if (quote == null) {
                message("Chọn báo giá đã được khách chấp nhận.")
                return@action
            }
            confirm("Phát hành hóa đơn từ báo giá đã chọn?") {
                request({ api.createInvoice(CreateBill(repair, quote.quoteId)) }) { load() }
            }
        }
    }

    private fun confirm(text: String, done: () -> Unit) {
        com.example.fixnear.core.ui.CreamDialogs.builder(this)
            .setTitle("Xác nhận thao tác")
            .setMessage(text)
            .setNegativeButton("Kiểm tra lại", null)
            .setPositiveButton("Xác nhận") { _, _ -> done() }
            .show()
    }
}
