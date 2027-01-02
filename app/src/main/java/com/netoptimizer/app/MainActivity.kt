package com.netoptimizer.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.netoptimizer.app.adblock.AdBlockController
import com.netoptimizer.app.data.HealthStats
import com.netoptimizer.app.data.HomeSnapshot
import com.netoptimizer.app.data.SessionHistory
import com.netoptimizer.app.data.readHomeSnapshot
import com.netoptimizer.app.service.NetworkGuardianService
import com.netoptimizer.app.ui.Accent
import com.netoptimizer.app.ui.HistoryPage
import com.netoptimizer.app.ui.HomePage
import com.netoptimizer.app.ui.LogsPage
import com.netoptimizer.app.ui.SettingsPage
import com.netoptimizer.app.ui.ShieldPage
import com.netoptimizer.app.ui.theme.SayyxfTheme
import kotlinx.coroutines.delay
import android.graphics.Color as AndroidColor

enum class Page {
    HOME,
    LOGS,
    HISTORY,
    SHIELD,
    SETTINGS,
}

class MainActivity : ComponentActivity() {
    private var appliedLanguage: String = LocaleHelper.SYSTEM

    private var currentPage by mutableStateOf(Page.HOME)

    private val notificationPermission =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission(),
        ) { }

    private val vpnConsent =
        registerForActivityResult(
            ActivityResultContracts.StartActivityForResult(),
        ) { result ->
            if (result.resultCode == RESULT_OK) {
                AdBlockController.enable(this)
            } else {
                prefs()
                    .edit()
                    .putBoolean(AdBlockController.KEY_ENABLED, false)
                    .putString(AdBlockController.KEY_LAST_ERROR, getString(R.string.adblock_error_consent))
                    .apply()
            }
        }

    override fun attachBaseContext(newBase: Context) {
        appliedLanguage = LocaleHelper.language(newBase)
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        if (savedInstanceState != null) {
            currentPage =
                Page.entries.getOrNull(savedInstanceState.getInt(KEY_CURRENT_PAGE, 0)) ?: Page.HOME
        }
        handleIntent(intent)
        setContent {
            val prefs =
                remember {
                    getSharedPreferences(NetworkGuardianService.PREFS, Context.MODE_PRIVATE)
                }
            val prefsVersion = rememberPrefsVersion(prefs)
            val pureBlack =
                remember(prefsVersion) {
                    prefs.getBoolean(NetworkGuardianService.KEY_PURE_BLACK, false)
                }
            val themeMode =
                remember(prefsVersion) {
                    prefs.getString(NetworkGuardianService.KEY_THEME_MODE, "dark") ?: "dark"
                }
            val dynamicColor =
                remember(prefsVersion) {
                    prefs.getBoolean(NetworkGuardianService.KEY_DYNAMIC_COLOR, false)
                }
            val language =
                remember(prefsVersion) {
                    prefs.getString(NetworkGuardianService.KEY_LANGUAGE, LocaleHelper.SYSTEM)
                        ?: LocaleHelper.SYSTEM
                }
            LaunchedEffect(language) {
                if (language != appliedLanguage) {
                    recreate()
                }
            }
            val darkTheme =
                when (themeMode) {
                    "light" -> false
                    "dark" -> true
                    else -> isSystemInDarkTheme()
                }
            LaunchedEffect(darkTheme) {
                val barStyle =
                    if (darkTheme) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }
            SayyxfTheme(
                pureBlack = pureBlack,
                themeMode = themeMode,
                dynamicColor = dynamicColor,
            ) {
                NetKeeperApp(
                    page = currentPage,
                    onPageChange = { currentPage = it },
                    start = ::startMonitoring,
                    stop = ::stopMonitoring,
                    reconnectNow = ::forceReconnect,
                    resetSession = ::resetSession,
                    toggleAdBlock = ::toggleAdBlock,
                )
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_CURRENT_PAGE, currentPage.ordinal)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        when (intent?.action) {
            ACTION_SHORTCUT_START -> startMonitoring()
            ACTION_SHORTCUT_STOP -> stopMonitoring()
            ACTION_SHORTCUT_LOGS, NetworkGuardianService.ACTION_OPEN_LOGS -> currentPage = Page.LOGS
            ACTION_OPEN_ADBLOCK -> currentPage = Page.SHIELD
        }
    }

    private fun prefs(): SharedPreferences = getSharedPreferences(NetworkGuardianService.PREFS, Context.MODE_PRIVATE)

    private fun startMonitoring() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        prefs()
            .edit()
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
        prefs()
            .edit()
            .putBoolean(NetworkGuardianService.KEY_ENABLED, false)
            .apply()
        startService(
            Intent(this, NetworkGuardianService::class.java)
                .setAction(NetworkGuardianService.ACTION_STOP_KEEP_ALIVE),
        )
    }

    private fun forceReconnect() {
        prefs()
            .edit()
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

    private fun toggleAdBlock(enabled: Boolean) {
        if (!enabled) {
            AdBlockController.disable(this)
            return
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        val consent = runCatching { VpnService.prepare(this) }.getOrNull()
        if (consent != null) {
            vpnConsent.launch(consent)
        } else {
            AdBlockController.enable(this)
        }
    }

    companion object {
        const val ACTION_OPEN_ADBLOCK = "com.netoptimizer.app.action.OPEN_ADBLOCK"
        const val ACTION_SHORTCUT_START = "com.netoptimizer.app.action.SHORTCUT_START"
        const val ACTION_SHORTCUT_STOP = "com.netoptimizer.app.action.SHORTCUT_STOP"
        const val ACTION_SHORTCUT_LOGS = "com.netoptimizer.app.action.SHORTCUT_LOGS"
        const val KEY_CURRENT_PAGE = "current_page"
    }
}

@Composable
private fun rememberPrefsVersion(prefs: SharedPreferences): Int {
    var version by remember { mutableStateOf(0) }
    DisposableEffect(prefs) {
        val mainHandler = Handler(Looper.getMainLooper())
        val listener =
            SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
                mainHandler.post { version++ }
            }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose {
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }
    return version
}

internal const val SHIELD_NAV_ICON_TEST_TAG = "netkeeper_shield_nav_icon"

/**
 * Shield tab icon. A normal tap opens the Shield page, while a long press plays a short
 * glow-and-wiggle animation in place (no message and no easter egg).
 */
@Composable
internal fun ShieldNavIcon(onClick: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    var burst by remember { mutableIntStateOf(0) }
    val progress = remember { Animatable(1f) }
    val longPressLabel = stringResource(R.string.cd_shield_long_press)
    LaunchedEffect(burst) {
        if (burst > 0) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(durationMillis = 780, easing = LinearEasing))
        }
    }
    val contentColor = LocalContentColor.current
    val p = progress.value
    val active = burst > 0 && p < 1f
    val wave = if (active) kotlin.math.sin(p * Math.PI).toFloat() else 0f
    val wiggle = if (active) kotlin.math.sin(p * 4.0 * Math.PI).toFloat() * (1f - p) else 0f
    Box(
        modifier =
            Modifier
                .size(32.dp)
                .testTag(SHIELD_NAV_ICON_TEST_TAG)
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                    onLongClickLabel = longPressLabel,
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        burst++
                    },
                ).drawBehind {
                    if (wave > 0f) {
                        drawCircle(
                            color = Accent.copy(alpha = 0.3f * wave),
                            radius = size.minDimension * (0.36f + 0.18f * p),
                        )
                        drawCircle(
                            color = Accent.copy(alpha = 0.6f * wave),
                            radius = size.minDimension * (0.28f + 0.12f * p),
                            style = Stroke(width = 2.dp.toPx()),
                        )
                    }
                },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Security,
            contentDescription = stringResource(R.string.nav_shield),
            tint = if (active) Accent else contentColor,
            modifier =
                Modifier.graphicsLayer {
                    scaleX = 1f + 0.3f * wave
                    scaleY = 1f + 0.3f * wave
                    rotationZ = 14f * wiggle
                },
        )
    }
}

@Composable
private fun NetKeeperApp(
    page: Page,
    onPageChange: (Page) -> Unit,
    start: () -> Unit,
    stop: () -> Unit,
    reconnectNow: () -> Unit,
    resetSession: () -> Unit,
    toggleAdBlock: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val prefs =
        remember {
            context.getSharedPreferences(NetworkGuardianService.PREFS, Context.MODE_PRIVATE)
        }
    val prefsVersion = rememberPrefsVersion(prefs)

    // Low-frequency ticker only to detect a stale service heartbeat and update live timers.
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(2000)
        }
    }

    val enabled =
        remember(prefsVersion, now) {
            val flag = prefs.getBoolean(NetworkGuardianService.KEY_ENABLED, false)
            val heartbeat = prefs.getLong(NetworkGuardianService.KEY_HEARTBEAT, 0L)
            flag && (heartbeat == 0L || now - heartbeat <= NetworkGuardianService.HEARTBEAT_STALE_MS)
        }

    val navContainer = MaterialTheme.colorScheme.surfaceVariant

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = navContainer) {
                NavigationBarItem(
                    selected = page == Page.HOME,
                    onClick = { onPageChange(Page.HOME) },
                    icon = {
                        Icon(Icons.Rounded.Home, contentDescription = stringResource(R.string.nav_home))
                    },
                    label = { Text(stringResource(R.string.nav_home)) },
                )
                NavigationBarItem(
                    selected = page == Page.LOGS,
                    onClick = { onPageChange(Page.LOGS) },
                    icon = {
                        Icon(
                            Icons.AutoMirrored.Rounded.Article,
                            contentDescription = stringResource(R.string.nav_logs),
                        )
                    },
                    label = { Text(stringResource(R.string.nav_logs)) },
                )
                NavigationBarItem(
                    selected = page == Page.HISTORY,
                    onClick = { onPageChange(Page.HISTORY) },
                    icon = {
                        Icon(Icons.Rounded.History, contentDescription = stringResource(R.string.nav_history))
                    },
                    label = { Text(stringResource(R.string.nav_history)) },
                )
                NavigationBarItem(
                    selected = page == Page.SHIELD,
                    onClick = { onPageChange(Page.SHIELD) },
                    icon = {
                        ShieldNavIcon(onClick = { onPageChange(Page.SHIELD) })
                    },
                    label = { Text(stringResource(R.string.nav_shield)) },
                )
                NavigationBarItem(
                    selected = page == Page.SETTINGS,
                    onClick = { onPageChange(Page.SETTINGS) },
                    icon = {
                        Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.nav_settings))
                    },
                    label = { Text(stringResource(R.string.nav_settings)) },
                )
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when (page) {
                Page.HOME -> {
                    val snapshot: HomeSnapshot = remember(prefsVersion) { readHomeSnapshot(prefs) }
                    HomePage(
                        enabled = enabled,
                        snapshot = snapshot,
                        now = now,
                        onToggle = { checked ->
                            if (checked) start() else stop()
                        },
                        openSettings = { onPageChange(Page.SETTINGS) },
                    )
                }
                Page.LOGS -> {
                    val logs =
                        remember(prefsVersion) {
                            prefs.getString(NetworkGuardianService.KEY_LOGS, "") ?: ""
                        }
                    LogsPage(
                        logs = logs,
                        onClear = {
                            prefs.edit().remove(NetworkGuardianService.KEY_LOGS).apply()
                        },
                    )
                }
                Page.HISTORY -> {
                    val sessions =
                        remember(prefsVersion) {
                            SessionHistory.decode(
                                prefs.getString(NetworkGuardianService.KEY_SESSION_HISTORY, "") ?: "",
                            )
                        }
                    val health =
                        remember(prefsVersion) {
                            HealthStats.decode(
                                prefs.getString(NetworkGuardianService.KEY_HEALTH_STATS, "") ?: "",
                            )
                        }
                    HistoryPage(
                        sessions = sessions,
                        health = health,
                        now = now,
                        onClear = {
                            prefs
                                .edit()
                                .remove(NetworkGuardianService.KEY_SESSION_HISTORY)
                                .remove(NetworkGuardianService.KEY_HEALTH_STATS)
                                .apply()
                        },
                    )
                }
                Page.SHIELD ->
                    ShieldPage(
                        prefsVersion = prefsVersion,
                        now = now,
                        onToggle = toggleAdBlock,
                    )
                Page.SETTINGS ->
                    SettingsPage(
                        prefsVersion = prefsVersion,
                        onReconnect = reconnectNow,
                        onResetSession = resetSession,
                    )
            }
        }
    }
}
