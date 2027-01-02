package com.netoptimizer.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import com.netoptimizer.app.data.HomeSnapshot
import com.netoptimizer.app.data.SessionHistory
import com.netoptimizer.app.data.readHomeSnapshot
import com.netoptimizer.app.service.NetworkGuardianService
import com.netoptimizer.app.ui.HistoryPage
import com.netoptimizer.app.ui.HomePage
import com.netoptimizer.app.ui.LogsPage
import com.netoptimizer.app.ui.SettingsPage
import com.netoptimizer.app.ui.theme.SayyxfTheme
import kotlinx.coroutines.delay
import android.graphics.Color as AndroidColor

enum class Page {
    HOME,
    LOGS,
    HISTORY,
    SETTINGS,
}

private const val HEARTBEAT_STALE_MS = 75_000L

class MainActivity : ComponentActivity() {
    private var appliedLanguage: String = LocaleHelper.SYSTEM

    private var currentPage by mutableStateOf(Page.HOME)

    private val notificationPermission =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission(),
        ) { }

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
        if (Build.VERSION.SDK_INT >= 33) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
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
            SayyxfTheme(pureBlack = pureBlack) {
                NetKeeperApp(
                    page = currentPage,
                    onPageChange = { currentPage = it },
                    start = ::startMonitoring,
                    stop = ::stopMonitoring,
                    reconnectNow = ::forceReconnect,
                    resetSession = ::resetSession,
                )
            }
        }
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
        }
    }

    private fun prefs(): SharedPreferences = getSharedPreferences(NetworkGuardianService.PREFS, Context.MODE_PRIVATE)

    private fun startMonitoring() {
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

    companion object {
        const val ACTION_SHORTCUT_START = "com.netoptimizer.app.action.SHORTCUT_START"
        const val ACTION_SHORTCUT_STOP = "com.netoptimizer.app.action.SHORTCUT_STOP"
        const val ACTION_SHORTCUT_LOGS = "com.netoptimizer.app.action.SHORTCUT_LOGS"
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

@Composable
private fun NetKeeperApp(
    page: Page,
    onPageChange: (Page) -> Unit,
    start: () -> Unit,
    stop: () -> Unit,
    reconnectNow: () -> Unit,
    resetSession: () -> Unit,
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
            flag && (heartbeat == 0L || now - heartbeat <= HEARTBEAT_STALE_MS)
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
                    HistoryPage(
                        sessions = sessions,
                        onClear = {
                            prefs.edit().remove(NetworkGuardianService.KEY_SESSION_HISTORY).apply()
                        },
                    )
                }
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
