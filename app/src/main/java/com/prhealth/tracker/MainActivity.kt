package com.prhealth.tracker

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prhealth.tracker.data.*
import com.prhealth.tracker.sensors.StepCounterService
import kotlinx.coroutines.launch
import java.time.LocalDate

private val Blue = Color(0xFF1769AA)
private val Ink = Color(0xFF172B4D)

class MainActivity : ComponentActivity() {
    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (Build.VERSION.SDK_INT < 29 || it[Manifest.permission.ACTIVITY_RECOGNITION] == true) {
            val i = Intent(this, StepCounterService::class.java)
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Blue, background = Color(0xFFF5F8FC), surface = Color.White)) {
                TrackerApp(
                    start = {
                        val needed = mutableListOf<String>()
                        if (Build.VERSION.SDK_INT >= 29 && checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED) needed.add(Manifest.permission.ACTIVITY_RECOGNITION)
                        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) needed.add(Manifest.permission.POST_NOTIFICATIONS)
                        if (needed.isEmpty()) {
                            val i = Intent(this, StepCounterService::class.java)
                            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
                        } else permissions.launch(needed.toTypedArray())
                    },
                    stop = { stopService(Intent(this, StepCounterService::class.java)) }
                )
            }
        }
    }
}

@Composable
private fun TrackerApp(start: () -> Unit, stop: () -> Unit) {
    var page by remember { mutableStateOf("Home") }
    val context = androidx.compose.ui.platform.LocalContext.current
    val dao = remember { HealthDatabase.get(context).healthDao() }
    val today = LocalDate.now().toString()
    val day by dao.observeDay(today).collectAsStateWithLifecycle(null)
    val days by dao.observeRecentDays().collectAsStateWithLifecycle(emptyList())
    val health by dao.observeHealthRecords().collectAsStateWithLifecycle(emptyList())
    val lifestyle by dao.observeLifestyleRecords().collectAsStateWithLifecycle(emptyList())

    Scaffold(
        containerColor = Color(0xFFF5F8FC),
        topBar = {
            Surface(color = Color.White, shadowElevation = 2.dp) {
                Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Favorite, null, tint = Blue)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Offline Health Tracker", fontWeight = FontWeight.Bold, color = Ink, style = MaterialTheme.typography.titleLarge)
                        Text("Your health, stored on this device", color = Color.Gray, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        },
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                val names = listOf("Home", "Health", "Lifestyle", "Reports", "Settings")
                val icons = listOf(Icons.Default.Home, Icons.Default.MonitorHeart, Icons.Default.WaterDrop, Icons.Default.BarChart, Icons.Default.Settings)
                names.forEachIndexed { index, name ->
                    NavigationBarItem(selected = page == name, onClick = { page = name }, icon = { Icon(icons[index], name) }, label = { Text(name) })
                }
            }
        }
    ) { padding ->
        when (page) {
            "Home" -> HomePage(Modifier.padding(padding), day, start, stop) { page = it }
            "Health" -> HealthPage(Modifier.padding(padding), health, dao)
            "Lifestyle" -> LifestylePage(Modifier.padding(padding), lifestyle, dao)
            "Reports" -> ReportsPage(Modifier.padding(padding), days)
            else -> SettingsPage(Modifier.padding(padding), start, stop)
        }
    }
}

@Composable
private fun HomePage(modifier: Modifier, day: DailyActivity?, start: () -> Unit, stop: () -> Unit, navigate: (String) -> Unit) {
    LazyColumn(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
        item {
            Text(LocalDate.now().toString(), color = Color.Gray)
            Text("Your daily activity", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Ink)
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Blue), shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.fillMaxWidth().padding(22.dp)) {
                    Text("TODAY'S STEPS", color = Color.White.copy(alpha = .8f), fontWeight = FontWeight.SemiBold)
                    Text("%,d".format(day?.steps ?: 0), style = MaterialTheme.typography.displayMedium, color = Color.White, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column { Text("%.2f km".format(day?.distanceKm ?: 0.0), color = Color.White, fontWeight = FontWeight.Bold); Text("Distance", color = Color.White.copy(alpha = .8f)) }
                        Column { Text("${day?.calories ?: 0} kcal", color = Color.White, fontWeight = FontWeight.Bold); Text("Estimated calories", color = Color.White.copy(alpha = .8f)) }
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = start, colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Blue)) { Text("Start tracking") }
                        OutlinedButton(onClick = stop, colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)) { Text("Stop") }
                    }
                }
            }
        }
        item { Text("Quick access", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Ink) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Card(onClick = { navigate("Health") }, modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    Column(Modifier.padding(16.dp)) { Icon(Icons.Default.MonitorHeart, null, tint = Blue); Text("Health readings", fontWeight = FontWeight.Bold); Text("BP, heart rate, weight", color = Color.Gray, style = MaterialTheme.typography.bodySmall) }
                }
                Card(onClick = { navigate("Lifestyle") }, modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    Column(Modifier.padding(16.dp)) { Icon(Icons.Default.WaterDrop, null, tint = Blue); Text("Lifestyle", fontWeight = FontWeight.Bold); Text("Water, sleep, exercise", color = Color.Gray, style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
        item { Text("Step tracking needs a compatible hardware sensor. Keep the ongoing notification enabled while tracking.", color = Color.Gray, style = MaterialTheme.typography.bodySmall) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HealthPage(modifier: Modifier, records: List<HealthRecord>, dao: HealthDao) {
    val scope = rememberCoroutineScope()
    var type by remember { mutableStateOf("Blood pressure") }
    var value by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val types = listOf("Blood pressure", "Heart rate", "SpO₂", "Weight", "Temperature")
    LazyColumn(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        item { Text("Health readings", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Ink) }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    var expanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                        OutlinedTextField(type, {}, readOnly = true, label = { Text("Reading type") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            types.forEach { option -> DropdownMenuItem(text = { Text(option) }, onClick = { type = option; expanded = false }) }
                        }
                    }
                    OutlinedTextField(value, { value = it }, label = { Text(if (type == "Blood pressure") "Value, e.g. 120/80" else "Value") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(note, { note = it }, label = { Text("Note (optional)") }, modifier = Modifier.fillMaxWidth())
                    Button(onClick = {
                        if (value.isNotBlank()) {
                            val record = HealthRecord(type = type, value = value.trim(), note = note.trim())
                            scope.launch { dao.addHealthRecord(record) }
                            value = ""; note = ""
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Save reading") }
                }
            }
        }
        item { Text("Recent readings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        items(records) { r ->
            Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) { Text(r.type, fontWeight = FontWeight.SemiBold); Text(r.note, color = Color.Gray, style = MaterialTheme.typography.bodySmall) }
                    Text(r.value, color = Blue, fontWeight = FontWeight.Bold)
                }
            }
        }
        item { Text("These values are entered manually. A phone cannot reliably measure blood pressure, oxygen saturation or temperature by itself.", color = Color.Gray, style = MaterialTheme.typography.bodySmall) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LifestylePage(modifier: Modifier, records: List<LifestyleRecord>, dao: HealthDao) {
    val scope = rememberCoroutineScope()
    var water by remember { mutableStateOf("250") }
    var sleep by remember { mutableStateOf("8") }
    var duration by remember { mutableStateOf("30") }
    var activity by remember { mutableStateOf("Walking") }
    val activities = listOf("Walking", "Running", "Cycling", "Yoga", "Other")
    LazyColumn(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        item { Text("Lifestyle tracker", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Ink) }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Water intake", fontWeight = FontWeight.Bold)
                    OutlinedTextField(water, { water = it }, label = { Text("Amount in ml") }, modifier = Modifier.fillMaxWidth())
                    Button(onClick = { water.toDoubleOrNull()?.takeIf { it > 0 }?.let { v -> scope.launch { dao.addLifestyleRecord(LifestyleRecord(type = "Water", amount = v, detail = "ml")) } } }, modifier = Modifier.fillMaxWidth()) { Text("Add water") }
                    HorizontalDivider()
                    Text("Sleep", fontWeight = FontWeight.Bold)
                    OutlinedTextField(sleep, { sleep = it }, label = { Text("Hours slept") }, modifier = Modifier.fillMaxWidth())
                    Button(onClick = { sleep.toDoubleOrNull()?.takeIf { it > 0 }?.let { v -> scope.launch { dao.addLifestyleRecord(LifestyleRecord(type = "Sleep", amount = v, detail = "hours")) } } }, modifier = Modifier.fillMaxWidth()) { Text("Save sleep") }
                    HorizontalDivider()
                    Text("Exercise", fontWeight = FontWeight.Bold)
                    var expanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                        OutlinedTextField(activity, {}, readOnly = true, label = { Text("Activity") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            activities.forEach { a -> DropdownMenuItem(text = { Text(a) }, onClick = { activity = a; expanded = false }) }
                        }
                    }
                    OutlinedTextField(duration, { duration = it }, label = { Text("Duration in minutes") }, modifier = Modifier.fillMaxWidth())
                    Button(onClick = { duration.toDoubleOrNull()?.takeIf { it > 0 }?.let { v -> scope.launch { dao.addLifestyleRecord(LifestyleRecord(type = activity, amount = v, detail = "minutes")) } } }, modifier = Modifier.fillMaxWidth()) { Text("Save activity") }
                }
            }
        }
        item { Text("Recent entries", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        items(records) { r ->
            Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(r.type, fontWeight = FontWeight.SemiBold)
                    Text("${r.amount} ${r.detail}", color = Blue)
                }
            }
        }
    }
}

@Composable
private fun ReportsPage(modifier: Modifier, days: List<DailyActivity>) {
    LazyColumn(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("Activity history", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Ink) }
        if (days.isEmpty()) item { Text("Daily activity appears here after step tracking starts.", color = Color.Gray) }
        items(days) { d ->
            Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column { Text(d.date, fontWeight = FontWeight.SemiBold); Text("%.2f km • %d kcal".format(d.distanceKm, d.calories), color = Color.Gray, style = MaterialTheme.typography.bodySmall) }
                    Text("%,d".format(d.steps), color = Blue, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SettingsPage(modifier: Modifier, start: () -> Unit, stop: () -> Unit) {
    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Settings", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Ink)
        Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Step tracking", fontWeight = FontWeight.Bold)
                Text("Start or stop the foreground sensor service.", color = Color.Gray)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Button(onClick = start) { Text("Start") }; OutlinedButton(onClick = stop) { Text("Stop") } }
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.padding(16.dp)) {
                Text("Privacy", fontWeight = FontWeight.Bold)
                Text("Your health data is stored locally in the app database. No account, cloud sync, analytics or internet permission is included.", color = Color.Gray)
            }
        }
        Text("Version 1.0", color = Color.Gray)
        Text("This is a personal wellness log, not a medical device or a substitute for professional care.", color = Color.Gray, style = MaterialTheme.typography.bodySmall)
    }
}
