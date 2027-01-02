package com.netoptimizer.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.netoptimizer.app.LocaleHelper
import com.netoptimizer.app.R
import com.netoptimizer.app.data.BackupSettings
import com.netoptimizer.app.data.SettingsBackup
import com.netoptimizer.app.service.NetworkGuardianService
import com.netoptimizer.app.service.PingerMath
import com.netoptimizer.app.util.normaliseHttpsUrl

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsPage(
    prefsVersion: Int,
    onReconnect: () -> Unit,
    onResetSession: () -> Unit,
) {
    val context = LocalContext.current
    val prefs =
        remember {
            context.getSharedPreferences(NetworkGuardianService.PREFS, Context.MODE_PRIVATE)
        }

    val exportFailedMessage = stringResource(R.string.toast_export_failed)
    val settingsExportedMessage = stringResource(R.string.toast_settings_exported)
    val targetSavedMessage = stringResource(R.string.toast_target_saved)
    val extraTargetsLimitMessage = stringResource(R.string.extra_targets_limit)
    val targetAddedMessage = stringResource(R.string.toast_target_added)
    val targetAlreadyAddedMessage = stringResource(R.string.toast_target_already_added)
    val exportFilename = stringResource(R.string.settings_export_filename)
    val historyClearedMessage = stringResource(R.string.toast_history_cleared)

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
    val extraTargets =
        remember(prefsVersion) {
            (prefs.getString(NetworkGuardianService.KEY_CUSTOM_TARGETS, "") ?: "")
                .lines()
                .mapNotNull { normaliseHttpsUrl(it) }
        }

    var custom by remember(prefsVersion) { mutableStateOf(target) }
    var customError by remember { mutableStateOf(false) }
    var extraInput by remember { mutableStateOf("") }
    var extraError by remember { mutableStateOf(false) }

    fun saveExtraTargets(list: List<String>) {
        prefs
            .edit()
            .putString(NetworkGuardianService.KEY_CUSTOM_TARGETS, list.joinToString("\n"))
            .apply()
    }

    val exportLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("text/plain"),
        ) { uri ->
            if (uri != null) {
                val backup =
                    SettingsBackup.encode(
                        BackupSettings(
                            intervalSeconds = prefs.getInt(NetworkGuardianService.KEY_INTERVAL, 15),
                            targetUrl =
                                prefs.getString(
                                    NetworkGuardianService.KEY_TARGET,
                                    NetworkGuardianService.DEFAULT_TARGET,
                                ) ?: NetworkGuardianService.DEFAULT_TARGET,
                            guardianMode =
                                prefs.getString(
                                    NetworkGuardianService.KEY_MODE,
                                    NetworkGuardianService.MODE_ADAPTIVE,
                                ) ?: NetworkGuardianService.MODE_ADAPTIVE,
                            multiTarget = prefs.getBoolean(NetworkGuardianService.KEY_MULTI_TARGET, true),
                            alertEnabled = prefs.getBoolean(NetworkGuardianService.KEY_ALERT_ENABLED, true),
                            alertSound = prefs.getBoolean(NetworkGuardianService.KEY_ALERT_SOUND, true),
                            startOnBoot = prefs.getBoolean(NetworkGuardianService.KEY_START_ON_BOOT, false),
                            language =
                                prefs.getString(NetworkGuardianService.KEY_LANGUAGE, LocaleHelper.SYSTEM)
                                    ?: LocaleHelper.SYSTEM,
                            customTargets = prefs.getString(NetworkGuardianService.KEY_CUSTOM_TARGETS, "") ?: "",
                            pureBlack = prefs.getBoolean(NetworkGuardianService.KEY_PURE_BLACK, false),
                        ),
                    )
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
                val decoded = raw?.let { SettingsBackup.decode(it) }
                if (decoded == null) {
                    Toast.makeText(context, R.string.toast_import_failed, Toast.LENGTH_SHORT).show()
                } else {
                    prefs
                        .edit()
                        .putInt(NetworkGuardianService.KEY_INTERVAL, decoded.intervalSeconds)
                        .putString(NetworkGuardianService.KEY_TARGET, decoded.targetUrl)
                        .putString(NetworkGuardianService.KEY_MODE, decoded.guardianMode)
                        .putBoolean(NetworkGuardianService.KEY_MULTI_TARGET, decoded.multiTarget)
                        .putBoolean(NetworkGuardianService.KEY_ALERT_ENABLED, decoded.alertEnabled)
                        .putBoolean(NetworkGuardianService.KEY_ALERT_SOUND, decoded.alertSound)
                        .putBoolean(NetworkGuardianService.KEY_START_ON_BOOT, decoded.startOnBoot)
                        .putString(NetworkGuardianService.KEY_LANGUAGE, decoded.language)
                        .putString(NetworkGuardianService.KEY_CUSTOM_TARGETS, decoded.customTargets)
                        .putBoolean(NetworkGuardianService.KEY_PURE_BLACK, decoded.pureBlack)
                        .apply()
                    Toast.makeText(context, R.string.toast_settings_imported, Toast.LENGTH_SHORT).show()
                }
            }
        }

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
                        onClick = {
                            prefs.edit().putString(NetworkGuardianService.KEY_TARGET, url).apply()
                        },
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
                                prefs
                                    .edit()
                                    .putString(NetworkGuardianService.KEY_TARGET, normalised)
                                    .apply()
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Switch(
                    checked = multiTarget,
                    onCheckedChange = { checked ->
                        prefs.edit().putBoolean(NetworkGuardianService.KEY_MULTI_TARGET, checked).apply()
                    },
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.multi_target))
            }
        }

        Spacer(Modifier.height(16.dp))

        SettingSection(
            title = stringResource(R.string.reliability_title),
            description = stringResource(R.string.reliability_desc),
        ) {
            val notificationsEnabled = rememberNotificationsEnabled()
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
                label = stringResource(R.string.start_on_boot_toggle),
                checked = startOnBoot,
                onCheckedChange = { checked ->
                    prefs.edit().putBoolean(NetworkGuardianService.KEY_START_ON_BOOT, checked).apply()
                },
            )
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
                OutlinedButton(onClick = onResetSession) {
                    Text(stringResource(R.string.btn_reset_session))
                }
                OutlinedButton(onClick = { openReleasesPage(context) }) {
                    Text(stringResource(R.string.btn_check_updates))
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        SettingSection(
            title = stringResource(R.string.backup_title),
            description = stringResource(R.string.backup_desc),
        ) {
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
                TextButton(
                    onClick = {
                        prefs.edit().remove(NetworkGuardianService.KEY_SESSION_HISTORY).apply()
                        Toast
                            .makeText(
                                context,
                                historyClearedMessage,
                                Toast.LENGTH_SHORT,
                            ).show()
                    },
                ) {
                    Text(stringResource(R.string.btn_clear_history))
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
            ToggleRow(
                label = stringResource(R.string.pure_black),
                checked = pureBlack,
                onCheckedChange = { checked ->
                    prefs.edit().putBoolean(NetworkGuardianService.KEY_PURE_BLACK, checked).apply()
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
        Switch(checked = checked, onCheckedChange = onCheckedChange)
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium)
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
    val intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    launchSettings(context, intent)
}

private fun openBatterySettings(context: Context) {
    launchSettings(context, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
}

private fun openReleasesPage(context: Context) {
    val intent =
        Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://github.com/sayyxf/NetKeeper/releases/latest"),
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
