package com.netoptimizer.app.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.netoptimizer.app.R
import com.netoptimizer.app.data.SessionHistory
import com.netoptimizer.app.data.SessionSummary
import com.netoptimizer.app.util.formatDuration
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HistoryPage(
    sessions: List<SessionSummary>,
    onClear: () -> Unit,
) {
    val context = LocalContext.current
    val currentSessions by rememberUpdatedState(sessions)
    val exportFailedMessage = stringResource(R.string.toast_export_failed)
    val historyExportedMessage = stringResource(R.string.toast_history_exported)
    val exportFilename = stringResource(R.string.history_export_filename)

    val exportLauncher =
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
                    onClick = {
                        exportLauncher.launch(exportFilename)
                    },
                ) {
                    Text(stringResource(R.string.history_export))
                }
                TextButton(onClick = onClear) {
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
                    }
                }
            }
        }
    }
}
