package com.battify.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {
    private val prefs by lazy { getSharedPreferences("battify", MODE_PRIVATE) }
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { if (prefs.getBoolean("auto_monitor", true)) startMonitor() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var enabled by remember { mutableStateOf(prefs.getBoolean("auto_monitor", true)) }
            BattifyTheme {
                Surface(Modifier.fillMaxSize(), color = Color(0xFF090B14)) {
                    Column(
                        Modifier.fillMaxSize()
                            .background(Brush.verticalGradient(listOf(Color(0xFF17152D), Color(0xFF090B14))))
                            .padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Headphones, null, tint = Color(0xFF9C8CFF), modifier = Modifier.size(34.dp))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("BATTIFY", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
                                Text("Bluetooth battery companion", color = Color(0xFFAAA9C0))
                            }
                        }
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF24213D)),
                            shape = RoundedCornerShape(26.dp),
                            modifier = Modifier.fillMaxWidth().animateContentSize()
                        ) {
                            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Bluetooth, null, tint = Color(0xFF9D8BFF), modifier = Modifier.size(27.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Text("پایش خودکار دستگاه‌ها", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    Switch(checked = enabled, onCheckedChange = {
                                        enabled = it
                                        prefs.edit().putBoolean("auto_monitor", it).apply()
                                        if (it) { requestPermissionsAndStart() } else stopService(Intent(this@MainActivity, MonitorService::class.java))
                                    })
                                }
                                Text(
                                    if (enabled) "با فعال بودن این گزینه، برنامه اتصال هدفون یا اسپیکر را در پس‌زمینه بررسی می‌کند."
                                    else "پایش پس‌زمینه خاموش است. برای شروع دوباره، گزینه را فعال کن.",
                                    color = Color(0xFFC7C4D9), style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF171B2B)),
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.BatteryFull, null, tint = Color(0xFF65E6B0))
                                    Spacer(Modifier.width(8.dp))
                                    Text("وضعیت باتری", color = Color.White, fontWeight = FontWeight.Bold)
                                }
                                Text("وقتی دستگاه متصل و درصد شارژ توسط اندروید قابل دریافت باشد، اطلاعات آن در اعلان نمایش داده می‌شود.", color = Color(0xFFB7B8C9))
                                HorizontalDivider(color = Color(0xFF30344A))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.NotificationsActive, null, tint = Color(0xFF9D8BFF))
                                    Spacer(Modifier.width(8.dp))
                                    Text("اعلان زنده", color = Color.White, fontWeight = FontWeight.SemiBold)
                                }
                                Text("اعلان پایش هنگام فعال بودن قابلیت در نوار اعلان باقی می‌ماند.", color = Color(0xFFB7B8C9))
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        Text("Android 10+  •  نسخه 1.0", color = Color(0xFF777A91), modifier = Modifier.align(Alignment.CenterHorizontally))
                    }
                }
            }
        }
        if (prefs.getBoolean("auto_monitor", true)) requestPermissionsAndStart()
    }

    private fun requestPermissionsAndStart() {
        val needed = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 31) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED)
                needed += Manifest.permission.BLUETOOTH_CONNECT
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED)
                needed += Manifest.permission.BLUETOOTH_SCAN
        } else if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            needed += Manifest.permission.ACCESS_FINE_LOCATION
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            needed += Manifest.permission.POST_NOTIFICATIONS

        if (needed.isNotEmpty()) permissionLauncher.launch(needed.toTypedArray()) else startMonitor()
    }

    private fun startMonitor() {
        val i = Intent(this, MonitorService::class.java)
        ContextCompat.startForegroundService(this, i)
    }
}

@Composable
private fun BattifyTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF9D8BFF), background = Color(0xFF090B14)), content = content)
}
