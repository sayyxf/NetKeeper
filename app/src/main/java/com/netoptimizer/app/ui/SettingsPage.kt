package com.netoptimizer.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.netoptimizer.app.LocaleHelper
import com.netoptimizer.app.R
import com.netoptimizer.app.adblock.AdBlockController
import com.netoptimizer.app.adblock.AdBlockEngine
import com.netoptimizer.app.data.BackupBundle
import com.netoptimizer.app.data.BackupSettings
import com.netoptimizer.app.data.DiagnosticsReport
import com.netoptimizer.app.data.SettingsBackup
import com.netoptimizer.app.data.UpdateChecker
import com.netoptimizer.app.service.NetworkGuardianService
import com.netoptimizer.app.service.PingerMath
import com.netoptimizer.app.service.ProbeEngine
import com.netoptimizer.app.util.normaliseHttpsUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsPage(
    prefsVersion: Int,
    onReconnect: () -> Unit,
    onResetSession: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val prefs =
        remember {
            context.getSharedPreferences(NetworkGuardianService.PREFS, Context.MODE_PRIVATE)
        }
    val scope = rememberCoroutineScope()

    val exportFailedMessage = stringResource(R.string.toast_export_failed)
    val settingsExportedMessage = stringResource(R.string.toast_settings_exported)
    val diagnosticsExportedMessage = stringResource(R.string.diagnostics_exported)
    val targetSavedMessage = stringResource(R.string.toast_target_saved)
    val extraTargetsLimitMessage = stringResource(R.string.extra_targets_limit)
    val targetAddedMessage = stringResource(R.string.toast_target_added)
    val targetAlreadyAddedMessage = stringResource(R.string.toast_target_already_added)
    val exportFilename = stringResource(R.string.settings_export_filename)
    val diagnosticsFilename = stringResource(R.string.diagnostics_filename)
    val historyClearedMessage = stringResource(R.string.toast_history_cleared)
    val logsClearedMessage = stringResource(R.string.toast_logs_cleared)
    val currentVersion =
        remember {
            runCatching {
                context.packageManager.getPackageInfo(context.packageName, 0).versionName
            }.getOrNull() ?: ""
        }

    val interval = remember(prefsVersion) { prefs.getInt(NetworkGuardianService.KEY_INTERVAL, 15) }
    val target =
        remember(prefsVersion) {
            prefs.getString(NetworkGuardianService.KEY_TARGET, NetworkGuardianService.DEFAULT_TARGET)
                ?: NetworkGuardianService.DEFAULT_TARGET
        }
    val mode =
        remember(prefsVersion) {
            prefs.getString(NetworkGuardianService.KEY_MODE, NetworkGuardianService.MODE_ADAPTIVE)
                ?: NetworkGuardianService.MODE_ADAPTIVE
        }
    val multiTarget =
        remember(prefsVersion) {
            prefs.getBoolean(NetworkGuardianService.KEY_MULTI_TARGET, true)
        }
    val alertEnabled =
        remember(prefsVersion) {
            prefs.getBoolean(NetworkGuardianService.KEY_ALERT_ENABLED, true)
        }
    val alertSound =
        remember(prefsVersion) {
            prefs.getBoolean(NetworkGuardianService.KEY_ALERT_SOUND, true)
        }
    val recoveryAlert =
        remember(prefsVersion) {
            prefs.getBoolean(NetworkGuardianService.KEY_RECOVERY_ALERT, true)
        }
    val startOnBoot =
        remember(prefsVersion) {
            prefs.getBoolean(NetworkGuardianService.KEY_START_ON_BOOT, false)
        }
    val language =
        remember(prefsVersion) {
            prefs.getString(NetworkGuardianService.KEY_LANGUAGE, LocaleHelper.SYSTEM) ?: LocaleHelper.SYSTEM
        }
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
    val probeMode =
        remember(prefsVersion) {
            prefs.getString(NetworkGuardianService.KEY_PROBE_MODE, ProbeEngine.MODE_HTTPS)
                ?: ProbeEngine.MODE_HTTPS
        }
    val probeTimeoutMs =
        remember(prefsVersion) {
            prefs.getInt(NetworkGuardianService.KEY_PROBE_TIMEOUT_MS, ProbeEngine.DEFAULT_TIMEOUT_MS.toInt())
        }
    val wifiOnly =
        remember(prefsVersion) {
            prefs.getBoolean(NetworkGuardianService.KEY_WIFI_ONLY, false)
        }
    val pauseMetered =
        remember(prefsVersion) {
            prefs.getBoolean(NetworkGuardianService.KEY_PAUSE_METERED, false)
        }
    val pauseBatterySaver =
        remember(prefsVersion) {
            prefs.getBoolean(NetworkGuardianService.KEY_PAUSE_BATTERY_SAVER, false)
        }
    val scheduleEnabled =
        remember(prefsVersion) {
            prefs.getBoolean(NetworkGuardianService.KEY_SCHEDULE_ENABLED, false)
        }
    val scheduleStart =
        remember(prefsVersion) {
            prefs.getInt(NetworkGuardianService.KEY_SCHEDULE_START, NetworkGuardianService.DEFAULT_SCHEDULE_START)
        }
    val scheduleEnd =
        remember(prefsVersion) {
            prefs.getInt(NetworkGuardianService.KEY_SCHEDULE_END, NetworkGuardianService.DEFAULT_SCHEDULE_END)
        }
    val logRetention =
        remember(prefsVersion) {
            PingerMath.normaliseLogRetention(prefs.getInt(NetworkGuardianService.KEY_LOG_RETENTION, 300))
        }
    val extraTargets =
        remember(prefsVersion) {
            PingerMath
                .reconcileExtraTargets(
                    target,
                    (prefs.getString(NetworkGuardianService.KEY_CUSTOM_TARGETS, "") ?: "")
                        .lines()
                        .mapNotNull { normaliseHttpsUrl(it) },
                    multiTarget,
                )
        }

    var custom by remember { mutableStateOf(target) }
    LaunchedEffect(target) {
        custom = target
    }
    var customError by remember { mutableStateOf(false) }
    var extraInput by remember { mutableStateOf("") }
    var extraError by remember { mutableStateOf(false) }
    var includeHistoryLogs by remember { mutableStateOf(true) }
    var permissionKey by remember { mutableStateOf(0) }
    var showResetDialog by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var showClearLogsDialog by remember { mutableStateOf(false) }
    var checkingUpdate by remember { mutableStateOf(false) }
    var updateTitle by remember { mutableStateOf("") }
    var updateMessage by remember { mutableStateOf<String?>(null) }
    var updateUrl by remember { mutableStateOf<String?>(null) }
    var scheduleDraftRevision by remember { mutableStateOf(0) }
    var scheduleStartDraft by remember { mutableStateOf(PingerMath.formatTimeOfDay(scheduleStart)) }
    var scheduleEndDraft by remember { mutableStateOf(PingerMath.formatTimeOfDay(scheduleEnd)) }
    LaunchedEffect(scheduleStart, scheduleEnd, scheduleDraftRevision) {
        if (scheduleDraftRevision > 0 || PingerMath.parseTimeOfDay(scheduleStartDraft) != scheduleStart) {
            scheduleStartDraft = PingerMath.formatTimeOfDay(scheduleStart)
        }
        if (scheduleDraftRevision > 0 || PingerMath.parseTimeOfDay(scheduleEndDraft) != scheduleEnd) {
            scheduleEndDraft = PingerMath.formatTimeOfDay(scheduleEnd)
        }
        if (scheduleDraftRevision > 0) scheduleDraftRevision = 0
    }

    fun saveExtraTargets(list: List<String>) {
        val reconciled = PingerMath.reconcileExtraTargets(target, list, multiTarget)
        prefs
            .edit()
            .putString(NetworkGuardianService.KEY_CUSTOM_TARGETS, reconciled.joinToString("\n"))
            .apply()
    }

    fun updateTarget(newTarget: String) {
        val reconciled =
            PingerMath.reconcileExtraTargets(
                newTarget,
                (prefs.getString(NetworkGuardianService.KEY_CUSTOM_TARGETS, "") ?: "")
                    .lines()
                    .mapNotNull { normaliseHttpsUrl(it) },
                prefs.getBoolean(NetworkGuardianService.KEY_MULTI_TARGET, true),
            )
        prefs
            .edit()
            .putString(NetworkGuardianService.KEY_TARGET, newTarget)
            .putString(NetworkGuardianService.KEY_CUSTOM_TARGETS, reconciled.joinToString("\n"))
            .apply()
    }

    fun updateMultiTarget(checked: Boolean) {
        val reconciled =
            PingerMath.reconcileExtraTargets(
                target,
                (prefs.getString(NetworkGuardianService.KEY_CUSTOM_TARGETS, "") ?: "")
                    .lines()
                    .mapNotNull { normaliseHttpsUrl(it) },
                checked,
            )
        prefs
            .edit()
            .putBoolean(NetworkGuardianService.KEY_MULTI_TARGET, checked)
            .putString(NetworkGuardianService.KEY_CUSTOM_TARGETS, reconciled.joinToString("\n"))
            .apply()
    }

    val notificationPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            permissionKey++
        }

    val exportLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("text/plain"),
        ) { uri ->
            if (uri != null) {
                val settings = readBackupSettings(prefs)
                val bundle =
                    BackupBundle(
                        settings = settings,
                        history =
                            if (includeHistoryLogs) {
                                prefs.getString(NetworkGuardianService.KEY_SESSION_HISTORY, "")
                            } else {
                                null
                            },
                        logs =
                            if (includeHistoryLogs) {
                                prefs.getString(NetworkGuardianService.KEY_LOGS, "")
                            } else {
                                null
                            },
                    )
                val backup = SettingsBackup.encodeBundle(bundle)
                val ok =
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(backup.toByteArray())
                        } ?: error("No output stream")
                    }.isSuccess
                Toast
                    .makeText(
                        context,
                        if (ok) settingsExportedMessage else exportFailedMessage,
                        Toast.LENGTH_SHORT,
                    ).show()
            }
        }

    val importLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument(),
        ) { uri ->
            if (uri != null) {
                val raw =
                    runCatching {
                        context.contentResolver
                            .openInputStream(uri)
                            ?.bufferedReader()
                            ?.use { it.readText() }
                    }.getOrNull()
                val decoded = raw?.let { SettingsBackup.decodeBundle(it) }
                if (decoded == null) {
                    Toast.makeText(context, R.string.toast_import_failed, Toast.LENGTH_SHORT).show()
                } else {
                    applyBackupBundle(context, prefs, decoded)
                    scheduleDraftRevision++
                    Toast.makeText(context, R.string.toast_settings_imported, Toast.LENGTH_SHORT).show()
                }
            }
        }

    val diagnosticsLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("text/plain"),
        ) { uri ->
            if (uri != null) {
                val report = DiagnosticsReport.build(context, prefs)
                val ok =
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(report.toByteArray())
                        } ?: error("No output stream")
                    }.isSuccess
                Toast
                    .makeText(
                        context,
                        if (ok) diagnosticsExportedMessage else exportFailedMessage,
                        Toast.LENGTH_SHORT,
                    ).show()
            }
        }

    val notificationsEnabled = rememberNotificationsEnabled(permissionKey)
    val scheduleStartError = scheduleStartDraft.isNotBlank() && PingerMath.parseTimeOfDay(scheduleStartDraft) == null
    val scheduleEndError = scheduleEndDraft.isNotBlank() && PingerMath.parseTimeOfDay(scheduleEndDraft) == null

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
    ) {
        Brand()
        Spacer(Modifier.height(18.dp))
        Text(
            text = stringResource(R.string.settings_title),
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.headlineSmall,
        )
        Spacer(Modifier.height(16.dp))

        SettingSection(
            title = stringResource(R.string.interval_title),
            description = stringResource(R.string.interval_desc),
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf(
                    5 to R.string.interval_turbo,
                    10 to R.string.interval_fast,
                    15 to R.string.interval_balanced,
                    30 to R.string.interval_saver,
                    60 to R.string.interval_1min,
                    120 to R.string.interval_2min,
                ).forEach { (seconds, label) ->
                    FilterChip(
                        selected = interval == seconds,
                        onClick = {
                            prefs.edit().putInt(NetworkGuardianService.KEY_INTERVAL, seconds).apply()
                        },
                        label = { Text(stringResource(label)) },
                    )
                }
            }
            Text(
                text = stringResource(R.string.interval_current, interval),
                color = Accent,
                style = MaterialTheme.typography.labelMedium,
            )
        }

        Spacer(Modifier.height(16.dp))

        SettingSection(
            title = stringResource(R.string.target_title),
            description = stringResource(R.string.target_desc),
        ) {
            val presets =
                listOf(
                    NetworkGuardianService.DEFAULT_TARGET to R.string.preset_google,
                    NetworkGuardianService.CLOUDFLARE_TARGET to R.string.preset_cloudflare,
                    NetworkGuardianService.DIALOG_TARGET to R.string.preset_dialog,
                    NetworkGuardianService.SLT_TARGET to R.string.preset_slt,
                    NetworkGuardianService.HUTCH_TARGET to R.string.preset_hutch,
                    NetworkGuardianService.FAST_TARGET to R.string.preset_fast,
                    NetworkGuardianService.MICROSOFT_TARGET to R.string.preset_microsoft,
                    NetworkGuardianService.APPLE_TARGET to R.string.preset_apple,
                )
            presets.forEach { (url, label) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Start,
                ) {
                    RadioButton(
                        selected = target == url,
                        onClick = { updateTarget(url) },
                    )
                    Column {
                        Text(stringResource(label))
                        Text(
                            text = url.substringAfter("//").take(42),
                            color = TextMuted,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
            OutlinedTextField(
                value = custom,
                onValueChange = {
                    custom = it
                    customError = false
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.custom_url_label)) },
                isError = customError,
                supportingText = {
                    Text(
                        stringResource(
                            if (customError) R.string.custom_url_error else R.string.custom_url_support,
                        ),
                    )
                },
                trailingIcon = {
                    IconButton(
                        onClick = {
                            val normalised = normaliseHttpsUrl(custom)
                            if (normalised == null) {
                                customError = true
                            } else {
                                custom = normalised
                                customError = false
                                updateTarget(normalised)
                                Toast
                                    .makeText(
                                        context,
                                        targetSavedMessage,
                                        Toast.LENGTH_SHORT,
                                    ).show()
                            }
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Save,
                            contentDescription = stringResource(R.string.cd_save_target),
                        )
                    }
                },
                singleLine = true,
            )
        }

        Spacer(Modifier.height(16.dp))

        SettingSection(
            title = stringResource(R.string.extra_targets_title),
            description = stringResource(R.string.extra_targets_desc),
        ) {
            if (extraTargets.isEmpty()) {
                Text(
                    text = stringResource(R.string.custom_targets_empty),
                    color = TextMuted,
                    style = MaterialTheme.typography.bodySmall,
                )
            } else {
                extraTargets.forEachIndexed { index, url ->
                    val host = url.substringAfter("//").take(36)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = host,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        IconButton(
                            onClick = {
                                if (index > 0) {
                                    val reordered = extraTargets.toMutableList()
                                    val item = reordered.removeAt(index)
                                    reordered.add(index - 1, item)
                                    saveExtraTargets(reordered)
                                }
                            },
                            enabled = index > 0,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowUp,
                                contentDescription = stringResource(R.string.reorder_target_up, host),
                            )
                        }
                        IconButton(
                            onClick = {
                                if (index < extraTargets.lastIndex) {
                                    val reordered = extraTargets.toMutableList()
                                    val item = reordered.removeAt(index)
                                    reordered.add(index + 1, item)
                                    saveExtraTargets(reordered)
                                }
                            },
                            enabled = index < extraTargets.lastIndex,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = stringResource(R.string.reorder_target_down, host),
                            )
                        }
                        IconButton(
                            onClick = {
                                saveExtraTargets(extraTargets.filterIndexed { i, _ -> i != index })
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.remove_target_cd, host),
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = extraInput,
                    onValueChange = {
                        extraInput = it
                        extraError = false
                    },
                    modifier = Modifier.weight(1f),
                    label = { Text(stringResource(R.string.custom_url_label)) },
                    isError = extraError,
                    supportingText =
                        if (extraError) {
                            { Text(stringResource(R.string.custom_url_error)) }
                        } else {
                            null
                        },
                    singleLine = true,
                )
                OutlinedButton(
                    onClick = {
                        val normalised = normaliseHttpsUrl(extraInput)
                        val hasRoom = extraTargets.size < PingerMath.maxExtraTargets(multiTarget)
                        if (normalised == null) {
                            extraError = true
                        } else if (normalised == target || normalised in extraTargets) {
                            extraError = false
                            Toast
                                .makeText(
                                    context,
                                    targetAlreadyAddedMessage,
                                    Toast.LENGTH_SHORT,
                                ).show()
                        } else if (!hasRoom) {
                            Toast
                                .makeText(
                                    context,
                                    extraTargetsLimitMessage,
                                    Toast.LENGTH_SHORT,
                                ).show()
                        } else {
                            extraInput = ""
                            extraError = false
                            saveExtraTargets(extraTargets + normalised)
                            Toast
                                .makeText(
                                    context,
                                    targetAddedMessage,
                                    Toast.LENGTH_SHORT,
                                ).show()
                        }
                    },
                ) {
                    Text(stringResource(R.string.add_target))
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        SettingSection(
            title = stringResource(R.string.probe_title),
            description = stringResource(R.string.probe_desc),
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf(
                    ProbeEngine.MODE_HTTPS to R.string.probe_mode_https,
                    ProbeEngine.MODE_TCP to R.string.probe_mode_tcp,
                ).forEach { (value, label) ->
                    FilterChip(
                        selected = probeMode == value,
                        onClick = {
                            prefs.edit().putString(NetworkGuardianService.KEY_PROBE_MODE, value).apply()
                        },
                        label = { Text(stringResource(label)) },
                    )
                }
            }
            Text(
                text = stringResource(R.string.timeout_title),
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.bodyMedium,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf(
                    2000 to R.string.timeout_2s,
                    3500 to R.string.timeout_3_5s,
                    5000 to R.string.timeout_5s,
                    8000 to R.string.timeout_8s,
                ).forEach { (millis, label) ->
                    FilterChip(
                        selected = probeTimeoutMs == millis,
                        onClick = {
                            prefs.edit().putInt(NetworkGuardianService.KEY_PROBE_TIMEOUT_MS, millis).apply()
                        },
                        label = { Text(stringResource(label)) },
                    )
                }
            }
            Text(
                text = stringResource(R.string.timeout_current, probeTimeoutMs),
                color = Accent,
                style = MaterialTheme.typography.labelMedium,
            )
        }

        Spacer(Modifier.height(16.dp))

        SettingSection(
            title = stringResource(R.string.guardian_title),
            description = stringResource(R.string.guardian_desc),
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf(
                    NetworkGuardianService.MODE_ADAPTIVE to R.string.mode_adaptive,
                    NetworkGuardianService.MODE_RADIO_WARM to R.string.mode_radio_warm,
                    NetworkGuardianService.MODE_GAMING to R.string.mode_gaming,
                    NetworkGuardianService.MODE_POWER to R.string.mode_power,
                ).forEach { (value, label) ->
                    FilterChip(
                        selected = mode == value,
                        onClick = {
                            prefs.edit().putString(NetworkGuardianService.KEY_MODE, value).apply()
                        },
                        label = { Text(stringResource(label)) },
                    )
                }
            }
            ToggleRow(
                label = stringResource(R.string.multi_target),
                checked = multiTarget,
                onCheckedChange = { checked -> updateMultiTarget(checked) },
            )
        }

        Spacer(Modifier.height(16.dp))

        SettingSection(
            title = stringResource(R.string.reliability_title),
            description = stringResource(R.string.reliability_desc),
        ) {
            Text(
                text =
                    stringResource(
                        if (notificationsEnabled) R.string.notifications_enabled else R.string.notifications_disabled,
                    ),
                color = if (notificationsEnabled) GoodGreen else WarnOrange,
                style = MaterialTheme.typography.bodySmall,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!notificationsEnabled) {
                    OutlinedButton(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= 33) {
                                notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                openNotificationSettings(context)
                            }
                        },
                    ) {
                        Text(stringResource(R.string.btn_allow_notifications))
                    }
                }
                OutlinedButton(onClick = { openNotificationSettings(context) }) {
                    Text(stringResource(R.string.btn_notification_settings))
                }
                OutlinedButton(onClick = { openBatterySettings(context) }) {
                    Text(stringResource(R.string.btn_battery_optimisation))
                }
            }
            ToggleRow(
                label = stringResource(R.string.alert_toggle),
                checked = alertEnabled,
                onCheckedChange = { checked ->
                    prefs.edit().putBoolean(NetworkGuardianService.KEY_ALERT_ENABLED, checked).apply()
                },
            )
            ToggleRow(
                label = stringResource(R.string.alert_sound_toggle),
                checked = alertSound,
                onCheckedChange = { checked ->
                    prefs.edit().putBoolean(NetworkGuardianService.KEY_ALERT_SOUND, checked).apply()
                },
            )
            ToggleRow(
                label = stringResource(R.string.alert_recovery_toggle),
                checked = recoveryAlert,
                onCheckedChange = { checked ->
                    prefs.edit().putBoolean(NetworkGuardianService.KEY_RECOVERY_ALERT, checked).apply()
                },
            )
            ToggleRow(
                label = stringResource(R.string.start_on_boot_toggle),
                checked = startOnBoot,
                onCheckedChange = { checked ->
                    prefs.edit().putBoolean(NetworkGuardianService.KEY_START_ON_BOOT, checked).apply()
                },
            )
        }

        Spacer(Modifier.height(16.dp))

        SettingSection(
            title = stringResource(R.string.guards_title),
            description = stringResource(R.string.guards_desc),
        ) {
            ToggleRow(
                label = stringResource(R.string.wifi_only_toggle),
                checked = wifiOnly,
                onCheckedChange = { checked ->
                    prefs.edit().putBoolean(NetworkGuardianService.KEY_WIFI_ONLY, checked).apply()
                },
            )
            ToggleRow(
                label = stringResource(R.string.pause_metered_toggle),
                checked = pauseMetered,
                onCheckedChange = { checked ->
                    prefs.edit().putBoolean(NetworkGuardianService.KEY_PAUSE_METERED, checked).apply()
                },
            )
            ToggleRow(
                label = stringResource(R.string.pause_battery_toggle),
                checked = pauseBatterySaver,
                onCheckedChange = { checked ->
                    prefs.edit().putBoolean(NetworkGuardianService.KEY_PAUSE_BATTERY_SAVER, checked).apply()
                },
            )
            ToggleRow(
                label = stringResource(R.string.schedule_toggle),
                checked = scheduleEnabled,
                onCheckedChange = { checked ->
                    prefs.edit().putBoolean(NetworkGuardianService.KEY_SCHEDULE_ENABLED, checked).apply()
                },
            )
            Text(
                text = stringResource(R.string.schedule_desc),
                color = TextMuted,
                style = MaterialTheme.typography.labelSmall,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = scheduleStartDraft,
                    onValueChange = { value ->
                        scheduleStartDraft = value
                        PingerMath.parseTimeOfDay(value)?.let { minutes ->
                            prefs.edit().putInt(NetworkGuardianService.KEY_SCHEDULE_START, minutes).apply()
                        }
                    },
                    modifier = Modifier.weight(1f),
                    label = { Text(stringResource(R.string.schedule_start_label)) },
                    isError = scheduleStartError,
                    supportingText =
                        if (scheduleStartError) {
                            { Text(stringResource(R.string.schedule_time_error)) }
                        } else {
                            null
                        },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = scheduleEndDraft,
                    onValueChange = { value ->
                        scheduleEndDraft = value
                        PingerMath.parseTimeOfDay(value)?.let { minutes ->
                            prefs.edit().putInt(NetworkGuardianService.KEY_SCHEDULE_END, minutes).apply()
                        }
                    },
                    modifier = Modifier.weight(1f),
                    label = { Text(stringResource(R.string.schedule_end_label)) },
                    isError = scheduleEndError,
                    supportingText =
                        if (scheduleEndError) {
                            { Text(stringResource(R.string.schedule_time_error)) }
                        } else {
                            null
                        },
                    singleLine = true,
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        SettingSection(
            title = stringResource(R.string.maintenance_title),
            description = stringResource(R.string.maintenance_desc),
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(onClick = onReconnect) {
                    Text(stringResource(R.string.btn_reconnect_now))
                }
                OutlinedButton(onClick = { showResetDialog = true }) {
                    Text(stringResource(R.string.btn_reset_session))
                }
                OutlinedButton(
                    onClick = {
                        if (checkingUpdate) return@OutlinedButton
                        checkingUpdate = true
                        scope.launch {
                            val fetched =
                                withContext(Dispatchers.IO) {
                                    runCatching { UpdateChecker.fetchLatest() }
                                }
                            checkingUpdate = false
                            fetched
                                .onSuccess { release ->
                                    if (UpdateChecker.isNewer(release.tag, currentVersion)) {
                                        updateTitle = resources.getString(R.string.update_title_available)
                                        updateMessage =
                                            resources.getString(
                                                R.string.update_available_message,
                                                release.tag,
                                                currentVersion,
                                            )
                                        updateUrl = release.htmlUrl
                                    } else {
                                        updateTitle = resources.getString(R.string.update_title_up_to_date)
                                        updateMessage =
                                            resources.getString(
                                                R.string.update_up_to_date_message,
                                                currentVersion,
                                            )
                                        updateUrl = null
                                    }
                                }.onFailure {
                                    updateTitle = resources.getString(R.string.update_title_failed)
                                    updateMessage = resources.getString(R.string.update_failed_message)
                                    updateUrl = null
                                }
                        }
                    },
                ) {
                    Text(
                        stringResource(
                            if (checkingUpdate) R.string.checking_updates else R.string.btn_check_updates,
                        ),
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        SettingSection(
            title = stringResource(R.string.backup_title),
            description = stringResource(R.string.backup_desc),
        ) {
            ToggleRow(
                label = stringResource(R.string.include_data_toggle),
                checked = includeHistoryLogs,
                onCheckedChange = { includeHistoryLogs = it },
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        exportLauncher.launch(exportFilename)
                    },
                ) {
                    Text(stringResource(R.string.btn_export_settings))
                }
                OutlinedButton(onClick = { importLauncher.launch(arrayOf("*/*")) }) {
                    Text(stringResource(R.string.btn_import_settings))
                }
                OutlinedButton(
                    onClick = {
                        diagnosticsLauncher.launch(diagnosticsFilename)
                    },
                ) {
                    Text(stringResource(R.string.btn_export_diagnostics))
                }
                TextButton(onClick = { showClearHistoryDialog = true }) {
                    Text(stringResource(R.string.btn_clear_history))
                }
                TextButton(onClick = { showClearLogsDialog = true }) {
                    Text(stringResource(R.string.btn_clear_logs))
                }
            }
            Text(
                text = stringResource(R.string.log_retention_title),
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.bodyMedium,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf(100, 300, 1000).forEach { value ->
                    FilterChip(
                        selected = logRetention == value,
                        onClick = {
                            prefs.edit().putInt(NetworkGuardianService.KEY_LOG_RETENTION, value).apply()
                        },
                        label = { Text(stringResource(R.string.log_retention_option, value)) },
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        SettingSection(
            title = stringResource(R.string.appearance_title),
            description = stringResource(R.string.appearance_desc),
        ) {
            Text(
                text = stringResource(R.string.language_label),
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.bodyMedium,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf(
                    LocaleHelper.SYSTEM to R.string.language_system,
                    LocaleHelper.ENGLISH to R.string.language_english,
                    LocaleHelper.TAMIL to R.string.language_tamil,
                ).forEach { (value, label) ->
                    FilterChip(
                        selected = language == value,
                        onClick = {
                            prefs.edit().putString(NetworkGuardianService.KEY_LANGUAGE, value).apply()
                        },
                        label = { Text(stringResource(label)) },
                    )
                }
            }
            Text(
                text = stringResource(R.string.theme_label),
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.bodyMedium,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf(
                    "system" to R.string.theme_system,
                    "dark" to R.string.theme_dark,
                    "light" to R.string.theme_light,
                ).forEach { (value, label) ->
                    FilterChip(
                        selected = themeMode == value,
                        onClick = {
                            prefs.edit().putString(NetworkGuardianService.KEY_THEME_MODE, value).apply()
                        },
                        label = { Text(stringResource(label)) },
                    )
                }
            }
            ToggleRow(
                label = stringResource(R.string.pure_black),
                checked = pureBlack,
                onCheckedChange = { checked ->
                    prefs.edit().putBoolean(NetworkGuardianService.KEY_PURE_BLACK, checked).apply()
                },
            )
            ToggleRow(
                label = stringResource(R.string.dynamic_color_toggle),
                checked = dynamicColor,
                onCheckedChange = { checked ->
                    prefs.edit().putBoolean(NetworkGuardianService.KEY_DYNAMIC_COLOR, checked).apply()
                },
            )
        }

        Spacer(Modifier.height(16.dp))

        SettingSection(
            title = stringResource(R.string.behavior_title),
            description = stringResource(R.string.behavior_desc),
        ) {
            listOf(
                R.string.behavior_1,
                R.string.behavior_2,
                R.string.behavior_3,
                R.string.behavior_4,
                R.string.behavior_5,
                R.string.behavior_6,
                R.string.behavior_7,
                R.string.behavior_8,
                R.string.behavior_9,
            ).forEach { label ->
                Text(
                    text = stringResource(label),
                    color = GoodGreen,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        Spacer(Modifier.height(24.dp))
    }

    if (showResetDialog) {
        ConfirmDialog(
            title = stringResource(R.string.reset_session_title),
            message = stringResource(R.string.reset_session_message),
            confirmLabel = stringResource(R.string.action_reset),
            onConfirm = onResetSession,
            onDismiss = { showResetDialog = false },
        )
    }
    if (showClearHistoryDialog) {
        ConfirmDialog(
            title = stringResource(R.string.history_clear_title),
            message = stringResource(R.string.history_clear_message),
            confirmLabel = stringResource(R.string.action_clear),
            onConfirm = {
                prefs
                    .edit()
                    .remove(NetworkGuardianService.KEY_SESSION_HISTORY)
                    .remove(NetworkGuardianService.KEY_HEALTH_STATS)
                    .apply()
                Toast.makeText(context, historyClearedMessage, Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showClearHistoryDialog = false },
        )
    }
    if (showClearLogsDialog) {
        ConfirmDialog(
            title = stringResource(R.string.logs_clear_title),
            message = stringResource(R.string.logs_clear_message),
            confirmLabel = stringResource(R.string.action_clear),
            onConfirm = {
                prefs.edit().remove(NetworkGuardianService.KEY_LOGS).apply()
                Toast.makeText(context, logsClearedMessage, Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showClearLogsDialog = false },
        )
    }
    updateMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { updateMessage = null },
            title = { Text(updateTitle) },
            text = { Text(message) },
            confirmButton = {
                val url = updateUrl
                if (url != null) {
                    TextButton(
                        onClick = {
                            openReleaseUrl(context, url)
                            updateMessage = null
                        },
                    ) {
                        Text(stringResource(R.string.update_open_release))
                    }
                } else {
                    TextButton(onClick = { updateMessage = null }) {
                        Text(stringResource(R.string.action_ok))
                    }
                }
            },
            dismissButton = {
                if (updateUrl != null) {
                    TextButton(onClick = { updateMessage = null }) {
                        Text(stringResource(R.string.action_close))
                    }
                }
            },
        )
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.semantics { contentDescription = label },
        )
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun rememberNotificationsEnabled(refreshKey: Int): Boolean {
    val context = LocalContext.current
    var enabled by remember(refreshKey) {
        mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled())
    }
    LifecycleResumeEffect(Unit) {
        enabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        onPauseOrDispose { }
    }
    return enabled
}

private fun readBackupSettings(prefs: android.content.SharedPreferences): BackupSettings =
    BackupSettings(
        intervalSeconds = prefs.getInt(NetworkGuardianService.KEY_INTERVAL, 15),
        targetUrl =
            prefs.getString(NetworkGuardianService.KEY_TARGET, NetworkGuardianService.DEFAULT_TARGET)
                ?: NetworkGuardianService.DEFAULT_TARGET,
        guardianMode =
            prefs.getString(NetworkGuardianService.KEY_MODE, NetworkGuardianService.MODE_ADAPTIVE)
                ?: NetworkGuardianService.MODE_ADAPTIVE,
        multiTarget = prefs.getBoolean(NetworkGuardianService.KEY_MULTI_TARGET, true),
        alertEnabled = prefs.getBoolean(NetworkGuardianService.KEY_ALERT_ENABLED, true),
        alertSound = prefs.getBoolean(NetworkGuardianService.KEY_ALERT_SOUND, true),
        startOnBoot = prefs.getBoolean(NetworkGuardianService.KEY_START_ON_BOOT, false),
        language =
            prefs.getString(NetworkGuardianService.KEY_LANGUAGE, LocaleHelper.SYSTEM)
                ?: LocaleHelper.SYSTEM,
        customTargets = prefs.getString(NetworkGuardianService.KEY_CUSTOM_TARGETS, "") ?: "",
        pureBlack = prefs.getBoolean(NetworkGuardianService.KEY_PURE_BLACK, false),
        recoveryAlert = prefs.getBoolean(NetworkGuardianService.KEY_RECOVERY_ALERT, true),
        wifiOnly = prefs.getBoolean(NetworkGuardianService.KEY_WIFI_ONLY, false),
        pauseMetered = prefs.getBoolean(NetworkGuardianService.KEY_PAUSE_METERED, false),
        pauseBatterySaver = prefs.getBoolean(NetworkGuardianService.KEY_PAUSE_BATTERY_SAVER, false),
        probeTimeoutMs = prefs.getInt(NetworkGuardianService.KEY_PROBE_TIMEOUT_MS, ProbeEngine.DEFAULT_TIMEOUT_MS.toInt()),
        logRetention =
            PingerMath.normaliseLogRetention(
                prefs.getInt(NetworkGuardianService.KEY_LOG_RETENTION, PingerMath.DEFAULT_LOG_RETENTION),
            ),
        adBlockEnabled = prefs.getBoolean(AdBlockController.KEY_ENABLED, false),
        adBlockFilter =
            AdBlockEngine.normaliseFilter(prefs.getString(AdBlockController.KEY_FILTER, "") ?: ""),
        adBlockUpstream =
            AdBlockEngine.normaliseUpstream(prefs.getString(AdBlockController.KEY_UPSTREAM, "") ?: ""),
        adBlockAllowlist = prefs.getString(AdBlockController.KEY_ALLOWLIST, "") ?: "",
        adBlockCustomBlocklist = prefs.getString(AdBlockController.KEY_CUSTOM_BLOCKLIST, "") ?: "",
        scheduleEnabled = prefs.getBoolean(NetworkGuardianService.KEY_SCHEDULE_ENABLED, false),
        scheduleStartMinutes =
            prefs.getInt(NetworkGuardianService.KEY_SCHEDULE_START, NetworkGuardianService.DEFAULT_SCHEDULE_START),
        scheduleEndMinutes =
            prefs.getInt(NetworkGuardianService.KEY_SCHEDULE_END, NetworkGuardianService.DEFAULT_SCHEDULE_END),
        themeMode = prefs.getString(NetworkGuardianService.KEY_THEME_MODE, "dark") ?: "dark",
        dynamicColor = prefs.getBoolean(NetworkGuardianService.KEY_DYNAMIC_COLOR, false),
        probeMode =
            prefs.getString(NetworkGuardianService.KEY_PROBE_MODE, ProbeEngine.MODE_HTTPS)
                ?: ProbeEngine.MODE_HTTPS,
    )

private fun applyBackupBundle(
    context: Context,
    prefs: android.content.SharedPreferences,
    bundle: BackupBundle,
) {
    val settings = bundle.settings
    val wasAdBlockRunning = AdBlockEngine.isRunning(prefs)
    // VPN consent cannot be requested from a background import. Start right away when consent
    // already exists (or the tunnel is live); otherwise restore the toggle as off and surface the
    // consent error on the Shield tab.
    val adBlockHasConsent =
        wasAdBlockRunning || runCatching { VpnService.prepare(context) == null }.getOrDefault(false)
    val adBlockShouldRun = settings.adBlockEnabled && adBlockHasConsent
    prefs
        .edit()
        .putInt(NetworkGuardianService.KEY_INTERVAL, settings.intervalSeconds)
        .putString(NetworkGuardianService.KEY_TARGET, settings.targetUrl)
        .putString(NetworkGuardianService.KEY_MODE, settings.guardianMode)
        .putBoolean(NetworkGuardianService.KEY_MULTI_TARGET, settings.multiTarget)
        .putBoolean(NetworkGuardianService.KEY_ALERT_ENABLED, settings.alertEnabled)
        .putBoolean(NetworkGuardianService.KEY_ALERT_SOUND, settings.alertSound)
        .putBoolean(NetworkGuardianService.KEY_START_ON_BOOT, settings.startOnBoot)
        .putString(NetworkGuardianService.KEY_LANGUAGE, settings.language)
        .putString(NetworkGuardianService.KEY_CUSTOM_TARGETS, settings.customTargets)
        .putBoolean(NetworkGuardianService.KEY_PURE_BLACK, settings.pureBlack)
        .putBoolean(NetworkGuardianService.KEY_RECOVERY_ALERT, settings.recoveryAlert)
        .putBoolean(NetworkGuardianService.KEY_WIFI_ONLY, settings.wifiOnly)
        .putBoolean(NetworkGuardianService.KEY_PAUSE_METERED, settings.pauseMetered)
        .putBoolean(NetworkGuardianService.KEY_PAUSE_BATTERY_SAVER, settings.pauseBatterySaver)
        .putInt(NetworkGuardianService.KEY_PROBE_TIMEOUT_MS, settings.probeTimeoutMs)
        .putInt(NetworkGuardianService.KEY_LOG_RETENTION, settings.logRetention)
        .putBoolean(AdBlockController.KEY_ENABLED, adBlockShouldRun)
        .putString(AdBlockController.KEY_FILTER, AdBlockEngine.normaliseFilter(settings.adBlockFilter))
        .putString(AdBlockController.KEY_UPSTREAM, AdBlockEngine.normaliseUpstream(settings.adBlockUpstream))
        .putString(AdBlockController.KEY_ALLOWLIST, settings.adBlockAllowlist)
        .putString(AdBlockController.KEY_CUSTOM_BLOCKLIST, settings.adBlockCustomBlocklist)
        .putBoolean(NetworkGuardianService.KEY_SCHEDULE_ENABLED, settings.scheduleEnabled)
        .putInt(NetworkGuardianService.KEY_SCHEDULE_START, settings.scheduleStartMinutes)
        .putInt(NetworkGuardianService.KEY_SCHEDULE_END, settings.scheduleEndMinutes)
        .putString(NetworkGuardianService.KEY_THEME_MODE, settings.themeMode)
        .putBoolean(NetworkGuardianService.KEY_DYNAMIC_COLOR, settings.dynamicColor)
        .putString(NetworkGuardianService.KEY_PROBE_MODE, settings.probeMode)
        .apply()
    bundle.history?.let { history ->
        prefs.edit().putString(NetworkGuardianService.KEY_SESSION_HISTORY, history).apply()
    }
    bundle.logs?.let { logs ->
        prefs.edit().putString(NetworkGuardianService.KEY_LOGS, logs).apply()
    }
    if (adBlockShouldRun) {
        if (wasAdBlockRunning) {
            AdBlockController.reloadIfRunning(context)
        } else {
            AdBlockController.enable(context)
        }
    } else if (wasAdBlockRunning) {
        AdBlockController.disable(context)
    } else if (settings.adBlockEnabled) {
        prefs
            .edit()
            .putString(AdBlockController.KEY_LAST_ERROR, context.getString(R.string.adblock_error_consent))
            .apply()
    }
}

private fun openNotificationSettings(context: Context) {
    val intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    launchSettings(context, intent)
}

private fun openBatterySettings(context: Context) {
    launchSettings(context, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
}

private fun openReleaseUrl(
    context: Context,
    url: String,
) {
    val intent =
        Intent(
            Intent.ACTION_VIEW,
            Uri.parse(url.ifBlank { "https://github.com/sayyxf/NetKeeper/releases/latest" }),
        )
    runCatching { context.startActivity(intent) }
}

private fun launchSettings(
    context: Context,
    intent: Intent,
) {
    runCatching { context.startActivity(intent) }
        .onFailure {
            runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
        }
}
