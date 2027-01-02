package com.netoptimizer.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.netoptimizer.app.R
import com.netoptimizer.app.data.LogCategory
import com.netoptimizer.app.data.LogParser

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LogsPage(
    logs: String,
    onClear: () -> Unit,
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(LogCategory.ALL) }
    var showClearDialog by remember { mutableStateOf(false) }
    val filtered = remember(logs, query, category) { LogParser.filter(logs, query, category) }
    val filteredText = remember(filtered) { filtered.joinToString("\n") { it.raw } }
    val currentFilteredText by rememberUpdatedState(filteredText)
    val exportFailedMessage = stringResource(R.string.toast_export_failed)
    val logsExportedMessage = stringResource(R.string.toast_logs_exported)
    val exportFilename = stringResource(R.string.export_logs_filename)

    val exportLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("text/plain"),
        ) { uri ->
            if (uri != null) {
                val ok =
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(currentFilteredText.toByteArray())
                        } ?: error("No output stream")
                    }.isSuccess
                Toast
                    .makeText(
                        context,
                        if (ok) logsExportedMessage else exportFailedMessage,
                        Toast.LENGTH_SHORT,
                    ).show()
            }
        }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(20.dp),
    ) {
        Brand()
        Spacer(Modifier.height(18.dp))
        Text(
            text = stringResource(R.string.logs_title),
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.headlineSmall,
        )
        if (logs.isNotBlank()) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TextButton(onClick = { shareLogs(context, filteredText.ifBlank { logs }) }) {
                    Text(stringResource(R.string.action_share))
                }
                TextButton(onClick = { copyLogs(context, filteredText.ifBlank { logs }) }) {
                    Text(stringResource(R.string.action_copy))
                }
                TextButton(onClick = { exportLauncher.launch(exportFilename) }) {
                    Text(stringResource(R.string.action_export))
                }
                TextButton(onClick = { showClearDialog = true }) {
                    Text(stringResource(R.string.action_clear))
                }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.logs_search_hint)) },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null)
                },
                singleLine = true,
            )
            FlowRow(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf(
                    LogCategory.ALL to R.string.logs_filter_all,
                    LogCategory.PROBES to R.string.logs_filter_probes,
                    LogCategory.NETWORK to R.string.logs_filter_network,
                    LogCategory.EVENTS to R.string.logs_filter_events,
                ).forEach { (value, labelRes) ->
                    FilterChip(
                        selected = category == value,
                        onClick = { category = value },
                        label = { Text(stringResource(labelRes)) },
                    )
                }
            }
        }

        when {
            logs.isBlank() -> {
                Text(
                    text = stringResource(R.string.logs_empty),
                    modifier = Modifier.padding(vertical = 30.dp),
                    color = TextMuted,
                )
            }
            filtered.isEmpty() -> {
                Text(
                    text = stringResource(R.string.logs_no_match),
                    modifier = Modifier.padding(vertical = 20.dp),
                    color = TextMuted,
                )
            }
            else -> {
                LazyColumn(
                    modifier =
                        Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(filtered) { entry ->
                        Card(
                            colors =
                                CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                        ) {
                            Text(
                                text = entry.raw,
                                modifier = Modifier.padding(14.dp),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
        }
    }
    if (showClearDialog) {
        ConfirmDialog(
            title = stringResource(R.string.logs_clear_title),
            message = stringResource(R.string.logs_clear_message),
            confirmLabel = stringResource(R.string.action_clear),
            onConfirm = onClear,
            onDismiss = { showClearDialog = false },
        )
    }
}

private fun shareLogs(
    context: Context,
    logs: String,
) {
    val intent =
        Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.share_logs_subject))
            putExtra(Intent.EXTRA_TEXT, logs)
        }
    runCatching {
        context.startActivity(
            Intent.createChooser(intent, context.getString(R.string.share_logs_chooser)),
        )
    }
}

private fun copyLogs(
    context: Context,
    logs: String,
) {
    runCatching {
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard?.setPrimaryClip(ClipData.newPlainText("NetKeeper logs", logs))
        Toast.makeText(context, context.getString(R.string.toast_logs_copied), Toast.LENGTH_SHORT).show()
    }
}
