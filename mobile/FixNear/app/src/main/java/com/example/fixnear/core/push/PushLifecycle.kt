package com.example.fixnear.core.push

import android.app.Activity
import android.app.Application
import android.os.Bundle

/** Chỉ đồng bộ sau khi đăng nhập và đã đồng ý nhận push. Không hỏi quyền ở mọi màn. */
class PushLifecycle : Application.ActivityLifecycleCallbacks {
    override fun onActivityResumed(activity: Activity) {
        PushCoordinator.authenticated(activity.applicationContext)
    }

    override fun onActivityCreated(activity: Activity, state: Bundle?) = Unit

    override fun onActivityStarted(activity: Activity) = Unit

    override fun onActivityPaused(activity: Activity) = Unit

    override fun onActivityStopped(activity: Activity) = Unit

    override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) = Unit

    override fun onActivityDestroyed(activity: Activity) = Unit
}
