package com.example.fixnear.features.shared.operations

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity

/** Tương thích deep link cũ: ca làm việc đã bỏ, chỉ còn lịch sửa chữa. */
class WorkShiftsActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val target =
            if (com.example.fixnear.core.session.SessionManager(this).getRoleType() == 3)
                com.example.fixnear.features.technician.schedule.TechnicianScheduleActivity::class
                    .java
            else com.example.fixnear.features.manager.schedule.ManagerSchedulesActivity::class.java
        startActivity(Intent(this, target).putExtra("SHOP_ID", intent.getIntExtra("SHOP_ID", 0)))
        finish()
    }
}
