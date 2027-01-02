package com.netoptimizer.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.netoptimizer.app.service.NetworkGuardianService
import com.netoptimizer.app.ui.theme.SayyxfTheme
import kotlinx.coroutines.delay
import java.net.URI

private const val HEARTBEAT_STALE_MS = 75_000L

class MainActivity : ComponentActivity() {

    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        if (Build.VERSION.SDK_INT >= 33) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            SayyxfTheme {
                NetKeeperApp(
                    start = ::startMonitoring,
                    stop = ::stopMonitoring,
                    reconnectNow = ::forceReconnect,
                    resetSession = ::resetSession,
                )
            }
        }
    }

    private fun prefs(): SharedPreferences =
        getSharedPreferences(NetworkGuardianService.PREFS, Context.MODE_PRIVATE)

    private fun startMonitoring() {
        prefs().edit()
            .putBoolean(NetworkGuardianService.KEY_ENABLED, true)
            .putLong(NetworkGuardianService.KEY_HEARTBEAT, System.currentTimeMillis())
            .apply()
        ContextCompat.startForegroundService(
            this,
            Intent(this, NetworkGuardianService::class.java)
                .setAction(NetworkGuardianService.ACTION_START_KEEP_ALIVE),
        )
    }

    private fun stopMonitoring() {
        prefs().edit()
            .putBoolean(NetworkGuardianService.KEY_ENABLED, false)
            .apply()
        startService(
            Intent(this, NetworkGuardianService::class.java)
                .setAction(NetworkGuardianService.ACTION_STOP_KEEP_ALIVE),
        )
    }

    private fun forceReconnect() {
        prefs().edit()
            .putLong(NetworkGuardianService.KEY_HEARTBEAT, System.currentTimeMillis())
            .apply()
        startService(
            Intent(this, NetworkGuardianService::class.java)
                .setAction(NetworkGuardianService.ACTION_FORCE_RECONNECT),
        )
    }

    private fun resetSession() {
        startService(
            Intent(this, NetworkGuardianService::class.java)
                .setAction(NetworkGuardianService.ACTION_RESET_STATS),
        )
    }
}

private enum class Page {
    HOME,
    LOGS,
    SETTINGS,
}

private data class HomeSnapshot(
    val status: String,
    val latency: String,
    val total: Int,
    val success: Int,
    val loss: Int,
    val jitter: Int,
    val score: Int,
    val networkState: String,
    val networkKind: String,
    val primaryStatus: String,
    val sessionLoss: Int,
    val responseBytes: Long,
    val method: String,
    val targetUrl: String,
    val latencySamples: List<Long>,
)

private fun readHomeSnapshot(prefs: SharedPreferences): HomeSnapshot {
    val samples = (prefs.getString(NetworkGuardianService.KEY_LATENCY_SAMPLES, "") ?: "")
        .split(',')
        .mapNotNull { it.trim().toLongOrNull() }
        .takeLast(30)
    return HomeSnapshot(
        status = prefs.getString(NetworkGuardianService.KEY_LAST_STATUS, "READY") ?: "READY",
        latency = prefs.getString(NetworkGuardianService.KEY_LAST_LATENCY, "") ?: "",
        total = prefs.getInt(NetworkGuardianService.KEY_TOTAL, 0),
        success = prefs.getInt(NetworkGuardianService.KEY_SUCCESS, 0),
        loss = prefs.getInt(NetworkGuardianService.KEY_LOSS, 0),
        jitter = prefs.getInt(NetworkGuardianService.KEY_JITTER, 0),
        score = prefs.getInt(NetworkGuardianService.KEY_SCORE, 0),
        networkState = prefs.getString(NetworkGuardianService.KEY_NETWORK_STATE, "Waiting") ?: "Waiting",
        networkKind = prefs.getString(NetworkGuardianService.KEY_NETWORK_KIND, "Unknown") ?: "Unknown",
        primaryStatus = prefs.getString(NetworkGuardianService.KEY_PRIMARY_STATUS, "—") ?: "—",
        sessionLoss = prefs.getInt(NetworkGuardianService.KEY_SESSION_LOSS, 0),
        responseBytes = prefs.getLong(NetworkGuardianService.KEY_DATA_USED, 0L),
        method = prefs.getString(NetworkGuardianService.KEY_LAST_METHOD, "HEAD") ?: "HEAD",
        targetUrl = prefs.getString(NetworkGuardianService.KEY_TARGET, NetworkGuardianService.DEFAULT_TARGET)
            ?: NetworkGuardianService.DEFAULT_TARGET,
        latencySamples = samples,
    )
}

/** Trims and validates an HTTPS URL. Returns null when the URL is not a usable HTTPS address. */
fun normaliseHttpsUrl(raw: String): String? {
    val trimmed = raw.trim()
    if (!trimmed.startsWith("https://") || trimmed.length <= 8) return null
    return runCatching {
        val uri = URI(trimmed)
        if (uri.scheme == "https" && !uri.host.isNullOrBlank()) trimmed else null
    }.getOrNull()
}

@Composable
private fun rememberPrefsVersion(prefs: SharedPreferences): Int {
    var version by remember { mutableStateOf(0) }
    DisposableEffect(prefs) {
        val mainHandler = Handler(Looper.getMainLooper())
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            mainHandler.post { version++ }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose {
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }
    return version
}

@Composable
private fun NetKeeperApp(
    start: () -> Unit,
    stop: () -> Unit,
    reconnectNow: () -> Unit,
    resetSession: () -> Unit,
) {
    var page by remember { mutableStateOf(Page.HOME) }
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences(NetworkGuardianService.PREFS, Context.MODE_PRIVATE)
    }
    val prefsVersion = rememberPrefsVersion(prefs)

    // Low-frequency ticker only to detect a stale service heartbeat (service gone without clearing the flag).
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(2000)
        }
    }

    val enabled = remember(prefsVersion, now) {
        val flag = prefs.getBoolean(NetworkGuardianService.KEY_ENABLED, false)
        val heartbeat = prefs.getLong(NetworkGuardianService.KEY_HEARTBEAT, 0L)
        flag && (heartbeat == 0L || now - heartbeat <= HEARTBEAT_STALE_MS)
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
                Page.HOME -> {
                    val snapshot = remember(prefsVersion) { readHomeSnapshot(prefs) }
                    HomePage(
                        enabled = enabled,
                        snapshot = snapshot,
                        onToggle = { checked ->
                            if (checked) start() else stop()
                        },
                        openSettings = { page = Page.SETTINGS },
                    )
                }
                Page.LOGS -> {
                    val logs = remember(prefsVersion) {
                        prefs.getString(NetworkGuardianService.KEY_LOGS, "") ?: ""
                    }
                    LogsPage(
                        logs = logs,
                        onClear = {
                            prefs.edit().remove(NetworkGuardianService.KEY_LOGS).apply()
                        },
                    )
                }
                Page.SETTINGS -> SettingsPage(
                    onReconnect = reconnectNow,
                    onResetSession = resetSession,
                )
            }
        }
    }
}

@Composable
private fun HomePage(
    enabled: Boolean,
    snapshot: HomeSnapshot,
    onToggle: (Boolean) -> Unit,
    openSettings: () -> Unit,
) {
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 0.82f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )

    val status = snapshot.status
    val latency = if (snapshot.latency.isBlank()) "—" else snapshot.latency
    val total = snapshot.total
    val score = snapshot.score

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF080B12))
            .verticalScroll(rememberScrollState())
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
                    text = "${snapshot.networkKind} · ${snapshot.networkState} · Quality score ${if (total == 0) "—" else score}/100",
                    color = Color(0xFFAAB8C8),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = "Primary target: ${snapshot.primaryStatus} · Session loss: ${if (total == 0) "—" else "${snapshot.sessionLoss}%"} · HTTP timing is not ICMP ping.",
                    color = Color(0xFFAAB8C8),
                    style = MaterialTheme.typography.labelSmall,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Metric("LATENCY", if (latency == "—") "—" else "$latency ms")
                    Metric("LOSS", if (total == 0) "—" else "${snapshot.loss}%")
                    Metric("JITTER", if (total < 2) "—" else "${snapshot.jitter} ms")
                }
                if (snapshot.latencySamples.size >= 2) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "LATENCY TREND · LAST ${snapshot.latencySamples.size} SAMPLES",
                            color = Color(0xFFAAB8C8),
                            style = MaterialTheme.typography.labelSmall,
                        )
                        LatencySparkline(
                            samples = snapshot.latencySamples,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            InfoCard(
                title = "Target",
                value = snapshot.targetUrl
                    .substringAfter("//")
                    .take(24),
                icon = Icons.Rounded.Language,
            )
            InfoCard(
                title = "Method",
                value = snapshot.method,
                icon = Icons.Rounded.DataUsage,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            InfoCard(
                title = "Response bytes",
                value = formatBytes(snapshot.responseBytes),
                icon = Icons.Rounded.DataUsage,
            )
            InfoCard(
                title = "Samples",
                value = total.toString(),
                icon = Icons.Rounded.Analytics,
            )
        }

        Text(
            text = "Low-data mode uses lightweight HTTPS requests. Response bytes counts only the payload read from GET fallback responses — HEAD headers and connection overhead are not included. Actual traffic depends on the server and network.",
            color = Color(0xFFAAB8C8),
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
private fun LatencySparkline(samples: List<Long>, modifier: Modifier = Modifier) {
    val lineColor = Color(0xFF7DE7FF)
    val fillColor = Color(0xFF7DE7FF)
    Canvas(modifier) {
        if (samples.size < 2) return@Canvas
        val maxValue = (samples.maxOrNull() ?: 1L).coerceAtLeast(1L)
        val minValue = samples.minOrNull() ?: 0L
        val range = (maxValue - minValue).coerceAtLeast(1L).toFloat()
        val chartWidth = size.width
        val chartHeight = size.height
        val stepX = chartWidth / (samples.size - 1).toFloat()
        val path = Path()
        val fillPath = Path()
        samples.forEachIndexed { index, value ->
            val normalized = (value - minValue) / range
            val x = index * stepX
            val y = chartHeight - (normalized * (chartHeight - 6f)) - 3f
            if (index == 0) {
                path.moveTo(x, y)
                fillPath.moveTo(x, chartHeight)
                fillPath.lineTo(x, y)
            } else {
                path.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(chartWidth, chartHeight)
        fillPath.close()
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                listOf(fillColor.copy(alpha = 0.28f), Color.Transparent),
            ),
        )
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 2.5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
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
private fun LogsPage(logs: String, onClear: () -> Unit) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF080B12))
            .padding(20.dp),
    ) {
        Brand()
        Spacer(Modifier.height(18.dp))
        Text(
            text = "Connection logs",
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.headlineSmall,
        )
        if (logs.isNotBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = { shareLogs(context, logs) }) {
                    Text("Share")
                }
                TextButton(onClick = onClear) {
                    Text("Clear")
                }
            }
        }

        if (logs.isBlank()) {
            Text(
                text = "No samples recorded yet. Start Keep-Alive from Home.",
                modifier = Modifier.padding(vertical = 30.dp),
                color = Color(0xFFAAB8C8),
            )
        } else {
            Spacer(Modifier.height(6.dp))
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

private fun shareLogs(context: Context, logs: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "NetKeeper connection logs")
        putExtra(Intent.EXTRA_TEXT, logs)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, "Share NetKeeper logs"))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsPage(
    onReconnect: () -> Unit,
    onResetSession: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences(NetworkGuardianService.PREFS, Context.MODE_PRIVATE)
    }
    var interval by remember { mutableStateOf(prefs.getInt(NetworkGuardianService.KEY_INTERVAL, 15)) }
    var target by remember {
        mutableStateOf(
            prefs.getString(NetworkGuardianService.KEY_TARGET, NetworkGuardianService.DEFAULT_TARGET)
                ?: NetworkGuardianService.DEFAULT_TARGET,
        )
    }
    var custom by remember { mutableStateOf(target) }
    var customError by remember { mutableStateOf<String?>(null) }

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
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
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
                            prefs.edit().putInt(NetworkGuardianService.KEY_INTERVAL, seconds).apply()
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
                NetworkGuardianService.DEFAULT_TARGET to "Google connectivity · 204",
                NetworkGuardianService.CLOUDFLARE_TARGET to "Cloudflare trace",
                NetworkGuardianService.DIALOG_TARGET to "Dialog Sri Lanka",
                NetworkGuardianService.SLT_TARGET to "SLT-MOBITEL Sri Lanka",
                NetworkGuardianService.HUTCH_TARGET to "Hutch Sri Lanka",
                NetworkGuardianService.FAST_TARGET to "Fast.com · Netflix route",
                NetworkGuardianService.MICROSOFT_TARGET to "Microsoft connectivity",
                NetworkGuardianService.APPLE_TARGET to "Apple captive portal check",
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
                            customError = null
                            prefs.edit().putString(NetworkGuardianService.KEY_TARGET, url).apply()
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
                onValueChange = {
                    custom = it
                    customError = null
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Custom HTTPS URL") },
                isError = customError != null,
                supportingText = {
                    Text(
                        customError
                            ?: "HTTPS only. Fast.com is for Netflix-route reachability; it does not measure speed inside this keep-alive loop.",
                    )
                },
                trailingIcon = {
                    IconButton(
                        onClick = {
                            val normalised = normaliseHttpsUrl(custom)
                            if (normalised == null) {
                                customError = "Enter a valid HTTPS URL, for example https://example.com/health"
                            } else {
                                custom = normalised
                                customError = null
                                target = normalised
                                prefs.edit()
                                    .putString(NetworkGuardianService.KEY_TARGET, normalised)
                                    .apply()
                                Toast.makeText(context, "Target saved", Toast.LENGTH_SHORT).show()
                            }
                        },
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = "Save target")
                    }
                },
                singleLine = true,
            )
        }

        Spacer(Modifier.height(16.dp))

        SettingSection(
            title = "Guardian mode",
            description = "Adaptive mode slows down on healthy connections and switches to 5-second recovery checks when instability appears.",
        ) {
            var mode by remember {
                mutableStateOf(
                    prefs.getString(NetworkGuardianService.KEY_MODE, NetworkGuardianService.MODE_ADAPTIVE)
                        ?: NetworkGuardianService.MODE_ADAPTIVE,
                )
            }
            var multiTarget by remember {
                mutableStateOf(prefs.getBoolean(NetworkGuardianService.KEY_MULTI_TARGET, true))
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf(
                    NetworkGuardianService.MODE_ADAPTIVE to "Adaptive",
                    NetworkGuardianService.MODE_RADIO_WARM to "Radio warm",
                    NetworkGuardianService.MODE_GAMING to "Gaming",
                    NetworkGuardianService.MODE_POWER to "Power saver",
                ).forEach { (value, label) ->
                    FilterChip(
                        selected = mode == value,
                        onClick = {
                            mode = value
                            prefs.edit().putString(NetworkGuardianService.KEY_MODE, value).apply()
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
                        prefs.edit().putBoolean(NetworkGuardianService.KEY_MULTI_TARGET, checked).apply()
                    },
                )
                Spacer(Modifier.width(8.dp))
                Text("Use multi-target fallback")
            }
        }

        Spacer(Modifier.height(16.dp))

        SettingSection(
            title = "Reliability",
            description = "Keep Android from silencing NetKeeper in the background. Some manufacturers also need auto-start or battery settings changed manually.",
        ) {
            val notificationsEnabled = rememberNotificationsEnabled()
            Text(
                text = if (notificationsEnabled) {
                    "Notifications: enabled"
                } else {
                    "Notifications: disabled — allow them so the keep-alive status stays visible."
                },
                color = if (notificationsEnabled) Color(0xFF9FE6B0) else Color(0xFFFFB86B),
                style = MaterialTheme.typography.bodySmall,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(onClick = { openNotificationSettings(context) }) {
                    Text("Notification settings")
                }
                OutlinedButton(onClick = { openBatterySettings(context) }) {
                    Text("Battery optimisation")
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        SettingSection(
            title = "Maintenance",
            description = "Reconnect now restarts monitoring with a fresh probe. Reset session clears counters, response bytes, latency trend and quality score.",
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(onClick = onReconnect) {
                    Text("Reconnect now")
                }
                OutlinedButton(onClick = onResetSession) {
                    Text("Reset session")
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        SettingSection(
            title = "Behavior",
            description = "NetKeeper measures connectivity. It cannot guarantee lower ISP latency or prevent every OEM from stopping background work.",
        ) {
            Text("✓ Background foreground service", color = Color(0xFF9FE6B0))
            Text("✓ Partial wake lock during monitoring", color = Color(0xFF9FE6B0))
            Text("✓ Immediate probe on network change", color = Color(0xFF9FE6B0))
            Text("✓ HEAD request with GET fallback", color = Color(0xFF9FE6B0))
            Text("✓ Real-time connection logs", color = Color(0xFF9FE6B0))
            Text("✓ No hidden analytics", color = Color(0xFF9FE6B0))
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun rememberNotificationsEnabled(): Boolean {
    val context = LocalContext.current
    var enabled by remember {
        mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled())
    }
    LifecycleResumeEffect(Unit) {
        enabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        onPauseOrDispose { }
    }
    return enabled
}

private fun openNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    launchSettings(context, intent)
}

private fun openBatterySettings(context: Context) {
    launchSettings(context, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
}

private fun launchSettings(context: Context, intent: Intent) {
    runCatching { context.startActivity(intent) }
        .onFailure {
            runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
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
