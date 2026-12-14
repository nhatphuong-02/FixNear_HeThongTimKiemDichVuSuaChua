package com.example.fixnear.core.push

import com.example.fixnear.core.session.SessionManager
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class FixNearMessagingService : FirebaseMessagingService() {
    override fun onRegistered(installationId: String) {
        PushCoordinator.tokenChanged(applicationContext, "fid:$installationId")
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val session = SessionManager(this)
        val uid = message.data["userId"]?.toIntOrNull() ?: session.getUserId()
        if (
            session.getUserId() <= 0 || uid != session.getUserId() || !PushCoordinator.enabled(this)
        )
            return
        PushNotifications.show(this, message.data["notificationId"]?.toIntOrNull() ?: 0, uid)
    }
}
