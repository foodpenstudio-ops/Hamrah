package com.hamrah.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat

class RequestActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_ACCEPT = "com.hamrah.app.ACTION_ACCEPT_REQUEST"
        const val ACTION_DECLINE = "com.hamrah.app.ACTION_DECLINE_REQUEST"
        const val EXTRA_ENDPOINT_ID = "endpoint_id"

        fun notificationId(endpointId: String): Int {
            return ("req" + endpointId).hashCode()
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        val endpointId: String = intent.getStringExtra(EXTRA_ENDPOINT_ID) ?: return
        val app: HamrahApplication = context.applicationContext as? HamrahApplication ?: return

        when (intent.action) {
            ACTION_ACCEPT -> app.connectionManager.accept(endpointId)
            ACTION_DECLINE -> app.connectionManager.reject(endpointId)
            else -> return
        }

        NotificationManagerCompat.from(context).cancel(notificationId(endpointId))
    }
}