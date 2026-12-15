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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.sp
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

private val Blue = Color(0xFF2864E8)
private val Ink = Color(0xFF17233D)
private val Mint = Color(0xFF18A889)
private val CanvasBg = Color(0xFFF4F7FC)

class MainActivity : ComponentActivity() {
    private var startAfterPermission = false

    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        val activityGranted = Build.VERSION.SDK_INT < 29 ||
            checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED
        if (startAfterPermission && activityGranted) startStepService()
        startAfterPermission = false
    }

    private fun missingPermissions(): Array<String> {
        val needed = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 29 &&
            checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED
        ) needed.add(Manifest.permission.ACTIVITY_RECOGNITION)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) needed.add(Manifest.permission.POST_NOTIFICATIONS)
        return needed.toTypedArray()
    }

    private fun requestStartupPermissions() {
        val activityGranted = Build.VERSION.SDK_INT < 29 ||
            checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED
        if (!activityGranted) {
            startAfterPermission = true
            permissions.launch(missingPermissions())
            return
        }
        val needed = missingPermissions()
        if (needed.isNotEmpty()) permissions.launch(needed)
        startStepService()
    }

    private fun startTracking() {
        val needed = missingPermissions()
        val activityGranted = Build.VERSION.SDK_INT < 29 ||
            checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED
        if (!activityGranted) {
            startAfterPermission = true
            permissions.launch(needed)
        } else {
            if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) permissions.launch(needed)
            startStepService()
        }
    }

    private fun startStepService() {
        val i = Intent(this, StepCounterService::class.java)
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Blue, secondary = Mint, background = CanvasBg, surface = Color.White, onSurface = Ink)) {
                TrackerApp(
                    start = { startTracking() },
                    stop = { stopService(Intent(this, StepCounterService::class.java)) },
                    requestPermissions = { requestStartupPermissions() }
                )
            }
        }
    }
}

@Composable
private fun TrackerApp(start: () -> Unit, stop: () -> Unit, requestPermissions: () -> Unit) {
    var page by remember { mutableStateOf("Home") }
    LaunchedEffect(Unit) { requestPermissions() }
    val context = androidx.compose.ui.platform.LocalContext.current
    val dao = remember { HealthDatabase.get(context).healthDao() }
    val today = LocalDate.now().toString()
    val day by dao.observeDay(today).collectAsStateWithLifecycle(null)
    val days by dao.observeRecentDays().collectAsStateWithLifecycle(emptyList())
    val health by dao.observeHealthRecords().collectAsStateWithLifecycle(emptyList())
    val lifestyle by dao.observeLifestyleRecords().collectAsStateWithLifecycle(emptyList())

    Scaffold(
        containerColor = CanvasBg,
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
            NavigationBar(containerColor = Color.White, tonalElevation = 8.dp) {
                val names = listOf("Home", "Health", "Lifestyle", "Reports", "Settings")
                val icons = listOf(Icons.Default.Home, Icons.Default.MonitorHeart, Icons.Default.WaterDrop, Icons.Default.BarChart, Icons.Default.Settings)
                names.forEachIndexed { index, name ->
                    NavigationBarItem(selected = page == name, onClick = { page = name }, icon = { Icon(icons[index], name) }, label = { Text(name, fontWeight = if (page == name) FontWeight.Bold else FontWeight.Normal) }, colors = NavigationBarItemDefaults.colors(selectedIconColor = Blue, selectedTextColor = Blue, indicatorColor = Blue.copy(alpha = .10f), unselectedIconColor = Color(0xFF8995A9), unselectedTextColor = Color(0xFF8995A9)))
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
    val steps = day?.steps ?: 0
    val goal = 8000
    val progress = (steps.toFloat() / goal).coerceIn(0f, 1f)
    LazyColumn(modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(17.dp), contentPadding = PaddingValues(top = 22.dp, bottom = 24.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("EEEE, d MMMM")), color = Blue, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Text("Your wellness", color = Ink, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text("A healthier day starts with small steps.", color = Color(0xFF7C899F), style = MaterialTheme.typography.bodySmall)
                }
                Surface(shape = RoundedCornerShape(16.dp), color = Color.White, shadowElevation = 2.dp) {
                    Icon(Icons.Default.Favorite, null, tint = Blue, modifier = Modifier.padding(13.dp).size(23.dp))
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF1745B5))) {
                Box {
                    androidx.compose.foundation.Canvas(Modifier.matchParentSize()) {
                        drawCircle(Color.White.copy(alpha = .05f), radius = size.width * .42f, center = Offset(size.width, 0f))
                        drawCircle(Color.White.copy(alpha = .04f), radius = size.width * .28f, center = Offset(size.width * .9f, size.height))
                    }
                    Column(Modifier.fillMaxWidth().padding(21.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.DirectionsWalk, null, tint = Color.White.copy(alpha = .85f), modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("TODAY'S ACTIVITY", color = Color.White.copy(alpha = .85f), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium, letterSpacing = 1.sp)
                            Spacer(Modifier.weight(1f))
                            Text("LIVE SUMMARY", color = Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.background(Color.White.copy(alpha = .15f), RoundedCornerShape(20.dp)).padding(horizontal = 9.dp, vertical = 5.dp))
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("%,d".format(steps), color = Color.White, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                                Text("steps completed", color = Color.White.copy(alpha = .78f))
                            }
                            Box(Modifier.size(86.dp), contentAlignment = Alignment.Center) {
                                androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                                    drawArc(Color.White.copy(alpha = .2f), -90f, 360f, false, style = androidx.compose.ui.graphics.drawscope.Stroke(8.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
                                    drawArc(Color.White, -90f, 360f * progress, false, style = androidx.compose.ui.graphics.drawscope.Stroke(8.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("%d%%".format((progress * 100).toInt()), color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                                    Text("of goal", color = Color.White.copy(alpha = .7f), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        Box(Modifier.fillMaxWidth().height(6.dp).background(Color.White.copy(alpha = .2f), CircleShape)) {
                            Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(Color.White, CircleShape))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column { Text("%.2f km".format(day?.distanceKm ?: 0.0), color = Color.White, fontWeight = FontWeight.Bold); Text("Distance", color = Color.White.copy(alpha = .7f), style = MaterialTheme.typography.labelSmall) }
                            Column { Text("%d kcal".format(day?.calories ?: 0), color = Color.White, fontWeight = FontWeight.Bold); Text("Calories", color = Color.White.copy(alpha = .7f), style = MaterialTheme.typography.labelSmall) }
                            Column { Text("%,d".format(kotlin.math.max(0, goal - steps)), color = Color.White, fontWeight = FontWeight.Bold); Text("To goal", color = Color.White.copy(alpha = .7f), style = MaterialTheme.typography.labelSmall) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            Button(onClick = start, colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF1745B5)), shape = RoundedCornerShape(13.dp)) { Icon(Icons.Default.PlayArrow, null); Spacer(Modifier.width(4.dp)); Text("Start tracking") }
                            OutlinedButton(onClick = stop, colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White), shape = RoundedCornerShape(13.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = .5f))) { Text("Stop") }
                        }
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Your health space", color = Ink, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Explore", color = Blue, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                Card(onClick = { navigate("Health") }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(21.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.size(38.dp).background(Blue.copy(alpha = .10f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) { Icon(Icons.Default.MonitorHeart, null, tint = Blue) }
                        Text("Health readings", color = Ink, fontWeight = FontWeight.Bold)
                        Text("BP • Heart rate • SpO₂", color = Color(0xFF7C899F), style = MaterialTheme.typography.labelSmall)
                        Text("Add reading  →", color = Blue, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }
                Card(onClick = { navigate("Lifestyle") }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(21.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.size(38.dp).background(Mint.copy(alpha = .11f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) { Icon(Icons.Default.Spa, null, tint = Mint) }
                        Text("Daily lifestyle", color = Ink, fontWeight = FontWeight.Bold)
                        Text("Water • Sleep • Exercise", color = Color(0xFF7C899F), style = MaterialTheme.typography.labelSmall)
                        Text("Log a habit  →", color = Mint, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Activity history", color = Ink, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("View reports  →", color = Blue, style = MaterialTheme.typography.labelMedium, modifier = Modifier.clickable { navigate("Reports") })
            }
        }
        item {
            Card(shape = RoundedCornerShape(21.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(Modifier.padding(17.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column { Text("Step tracker", color = Ink, fontWeight = FontWeight.Bold); Text("Your recent daily movement", color = Color(0xFF7C899F), style = MaterialTheme.typography.labelSmall) }
                        Icon(Icons.Default.ShowChart, null, tint = Blue)
                    }
                    Spacer(Modifier.height(13.dp))
                    val recent = day?.steps ?: 0
                    Text("%,d steps today".format(recent), color = Blue, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                    Text("Your activity history will build as you use step tracking.", color = Color(0xFF7C899F), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Lock, null, tint = Mint, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(7.dp))
                Text("Private by design • Your data stays on this device.", color = Color(0xFF7C899F), style = MaterialTheme.typography.labelSmall)
            }
        }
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
