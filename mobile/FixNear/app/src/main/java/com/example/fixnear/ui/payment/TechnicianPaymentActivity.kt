package com.example.fixnear.ui.payment

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.fixnear.R
import com.example.fixnear.data.remote.RetrofitClient
import com.example.fixnear.ui.assignment.TechnicianPayment
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.IOException
import java.text.NumberFormat
import java.util.Locale

class TechnicianPaymentActivity : AppCompatActivity() {

    private var repairRequestId = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_technician_payment)

        repairRequestId = intent.getIntExtra(
            "repairRequestId", -1
        )

        setupBackButton()
        setupPaymentScreen()
    }

    // =====================================
    // NUT QUAY LAI
    // =====================================

    private fun setupBackButton() {
        findViewById<TextView>(
            R.id.btnBackPayment
        ).setOnClickListener {
            finish()
        }
    }

    // =====================================
    // KHOI TAO GIAO DIEN
    // =====================================

    private fun setupPaymentScreen() {

        setText(
            R.id.tvPaymentInvoiceId,
            "Mã hóa đơn: --"
        )

        setText(
            R.id.tvPaymentStatus,
            "Chưa có dữ liệu"
        )

        setText(
            R.id.tvPaymentAmount,
            "--"
        )

        setText(
            R.id.tvPaymentAmountDescription,
            "Chưa có thông tin số tiền"
        )

        setText(
            R.id.tvPaymentMethod,
            "Phương thức: --"
        )

        setText(
            R.id.tvPaymentTime,
            "Thời gian thanh toán: --"
        )

        setText(
            R.id.tvPaymentTransactionId,
            "Mã giao dịch: --"
        )

        findViewById<View>(
            R.id.progressPayment
        ).visibility = View.GONE

        if (repairRequestId <= 0) {

            setText(
                R.id.tvPaymentRepairId,
                "Mã yêu cầu sửa chữa: --"
            )

            showMessage(
                "Chưa có mã yêu cầu sửa chữa hợp lệ."
            )

            return
        }

        setText(
            R.id.tvPaymentRepairId,
            "Mã yêu cầu sửa chữa: #$repairRequestId"
        )

        loadPayment()
    }

    // =====================================
    // GOI API THANH TOAN
    // =====================================

    private fun loadPayment() {

        val progress = findViewById<View>(
            R.id.progressPayment
        )

        progress.visibility = View.VISIBLE

        showMessage("Đang tải thông tin thanh toán...")

        lifecycleScope.launch {

            try {

                val response =
                    RetrofitClient.technicianApi
                        .getPayment(repairRequestId)

                if (response.isSuccessful) {

                    val payment = response.body()?.data

                    if (payment != null) {
                        bindPayment(payment)
                    } else {
                        showMessage(
                            "Không tìm thấy dữ liệu thanh toán."
                        )
                    }

                } else {

                    val message = when (response.code()) {

                        401 ->
                            "Phiên đăng nhập không hợp lệ."

                        403 ->
                            "Bạn không có quyền xem thanh toán."

                        404 ->
                            "Chưa có thanh toán hoặc không có quyền xem."

                        else ->
                            "Không thể tải thanh toán (${response.code()})."
                    }

                    showMessage(message)
                }

            } catch (e: CancellationException) {
                throw e

            } catch (e: IOException) {

                showMessage(
                    "Không thể kết nối Backend."
                )

            } catch (e: Exception) {

                showMessage(
                    "Không thể đọc dữ liệu thanh toán."
                )

            } finally {

                progress.visibility = View.GONE
            }
        }
    }

    // =====================================
    // HIEN THI DU LIEU THANH TOAN
    // =====================================

    private fun bindPayment(payment: TechnicianPayment) {

        setText(
            R.id.tvPaymentInvoiceId,
            "Mã hóa đơn: ${payment.invoiceNumber}"
        )

        setText(
            R.id.tvPaymentAmount,
            formatMoney(payment.amount)
        )

        setText(
            R.id.tvPaymentAmountDescription,
            "Tổng số tiền thanh toán"
        )

        // Phuong thuc thanh toan
        val methodText = when (payment.paymentMethod) {

            1 -> "Tiền mặt"

            3 -> "Chuyển khoản QR"

            else -> "Mã phương thức: ${payment.paymentMethod}"
        }

        setText(
            R.id.tvPaymentMethod,
            "Phương thức: $methodText"
        )

        // Trang thai thanh toan
        val statusText = when {

            !payment.paidAt.isNullOrBlank() ->
                "Đã thanh toán"

            payment.status == 1 ->
                "Chờ xác nhận"

            else ->
                "Mã trạng thái: ${payment.status}"
        }

        setText(
            R.id.tvPaymentStatus,
            statusText
        )

        setText(
            R.id.tvPaymentTime,
            "Thời gian thanh toán: ${formatDate(payment.paidAt)}"
        )

        // Lay giao dich gan nhat
        val latestTransaction = payment.transactions
            .lastOrNull()

        setText(
            R.id.tvPaymentTransactionId,
            if (latestTransaction != null) {
                "ID giao dịch: #${latestTransaction.paymentTransactionId}"
            } else {
                "ID giao dịch: --"
            }
        )

        // Hien thi lich su giao dich
        val history = payment.transactions
            .mapIndexed { index, transaction ->

                val transactionStatus =
                    when (transaction.status) {

                        1 -> "Chờ xác nhận"

                        else ->
                            "Mã trạng thái: ${transaction.status}"
                    }

                "${index + 1}. Giao dịch #${transaction.paymentTransactionId}\n" +
                        "Trạng thái: $transactionStatus\n" +
                        "Thời gian: ${formatDate(transaction.createdAt)}"
            }
            .joinToString("\n\n")

        showMessage(
            "Mã thanh toán: #${payment.paymentId}\n\n" +
                    "Lịch sử giao dịch:\n\n" +
                    history.ifBlank {
                        "Chưa có lịch sử giao dịch."
                    }
        )
    }

    // =====================================
    // HAM HO TRO
    // =====================================

    private fun setText(id: Int, value: String) {
        findViewById<TextView>(id).text = value
    }

    private fun showMessage(message: String) {
        setText(
            R.id.tvPaymentMessage,
            message
        )
    }

    private fun formatMoney(amount: Double): String {

        return NumberFormat
            .getNumberInstance(Locale("vi", "VN"))
            .format(amount) + " đ"
    }

    private fun formatDate(value: String?): String {

        if (value.isNullOrBlank()) return "--"

        val parts = value.take(10).split("-")

        val date = if (parts.size == 3) {
            "${parts[2]}/${parts[1]}/${parts[0]}"
        } else {
            return value
        }

        val time = value
            .substringAfter("T", "")
            .take(5)

        return if (time.isNotBlank()) {
            "$date $time (UTC)"
        } else {
            date
        }
    }
}