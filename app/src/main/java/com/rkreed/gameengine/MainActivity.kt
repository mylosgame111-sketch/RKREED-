
package com.rkreed.gameengine

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Locale

private val BG = Color(0xFF080D18)
private val PANEL = Color(0xFF121D30)
private val CYAN = Color(0xFF36D9FF)
private val WHITE = Color.White
private val MUTED = Color.LightGray

data class DeviceStats(
    val battery: Int = 0,
    val charging: String = "Checking",
    val batteryTemp: String = "Unavailable",
    val ram: Int = 0,
    val ramUsed: String = "--",
    val ramTotal: String = "--",
    val storageUsed: String = "--",
    val storageTotal: String = "--",
    val thermal: String = "Checking",
    val network: String = "Checking",
    val androidVersion: String = Build.VERSION.RELEASE
)

data class AppEntry(
    val name: String,
    val packageName: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            NovaDashboard(this)
        }
    }
}

fun formatSize(bytes: Long): String {
    val gb = bytes / (1024.0 * 1024.0 * 1024.0)
    return if (gb >= 1) {
        String.format(Locale.US, "%.2f GB", gb)
    } else {
        String.format(
            Locale.US, "%.0f MB",
            bytes / (1024.0 * 1024.0)
        )
    }
}

fun readDeviceStats(context: Context): DeviceStats {
    val bm = context.getSystemService(
        Context.BATTERY_SERVICE
    ) as BatteryManager

    val batteryIntent = context.registerReceiver(
        null,
        IntentFilter(Intent.ACTION_BATTERY_CHANGED)
    )

    val batteryLevel = bm.getIntProperty(
        BatteryManager.BATTERY_PROPERTY_CAPACITY
    ).takeIf { it in 0..100 }
        ?: batteryIntent?.let {
            val level = it.getIntExtra(
                BatteryManager.EXTRA_LEVEL, -1
            )
            val scale = it.getIntExtra(
                BatteryManager.EXTRA_SCALE, -1
            )
            if (level >= 0 && scale > 0)
                level * 100 / scale else 0
        } ?: 0

    val status = batteryIntent?.getIntExtra(
        BatteryManager.EXTRA_STATUS, -1
    ) ?: -1

    val charging = when (status) {
        BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
        BatteryManager.BATTERY_STATUS_FULL -> "Full"
        BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
        else -> "Not charging"
    }

    val temp = batteryIntent?.getIntExtra(
        BatteryManager.EXTRA_TEMPERATURE, -1
    ) ?: -1

    val batteryTemp = if (temp >= 0) {
        String.format(Locale.US, "%.1f °C", temp / 10f)
    } else "Unavailable"

    val am = context.getSystemService(
        Context.ACTIVITY_SERVICE
    ) as ActivityManager

    val memory = ActivityManager.MemoryInfo()
    am.getMemoryInfo(memory)

    val usedRam = memory.totalMem - memory.availMem
    val ramPercent = if (memory.totalMem > 0) {
        (usedRam * 100 / memory.totalMem).toInt()
    } else 0

    val stat = StatFs(Environment.getDataDirectory().path)
    val totalStorage = stat.totalBytes
    val freeStorage = stat.availableBytes
    val usedStorage = totalStorage - freeStorage

    val thermal = if (Build.VERSION.SDK_INT >= 29) {
        val pm = context.getSystemService(
            Context.POWER_SERVICE
        ) as PowerManager

        when (pm.currentThermalStatus) {
            PowerManager.THERMAL_STATUS_NONE -> "Normal"
            PowerManager.THERMAL_STATUS_LIGHT -> "Light"
            PowerManager.THERMAL_STATUS_MODERATE -> "Moderate"
            PowerManager.THERMAL_STATUS_SEVERE -> "Severe"
            PowerManager.THERMAL_STATUS_CRITICAL -> "Critical"
            PowerManager.THERMAL_STATUS_EMERGENCY -> "Emergency"
            PowerManager.THERMAL_STATUS_SHUTDOWN -> "Shutdown"
            else -> "Unknown"
        }
    } else "Unavailable"

    val cm = context.getSystemService(
        Context.CONNECTIVITY_SERVICE
    ) as ConnectivityManager

    val network = if (Build.VERSION.SDK_INT >= 23) {
        val active = cm.activeNetwork
        val caps = cm.getNetworkCapabilities(active)

        when {
            caps == null -> "Offline"
            caps.hasTransport(
                NetworkCapabilities.TRANSPORT_WIFI
            ) -> "Wi-Fi Connected"
            caps.hasTransport(
                NetworkCapabilities.TRANSPORT_CELLULAR
            ) -> "Mobile Data Connected"
            caps.hasTransport(
                NetworkCapabilities.TRANSPORT_ETHERNET
            ) -> "Ethernet Connected"
            else -> "Connected"
        }
    } else "Unavailable"

    return DeviceStats(
        battery = batteryLevel,
        charging = charging,
        batteryTemp = batteryTemp,
        ram = ramPercent,
        ramUsed = formatSize(usedRam),
        ramTotal = formatSize(memory.totalMem),
        storageUsed = formatSize(usedStorage),
        storageTotal = formatSize(totalStorage),
        thermal = thermal,
        network = network
    )
}

fun getLaunchableApps(context: Context): List<AppEntry> {
    val intent = Intent(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_LAUNCHER)
    }

    return context.packageManager
        .queryIntentActivities(intent, 0)
        .mapNotNull { info ->
            val packageName = info.activityInfo.packageName
            if (packageName == context.packageName) {
                null
            } else {
                AppEntry(
                    name = info.loadLabel(
                        context.packageManager
                    ).toString(),
                    packageName = packageName
                )
            }
        }
        .distinctBy { it.packageName }
        .sortedBy { it.name.lowercase() }
}

@Composable
fun NovaDashboard(context: Context) {
    var stats by remember {
        mutableStateOf(readDeviceStats(context))
    }

    var apps by remember {
        mutableStateOf(emptyList<AppEntry>())
    }

    var selectedTab by remember {
        mutableStateOf("Dashboard")
    }

    var search by remember {
        mutableStateOf("")
    }

    var profile by remember {
        mutableStateOf("Balanced")
    }

    LaunchedEffect(Unit) {
        apps = getLaunchableApps(context)

        while (true) {
            stats = readDeviceStats(context)
            delay(3000)
        }
    }

    val filteredApps = apps.filter {
        it.name.contains(search, ignoreCase = true)
    }

    MaterialTheme {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(BG)
                .verticalScroll(rememberScrollState())
                .padding(18.dp)
        ) {
            Text(
                "RKREED",
                color = CYAN,
                fontSize = 32.sp
            )

            Text(
                "ADVANCED GAMING UTILITY",
                color = MUTED,
                fontSize = 12.sp
            )

            Spacer(Modifier.height(22.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "Dashboard", "Games", "Tools"
                ).forEach { tab ->
                    Button(
                        onClick = { selectedTab = tab },
                        colors = ButtonDefaults.buttonColors(
                            containerColor =
                                if (selectedTab == tab)
                                    CYAN else PANEL,
                            contentColor =
                                if (selectedTab == tab)
                                    BG else WHITE
                        ),
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(5.dp)
                    ) {
                        Text(tab, fontSize = 11.sp)
                    }
                }
            }

            Spacer(Modifier.height(22.dp))

            when (selectedTab) {
                "Dashboard" -> {
                    Text(
                        "LIVE PERFORMANCE",
                        color = CYAN,
                        fontSize = 18.sp
                    )

                    Spacer(Modifier.height(12.dp))

                    Row(
                        horizontalArrangement =
                            Arrangement.spacedBy(10.dp)
                    ) {
                        InfoCard(
                            "BATTERY",
                            "${stats.battery}%",
                            Modifier.weight(1f)
                        )
                        InfoCard(
                            "RAM USED",
                            "${stats.ram}%",
                            Modifier.weight(1f)
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(
                        horizontalArrangement =
                            Arrangement.spacedBy(10.dp)
                    ) {
                        InfoCard(
                            "THERMAL",
                            stats.thermal,
                            Modifier.weight(1f)
                        )
                        InfoCard(
                            "BATTERY TEMP",
                            stats.batteryTemp,
                            Modifier.weight(1f)
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(
                        horizontalArrangement =
                            Arrangement.spacedBy(10.dp)
                    ) {
                        InfoCard(
                            "CHARGING",
                            stats.charging,
                            Modifier.weight(1f)
                        )
                        InfoCard(
                            "NETWORK",
                            stats.network,
                            Modifier.weight(1f)
                        )
                    }

                    Spacer(Modifier.height(20.dp))

                    SectionTitle("MEMORY & STORAGE")

                    InfoCard(
                        "RAM",
                        "${stats.ramUsed} / ${stats.ramTotal}",
                        Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(10.dp))

                    InfoCard(
                        "INTERNAL STORAGE USED",
                        "${stats.storageUsed} / ${stats.storageTotal}",
                        Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(20.dp))

                    SectionTitle("GAMING PROFILE")

                    listOf(
                        "Balanced",
                        "Performance",
                        "Battery Saver"
                    ).forEach { item ->
                        Row(
                            verticalAlignment =
                                Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = profile == item,
                                onClick = { profile = item },
                                colors =
                                    RadioButtonDefaults.colors(
                                        selectedColor = CYAN
                                    )
                            )
                            Text(item, color = WHITE)
                        }
                    }

                    Text(
                        "Profile is a saved preference. " +
                            "It does not directly change CPU/GPU speed.",
                        color = MUTED,
                        fontSize = 11.sp
                    )

                    Spacer(Modifier.height(14.dp))

                    TextButton(
                        onClick = {
                            stats = readDeviceStats(context)
                        }
                    ) {
                        Text(
                            "REFRESH NOW",
                            color = CYAN
                        )
                    }
                }

                "Games" -> {
                    SectionTitle("MY GAMES & APPS")

                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        label = { Text("Search installed apps") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(12.dp))

                    Text(
                        "${filteredApps.size} launchable apps found",
                        color = MUTED,
                        fontSize = 12.sp
                    )

                    filteredApps.forEach { app ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = PANEL
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment =
                                    Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        app.name,
                                        color = WHITE
                                    )
                                    Text(
                                        app.packageName,
                                        color = MUTED,
                                        fontSize = 9.sp
                                    )
                                }

                                Button(
                                    onClick = {
                                        val launchIntent =
                                            context.packageManager
                                                .getLaunchIntentForPackage(
                                                    app.packageName
                                                )

                                        launchIntent?.let {
                                            context.startActivity(it)
                                        }
                                    },
                                    colors =
                                        ButtonDefaults.buttonColors(
                                            containerColor = CYAN,
                                            contentColor = BG
                                        )
                                ) {
                                    Text("OPEN")
                                }
                            }
                        }
                    }
                }

                "Tools" -> {
                    SectionTitle("DEVICE INFORMATION")

                    InfoCard(
                        "ANDROID VERSION",
                        stats.androidVersion,
                        Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(10.dp))

                    InfoCard(
                        "DEVICE",
                        "${Build.MANUFACTURER} ${Build.MODEL}",
                        Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(10.dp))

                    InfoCard(
                        "NETWORK",
                        stats.network,
                        Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(10.dp))

                    InfoCard(
                        "BATTERY STATUS",
                        stats.charging,
                        Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(18.dp))

                    SectionTitle("SAFE SYSTEM TOOLS")

                    Text(
                        "Open Android system settings to manage " +
                            "your device, apps and battery.",
                        color = MUTED,
                        fontSize = 12.sp
                    )

                    Spacer(Modifier.height(10.dp))

                    Button(
                        onClick = {
                            context.startActivity(
                                Intent(
                                    android.provider.Settings.ACTION_SETTINGS
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CYAN,
                            contentColor = BG
                        )
                    ) {
                        Text("OPEN SYSTEM SETTINGS")
                    }

                    Spacer(Modifier.height(10.dp))

                    Button(
                        onClick = {
                            context.startActivity(
                                Intent(
                                    android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS
                                ).apply {
                                    data = android.net.Uri.parse(
                                        "package:${context.packageName}"
                                    )
                                }
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PANEL,
                            contentColor = WHITE
                        )
                    ) {
                        Text("APP INFORMATION")
                    }
                }
            }

            Spacer(Modifier.height(30.dp))

            Text(
                "RKREED ADVANCED v2.0",
                color = CYAN,
                fontSize = 11.sp
            )

            Text(
                "Live device information • No root required",
                color = MUTED,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
fun SectionTitle(title: String) {
    Text(
        title,
        color = CYAN,
        fontSize = 18.sp
    )
    Spacer(Modifier.height(12.dp))
}

@Composable
fun InfoCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(PANEL, RoundedCornerShape(16.dp))
