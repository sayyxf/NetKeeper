package com.netoptimizer.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netoptimizer.app.R
import java.util.Locale

internal val CardContainer = Color(0xB8172230)
internal val CardBorder = Color(0x337DE7FF)
internal val Accent = Color(0xFF7DE7FF)
internal val TextMuted = Color(0xFFAAB8C8)
internal val GoodGreen = Color(0xFF9FE6B0)
internal val WarnOrange = Color(0xFFFFB86B)
internal val WarnRed = Color(0xFFFF8A80)

@Composable
internal fun GlassCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
    ) {
        Column(Modifier.padding(18.dp)) {
            content()
        }
    }
}

@Composable
internal fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm()
                    onDismiss()
                },
            ) {
                Text(confirmLabel, color = WarnRed)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
internal fun SettingSection(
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
            color = TextMuted,
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            content()
        }
    }
}

@Composable
internal fun Brand() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            painter = painterResource(R.drawable.ic_s_monogram),
            contentDescription = null,
            modifier = Modifier.size(38.dp),
            tint = Accent,
        )
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                text = stringResource(R.string.app_name).uppercase(Locale.ROOT),
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp,
            )
            Text(
                text = stringResource(R.string.brand_tagline),
                color = TextMuted,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
internal fun RowScope.Metric(
    label: String,
    value: String,
) {
    Column(Modifier.weight(1f)) {
        Text(
            text = label,
            color = TextMuted,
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
internal fun RowScope.InfoCard(
    title: String,
    value: String,
    icon: ImageVector,
) {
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
                color = TextMuted,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
internal fun LatencySparkline(
    samples: List<Long>,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val lineColor = Accent
    val fillColor = Accent
    Canvas(modifier.semantics { this.contentDescription = contentDescription }) {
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
            brush =
                Brush.verticalGradient(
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
