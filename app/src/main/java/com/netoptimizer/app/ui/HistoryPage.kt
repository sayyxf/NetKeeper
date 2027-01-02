package com.netoptimizer.app.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.netoptimizer.app.R
import com.netoptimizer.app.data.HealthBucket
import com.netoptimizer.app.data.HealthStats
import com.netoptimizer.app.data.HealthWindow
import com.netoptimizer.app.data.SessionHistory
import com.netoptimizer.app.data.SessionSummary
import com.netoptimizer.app.util.formatDuration
import com.netoptimizer.app.util.historyNetworkKindLabel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HistoryPage(
    sessions: List<SessionSummary>,
    onClear: () -> Unit,
    health: List<HealthBucket> = emptyList(),
    now: Long = System.currentTimeMillis(),
) {
    val context = LocalContext.current
    val currentSessions by rememberUpdatedState(sessions)
    val exportFailedMessage = stringResource(R.string.toast_export_failed)
    val historyExportedMessage = stringResource(R.string.toast_history_exported)
    val exportFilename = stringResource(R.string.history_export_filename)
    val exportJsonFilename = stringResource(R.string.history_export_filename_json)

    val csvLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("text/csv"),
        ) { uri ->
            if (uri != null) {
                val ok =
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(SessionHistory.toCsv(currentSessions).toByteArray())
                        } ?: error("No output stream")
                    }.isSuccess
                Toast
                    .makeText(
                        context,
                        if (ok) historyExportedMessage else exportFailedMessage,
                        Toast.LENGTH_SHORT,
                    ).show()
            }
        }

    val jsonLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/json"),
        ) { uri ->
            if (uri != null) {
                val ok =
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(SessionHistory.toJson(currentSessions).toByteArray())
                        } ?: error("No output stream")
                    }.isSuccess
                Toast
                    .makeText(
                        context,
                        if (ok) historyExportedMessage else exportFailedMessage,
                        Toast.LENGTH_SHORT,
                    ).show()
            }
        }

    var showClearDialog by remember { mutableStateOf(false) }
    val dayWindow = remember(health, now) { HealthStats.summarize(health, now, HealthStats.DAY_MS) }
    val weekWindow = remember(health, now) { HealthStats.summarize(health, now, HealthStats.WEEK_MS) }
    val series = remember(health, now) { HealthStats.hourlySeries(health, now, 24) }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Brand()
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.history_title),
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(
            text = stringResource(R.string.history_desc),
            color = TextMuted,
            style = MaterialTheme.typography.bodySmall,
        )

        GlassCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.history_health_title),
                    color = Accent,
                    style = MaterialTheme.typography.labelLarge,
                )
                if (dayWindow.probeCount == 0 && weekWindow.probeCount == 0) {
                    Text(
                        text = stringResource(R.string.history_no_data),
                        color = TextMuted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else {
                    HealthWindowRow(
                        label = stringResource(R.string.history_window_24h),
                        window = dayWindow,
                    )
                    HealthWindowRow(
                        label = stringResource(R.string.history_window_7d),
                        window = weekWindow,
                    )
                }
                Text(
                    text = stringResource(R.string.history_chart_label),
                    color = TextMuted,
                    style = MaterialTheme.typography.labelSmall,
                )
                HourlyHealthChart(
                    series = series,
                    contentDescription = stringResource(R.string.history_chart_cd),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(72.dp),
                )
            }
        }

        if (sessions.isEmpty()) {
            GlassCard {
                Text(
                    text = stringResource(R.string.history_empty),
                    color = TextMuted,
                )
            }
        } else {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { csvLauncher.launch(exportFilename) },
                ) {
                    Text(stringResource(R.string.history_export))
                }
                OutlinedButton(
                    onClick = { jsonLauncher.launch(exportJsonFilename) },
                ) {
                    Text(stringResource(R.string.history_export_json))
                }
                TextButton(onClick = { showClearDialog = true }) {
                    Text(stringResource(R.string.action_clear))
                }
            }
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.history_header),
                        color = Accent,
                        style = MaterialTheme.typography.labelMedium,
                    )
                    sessions.forEach { session ->
                        val date =
                            remember(session.startedAt) {
                                SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                                    .format(Date(session.startedAt))
                            }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text =
                                    stringResource(
                                        R.string.session_history_item,
                                        date,
                                        formatDuration(session.durationSeconds),
                                        session.totalProbes,
                                        session.averageLatencyMs,
                                        session.lossPercent,
                                        session.score,
                                    ),
                                color = TextMuted,
                                style = MaterialTheme.typography.bodySmall,
                            )
                            val kind = historyNetworkKindLabel(context, session.networkKind)
                            val meta =
                                stringResource(
                                    if (session.interrupted) {
                                        R.string.history_meta_interrupted
                                    } else {
                                        R.string.history_meta_format
                                    },
                                    kind,
                                    session.outageCount,
                                    formatDuration(session.outageDurationSeconds),
                                )
                            Text(
                                text = meta,
                                color = TextMuted,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        ConfirmDialog(
            title = stringResource(R.string.history_clear_title),
            message = stringResource(R.string.history_clear_message),
            confirmLabel = stringResource(R.string.action_clear),
            onConfirm = onClear,
            onDismiss = { showClearDialog = false },
        )
    }
}

@Composable
private fun HealthWindowRow(
    label: String,
    window: HealthWindow,
) {
    val dash = stringResource(R.string.value_dash)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            color = TextMuted,
            style = MaterialTheme.typography.labelSmall,
        )
        Text(
            text =
                stringResource(
                    R.string.history_uptime,
                    window.uptimePercent ?: 0,
                ),
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text =
                stringResource(
                    R.string.history_latency_p,
                    window.p50LatencyMs?.toString() ?: dash,
                    window.p95LatencyMs?.toString() ?: dash,
                ),
            color = TextMuted,
            style = MaterialTheme.typography.bodySmall,
        )
        Text(
            text =
                stringResource(
                    R.string.history_outages,
                    window.outageCount,
                    formatDuration(window.outageSeconds),
                ),
            color = TextMuted,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun HourlyHealthChart(
    series: List<HealthBucket?>,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val emptyColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    val maxProbes = (series.maxOfOrNull { it?.probes ?: 0 } ?: 0).coerceAtLeast(1)
    Canvas(modifier = modifier.semantics { this.contentDescription = contentDescription }) {
        if (series.isEmpty()) return@Canvas
        val slot = size.width / series.size
        val barWidth = (slot * 0.68f).coerceAtLeast(1f)
        val radius = CornerRadius(barWidth / 2f, barWidth / 2f)
        series.forEachIndexed { index, bucket ->
            val x = index * slot + (slot - barWidth) / 2f
            if (bucket == null || bucket.probes == 0) {
                val baseline = 2.dp.toPx()
                drawRoundRect(
                    color = emptyColor,
                    topLeft = Offset(x, size.height - baseline),
                    size = Size(barWidth, baseline),
                    cornerRadius = radius,
                )
            } else {
                val fraction = bucket.probes.toFloat() / maxProbes.toFloat()
                val height = (fraction * (size.height - 4f)).coerceAtLeast(4f)
                val color =
                    when {
                        bucket.success >= bucket.probes -> GoodGreen
                        bucket.success == 0 -> WarnRed
                        else -> WarnOrange
                    }
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x, size.height - height),
                    size = Size(barWidth, height),
                    cornerRadius = radius,
                )
            }
        }
    }
}
