package com.example.fixnear.ui.account

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.example.fixnear.R
import com.example.fixnear.data.local.SessionManager

class TechnicianHelpActivity : AppCompatActivity() {

    private lateinit var sessionManager: SessionManager

    private lateinit var layoutQuestions: LinearLayout

    private data class HelpQuestion(
        val question: String,
        val answer: String
    )

    private val questions = listOf(

        HelpQuestion(
            "Làm thế nào để nhận công việc?",

            "Vào mục Công việc trên thanh điều hướng. " +
                    "Chọn công việc được cửa hàng phân công, " +
                    "kiểm tra thông tin và nhấn Chấp nhận. " +
                    "Nếu không thể thực hiện, hãy chọn Từ chối."
        ),

        HelpQuestion(
            "Làm thế nào để khảo sát và lập báo giá?",

            "Mở chi tiết công việc đã chấp nhận, " +
                    "bắt đầu khảo sát và ghi nhận tình trạng thiết bị. " +
                    "Sau khi hoàn thành khảo sát, lập báo giá " +
                    "để cửa hàng kiểm tra và gửi cho khách hàng."
        ),

        HelpQuestion(
            "Khi nào có thể bắt đầu sửa chữa?",

            "Sau khi báo giá được khách hàng chấp nhận " +
                    "và công việc đủ điều kiện sửa chữa, " +
                    "bạn có thể bắt đầu thực hiện. " +
                    "Ghi nhận linh kiện sử dụng và cập nhật " +
                    "tiến độ theo tình trạng thực tế."
        ),

        HelpQuestion(
            "Làm thế nào để hoàn thành công việc?",

            "Kiểm tra các hạng mục sửa chữa và linh kiện " +
                    "đã sử dụng. Sau khi thực hiện đầy đủ " +
                    "các yêu cầu, chọn hoàn thành sửa chữa."
        ),

        HelpQuestion(
            "Xem hóa đơn và thanh toán ở đâu?",

            "Mở chi tiết công việc tương ứng, " +
                    "chọn mục Hóa đơn hoặc Thanh toán " +
                    "để kiểm tra thông tin và trạng thái hiện tại."
        ),

        HelpQuestion(
            "Làm thế nào để xem lịch làm việc?",

            "Chọn tab Lịch làm việc. Bạn có thể xem " +
                    "lịch hẹn theo ngày, chuyển ngày hoặc " +
                    "chọn ngày cụ thể trên lịch."
        ),

        HelpQuestion(
            "Làm thế nào để hợp tác với cửa hàng?",

            "Vào Hồ sơ, chọn Lời mời hợp tác. " +
                    "Kiểm tra thông tin cửa hàng và chấp nhận " +
                    "hoặc từ chối lời mời."
        ),

        HelpQuestion(
            "Làm thế nào để liên hệ khách hàng?",

            "Mở chi tiết công việc đã được phân công " +
                    "và sử dụng chức năng nhắn tin nhóm " +
                    "khi công việc cho phép. Bạn cũng có thể " +
                    "xem các cuộc trò chuyện từ mục Tin nhắn."
        ),

        HelpQuestion(
            "Làm thế nào để cập nhật chuyên môn?",

            "Vào Hồ sơ, chọn Hồ sơ chuyên môn. " +
                    "Cập nhật số năm kinh nghiệm, giới thiệu " +
                    "và các dịch vụ bạn có thể thực hiện."
        ),

        HelpQuestion(
            "Tôi có thể xem đánh giá ở đâu?",

            "Chọn tab Đánh giá để xem điểm đánh giá " +
                    "trung bình, số sao và nhận xét " +
                    "từ khách hàng."
        ),

        HelpQuestion(
            "Làm thế nào để đổi mật khẩu?",

            "Vào Hồ sơ, chọn Bảo mật tài khoản, " +
                    "sau đó chọn Đổi mật khẩu. " +
                    "Nhập mật khẩu hiện tại, mật khẩu mới " +
                    "và mã OTP được gửi qua email. " +
                    "Sau khi thành công, đăng nhập lại."
        ),

        HelpQuestion(
            "Không nhận được mã OTP thì làm gì?",

            "Kiểm tra địa chỉ email, thư rác và kết nối mạng. " +
                    "Chờ hết thời gian gửi lại trước khi yêu cầu " +
                    "mã OTP mới. Không chia sẻ OTP cho người khác."
        )
    )

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)

        setContentView(
            R.layout.activity_technician_help
        )

        sessionManager = SessionManager(this)

        if (!sessionManager.isLoggedIn() ||
            sessionManager.getRoleType() != 3
        ) {
            finish()
            return
        }

        layoutQuestions = findViewById(
            R.id.layoutHelpQuestions
        )

        setupEvents()

        displayQuestions()

        displayAppVersion()
    }

    private fun setupEvents() {

        findViewById<View>(
            R.id.btnBackHelp
        ).setOnClickListener {

            finish()
        }

        findViewById<View>(
            R.id.btnHelpMyShop
        ).setOnClickListener {

            startActivity(
                Intent(
                    this,
                    TechnicianMyShopsActivity::class.java
                )
            )
        }
    }

    private fun displayQuestions() {

        layoutQuestions.removeAllViews()

        questions.forEach { item ->

            val view = layoutInflater.inflate(
                R.layout.item_technician_help,
                layoutQuestions,
                false
            )

            val layoutQuestion =
                view.findViewById<View>(
                    R.id.layoutHelpQuestion
                )

            val tvQuestion =
                view.findViewById<TextView>(
                    R.id.tvHelpQuestion
                )

            val tvAnswer =
                view.findViewById<TextView>(
                    R.id.tvHelpAnswer
                )

            val tvExpand =
                view.findViewById<TextView>(
                    R.id.tvHelpExpand
                )

            tvQuestion.text = item.question

            tvAnswer.text = item.answer

            layoutQuestion.contentDescription =
                "${item.question}. Mở câu trả lời."

            layoutQuestion.setOnClickListener {

                val expanded =
                    tvAnswer.visibility == View.VISIBLE

                tvAnswer.visibility = if (expanded) {
                    View.GONE
                } else {
                    View.VISIBLE
                }

                tvExpand.text = if (expanded) {
                    "+"
                } else {
                    "−"
                }

                layoutQuestion.contentDescription =
                    if (expanded) {
                        "${item.question}. Mở câu trả lời."
                    } else {
                        "${item.question}. Đóng câu trả lời."
                    }
            }

            layoutQuestions.addView(view)
        }
    }

    @Suppress("DEPRECATION")
    private fun displayAppVersion() {

        val versionName = try {

            packageManager.getPackageInfo(
                packageName,
                0
            ).versionName

        } catch (_: Exception) {

            null
        }

        val tvVersion = findViewById<TextView>(
            R.id.tvHelpAppVersion
        )

        tvVersion.text =
            if (versionName.isNullOrBlank()) {
                "FixNear"
            } else {
                "FixNear - Phiên bản $versionName"
            }
    }
}