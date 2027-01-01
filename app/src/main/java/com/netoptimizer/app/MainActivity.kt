package com.netoptimizer.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.netoptimizer.app.service.NetworkGuardianService
import com.netoptimizer.app.ui.theme.SayyxfTheme
import kotlinx.coroutines.delay

private const val DEFAULT_TARGET = "https://connectivitycheck.gstatic.com/generate_204"

class MainActivity : ComponentActivity() {

    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            SayyxfTheme {
                NetKeeperApp(::startMonitoring, ::stopMonitoring)
            }
        }
    }

    private fun startMonitoring() {
        getSharedPreferences("pinger_preferences", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("monitoring_enabled", true)
            .apply()
        ContextCompat.startForegroundService(
            this,
            Intent(this, NetworkGuardianService::class.java)
                .setAction("com.netoptimizer.app.action.START_KEEP_ALIVE"),
        )
    }

    private fun stopMonitoring() {
        startService(
            Intent(this, NetworkGuardianService::class.java)
                .setAction("com.netoptimizer.app.action.STOP_KEEP_ALIVE"),
        )
    }
}

private enum class Page {
    HOME,
    LOGS,
    SETTINGS,
}

@Composable
private fun NetKeeperApp(start: () -> Unit, stop: () -> Unit) {
    var page by remember { mutableStateOf(Page.HOME) }
    var enabled by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences("pinger_preferences", Context.MODE_PRIVATE)
    }

    LaunchedEffect(Unit) {
        while (true) {
            enabled = prefs.getBoolean("monitoring_enabled", false)
            delay(1000)
        }
    }

    Scaffold(
        bottomBar = {
            NavigationBar(containerColor = Color(0xFF0D131D)) {
                NavigationBarItem(
                    selected = page == Page.HOME,
                    onClick = { page = Page.HOME },
                    icon = { Icon(Icons.Rounded.Home, contentDescription = "Home") },
                    label = { Text("Home") },
                )
                NavigationBarItem(
                    selected = page == Page.LOGS,
                    onClick = { page = Page.LOGS },
                    icon = { Icon(Icons.Rounded.History, contentDescription = "Logs") },
                    label = { Text("Logs") },
                )
                NavigationBarItem(
                    selected = page == Page.SETTINGS,
                    onClick = { page = Page.SETTINGS },
                    icon = { Icon(Icons.Rounded.Settings, contentDescription = "Settings") },
                    label = { Text("Settings") },
                )
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when (page) {
                Page.HOME -> HomePage(
                    enabled = enabled,
                    onToggle = { checked ->
                        enabled = checked
                        if (checked) start() else stop()
                    },
                    openSettings = { page = Page.SETTINGS },
                )
                Page.LOGS -> LogsPage()
                Page.SETTINGS -> SettingsPage()
            }
        }
    }
}

@Composable
private fun HomePage(enabled: Boolean, onToggle: (Boolean) -> Unit, openSettings: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences("pinger_preferences", Context.MODE_PRIVATE)
    }

    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 0.82f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )

    var status by remember { mutableStateOf("READY") }
    var latency by remember { mutableStateOf("—") }
    var total by remember { mutableStateOf(0) }
    var success by remember { mutableStateOf(0) }
    var loss by remember { mutableStateOf(0) }
    var jitter by remember { mutableStateOf(0) }
    var score by remember { mutableStateOf(0) }
    var networkState by remember { mutableStateOf("Waiting") }
    var networkKind by remember { mutableStateOf("Unknown") }
    var primaryStatus by remember { mutableStateOf("—") }
    var sessionLoss by remember { mutableStateOf(0) }
    var dataUsed by remember { mutableStateOf(0L) }

    LaunchedEffect(Unit) {
        while (true) {
            status = prefs.getString("last_status", "READY") ?: "READY"
            val latencyValue = prefs.getString("last_latency", "")
            latency = if (latencyValue.isNullOrBlank()) "—" else latencyValue
            total = prefs.getInt("total_probes", 0)
            success = prefs.getInt("successful_probes", 0)
            loss = prefs.getInt("packet_loss", 0)
            jitter = prefs.getInt("jitter", 0)
            score = prefs.getInt("quality_score", 0)
            networkState = prefs.getString("network_state", "Waiting") ?: "Waiting"
            networkKind = prefs.getString("network_kind", "Unknown") ?: "Unknown"
            primaryStatus = prefs.getString("primary_status", "—") ?: "—"
            sessionLoss = prefs.getInt("session_packet_loss", 0)
            dataUsed = prefs.getLong("data_used_bytes", 0L)
            delay(1000)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF080B12))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Brand()
            IconButton(onClick = openSettings) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = "Open settings",
                    tint = Color(0xFFAAB8C8),
                )
            }
        }

        Text(
            text = "Stay connected.\nStay in control.",
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.headlineMedium,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NetworkMascot(status, score)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = mascotHeadline(status, score),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = mascotSubtitle(status, score),
                    color = Color(0xFFAAB8C8),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .alpha(if (enabled) pulse else 1f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF7DE7FF).copy(alpha = 0.35f),
                                    Color(0xFF243B75),
                                ),
                            ),
                        ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NetworkCheck,
                        contentDescription = null,
                        modifier = Modifier.padding(19.dp),
                        tint = Color.White,
                    )
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (enabled) "KEEP-ALIVE ACTIVE" else "READY TO CONNECT",
                        color = if (enabled) Color(0xFF7DE7FF) else Color(0xFFAAB8C8),
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (enabled) "Background service is monitoring" else "Protect your mobile data connection",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Switch(checked = enabled, onCheckedChange = onToggle)
            }
        }

        GlassCard {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "CURRENT SESSION",
                        color = Color(0xFF7DE7FF),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        text = "HTTP REACHABILITY",
                        color = Color(0xFFAAB8C8),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                Text(
                    text = if (status == "READY") "Live measurements appear in Logs" else status,
                    color = if (status == "UNSTABLE" || status == "RECOVERING") {
                        Color(0xFFFFB86B)
                    } else {
                        Color.Unspecified
                    },
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = "$networkKind · $networkState · Quality score ${if (total == 0) "—" else score}/100",
                    color = Color(0xFFAAB8C8),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = "Primary target: $primaryStatus · Session loss: ${if (total == 0) "—" else "$sessionLoss%"} · HTTP timing is not ICMP ping.",
                    color = Color(0xFFAAB8C8),
                    style = MaterialTheme.typography.labelSmall,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Metric("LATENCY", if (latency == "—") "—" else "$latency ms")
                    Metric("LOSS", if (total == 0) "—" else "$loss%")
                    Metric("JITTER", if (total < 2) "—" else "$jitter ms")
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            InfoCard(
                title = "Target",
                value = (prefs.getString("target_url", DEFAULT_TARGET) ?: DEFAULT_TARGET)
                    .substringAfter("//")
                    .take(24),
                icon = Icons.Rounded.Language,
            )
            InfoCard(
                title = "Method",
                value = prefs.getString("last_method", "HEAD") ?: "HEAD",
                icon = Icons.Rounded.DataUsage,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            InfoCard(
                title = "Data used",
                value = formatBytes(dataUsed),
                icon = Icons.Rounded.DataUsage,
            )
            InfoCard(
                title = "Samples",
                value = total.toString(),
                icon = Icons.Rounded.Analytics,
            )
        }

        Spacer(Modifier.weight(1f))

        Text(
            text = "Low-data mode uses lightweight HTTPS requests. Actual traffic depends on the server and network.",
            color = Color(0xFFAAB8C8),
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

private fun mascotHeadline(status: String, score: Int): String = when {
    status == "RECOVERING" -> "I am reconnecting…"
    status == "UNSTABLE" -> "Connection needs attention"
    status == "DEGRADED" -> "Connection is a little tired"
    score >= 85 -> "Network is feeling great"
    score >= 60 -> "Network is staying steady"
    else -> "Ready to protect your link"
}

private fun mascotSubtitle(status: String, score: Int): String = when {
    status == "RECOVERING" -> "Fast recovery checks are active"
    status == "UNSTABLE" -> "Checking carrier and fallback paths"
    score >= 85 -> "Low jitter · healthy reachability"
    else -> "Adaptive guardian is watching the path"
}

@Composable
private fun NetworkMascot(status: String, score: Int) {
    val transition = rememberInfiniteTransition(label = "mascot-breathe")
    val bob by transition.animateFloat(
        initialValue = 0f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "mascot-bob",
    )

    val targetFaceColor = when {
        status == "RECOVERING" -> Color(0xFFFFA85C)
        status == "UNSTABLE" || status == "DEGRADED" -> Color(0xFFFFD166)
        score >= 80 -> Color(0xFF65E6B0)
        else -> Color(0xFF7DE7FF)
    }
    val faceColor by animateColorAsState(
        targetValue = targetFaceColor,
        label = "mascot-face",
    )
    val smile = status != "UNSTABLE" && status != "RECOVERING"

    Canvas(
        modifier = Modifier
            .size(96.dp)
            .offset(y = bob.dp),
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val minDim = size.minDimension

        drawCircle(
            color = faceColor.copy(alpha = 0.18f),
            radius = minDim / 2f,
            center = Offset(cx, cy),
        )
        drawCircle(
            color = faceColor,
            radius = 0.34f * minDim,
            center = Offset(cx, cy),
        )
        drawCircle(
            color = Color.White,
            radius = minDim * 0.055f,
            center = Offset(cx - 12f, cy - 6f),
        )
        drawCircle(
            color = Color.White,
            radius = minDim * 0.055f,
            center = Offset(cx + 12f, cy - 6f),
        )

        if (smile) {
            drawArc(
                color = Color(0xFF0B1520),
                startAngle = 15f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(cx - 15f, cy + 1f),
                size = Size(30f, 20f),
                style = Stroke(width = 3f),
            )
        } else {
            drawLine(
                color = Color(0xFF0B1520),
                start = Offset(cx - 12f, cy + 10f),
                end = Offset(cx + 12f, cy + 10f),
                strokeWidth = 3f,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun LogsPage() {
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences("pinger_preferences", Context.MODE_PRIVATE)
    }
    var logs by remember {
        mutableStateOf(prefs.getString("connection_logs", "") ?: "")
    }

    LaunchedEffect(Unit) {
        while (true) {
            logs = prefs.getString("connection_logs", "") ?: ""
            delay(1000)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF080B12))
            .padding(20.dp),
    ) {
        Brand()
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Connection logs",
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.headlineSmall,
            )
            TextButton(
                onClick = {
                    prefs.edit().remove("connection_logs").apply()
                    logs = ""
                },
            ) {
                Text("Clear")
            }
        }

        if (logs.isBlank()) {
            Text(
                text = "No samples recorded yet. Start Keep-Alive from Home.",
                modifier = Modifier.padding(vertical = 30.dp),
                color = Color(0xFFAAB8C8),
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(logs.lines().filter { it.isNotBlank() }) { line ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xB8172230)),
                        border = BorderStroke(1.dp, Color(0x223B536B)),
                    ) {
                        Text(
                            text = line,
                            modifier = Modifier.padding(14.dp),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsPage() {
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences("pinger_preferences", Context.MODE_PRIVATE)
    }
    var interval by remember { mutableStateOf(prefs.getInt("interval_seconds", 15)) }
    var target by remember {
        mutableStateOf(prefs.getString("target_url", DEFAULT_TARGET) ?: DEFAULT_TARGET)
    }
    var custom by remember { mutableStateOf(target) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF080B12))
            .padding(20.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        Brand()
        Spacer(Modifier.height(18.dp))
        Text(
            text = "Settings",
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.headlineSmall,
        )
        Spacer(Modifier.height(16.dp))

        SettingSection(
            title = "Keep-alive interval",
            description = "Shorter intervals can improve continuity but use more battery and data.",
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    5 to "Turbo",
                    10 to "Fast",
                    15 to "Balanced",
                    30 to "Saver",
                ).forEach { (seconds, label) ->
                    FilterChip(
                        selected = interval == seconds,
                        onClick = {
                            interval = seconds
                            prefs.edit().putInt("interval_seconds", seconds).apply()
                        },
                        label = { Text(label) },
                    )
                }
            }
            Text(
                text = "Current: ${interval}s",
                color = Color(0xFF7DE7FF),
                style = MaterialTheme.typography.labelMedium,
            )
        }

        SettingSection(
            title = "Target server",
            description = "Choose a preset or enter an HTTPS health URL such as a game server endpoint.",
        ) {
            val presets = listOf(
                "https://connectivitycheck.gstatic.com/generate_204" to "Google connectivity · 204",
                "https://www.cloudflare.com/cdn-cgi/trace" to "Cloudflare trace",
                "https://dialog.lk" to "Dialog Sri Lanka",
                "https://www.slt.lk" to "SLT-MOBITEL Sri Lanka",
                "https://hutch.lk" to "Hutch Sri Lanka",
                "https://fast.com" to "Fast.com · Netflix route",
                "https://www.msftconnecttest.com/connecttest.txt" to "Microsoft connectivity",
                "https://captive.apple.com/hotspot-detect.html" to "Apple captive portal check",
            )
            presets.forEach { (url, label) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Start,
                ) {
                    RadioButton(
                        selected = target == url,
                        onClick = {
                            target = url
                            custom = url
                            prefs.edit().putString("target_url", url).apply()
                        },
                    )
                    Column {
                        Text(label)
                        Text(
                            text = url.substringAfter("//").take(42),
                            color = Color(0xFFAAB8C8),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
            OutlinedTextField(
                value = custom,
                onValueChange = { custom = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Custom HTTPS URL") },
                supportingText = {
                    Text("HTTPS only. Fast.com is for Netflix-route reachability; it does not measure speed inside this keep-alive loop.")
                },
                trailingIcon = {
                    IconButton(
                        onClick = {
                            if (custom.startsWith("https://") && custom.length > 8) {
                                target = custom
                                prefs.edit().putString("target_url", custom).apply()
                            }
                        },
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = "Save target")
                    }
                },
                singleLine = true,
            )
        }

        SettingSection(
            title = "Guardian mode",
            description = "Adaptive mode slows down on healthy connections and switches to 5-second recovery checks when instability appears.",
        ) {
            var mode by remember {
                mutableStateOf(prefs.getString("guardian_mode", "ADAPTIVE") ?: "ADAPTIVE")
            }
            var multiTarget by remember {
                mutableStateOf(prefs.getBoolean("multi_target", true))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    "ADAPTIVE" to "Adaptive",
                    "RADIO_WARM" to "Radio warm",
                    "GAMING" to "Gaming",
                    "POWER" to "Power saver",
                ).forEach { (value, label) ->
                    FilterChip(
                        selected = mode == value,
                        onClick = {
                            mode = value
                            prefs.edit().putString("guardian_mode", value).apply()
                        },
                        label = { Text(label) },
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Switch(
                    checked = multiTarget,
                    onCheckedChange = { checked ->
                        multiTarget = checked
                        prefs.edit().putBoolean("multi_target", checked).apply()
                    },
                )
                Spacer(Modifier.width(8.dp))
                Text("Use multi-target fallback")
            }
        }

        SettingSection(
            title = "Behavior",
            description = "NetKeeper measures connectivity. It cannot guarantee lower ISP latency or prevent every OEM from stopping background work.",
        ) {
            Text("✓ Background foreground service", color = Color(0xFF9FE6B0))
            Text("✓ HEAD request with GET fallback", color = Color(0xFF9FE6B0))
            Text("✓ Real-time connection logs", color = Color(0xFF9FE6B0))
            Text("✓ No hidden analytics", color = Color(0xFF9FE6B0))
        }
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1048576 -> "${bytes / 1024} KB"
    else -> "${bytes / 1048576} MB"
}

@Composable
private fun SettingSection(
    title: String,
    description: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    GlassCard {
        Text(
            text = title,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = description,
            color = Color(0xFFAAB8C8),
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            content()
        }
    }
}

@Composable
private fun GlassCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xB8172230)),
        border = BorderStroke(1.dp, Color(0x337DE7FF)),
    ) {
        Column(Modifier.padding(18.dp)) {
            content()
        }
    }
}

@Composable
private fun Brand() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            painter = painterResource(R.drawable.ic_s_monogram),
            contentDescription = null,
            modifier = Modifier.size(38.dp),
            tint = Color(0xFF7DE7FF),
        )
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                text = "NETKEEPER",
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp,
            )
            Text(
                text = "NETWORK KEEP-ALIVE",
                color = Color(0xFFAAB8C8),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
private fun RowScope.Metric(label: String, value: String) {
    Column(Modifier.weight(1f)) {
        Text(
            text = label,
            color = Color(0xFFAAB8C8),
            style = MaterialTheme.typography.labelSmall,
        )
        Text(
            text = value,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@Composable
private fun RowScope.InfoCard(title: String, value: String, icon: ImageVector) {
    Card(
        modifier = Modifier.weight(1f),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0x99111722)),
    ) {
        Column(
            modifier = Modifier.padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color(0xFF9AB7FF),
            )
            Text(
                text = title,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = value,
                color = Color(0xFFAAB8C8),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}
