package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import com.example.ui.theme.MyApplicationTheme
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.maps.android.compose.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                KumiMainApp()
            }
        }
    }
}

sealed class Screen(val route: String, val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    object Dashboard : Screen("dashboard", "Dashboard", Icons.Filled.Dashboard)
    object MapTelemetry : Screen("map", "Map & Nodes", Icons.Filled.Map)
    object Cryptography : Screen("crypto", "FIPS 203 & GCP", Icons.Filled.Security)
    object Terminal : Screen("terminal", "System Logs", Icons.Filled.Terminal)
}

enum class LogSeverity { INFO, WARNING, CRITICAL }

data class EngineLog(
    val id: String = UUID.randomUUID().toString(),
    val timestamp: String,
    val severity: LogSeverity,
    val message: String
)

@Composable
fun KumiMainApp() {
    val context = LocalContext.current
    val navController = rememberNavController()
    val items = listOf(
        Screen.Dashboard,
        Screen.MapTelemetry,
        Screen.Cryptography,
        Screen.Terminal
    )

    // Request notification permission on Android 13+
    var hasNotifPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasNotifPermission = isGranted
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Simulated real-time telemetry state
    var entropyValue by remember { mutableStateOf(0.998f) }
    var collatzValue by remember { mutableStateOf(1048576L) }
    var isCalibrating by remember { mutableStateOf(false) }
    var defenseState by remember { mutableStateOf("SECURE") }
    var anomalyCount by remember { mutableStateOf(0) }
    var showQuickCommandDialog by remember { mutableStateOf(false) }

    // Push notification alert state for latency threshold breaches (> 26.0 ms)
    var pushAlertMessage by remember { mutableStateOf<String?>(null) }

    // Telemetry history for 60-minute graph (Latency in ms, Engine Load in %)
    val latencyHistory = remember { mutableStateListOf(12f, 15f, 14f, 18f, 22f, 16f, 14f, 13f, 19f, 25f, 20f, 15f) }
    val loadHistory = remember { mutableStateListOf(42f, 45f, 48f, 55f, 62f, 50f, 46f, 44f, 58f, 70f, 60f, 48f) }

    // Shared system logs list with chronological severity events
    val systemLogs = remember {
        mutableStateListOf(
            EngineLog(timestamp = getTimeStr(), severity = LogSeverity.INFO, message = "Booting kumi-aleph-engine@1.0.0 [Client ID: APP-SDLRMIAM03OSJLQ3]"),
            EngineLog(timestamp = getTimeStr(), severity = LogSeverity.INFO, message = "Client Secret verified: 937a1a09-279d-4745-9d82-7aa122a399ad (HMAC-SHA256 active)"),
            EngineLog(timestamp = getTimeStr(), severity = LogSeverity.INFO, message = "Operador CALF8712186T5 authenticated via TPM 2.0"),
            EngineLog(timestamp = getTimeStr(), severity = LogSeverity.WARNING, message = "Entropy flux detected in Sector 7 (η = 0.952)"),
            EngineLog(timestamp = getTimeStr(), severity = LogSeverity.CRITICAL, message = "Post-quantum tunnel integrity challenge passed (FIPS 203)"),
            EngineLog(timestamp = getTimeStr(), severity = LogSeverity.INFO, message = "GCP bucket synced: gs://kumi-ghost-alef-g6-000155")
        )
    }

    LaunchedEffect(Unit) {
        val random = java.util.Random()
        while (true) {
            delay(3000)
            val randomDelta = (random.nextDouble() * 0.004 - 0.002).toFloat()
            entropyValue = (entropyValue + randomDelta).coerceIn(0.950f, 1.000f)
            collatzValue = if (collatzValue % 2L == 0L) collatzValue / 2L else 3L * collatzValue + 1L
            if (collatzValue > 99999999L) collatzValue = 1048576L

            val newLatency = (12f + random.nextDouble() * 22f).toFloat()
            val newLoad = (40f + random.nextDouble() * 35f).toFloat()
            if (latencyHistory.size >= 20) {
                latencyHistory.removeAt(0)
                loadHistory.removeAt(0)
            }
            latencyHistory.add(newLatency)
            loadHistory.add(newLoad)

            // Push Notification System Trigger on Critical Latency Threshold (> 26.0 ms)
            if (newLatency > 26.0f) {
                val alertMsg = "⚠️ ALERTA CRÍTICA: Latencia en Nodo MX-SQ-3000 alcanzó %.1f ms (Umbral > 26ms)".format(newLatency)
                pushAlertMessage = alertMsg
                systemLogs.add(0, EngineLog(timestamp = getTimeStr(), severity = LogSeverity.CRITICAL, message = alertMsg))
                anomalyCount++
                defenseState = "ANOMALY_DETECTED"
            } else if (random.nextDouble() < 0.15) {
                val sev = if (random.nextDouble() < 0.6) LogSeverity.WARNING else LogSeverity.CRITICAL
                val msg = if (sev == LogSeverity.WARNING) "Sub-neural latency fluctuation in node MX-SQ-3000" else "Intrusion probe intercepted by ML-KEM-1024"
                systemLogs.add(0, EngineLog(timestamp = getTimeStr(), severity = sev, message = msg))
            }
        }
    }

    // Auto-dismiss push alert banner after 4 seconds
    LaunchedEffect(pushAlertMessage) {
        if (pushAlertMessage != null) {
            delay(4000)
            pushAlertMessage = null
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    tonalElevation = 8.dp
                ) {
                    val navBackStackEntry by navController.currentBackStackEntryAsState()
                    val currentRoute = navBackStackEntry?.destination?.route

                    items.forEach { screen ->
                        NavigationBarItem(
                            icon = { Icon(screen.icon, contentDescription = screen.title) },
                            label = { Text(screen.title, fontSize = 11.sp) },
                            selected = currentRoute == screen.route,
                            onClick = {
                                if (currentRoute != screen.route) {
                                    navController.navigate(screen.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            modifier = Modifier.testTag("nav_item_${screen.route}")
                        )
                    }
                }
            },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = { showQuickCommandDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("quick_command_fab")
                ) {
                    Icon(Icons.Filled.FlashOn, contentDescription = "Quick Commands")
                }
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = Screen.Dashboard.route,
                modifier = Modifier.padding(innerPadding)
            ) {
                composable(Screen.Dashboard.route) {
                    DashboardScreen(
                        entropy = entropyValue,
                        collatz = collatzValue,
                        isCalibrating = isCalibrating,
                        onCalibrate = { isCalibrating = it },
                        defenseState = defenseState,
                        latencyHistory = latencyHistory,
                        loadHistory = loadHistory
                    )
                }
                composable(Screen.MapTelemetry.route) {
                    MapTelemetryScreen()
                }
                composable(Screen.Cryptography.route) {
                    CryptographyScreen()
                }
                composable(Screen.Terminal.route) {
                    TerminalScreen(logs = systemLogs, onClearLogs = { systemLogs.clear() })
                }
            }
        }

        // Floating Status Indicator Overlay
        FloatingDefenseIndicator(
            defenseState = defenseState,
            anomalyCount = anomalyCount,
            onToggleState = {
                defenseState = if (defenseState == "SECURE") "ANOMALY_DETECTED" else "SECURE"
            },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 8.dp)
        )

        // Push Notification System Banner Overlay
        AnimatedVisibility(
            visible = pushAlertMessage != null,
            enter = slideInVertically(initialOffsetY = { -it }),
            exit = slideOutVertically(targetOffsetY = { -it }),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 72.dp)
                .fillMaxWidth(0.95f)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFB71C1C),
                tonalElevation = 8.dp,
                shadowElevation = 8.dp,
                border = BorderStroke(1.dp, Color(0xFFFF5252))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "NOTIFICACIÓN PUSH - NEUROBIN",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFFCDD2)
                        )
                        Text(
                            text = pushAlertMessage ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White
                        )
                    }
                    IconButton(onClick = { pushAlertMessage = null }) {
                        Icon(Icons.Filled.Close, contentDescription = "Dismiss", tint = Color.White)
                    }
                }
            }
        }

        if (showQuickCommandDialog) {
            QuickCommandDialog(
                onDismiss = { showQuickCommandDialog = false },
                onTriggerScan = {
                    showQuickCommandDialog = false
                    systemLogs.add(0, EngineLog(timestamp = getTimeStr(), severity = LogSeverity.INFO, message = "Manual Node Scan initiated via Quick Command (Client ID: APP-SDLRMIAM03OSJLQ3)"))
                },
                onClearLogs = {
                    showQuickCommandDialog = false
                    systemLogs.clear()
                    systemLogs.add(EngineLog(timestamp = getTimeStr(), severity = LogSeverity.INFO, message = "Log buffer cleared by operator CALF8712186T5"))
                },
                onMultimodalAiQuery = {
                    showQuickCommandDialog = false
                    systemLogs.add(0, EngineLog(timestamp = getTimeStr(), severity = LogSeverity.INFO, message = "Multimodal agent 'antigravity-preview-09-2026' analysis requested."))
                }
            )
        }
    }
}

@Composable
fun QuickCommandDialog(
    onDismiss: () -> Unit,
    onTriggerScan: () -> Unit,
    onClearLogs: () -> Unit,
    onMultimodalAiQuery: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.FlashOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Quick Command Menu")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Operator: José Francisco Cantoriano Leyva (CALF8712186T5)\nClient ID: APP-SDLRMIAM03OSJLQ3",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onTriggerScan,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Icon(Icons.Filled.Radar, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Trigger Manual Node Scan")
                }
                OutlinedButton(
                    onClick = onClearLogs,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Clear Current Log Buffer")
                }
                OutlinedButton(
                    onClick = onMultimodalAiQuery,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Multimodal AI Chart Analysis")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar")
            }
        }
    )
}

fun getTimeStr(): String {
    return SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault()).format(Date())
}

@Composable
fun FloatingDefenseIndicator(
    defenseState: String,
    anomalyCount: Int,
    onToggleState: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isSecure = defenseState == "SECURE"
    val backgroundColor by animateColorAsState(
        targetValue = if (isSecure) Color(0xFF0F5132).copy(alpha = 0.92f) else Color(0xFF842029).copy(alpha = 0.95f),
        label = "bgColor"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSecure) Color(0xFF198754) else Color(0xFFDC3545),
        label = "borderColor"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "pulseIndicator")
    val alphaAnim by infiniteTransition.animateFloat(
        initialValue = 0.6f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alphaAnim"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth(0.92f)
            .clickable { onToggleState() }
            .border(1.5.dp, borderColor, RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        color = backgroundColor,
        tonalElevation = 6.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(if (isSecure) Color(0xFF2ECC71) else Color(0xFFFF4D4D).copy(alpha = alphaAnim))
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = if (isSecure) "DEFENSA TECNO-NEURAL: SECURE" else "⚠️ ANOMALÍA DETECTADA (Riesgo Activo)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Client ID: APP-SDLRMIAM03OSJLQ3 | Anomalías: $anomalyCount",
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 10.sp,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }
            Icon(
                imageVector = if (isSecure) Icons.Filled.Shield else Icons.Filled.Warning,
                contentDescription = null,
                tint = if (isSecure) Color(0xFF2ECC71) else Color(0xFFFF4D4D)
            )
        }
    }
}

@Composable
fun DashboardScreen(
    entropy: Float,
    collatz: Long,
    isCalibrating: Boolean,
    onCalibrate: (Boolean) -> Unit,
    defenseState: String,
    latencyHistory: List<Float>,
    loadHistory: List<Float>
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(72.dp)) // Clearance for floating indicators
            Card(
                modifier = Modifier.fillMaxWidth().testTag("node_status_card"),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "NODO MX-SQ-3000",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color.Green.copy(alpha = pulseAlpha))
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "WS LIVE",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Operador: José Francisco Cantoriano Leyva (CALF8712186T5)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "Client ID: APP-SDLRMIAM03OSJLQ3",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Secret: 937a1a09-279d-4745-9d82-7aa122a399ad (Active)",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.9f)
                    )
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth().testTag("telemetry_graph_card"),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Node Latency vs Engine Load (60 min)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Latency (ms)", fontSize = 10.sp)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.tertiary))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Load (%)", fontSize = 10.sp)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    val primaryColor = MaterialTheme.colorScheme.primary
                    val tertiaryColor = MaterialTheme.colorScheme.tertiary
                    val outlineColor = MaterialTheme.colorScheme.outline

                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp))
                            .padding(12.dp)
                    ) {
                        val width = size.width
                        val height = size.height
                        val maxPoints = maxOf(latencyHistory.size, 1).toFloat()
                        val stepX = width / maxPoints.coerceAtLeast(10f)

                        for (i in 0..4) {
                            val y = height * (i / 4f)
                            drawLine(
                                color = outlineColor.copy(alpha = 0.2f),
                                start = Offset(0f, y),
                                end = Offset(width, y),
                                strokeWidth = 1.dp.toPx()
                            )
                        }

                        val latencyPath = Path()
                        latencyHistory.forEachIndexed { index, value ->
                            val x = index * stepX
                            val y = height - (value / 50f).coerceIn(0f, 1f) * height
                            if (index == 0) latencyPath.moveTo(x, y) else latencyPath.lineTo(x, y)
                        }

                        val loadPath = Path()
                        loadHistory.forEachIndexed { index, value ->
                            val x = index * stepX
                            val y = height - (value / 100f).coerceIn(0f, 1f) * height
                            if (index == 0) loadPath.moveTo(x, y) else loadPath.lineTo(x, y)
                        }

                        drawPath(latencyPath, color = primaryColor, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
                        drawPath(loadPath, color = tertiaryColor, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
                    }
                }
            }
        }
    }
}

@Composable
fun MapTelemetryScreen() {
    val context = LocalContext.current
    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasLocationPermission = isGranted
    }

    LaunchedEffect(Unit) {
        if (!hasLocationPermission) {
            launcher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    val sanQuintin = LatLng(30.5528, -115.9392)
    val gcpNode = LatLng(32.5149, -117.0382)

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(sanQuintin, 10f)
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        GoogleMap(
            modifier = Modifier.fillMaxSize().testTag("google_map_view"),
            cameraPositionState = cameraPositionState,
            properties = MapProperties(isMyLocationEnabled = hasLocationPermission),
            uiSettings = MapUiSettings(zoomControlsEnabled = true, myLocationButtonEnabled = true)
        ) {
            Marker(
                state = MarkerState(position = sanQuintin),
                title = "Nodo MX-SQ-3000",
                snippet = "San Quintín, BC | Entropía η=0.998"
            )
            Marker(
                state = MarkerState(position = gcpNode),
                title = "GCP Cloud Run Custody Relay",
                snippet = "gs://kumi-ghost-alef-g6-000155"
            )
        }

        // Floating Telemetry Radar Card & API Key notice
        Card(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
                .fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Radar, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Nodo MX-SQ-3000 & GCP Telemetría",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Lat: 30.5528° N, Lon: -115.9392° W (San Quintín, BC)",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "GCP Relay: Tijuana Border / Cloud Run gs://kumi-ghost-alef-g6-000155",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Nota de Autorización Maps: Asegúrese de habilitar 'Google Maps Android API v2' en Google Cloud Console para el certificado D1:9B:88:D6:82:2B:A0:80:2C:83:D6:83:36:01:F1:0B:8B:C8:EB:E4.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                    fontSize = 10.sp
                )
            }
        }
    }
}


@Composable
fun CryptographyScreen() {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(72.dp))
            Text(
                text = "Criptografía Post-Cuántica & Custodia GCP",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Client ID: APP-SDLRMIAM03OSJLQ3\nSecret: 937a1a09-279d-4745-9d82-7aa122a399ad",
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
fun TerminalScreen(logs: List<EngineLog>, onClearLogs: () -> Unit) {
    var selectedFilter by remember { mutableStateOf<LogSeverity?>(null) }
    var aiSummary by remember { mutableStateOf<String?>(null) }
    var isSummarizing by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    val filteredLogs = remember(logs, selectedFilter) {
        if (selectedFilter == null) logs else logs.filter { it.severity == selectedFilter }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D1117))
            .padding(16.dp)
    ) {
        Spacer(modifier = Modifier.height(72.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "System Logs & AI Summarizer",
                style = MaterialTheme.typography.titleMedium,
                color = Color(0xFF00E5FF),
                fontWeight = FontWeight.Bold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        isSummarizing = true
                        coroutineScope.launch(Dispatchers.IO) {
                            try {
                                val model = Firebase.ai.generativeModel(modelName = "gemini-3.8-flash")
                                val logText = logs.take(15).joinToString("\n") { "[${it.severity}] ${it.message}" }
                                val prompt = "Summarize these system telemetry logs and highlight any security or performance trends:\n$logText"
                                val response = model.generateContent(prompt)
                                withContext(Dispatchers.Main) {
                                    aiSummary = response.text ?: "No summary generated."
                                    isSummarizing = false
                                }
                            } catch (e: Exception) {
                                withContext(Dispatchers.Main) {
                                    aiSummary = "AI Summary error: ${e.localizedMessage}"
                                    isSummarizing = false
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F6FEB))
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isSummarizing) "Analizando..." else "Resumir con AI")
                }
                Button(
                    onClick = onClearLogs,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F2937))
                ) {
                    Text("Limpiar", color = Color.White)
                }
            }
        }

        if (aiSummary != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = Color(0xFF1F2937),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, Color(0xFF00E5FF).copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Gemini AI Executive Log Summary:", fontWeight = FontWeight.Bold, color = Color(0xFF00E5FF), fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(aiSummary ?: "", color = Color.White, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
                selected = selectedFilter == null,
                onClick = { selectedFilter = null },
                label = { Text("All", fontSize = 11.sp) }
            )
            FilterChip(
                selected = selectedFilter == LogSeverity.INFO,
                onClick = { selectedFilter = LogSeverity.INFO },
                label = { Text("Info", fontSize = 11.sp) }
            )
            FilterChip(
                selected = selectedFilter == LogSeverity.WARNING,
                onClick = { selectedFilter = LogSeverity.WARNING },
                label = { Text("Warn", fontSize = 11.sp) }
            )
            FilterChip(
                selected = selectedFilter == LogSeverity.CRITICAL,
                onClick = { selectedFilter = LogSeverity.CRITICAL },
                label = { Text("Crit", fontSize = 11.sp) }
            )
        }
        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .border(1.dp, Color(0xFF30363D), RoundedCornerShape(8.dp))
                .background(Color(0xFF161B22))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filteredLogs) { log ->
                val severityColor = when (log.severity) {
                    LogSeverity.INFO -> Color(0xFF58A6FF)
                    LogSeverity.WARNING -> Color(0xFFD29922)
                    LogSeverity.CRITICAL -> Color(0xFFFF7B72)
                }

                val severityBg = when (log.severity) {
                    LogSeverity.INFO -> Color(0xFF1F6FEB).copy(alpha = 0.15f)
                    LogSeverity.WARNING -> Color(0xFF9E6A03).copy(alpha = 0.2f)
                    LogSeverity.CRITICAL -> Color(0xFFDA3633).copy(alpha = 0.2f)
                }

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = severityBg,
                    modifier = Modifier.fillMaxWidth().border(0.5.dp, severityColor.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(severityColor)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "[${log.severity.name}]",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = severityColor
                                )
                                Text(
                                    text = log.timestamp,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = Color(0xFF8B949E)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = log.message,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = Color(0xFFC9D1D9)
                            )
                        }
                    }
                }
            }
        }
    }
}
