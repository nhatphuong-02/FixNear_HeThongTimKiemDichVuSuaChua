package com.example.fixnear.features.technician.payment

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.fixnear.core.network.RetrofitClient
import com.example.fixnear.data.dto.billing.payment.TechnicianPayment
import com.example.fixnear.databinding.ActivityTechnicianPaymentBinding
import java.io.IOException
import java.text.NumberFormat
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class TechnicianPaymentActivity : AppCompatActivity() {

    // Binding thuộc vòng đời Activity; không giữ view trong singleton.
    private lateinit var binding: ActivityTechnicianPaymentBinding

    private var repairRequestId = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityTechnicianPaymentBinding.inflate(layoutInflater)
        setContentView(binding.root)

        repairRequestId = intent.getIntExtra("repairRequestId", -1)

        setupBackButton()
        setupPaymentScreen()
    }

    // =====================================
    // NUT QUAY LAI
    // =====================================

    private fun setupBackButton() {
        binding.btnBackPayment.setOnClickListener { finish() }
    }

    // =====================================
    // KHOI TAO GIAO DIEN
    // =====================================

    private fun setupPaymentScreen() {

        setText(binding.tvPaymentInvoiceId, "Mã hóa đơn: --")

        setText(binding.tvPaymentStatus, "Chưa có dữ liệu")

        setText(binding.tvPaymentAmount, "--")

        setText(binding.tvPaymentAmountDescription, "Chưa có thông tin số tiền")

        setText(binding.tvPaymentMethod, "Phương thức: --")

        setText(binding.tvPaymentTime, "Thời gian thanh toán: --")

        setText(binding.tvPaymentTransactionId, "Mã giao dịch: --")
        binding.progressPayment.visibility = View.GONE

        if (repairRequestId <= 0) {

            setText(binding.tvPaymentRepairId, "Mã yêu cầu sửa chữa: --")

            showMessage("Chưa có mã yêu cầu sửa chữa hợp lệ.")

            return
        }

        setText(binding.tvPaymentRepairId, "Mã yêu cầu sửa chữa: #$repairRequestId")

        loadPayment()
    }

    // =====================================
    // GOI API THANH TOAN
    // =====================================

    private fun loadPayment() {

        val progress = binding.progressPayment

        progress.visibility = View.VISIBLE

        showMessage("Đang tải thông tin thanh toán...")

        lifecycleScope.launch {
            try {

                val response = RetrofitClient.technicianApi.getPayment(repairRequestId)

                if (response.isSuccessful) {

                    val payment = response.body()?.data

                    if (payment != null) {
                        bindPayment(payment)
                    } else {
                        showMessage("Không tìm thấy dữ liệu thanh toán.")
                    }
                } else {

                    val message =
                        when (response.code()) {
                            401 -> "Phiên đăng nhập không hợp lệ."

                            403 -> "Bạn không có quyền xem thanh toán."

                            404 -> "Chưa có thanh toán hoặc không có quyền xem."

                            else -> "Không thể tải thanh toán (${response.code()})."
                        }

                    showMessage(message)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {

                showMessage("Không thể kết nối Backend.")
            } catch (e: Exception) {

                showMessage("Không thể đọc dữ liệu thanh toán.")
            } finally {

                progress.visibility = View.GONE
            }
        }
    }

    // =====================================
    // HIEN THI DU LIEU THANH TOAN
    // =====================================

    private fun bindPayment(payment: TechnicianPayment) {

        setText(binding.tvPaymentInvoiceId, "Mã hóa đơn: ${payment.invoiceNumber}")

        setText(binding.tvPaymentAmount, formatMoney(payment.amount))

        setText(binding.tvPaymentAmountDescription, "Tổng số tiền thanh toán")

        // Phuong thuc thanh toan
        val methodText =
            when (payment.paymentMethod) {
                1 -> "Tiền mặt"

                3 -> "Chuyển khoản QR"

                else -> "Mã phương thức: ${payment.paymentMethod}"
            }

        setText(binding.tvPaymentMethod, "Phương thức: $methodText")

        // Trang thai thanh toan
        val statusText =
            when {
                !payment.paidAt.isNullOrBlank() -> "Đã thanh toán"

                payment.status == 1 -> "Chờ xác nhận"

                else -> "Mã trạng thái: ${payment.status}"
            }

        setText(binding.tvPaymentStatus, statusText)

        setText(binding.tvPaymentTime, "Thời gian thanh toán: ${formatDate(payment.paidAt)}")

        // Lay giao dich gan nhat
        val latestTransaction = payment.transactions.lastOrNull()

        setText(
            binding.tvPaymentTransactionId,
            if (latestTransaction != null) {
                "ID giao dịch: #${latestTransaction.paymentTransactionId}"
            } else {
                "ID giao dịch: --"
            },
        )

        // Hien thi lich su giao dich
        val history =
            payment.transactions
                .mapIndexed { index, transaction ->
                    val transactionStatus =
                        when (transaction.status) {
                            1 -> "Chờ xác nhận"

                            else -> "Mã trạng thái: ${transaction.status}"
                        }

                    "${index + 1}. Giao dịch #${transaction.paymentTransactionId}\n" +
                        "Trạng thái: $transactionStatus\n" +
                        "Thời gian: ${formatDate(transaction.createdAt)}"
                }
                .joinToString("\n\n")

        showMessage(
            "Mã thanh toán: #${payment.paymentId}\n\n" +
                "Lịch sử giao dịch:\n\n" +
                history.ifBlank { "Chưa có lịch sử giao dịch." }
        )
    }

    // =====================================
    // HAM HO TRO
    // =====================================

    private fun setText(view: TextView, value: String) {
        view.text = value
    }

    private fun showMessage(message: String) {
        setText(binding.tvPaymentMessage, message)
    }

    private fun formatMoney(amount: Double): String {

        return NumberFormat.getNumberInstance(Locale("vi", "VN")).format(amount) + " đ"
    }

    private fun formatDate(value: String?): String {

        if (value.isNullOrBlank()) return "--"

        val parts = value.take(10).split("-")

        val date =
            if (parts.size == 3) {
                "${parts[2]}/${parts[1]}/${parts[0]}"
            } else {
                return value
            }

        val time = value.substringAfter("T", "").take(5)

        return if (time.isNotBlank()) {
            "$date $time (UTC)"
        } else {
            date
        }
    }
}
