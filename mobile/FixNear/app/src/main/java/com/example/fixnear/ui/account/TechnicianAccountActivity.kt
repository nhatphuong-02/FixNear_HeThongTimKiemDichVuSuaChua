package com.example.fixnear.ui.account

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.fixnear.data.local.SessionManager
import com.example.fixnear.data.remote.RetrofitClient
import com.example.fixnear.databinding.ActivityTechnicianAccountBinding
import com.example.fixnear.ui.auth.LoginActivity
import com.example.fixnear.ui.assignment.AssignmentActivity
import com.example.fixnear.ui.review.TechnicianReviewsActivity
import com.example.fixnear.ui.review.TechnicianFeedbackActivity
import com.example.fixnear.ui.notification.TechnicianNotificationActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.tabs.TabLayout
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import android.widget.Toast
import com.example.fixnear.ui.home.CustomerConversationsActivity

class TechnicianAccountActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTechnicianAccountBinding
    private lateinit var sessionManager: SessionManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityTechnicianAccountBinding.inflate(
            layoutInflater
        )

        setContentView(binding.root)

        sessionManager = SessionManager(this)

        if (!sessionManager.isLoggedIn() ||
            sessionManager.getRoleType() != 3
        ) {
            goToLogin()
            return
        }

        loadAccountInformation()
        setupNavigation()
        setupEvents()
    }

    override fun onResume() {
        super.onResume()

        if (!isFinishing &&
            sessionManager.isLoggedIn() &&
            sessionManager.getRoleType() == 3
        ) {
            loadAccountInformation()
            loadUnreadNotificationCount()
        }
    }

    // =====================================
    // CAC SU KIEN GIAO DIEN
    // =====================================

    private fun setupEvents() {

        // Quay ve man hinh chinh
        binding.btnBack.setOnClickListener {
            navigateTo(AssignmentActivity::class.java)
        }

        // Mo thong bao
        binding.btnNotification.setOnClickListener {
            val intent = Intent(
                this,
                TechnicianNotificationActivity::class.java
            )

            startActivity(intent)
        }

        // Thong tin ca nhan
        binding.btnPersonalInformation.setOnClickListener {

            val intent = Intent(
                this,
                TechnicianPersonalInfoActivity::class.java
            )

            startActivity(intent)
        }

        // Ho so chuyen mon
        binding.btnProfessionalProfile.setOnClickListener {

            val intent = Intent(
                this,
                TechnicianProfessionalProfileActivity::class.java
            )

            startActivity(intent)
        }

        // Cua hang cua toi
        binding.btnMyShop.setOnClickListener {

            val intent = Intent(
                this,
                TechnicianMyShopsActivity::class.java
            )

            startActivity(intent)
        }
        // Loi moi hop tac
        binding.btnShopInvitations.setOnClickListener {

            val intent = Intent(
                this,
                TechnicianInvitationsActivity::class.java
            )

            startActivity(intent)
        }

        // Tin nhan nhom
        binding.btnMessages.setOnClickListener {

            val intent = Intent(
                this,
                CustomerConversationsActivity::class.java
            )

            startActivity(intent)
        }

        // Lich lam viec
        binding.btnWorkSchedule.setOnClickListener {
            showFeatureMessage("Lịch làm việc")
        }

        // Bao mat tai khoan
        binding.btnAccountSecurity.setOnClickListener {
            showFeatureMessage("Bảo mật tài khoản")
        }

        // Ho tro va tro giup
        binding.btnHelpSupport.setOnClickListener {
            showFeatureMessage("Hỗ trợ và trợ giúp")
        }

        // Dang xuat
        binding.btnLogout.setOnClickListener {
            showLogoutDialog()
        }
    }
    private fun showFeatureMessage(featureName: String) {
        Toast.makeText(
            this,
            "$featureName đang được hoàn thiện.",
            Toast.LENGTH_SHORT
        ).show()
    }

    // =====================================
    // ACCOUNT INFORMATION
    // =====================================

    private fun loadAccountInformation() {

        val fullName = sessionManager.getFullName()
            ?.takeIf { it.isNotBlank() }
            ?: "Kỹ thuật viên"

        binding.tvFullName.text = fullName

        binding.tvAvatarInitial.text =
            fullName.trim().lastIndexOf(' ').let {

                fullName.trim().substring(it + 1)
                    .take(1).uppercase()
            }

        binding.tvUserId.text =
            "Mã tài khoản: ${sessionManager.getUserId()}"

        binding.tvLoginStatus.text =
            "Đã đăng nhập"
    }

    // =====================================
    // DEM THONG BAO CHUA DOC
    // =====================================

    private fun loadUnreadNotificationCount() {

        binding.tvNotificationBadge.visibility =
            View.GONE

        binding.btnNotification.contentDescription =
            "Thông báo"

        lifecycleScope.launch {

            try {

                val response =
                    RetrofitClient.technicianApi
                        .getUnreadCount()

                val result = response.body()

                if (response.isSuccessful &&
                    result != null
                ) {

                    val count = result.unreadCount

                    binding.tvNotificationBadge.text =
                        if (count > 99) {
                            "99+"
                        } else {
                            count.toString()
                        }

                    binding.tvNotificationBadge.visibility =
                        if (count > 0) {
                            View.VISIBLE
                        } else {
                            View.GONE
                        }

                    binding.btnNotification.contentDescription =
                        if (count > 0) {
                            "Thông báo, $count chưa đọc"
                        } else {
                            "Thông báo"
                        }

                } else {

                    binding.tvNotificationBadge.visibility =
                        View.GONE

                    binding.btnNotification.contentDescription =
                        "Thông báo"
                }

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                binding.tvNotificationBadge.visibility =
                    View.GONE

                binding.btnNotification.contentDescription =
                    "Thông báo"
            }
        }
    }

    // =====================================
    // BOTTOM NAVIGATION
    // =====================================

    private fun setupNavigation() {

        binding.tabAccountSection.getTabAt(3)?.select()

        binding.tabAccountSection.addOnTabSelectedListener(
            object : TabLayout.OnTabSelectedListener {

                override fun onTabSelected(tab: TabLayout.Tab) {

                    when (tab.position) {

                        0 -> navigateTo(
                            AssignmentActivity::class.java
                        )

                        1 -> navigateTo(
                            TechnicianReviewsActivity::class.java
                        )

                        2 -> navigateTo(
                            TechnicianFeedbackActivity::class.java
                        )

                        3 -> Unit
                    }
                }

                override fun onTabUnselected(
                    tab: TabLayout.Tab
                ) = Unit

                override fun onTabReselected(
                    tab: TabLayout.Tab
                ) = Unit
            }
        )
    }

    private fun navigateTo(activity: Class<*>) {

        val intent = Intent(this, activity).apply {

            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

        startActivity(intent)
        finish()
    }

    // =====================================
    // LOGOUT CONFIRMATION
    // =====================================

    private fun showLogoutDialog() {

        MaterialAlertDialogBuilder(this)
            .setTitle("Xác nhận đăng xuất")
            .setMessage(
                "Bạn có chắc chắn muốn đăng xuất khỏi tài khoản FixNear không?"
            )
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Đăng xuất") { _, _ ->

                sessionManager.clearSession()

                goToLogin()
            }
            .show()
    }

    // =====================================
    // RETURN TO LOGIN
    // =====================================

    private fun goToLogin() {

        val intent = Intent(
            this,
            LoginActivity::class.java
        ).apply {

            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK
        }

        startActivity(intent)
        finish()
    }
}