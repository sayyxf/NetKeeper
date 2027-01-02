package com.netoptimizer.app.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.netoptimizer.app.R
import com.netoptimizer.app.data.HomeSnapshot
import com.netoptimizer.app.service.PingerMath
import com.netoptimizer.app.util.failureReasonLabel
import com.netoptimizer.app.util.formatBytes
import com.netoptimizer.app.util.formatDuration
import com.netoptimizer.app.util.hostOf
import com.netoptimizer.app.util.intOrDash
import com.netoptimizer.app.util.networkKindLabel
import com.netoptimizer.app.util.networkStateLabel
import com.netoptimizer.app.util.pauseReasonLabelRes
import com.netoptimizer.app.util.primaryStatusLabel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun HomePage(
    enabled: Boolean,
    snapshot: HomeSnapshot,
    now: Long,
    onToggle: (Boolean) -> Unit,
    openSettings: () -> Unit,
) {
    val context = LocalContext.current
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 0.82f,
        targetValue = 1f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(1400),
                repeatMode = RepeatMode.Reverse,
            ),
        label = "pulse",
    )

    val status = snapshot.status
    val score = snapshot.score
    val total = snapshot.total
    val dash = stringResource(R.string.value_dash)
    val keepAliveToggleDescription = stringResource(R.string.cd_keepalive_toggle)
    val latencyText = if (snapshot.latency.isBlank()) dash else stringResource(R.string.latency_ms, snapshot.latency)
    val headline = stringResource(mascotHeadlineRes(status, score))
    val baseSubtitle = stringResource(mascotSubtitleRes(status, score))
    val mascotDescription = stringResource(R.string.cd_network_mascot, headline)
    val mascotTapLabel = stringResource(R.string.cd_mascot_tap)
    var mascotTapCount by rememberSaveable { mutableIntStateOf(0) }
    var mascotReaction by rememberSaveable { mutableStateOf(MascotReaction.NONE) }
    var mascotReactionNonce by remember { mutableIntStateOf(0) }
    var showEasterEgg by rememberSaveable { mutableStateOf(false) }
    val reactionMessageRes = mascotReactionMessageRes(mascotReaction)
    val subtitle = if (reactionMessageRes != null) stringResource(reactionMessageRes) else baseSubtitle
    val statusText =
        if (status == "READY") {
            stringResource(R.string.session_no_data)
        } else {
            statusLabelRes(status)?.let { stringResource(it) } ?: status
        }
    val statusColor =
        when (status) {
            PingerMath.STATUS_OUTAGE -> WarnRed
            PingerMath.STATUS_UNSTABLE,
            PingerMath.STATUS_RECOVERING,
            PingerMath.STATUS_DEGRADED,
            -> WarnOrange
            PingerMath.STATUS_CONNECTED -> GoodGreen
            else -> Color.Unspecified
        }
    val outageActive = enabled && status == PingerMath.STATUS_OUTAGE
    val outageRemainingMs =
        if (outageActive) {
            PingerMath.outageHoldRemainingMs(snapshot.outageStartedAt, now)
        } else {
            0L
        }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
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
                    contentDescription = stringResource(R.string.cd_open_settings),
                    tint = TextMuted,
                )
            }
        }

        Text(
            text = stringResource(R.string.home_headline),
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.headlineMedium,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NetworkMascot(
                status = status,
                score = score,
                total = total,
                contentDescription = mascotDescription,
                reaction = mascotReaction,
                reactionNonce = mascotReactionNonce,
                onTap = {
                    val result = mascotTap(mascotTapCount)
                    mascotTapCount = result.nextTapCount
                    mascotReaction = result.reaction
                    mascotReactionNonce++
                    if (result.easterEgg) showEasterEgg = true
                },
                onTapLabel = mascotTapLabel,
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = headline,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = subtitle,
                    color = TextMuted,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier =
                        Modifier
                            .size(68.dp)
                            .alpha(if (enabled) pulse else 1f)
                            .clip(RoundedCornerShape(22.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Accent.copy(alpha = 0.35f),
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
                        text =
                            stringResource(
                                if (enabled) R.string.keepalive_active else R.string.keepalive_inactive,
                            ),
                        color = if (enabled) Accent else TextMuted,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text =
                            stringResource(
                                when {
                                    !enabled -> R.string.keepalive_inactive_sub
                                    outageActive -> R.string.keepalive_outage_sub
                                    else -> R.string.keepalive_active_sub
                                },
                            ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggle,
                    modifier =
                        Modifier.semantics {
                            contentDescription = keepAliveToggleDescription
                        },
                )
            }
        }

        GlassCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.session_title),
                        color = Accent,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        text = stringResource(R.string.session_reachability),
                        color = TextMuted,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                Text(
                    text = statusText,
                    color = statusColor,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.titleLarge,
                )
                if (enabled && snapshot.pauseReason.isNotBlank()) {
                    Text(
                        text =
                            stringResource(
                                R.string.home_paused_format,
                                stringResource(pauseReasonLabelRes(snapshot.pauseReason)),
                            ),
                        color = WarnOrange,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (outageActive) {
                    Text(
                        text =
                            if (outageRemainingMs > 0L) {
                                stringResource(
                                    R.string.outage_guard_active,
                                    formatDuration(outageRemainingMs / 1000L),
                                )
                            } else {
                                stringResource(R.string.outage_guard_extended)
                            },
                        color = WarnOrange,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else if (enabled && snapshot.lastOutageMs > 0L) {
                    Text(
                        text =
                            stringResource(
                                R.string.outage_last_recovered,
                                formatDuration(snapshot.lastOutageMs / 1000L),
                            ),
                        color = TextMuted,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                if (snapshot.outageCount > 0) {
                    Text(
                        text =
                            stringResource(
                                R.string.home_outage_summary,
                                snapshot.outageCount,
                                formatDuration(snapshot.outageTotalMs / 1000L),
                            ),
                        color = TextMuted,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                Text(
                    text =
                        stringResource(
                            R.string.session_summary,
                            networkKindLabel(context, snapshot.networkKind),
                            networkStateLabel(context, snapshot.networkState),
                            if (total == 0) dash else score.toString(),
                        ),
                    color = TextMuted,
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text =
                        stringResource(
                            R.string.session_meta,
                            primaryStatusLabel(context, snapshot.primaryStatus),
                            if (total == 0) dash else "${snapshot.sessionLoss}%",
                        ),
                    color = TextMuted,
                    style = MaterialTheme.typography.labelSmall,
                )
                if (!outageActive && snapshot.lastFailureReason.isNotBlank()) {
                    Text(
                        text =
                            stringResource(
                                R.string.home_failure_reason,
                                failureReasonLabel(context, snapshot.lastFailureReason),
                            ),
                        color = WarnOrange,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                if (snapshot.captivePortal) {
                    Text(
                        text = stringResource(R.string.captive_portal_warning),
                        color = WarnOrange,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (enabled && snapshot.sessionStartedAt > 0L) {
                    val runningFor = formatDuration(((now - snapshot.sessionStartedAt) / 1000L).coerceAtLeast(0L))
                    val nextIn = formatDuration(((snapshot.nextProbeAt - now) / 1000L).coerceAtLeast(0L))
                    Text(
                        text = stringResource(R.string.session_running_for, runningFor, nextIn),
                        color = TextMuted,
                        style = MaterialTheme.typography.labelSmall,
                    )
                    if (snapshot.lastProbeAt > 0L) {
                        val age = formatDuration(((now - snapshot.lastProbeAt) / 1000L).coerceAtLeast(0L))
                        Text(
                            text = stringResource(R.string.session_last_probe, age),
                            color = TextMuted,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Metric(stringResource(R.string.metric_latency), latencyText)
                    Metric(stringResource(R.string.metric_loss), if (total == 0) dash else "${snapshot.loss}%")
                    Metric(stringResource(R.string.metric_jitter), if (total < 2) dash else "${snapshot.jitter} ms")
                }
                if (snapshot.dnsMs >= 0 || snapshot.tcpMs >= 0 || snapshot.tlsMs >= 0 || snapshot.ttfbMs >= 0) {
                    Text(
                        text =
                            stringResource(
                                R.string.breakdown_line,
                                intOrDash(snapshot.dnsMs),
                                intOrDash(snapshot.tcpMs),
                                intOrDash(snapshot.tlsMs),
                                intOrDash(snapshot.ttfbMs),
                            ),
                        color = TextMuted,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                if (snapshot.latencySamples.size >= 2) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.latency_trend_label, snapshot.latencySamples.size),
                            color = TextMuted,
                            style = MaterialTheme.typography.labelSmall,
                        )
                        LatencySparkline(
                            samples = snapshot.latencySamples,
                            contentDescription =
                                stringResource(
                                    R.string.cd_latency_trend,
                                    snapshot.latencySamples.size,
                                ),
                            modifier =
                                Modifier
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
                title = stringResource(R.string.card_target),
                value = hostOf(snapshot.targetUrl).take(24),
                icon = Icons.Rounded.Language,
            )
            InfoCard(
                title = stringResource(R.string.card_method),
                value = snapshot.method,
                icon = Icons.Rounded.DataUsage,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            InfoCard(
                title = stringResource(R.string.card_response_bytes),
                value = formatBytes(snapshot.responseBytes),
                icon = Icons.Rounded.DataUsage,
            )
            InfoCard(
                title = stringResource(R.string.card_samples),
                value = total.toString(),
                icon = Icons.Rounded.Analytics,
            )
        }

        if (snapshot.targetResults.isNotEmpty()) {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.target_checks_title),
                        color = Accent,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    snapshot.targetResults.forEach { result ->
                        val okText =
                            stringResource(
                                if (result.ok) R.string.target_result_ok else R.string.target_result_fail,
                            )
                        val latency =
                            result.latencyMs?.let {
                                stringResource(R.string.latency_ms, it.toString())
                            } ?: dash
                        val text =
                            if (!result.ok && result.failureReason.isNotBlank()) {
                                stringResource(
                                    R.string.target_result_fail_reason_format,
                                    hostOf(result.url),
                                    failureReasonLabel(context, result.failureReason),
                                )
                            } else {
                                stringResource(
                                    R.string.target_result_format,
                                    hostOf(result.url),
                                    okText,
                                    latency,
                                )
                            }
                        Text(
                            text = text,
                            color = if (result.ok) GoodGreen else WarnOrange,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }

        if (snapshot.recentSessions.isNotEmpty()) {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.recent_sessions_title),
                        color = Accent,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    snapshot.recentSessions.forEach { session ->
                        val date =
                            remember(session.startedAt) {
                                SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(session.startedAt))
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

        Text(
            text = stringResource(R.string.home_response_note),
            color = TextMuted,
            style = MaterialTheme.typography.labelSmall,
        )
    }

    if (showEasterEgg) {
        val dismissEasterEgg = {
            showEasterEgg = false
            if (mascotReaction == MascotReaction.FOUNDER) {
                mascotReaction = MascotReaction.NONE
            }
        }
        AlertDialog(
            onDismissRequest = dismissEasterEgg,
            title = { Text(stringResource(R.string.mascot_easter_egg_title)) },
            text = { Text(stringResource(R.string.mascot_easter_egg_message)) },
            confirmButton = {
                TextButton(onClick = dismissEasterEgg) {
                    Text(stringResource(R.string.mascot_easter_egg_ok))
                }
            },
        )
    }
}
