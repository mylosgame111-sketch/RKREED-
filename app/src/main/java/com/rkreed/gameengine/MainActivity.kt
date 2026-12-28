
package com.rkreed.gameengine

import android.app.ActivityManager
import android.content.Context
import android.os.BatteryManager
import android.os.Bundle
import android.os.PowerManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private val BG = Color(0xFF080D18)
private val PANEL = Color(0xFF121D30)
private val CYAN = Color(0xFF36D9FF)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NovaDashboard(this) }
    }
}

@Composable
fun NovaDashboard(context: Context) {
    var battery by remember { mutableIntStateOf(0) }
    var ram by remember { mutableIntStateOf(0) }
    var thermal by remember { mutableStateOf("Checking") }
    var selected by remember { mutableStateOf("Balanced") }

    fun refresh() {
        val bm = context.getSystemService(Context.BATTERY_SERVICE)
            as BatteryManager
        battery = bm.getIntProperty(
            BatteryManager.BATTERY_PROPERTY_CAPACITY
        )

        val am = context.getSystemService(Context.ACTIVITY_SERVICE)
            as ActivityManager
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        ram = (((info.totalMem - info.availMem).toDouble()
            / info.totalMem) * 100).toInt()

        thermal = if (android.os.Build.VERSION.SDK_INT >= 29) {
            val pm = context.getSystemService(Context.POWER_SERVICE)
                as PowerManager
            when (pm.currentThermalStatus) {
                0 -> "Normal"
                1 -> "Light"
                2 -> "Moderate"
                3 -> "Severe"
                else -> "High"
            }
        } else {
            "Unavailable"
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            refresh()
            delay(3000)
        }
    }

    MaterialTheme {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(BG)
                .padding(20.dp)
        ) {
            Text(
                "RKREED",
                color = CYAN,
                fontSize = 30.sp
            )
            Text(
                "ULTIMATE GAME ENGINE",
                color = Color.LightGray,
                fontSize = 12.sp
            )

            Spacer(Modifier.height(25.dp))

            Text("PERFORMANCE MONITOR",
                color = Color.White, fontSize = 18.sp)

            Spacer(Modifier.height(12.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    InfoCard("BATTERY", "$battery%")
                }
                item {
                    InfoCard("RAM USED", "$ram%")
                }
                item {
                    InfoCard("THERMAL", thermal)
                }
                item {
                    InfoCard("ROOT ACCESS", "Not required")
                }
            }

            Spacer(Modifier.height(25.dp))

            Text("GAMING PROFILE",
                color = CYAN, fontSize = 18.sp)

            listOf("Balanced", "Performance", "Battery Saver")
                .forEach { profile ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selected == profile,
                            onClick = { selected = profile },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = CYAN
                            )
                        )
                        Text(profile, color = Color.White)
                    }
                }

            Spacer(Modifier.height(12.dp))

            Text(
                "Profile selection is currently a UI setting. " +
                    "It does not yet change CPU or GPU performance.",
                color = Color.LightGray,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
fun InfoCard(title: String, value: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(PANEL, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Text(title, color = CYAN, fontSize = 12.sp)
        Spacer(Modifier.height(10.dp))
        Text(value, color = Color.White, fontSize = 19.sp)
    }
}
