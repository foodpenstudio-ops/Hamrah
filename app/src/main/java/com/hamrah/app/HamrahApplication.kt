package com.hamrah.app

import android.Manifest
import android.app.Activity
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.hamrah.app.network.NearbyConnectionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class HamrahApplication : Application() {

    companion object {
        const val CHANNEL_MESSAGES = "hamrah_messages"
        const val CHANNEL_SOS = "hamrah_sos"
        const val CHANNEL_LOCATION = "hamrah_location"
    }

    val connectionManager: NearbyConnectionManager by lazy {
        NearbyConnectionManager(this)
    }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val seenAlertIds = mutableSetOf<String>()
    private val seenMessageIds = mutableSetOf<String>()
    private var knownSharers: Set<String> = emptySet()
    private val handler = Handler(Looper.getMainLooper())
    private var ringtone: Ringtone? = null
    private var startedActivities = 0

    private val appInForeground: Boolean
        get() = startedActivities > 0

    override fun onCreate() {
        super.onCreate()
        createChannels()

        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) {
                startedActivities++
            }

            override fun onActivityStopped(activity: Activity) {
                if (startedActivities > 0) startedActivities--
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityResumed(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })

        appScope.launch {
            connectionManager.alerts.collect { list ->
                for (alert in list) {
                    if (!alert.mine && !alert.cancelled && seenAlertIds.add(alert.id)) {
                        alertUser()
                        if (!appInForeground) {
                            showNotification(
                                CHANNEL_SOS,
                                alert.id.hashCode(),
                                "EMERGENCY from ${alert.senderName}",
                                alert.text
                            )
                        }
                    }
                }
            }
        }

        appScope.launch {
            connectionManager.messages.collect { list ->
                for (message in list) {
                    val isLiveIncoming = !message.mine && message.endpointId.isNotEmpty()
                    if (isLiveIncoming && seenMessageIds.add(message.id)) {
                        if (!appInForeground) {
                            showNotification(
                                CHANNEL_MESSAGES,
                                message.id.hashCode(),
                                message.senderName,
                                message.text
                            )
                        }
                    }
                }
            }
        }

        appScope.launch {
            connectionManager.locations.collect { list ->
                val names: Set<String> = list.map { l -> l.senderName }.toSet()
                for (name in names) {
                    if (name !in knownSharers && !appInForeground) {
                        showNotification(
                            CHANNEL_LOCATION,
                            ("loc" + name).hashCode(),
                            "$name is sharing their location",
                            "Open Hamrah to see where they are."
                        )
                    }
                }
                knownSharers = names
            }
        }
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_MESSAGES,
                    "Messages",
                    NotificationManager.IMPORTANCE_HIGH
                )
            )
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_SOS,
                    "Emergency alerts",
                    NotificationManager.IMPORTANCE_HIGH
                )
            )
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_LOCATION,
                    "Shared locations",
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }
    }

    private fun showNotification(channel: String, id: Int, title: String, text: String) {
        try {
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                return
            }

            val openApp = Intent(this, MainActivity::class.java)
            openApp.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            val pendingIntent = PendingIntent.getActivity(
                this,
                0,
                openApp,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

            val notification = NotificationCompat.Builder(this, channel)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .build()

            NotificationManagerCompat.from(this).notify(id, notification)
        } catch (e: SecurityException) {
            // Notifications are a bonus; the app keeps working without them.
        }
    }

    private fun alertUser() {
        try {
            vibrate()
        } catch (e: Exception) {
            // Vibration is a bonus; the on-screen alert still appears.
        }
        try {
            playSound()
        } catch (e: Exception) {
            // Sound is a bonus; the on-screen alert still appears.
        }
    }

    @Suppress("DEPRECATION")
    private fun vibrate() {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
            val manager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            manager.defaultVibrator
        } else {
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator == null || !vibrator.hasVibrator()) return

        val pattern = longArrayOf(0, 500, 300, 500, 300, 500, 300, 500)
        if (Build.VERSION.SDK_INT >= 26) {
            vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
        } else {
            vibrator.vibrate(pattern, -1)
        }
    }

    private fun playSound() {
        ringtone?.stop()
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val sound: Ringtone = RingtoneManager.getRingtone(this, uri) ?: return
        sound.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        ringtone = sound
        sound.play()
        handler.postDelayed({ sound.stop() }, 5000L)
    }
}