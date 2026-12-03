package com.vendofacil.app.push

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.vendofacil.app.data.repo.AuthRepository
import com.vendofacil.app.data.repo.PushRepository
import com.vendofacil.app.data.repo.RefreshBus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

/** Recibe los mensajes de Firebase Cloud Messaging (RF-NOT-01) y los tokens nuevos (RF-NOT-03). */
class PushService : FirebaseMessagingService() {
    private val auth: AuthRepository by inject()
    private val push: PushRepository by inject()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        if (auth.isSignedIn()) scope.launch { runCatching { push.register(token) } }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val kind = message.data["kind"]
        // Citas, membresías y promociones cambian lo que se ve: las pantallas abiertas se recargan.
        RefreshBus.emit(kind ?: "push")
        val n = message.notification ?: return
        Notifications.show(
            this, (message.data["notification_id"] ?: message.messageId ?: "").hashCode(), Notifications.channelFor(kind),
            n.title.orEmpty(), n.body.orEmpty(), message.data["deeplink"], private = kind == "daily_summary",
            businessId = message.data["business_id"],
        )
    }
}
