package com.example.fixnear.core.ui

import android.app.Activity
import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import com.example.fixnear.databinding.LayoutActorShortcutsBinding
import com.example.fixnear.features.shared.assistant.AssistantActivity
import com.example.fixnear.features.shared.assistant.DiagnosisActivity

/** Cùng một lối vào nghiệp vụ trên bốn trang chủ, không phụ thuộc cây binding từng actor. */
object ActorShortcuts {
    fun attach(activity: Activity, root: View, customer: Boolean = false) {
        fun scroll(view: View): ScrollView? {
            if (view is ScrollView) return view
            if (view is ViewGroup)
                for (i in 0 until view.childCount) {
                    scroll(view.getChildAt(i))?.let {
                        return it
                    }
                }
            return null
        }
        val parent = scroll(root)?.getChildAt(0) as? LinearLayout ?: return
        val binding = LayoutActorShortcutsBinding.inflate(activity.layoutInflater, parent, false)
        val panel = binding.root
        parent.addView(panel, minOf(2, parent.childCount))
        fun bind(view: View, destination: Class<*>) {
            view.setOnClickListener { activity.startActivity(Intent(activity, destination)) }
        }
        bind(binding.shortcutAssistant, AssistantActivity::class.java)
        binding.shortcutWarranty.visibility = View.GONE
        binding.shortcutWorkspace.setOnClickListener {
            activity.startActivity(
                Intent(
                        activity,
                        com.example.fixnear.features.shared.operations.RoleFunctionsActivity::class
                            .java,
                    )
                    .putExtra("SHOP_ID", activity.intent.getIntExtra("SHOP_ID", 0))
            )
        }
        bind(
            binding.shortcutNotifications,
            com.example.fixnear.features.shared.notification.NotificationCenterActivity::class.java,
        )
        binding.shortcutDiagnosis.apply {
            visibility = if (customer) View.VISIBLE else View.GONE
            setOnClickListener {
                activity.startActivity(Intent(activity, DiagnosisActivity::class.java))
            }
        }
    }
}
