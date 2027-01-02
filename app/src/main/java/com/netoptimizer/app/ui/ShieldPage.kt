package com.netoptimizer.app.ui

import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.netoptimizer.app.R
import com.netoptimizer.app.adblock.AdBlockController
import com.netoptimizer.app.adblock.AdBlockEngine
import com.netoptimizer.app.service.NetworkGuardianService

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ShieldPage(
    prefsVersion: Int,
    now: Long,
    onToggle: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val prefs =
        remember {
            context.getSharedPreferences(NetworkGuardianService.PREFS, Context.MODE_PRIVATE)
        }
    val enabled = remember(prefsVersion) { prefs.getBoolean(AdBlockController.KEY_ENABLED, false) }
    val running = remember(prefsVersion, now) { AdBlockEngine.isRunning(prefs, now) }
    val filter =
        remember(prefsVersion) {
            AdBlockEngine.normaliseFilter(prefs.getString(AdBlockController.KEY_FILTER, "") ?: "")
        }
    val upstream =
        remember(prefsVersion) {
            AdBlockEngine.normaliseUpstream(prefs.getString(AdBlockController.KEY_UPSTREAM, "") ?: "")
        }
    val blocked = remember(prefsVersion) { prefs.getLong(AdBlockController.KEY_BLOCKED, 0L) }
    val allowed = remember(prefsVersion) { prefs.getLong(AdBlockController.KEY_ALLOWED, 0L) }
    val total = remember(prefsVersion) { prefs.getLong(AdBlockController.KEY_TOTAL, 0L) }
    val lastError = remember(prefsVersion) { prefs.getString(AdBlockController.KEY_LAST_ERROR, "") ?: "" }
    val recent =
        remember(prefsVersion) {
            (prefs.getString(AdBlockController.KEY_RECENT, "") ?: "")
                .lines()
                .filter { it.isNotBlank() }
        }

    // Drafts are intentionally not keyed on prefsVersion: the service writes stats frequently and
    // must not wipe text the user is typing. They reset when the page is re-entered.
    var allowlistDraft by remember {
        mutableStateOf(prefs.getString(AdBlockController.KEY_ALLOWLIST, "") ?: "")
    }
    var customDraft by remember {
        mutableStateOf(prefs.getString(AdBlockController.KEY_CUSTOM_BLOCKLIST, "") ?: "")
    }
    var showResetDialog by remember { mutableStateOf(false) }
    val rulesSavedMessage = stringResource(R.string.adblock_rules_saved)
    val filterLabel =
        stringResource(
            if (filter == AdBlockEngine.FILTER_STRICT) R.string.adblock_filter_strict else R.string.adblock_filter_standard,
        )
    val statusText =
        when {
            running -> stringResource(R.string.adblock_status_on, filterLabel)
            enabled -> stringResource(R.string.adblock_status_starting)
            else -> stringResource(R.string.adblock_status_off)
        }
    val statusColor =
        when {
            running -> GoodGreen
            enabled -> WarnOrange
            else -> TextMuted
        }
    val toggleDescription = stringResource(R.string.adblock_toggle)

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Brand()
        Spacer(Modifier.height(2.dp))
        Text(
            text = stringResource(R.string.adblock_title),
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(
            text = stringResource(R.string.adblock_desc),
            color = TextMuted,
            style = MaterialTheme.typography.bodySmall,
        )

        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = statusText,
                        color = statusColor,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text =
                            if (enabled) {
                                stringResource(R.string.adblock_toggle_on_help)
                            } else {
                                stringResource(R.string.adblock_toggle_off_help)
                            },
                        color = TextMuted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggle,
                    modifier = Modifier.semantics { contentDescription = toggleDescription },
                )
            }
            if (lastError.isNotBlank()) {
                Text(
                    text = stringResource(R.string.adblock_error_format, lastError),
                    color = WarnOrange,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Metric(stringResource(R.string.adblock_stat_blocked), blocked.toString())
                Metric(stringResource(R.string.adblock_stat_allowed), allowed.toString())
                Metric(stringResource(R.string.adblock_stat_queries), total.toString())
            }
        }

        SettingSection(
            title = stringResource(R.string.adblock_filter_title),
            description = stringResource(R.string.adblock_filter_desc),
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf(
                    AdBlockEngine.FILTER_STANDARD to R.string.adblock_filter_standard,
                    AdBlockEngine.FILTER_STRICT to R.string.adblock_filter_strict,
                ).forEach { (value, labelRes) ->
                    FilterChip(
                        selected = filter == value,
                        onClick = {
                            AdBlockController.saveConfig(context, value, upstream, allowlistDraft, customDraft)
                        },
                        label = { Text(stringResource(labelRes)) },
                    )
                }
            }
            Text(
                text = stringResource(R.string.adblock_upstream_label),
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.bodyMedium,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf(
                    AdBlockController.UPSTREAM_CLOUDFLARE to R.string.adblock_upstream_cloudflare,
                    AdBlockController.UPSTREAM_GOOGLE to R.string.adblock_upstream_google,
                    AdBlockController.UPSTREAM_QUAD9 to R.string.adblock_upstream_quad9,
                ).forEach { (value, labelRes) ->
                    FilterChip(
                        selected = upstream == value,
                        onClick = {
                            AdBlockController.saveConfig(context, filter, value, allowlistDraft, customDraft)
                        },
                        label = { Text(stringResource(labelRes)) },
                    )
                }
            }
            Text(
                text = stringResource(R.string.adblock_note),
                color = TextMuted,
                style = MaterialTheme.typography.labelSmall,
            )
        }

        SettingSection(
            title = stringResource(R.string.adblock_rules_title),
            description = stringResource(R.string.adblock_rules_desc),
        ) {
            OutlinedTextField(
                value = allowlistDraft,
                onValueChange = { allowlistDraft = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.adblock_allowlist_label)) },
                supportingText = { Text(stringResource(R.string.adblock_allowlist_help)) },
                minLines = 2,
                maxLines = 4,
            )
            OutlinedTextField(
                value = customDraft,
                onValueChange = { customDraft = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.adblock_custom_label)) },
                supportingText = { Text(stringResource(R.string.adblock_custom_help)) },
                minLines = 2,
                maxLines = 4,
            )
            OutlinedButton(
                onClick = {
                    AdBlockController.saveConfig(context, filter, upstream, allowlistDraft, customDraft)
                    Toast.makeText(context, rulesSavedMessage, Toast.LENGTH_SHORT).show()
                },
            ) {
                Text(stringResource(R.string.adblock_save_rules))
            }
        }

        GlassCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.adblock_recent_title),
                        color = Accent,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    TextButton(onClick = { showResetDialog = true }) {
                        Text(stringResource(R.string.adblock_reset_stats))
                    }
                }
                if (recent.isEmpty()) {
                    Text(
                        text = stringResource(R.string.adblock_recent_empty),
                        color = TextMuted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else {
                    recent.forEach { entry ->
                        Text(
                            text = entry,
                            color = TextMuted,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }

    if (showResetDialog) {
        ConfirmDialog(
            title = stringResource(R.string.adblock_reset_title),
            message = stringResource(R.string.adblock_reset_message),
            confirmLabel = stringResource(R.string.action_reset),
            onConfirm = { AdBlockController.resetStats(context) },
            onDismiss = { showResetDialog = false },
        )
    }
}
