package com.tareqaziz.gpsspeedometer

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

private val Navy = Color(0xFF101820)
private val Panel = Color(0xFF1B2833)
private val Cyan = Color(0xFF32D6E5)
private val Muted = Color(0xFF9BAAB5)

class MainActivity : ComponentActivity() {
    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true || result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) startTrackingService()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(16, 24, 32)
        window.navigationBarColor = android.graphics.Color.rgb(16, 24, 32)
        setContent { SpeedometerScreen(onStart = { requestTrackingPermissions() }, onStop = { stopTrackingService() }) }
    }

    private fun requestTrackingPermissions() {
        val permissions = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33) permissions += Manifest.permission.POST_NOTIFICATIONS
        permissionLauncher.launch(permissions.toTypedArray())
    }

    private fun startTrackingService() {
        ContextCompat.startForegroundService(this, Intent(this, GpsTrackingService::class.java))
    }

    private fun stopTrackingService() {
        startService(Intent(this, GpsTrackingService::class.java).setAction(GpsTrackingService.ACTION_STOP))
    }
}

@Composable
private fun SpeedometerScreen(onStart: () -> Unit, onStop: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(GpsTrackingService.PREFS, android.content.Context.MODE_PRIVATE) }
    var speed by remember { mutableFloatStateOf(prefs.getFloat("speed", 0f)) }
    var maxSpeed by remember { mutableFloatStateOf(prefs.getFloat("max_speed", 0f)) }
    var distance by remember { mutableFloatStateOf(prefs.getFloat("distance_km", 0f)) }
    var accuracy by remember { mutableFloatStateOf(prefs.getFloat("accuracy", -1f)) }
    var duration by remember { mutableIntStateOf(prefs.getInt("duration", 0)) }
    var tracking by remember { mutableStateOf(prefs.getBoolean("tracking", false)) }
    var gpsFix by remember { mutableStateOf(prefs.getBoolean("gps_fix", false)) }
    var unit by remember { mutableStateOf(prefs.getString("unit", "km/h") ?: "km/h") }
    var maxLimit by remember { mutableFloatStateOf(prefs.getFloat("speed_limit", 100f)) }
    var showSettings by remember { mutableStateOf(false) }
    var availableUpdate by remember { mutableStateOf<ReleaseUpdate?>(null) }
    LaunchedEffect(Unit) {
        availableUpdate = withContext(Dispatchers.IO) { UpdateChecker.check(context) }
    }
    LaunchedEffect(Unit) {
        while (true) {
            speed = prefs.getFloat("speed", 0f); maxSpeed = prefs.getFloat("max_speed", 0f)
            distance = prefs.getFloat("distance_km", 0f); accuracy = prefs.getFloat("accuracy", -1f)
            duration = prefs.getInt("duration", 0); tracking = prefs.getBoolean("tracking", false)
            gpsFix = prefs.getBoolean("gps_fix", false); unit = prefs.getString("unit", "km/h") ?: "km/h"
            maxLimit = prefs.getFloat("speed_limit", 100f)
            delay(500)
        }
    }
    val displayed = if (unit == "mph") speed / 1.60934f else speed
    val displayedMax = if (unit == "mph") maxSpeed / 1.60934f else maxSpeed
    val displayedLimit = if (unit == "mph") maxLimit / 1.60934f else maxLimit

    MaterialTheme(colorScheme = darkColorScheme(primary = Cyan, background = Navy, surface = Panel)) {
        Column(Modifier.fillMaxSize().background(Navy).padding(horizontal = 20.dp, vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("GPS SPEEDOMETER", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                    Text("REAL-TIME GPS TRACKING", color = Muted, fontSize = 10.sp, letterSpacing = 1.6.sp)
                }
                TextButton(onClick = { showSettings = true }) { Text("SETTINGS", color = Cyan) }
            }
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.GpsFixed, null, tint = if (gpsFix) Cyan else Muted, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(7.dp))
                Text(if (gpsFix) "GPS SIGNAL ACQUIRED" else if (tracking) "SEARCHING FOR GPS…" else "GPS NOT TRACKING", color = if (gpsFix) Cyan else Muted, fontSize = 11.sp, letterSpacing = 1.sp)
            }
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    AnalogGauge(speed = displayed, unit = unit, modifier = Modifier.fillMaxWidth().aspectRatio(1.18f))
                    Text("${displayed.toInt()}", color = Color.White, fontSize = 76.sp, fontWeight = FontWeight.Light, lineHeight = 80.sp)
                    Text(unit, color = Cyan, fontSize = 16.sp, letterSpacing = 2.sp)
                    if (displayed > displayedLimit) Text("OVERSPEED WARNING", color = Color(0xFFFF6B6B), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard("MAX SPEED", "%.1f".format(displayedMax), unit, Modifier.weight(1f))
                MetricCard("DISTANCE", "%.2f".format(distance), "km", Modifier.weight(1f))
                MetricCard("GPS ACCURACY", if (accuracy >= 0) "%.0f".format(accuracy) else "—", if (accuracy >= 0) "m" else "", Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Text("JOURNEY TIME  ${formatDuration(duration)}", color = Muted, fontSize = 12.sp)
            Spacer(Modifier.height(14.dp))
            Button(onClick = { if (tracking) onStop() else onStart() }, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = if (tracking) Color(0xFFB94040) else Cyan, contentColor = if (tracking) Color.White else Navy)) {
                Icon(if (tracking) Icons.Default.Stop else Icons.Default.PlayArrow, null)
                Spacer(Modifier.width(8.dp))
                Text(if (tracking) "STOP TRACKING" else "START TRACKING", fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            }
            Spacer(Modifier.height(8.dp))
            Text("GPS works offline · Keep location enabled", color = Muted, fontSize = 10.sp)
        }
        if (availableUpdate != null) {
            val update = availableUpdate!!
            AlertDialog(
                onDismissRequest = { availableUpdate = null },
                title = { Text("Update available") },
                text = {
                    Column {
                        Text("GPS Speedometer ${update.version} is available. Would you like to download and install it?")
                        if (update.notes.isNotBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Text(update.notes.take(500), style = MaterialTheme.typography.bodySmall, color = Muted)
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(update.downloadUrl))
                        context.startActivity(intent)
                        availableUpdate = null
                    }) { Text("UPDATE") }
                },
                dismissButton = {
                    TextButton(onClick = { availableUpdate = null }) { Text("LATER") }
                }
            )
        }
        if (showSettings) {
            AlertDialog(onDismissRequest = { showSettings = false }, title = { Text("Settings") },
                text = {
                    Column {
                        Text("Speed unit", fontWeight = FontWeight.SemiBold)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = unit == "km/h", onClick = { unit = "km/h"; prefs.edit().putString("unit", unit).apply() })
                            Text("km/h")
                            Spacer(Modifier.width(16.dp))
                            RadioButton(selected = unit == "mph", onClick = { unit = "mph"; prefs.edit().putString("unit", unit).apply() })
                            Text("mph")
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Overspeed alert: ${displayedLimit.toInt()} $unit")
                        Slider(value = displayedLimit.coerceIn(20f, 200f), onValueChange = { v -> maxLimit = if (unit == "mph") v * 1.60934f else v }, valueRange = 20f..200f, onValueChangeFinished = { prefs.edit().putFloat("speed_limit", maxLimit).apply() })
                    }
                }, confirmButton = { TextButton(onClick = { prefs.edit().putFloat("speed_limit", maxLimit).apply(); showSettings = false }) { Text("DONE") } })
        }
    }
}

@Composable
private fun AnalogGauge(speed: Float, unit: String, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val diameter = size.width.coerceAtMost(size.height * 1.35f) * 0.88f
        val radius = diameter / 2f
        val center = Offset(size.width / 2f, size.height * 0.57f)
        val topLeft = Offset(center.x - radius, center.y - radius)
        val arcSize = androidx.compose.ui.geometry.Size(diameter, diameter)
        drawArc(Panel, 180f, 180f, false, topLeft, arcSize, style = Stroke(18f, cap = StrokeCap.Round))
        val maxGauge = if (unit == "mph") 120f else 200f
        val sweep = (speed / maxGauge).coerceIn(0f, 1f) * 180f
        drawArc(Cyan, 180f, sweep, false, topLeft, arcSize, style = Stroke(18f, cap = StrokeCap.Round))
        for (i in 0..10) {
            val angle = Math.toRadians((180 + i * 18).toDouble())
            val outer = radius - 3f
            val inner = radius - if (i % 2 == 0) 24f else 15f
            val p1 = Offset(center.x + cos(angle).toFloat() * inner, center.y + sin(angle).toFloat() * inner)
            val p2 = Offset(center.x + cos(angle).toFloat() * outer, center.y + sin(angle).toFloat() * outer)
            drawLine(Muted, p1, p2, if (i % 2 == 0) 3f else 2f, cap = StrokeCap.Round)
        }
        val needleAngle = Math.toRadians((180 + (speed / maxGauge).coerceIn(0f, 1f) * 180).toDouble())
        val needleEnd = Offset(center.x + cos(needleAngle).toFloat() * (radius * 0.68f), center.y + sin(needleAngle).toFloat() * (radius * 0.68f))
        drawLine(Cyan, center, needleEnd, 5f, cap = StrokeCap.Round)
        drawCircle(Cyan, 9f, center)
    }
}

@Composable
private fun MetricCard(title: String, value: String, unit: String, modifier: Modifier = Modifier) {
    Column(modifier.background(Panel, RoundedCornerShape(14.dp)).padding(vertical = 12.dp, horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, color = Muted, fontSize = 8.sp, letterSpacing = 0.6.sp)
        Spacer(Modifier.height(5.dp))
        Text(value, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Text(unit, color = Cyan, fontSize = 9.sp)
    }
}

private fun formatDuration(seconds: Int): String {
    val h = seconds / 3600; val m = (seconds % 3600) / 60; val s = seconds % 60
    return "%02d:%02d:%02d".format(h, m, s)
}
