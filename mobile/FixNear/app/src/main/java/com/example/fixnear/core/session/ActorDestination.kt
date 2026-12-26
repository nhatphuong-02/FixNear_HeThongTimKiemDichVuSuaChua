package com.example.fixnear.core.session

import android.app.Activity

object ActorDestination {
    fun home(role: Int, partner: Boolean): Class<out Activity>? =
        when (role) {
            1 -> com.example.fixnear.features.customer.home.HomeActivity::class.java
            2 ->
                if (partner)
                    com.example.fixnear.features.partner.home.PartnerHomeActivity::class.java
                else com.example.fixnear.features.manager.home.ManagerHomeActivity::class.java
            3 -> com.example.fixnear.features.technician.assignment.AssignmentActivity::class.java
            else -> null
        }
}
