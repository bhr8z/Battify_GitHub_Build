package com.battify.app

import android.app.*
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.*
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.*

class MonitorService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val channelId = "battify_monitor"
    private val notificationId = 4101
    private var batteryReceiverRegistered = false
    private var monitorJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
        registerBatteryReceiver()
        startForeground(notificationId, notification("Battify فعال است", "در حال بررسی دستگاه‌های بلوتوثی…"))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (monitorJob?.isActive != true) {
            monitorJob = scope.launch {
                while (isActive) {
                    updateConnectedDevices()
                    delay(15_000)
                }
            }
        }
        return START_STICKY
    }

    private fun updateConnectedDevices() {
        try {
            val adapter = BluetoothAdapter.getDefaultAdapter()
            if (adapter == null || !adapter.isEnabled) {
                show("بلوتوث خاموش است", "برای پایش باتری، بلوتوث را روشن کن.")
                return
            }
            val connected = mutableListOf<BluetoothDevice>()
            val profiles = listOf(BluetoothAdapter.STATE_CONNECTED)
            @Suppress("DEPRECATION")
            for (device in adapter.bondedDevices) {
                val name = try { device.name ?: "دستگاه بلوتوثی" } catch (_: SecurityException) { "دستگاه بلوتوثی" }
                // Battery retrieval is attempted for paired devices; actual availability depends on Android/OEM/device.
                val level = readBattery(device)
                if (level >= 0) connected += device
            }
            val best = connected.firstOrNull()
            if (best == null) {
                show("منتظر اتصال دستگاه", "هدفون یا اسپیکر را به گوشی وصل کن.")
            } else {
                val name = try { best.name ?: "دستگاه بلوتوثی" } catch (_: Exception) { "دستگاه بلوتوثی" }
                val level = readBattery(best)
                show("🎧 $name", if (level in 0..100) "شارژ باتری: $level٪" else "دستگاه متصل است؛ درصد شارژ در دسترس نیست.")
            }
        } catch (_: SecurityException) {
            show("دسترسی بلوتوث لازم است", "مجوز دستگاه‌های نزدیک را برای Battify فعال کن.")
        } catch (_: Exception) {
            show("Battify فعال است", "در انتظار اطلاعات باتری دستگاه…")
        }
    }

    private fun readBattery(device: BluetoothDevice): Int {
        if (Build.VERSION.SDK_INT >= 33) {
            try {
                val value = device.batteryLevel
                if (value in 0..100) return value
            } catch (_: Exception) {}
        }
        // Some Android builds expose a vendor/system battery-level broadcast.
        return lastBroadcastLevel
    }

    private var lastBroadcastLevel = -1
    private fun registerBatteryReceiver() {
        val filter = IntentFilter().apply {
            addAction("android.bluetooth.device.action.BATTERY_LEVEL_CHANGED")
            addAction("android.bluetooth.device.action.BATTERY_LEVEL")
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                val value = intent?.getIntExtra("android.bluetooth.device.extra.BATTERY_LEVEL", -1) ?: -1
                if (value in 0..100) lastBroadcastLevel = value
                updateConnectedDevices()
            }
        }
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(receiver, filter, RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                registerReceiver(receiver, filter)
            }
            batteryReceiverRegistered = true
        } catch (_: Exception) {}
        batteryReceiver = receiver
    }
    private var batteryReceiver: BroadcastReceiver? = null

    private fun show(title: String, body: String) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(notificationId, notification(title, body))
    }

    private fun notification(title: String, body: String): Notification {
        val launch = packageManager.getLaunchIntentForPackage(packageName)
        val pending = launch?.let {
            PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0))
        }
        return NotificationCompat.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pending)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(channelId, "پایش باتری بلوتوث", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        if (batteryReceiverRegistered) try { unregisterReceiver(batteryReceiver) } catch (_: Exception) {}
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
}
