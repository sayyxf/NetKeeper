package com.netoptimizer.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.netoptimizer.app.R
import kotlin.math.cos
import kotlin.math.sin

internal enum class MascotMood {
    READY,
    HAPPY,
    CALM,
    TIRED,
    WORRIED,
    DETERMINED,
    PROTECTED,
}

internal fun mascotMood(
    status: String,
    score: Int,
    total: Int,
): MascotMood =
    when {
        status == "OUTAGE" -> MascotMood.PROTECTED
        status == "RECOVERING" -> MascotMood.DETERMINED
        status == "UNSTABLE" -> MascotMood.WORRIED
        status == "DEGRADED" -> MascotMood.TIRED
        status == "READY" || total <= 0 -> MascotMood.READY
        score >= 85 -> MascotMood.HAPPY
        else -> MascotMood.CALM
    }

private fun moodColor(mood: MascotMood): Color =
    when (mood) {
        MascotMood.READY -> Color(0xFF7DE7FF)
        MascotMood.HAPPY -> Color(0xFF65E6B0)
        MascotMood.CALM -> Color(0xFF6FD8F0)
        MascotMood.TIRED -> Color(0xFFFFD166)
        MascotMood.WORRIED -> Color(0xFFFFB45C)
        MascotMood.DETERMINED -> Color(0xFFFF9F5A)
        MascotMood.PROTECTED -> Color(0xFFFFA85C)
    }

internal fun mascotHeadlineRes(
    status: String,
    score: Int,
): Int =
    when {
        status == "OUTAGE" -> R.string.mascot_headline_outage
        status == "RECOVERING" -> R.string.mascot_headline_recovering
        status == "UNSTABLE" -> R.string.mascot_headline_unstable
        status == "DEGRADED" -> R.string.mascot_headline_degraded
        score >= 85 -> R.string.mascot_headline_great
        score >= 60 -> R.string.mascot_headline_steady
        else -> R.string.mascot_headline_ready
    }

internal fun mascotSubtitleRes(
    status: String,
    score: Int,
): Int =
    when {
        status == "OUTAGE" -> R.string.mascot_subtitle_outage
        status == "RECOVERING" -> R.string.mascot_subtitle_recovering
        status == "UNSTABLE" -> R.string.mascot_subtitle_unstable
        status == "DEGRADED" -> R.string.mascot_subtitle_degraded
        score >= 85 -> R.string.mascot_subtitle_great
        else -> R.string.mascot_subtitle_watching
    }

internal fun statusLabelRes(status: String): Int? =
    when (status) {
        "READY" -> R.string.status_ready
        "CONNECTED" -> R.string.status_connected
        "DEGRADED" -> R.string.status_degraded
        "UNSTABLE" -> R.string.status_unstable
        "RECOVERING" -> R.string.status_recovering
        "OUTAGE" -> R.string.status_outage
        else -> null
    }

@Composable
internal fun NetworkMascot(
    status: String,
    score: Int,
    total: Int,
    contentDescription: String,
) {
    val mood = mascotMood(status, score, total)
    val transition = rememberInfiniteTransition(label = "mascot")
    val bob by transition.animateFloat(
        initialValue = 0f,
        targetValue = 4f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(1600),
                repeatMode = RepeatMode.Reverse,
            ),
        label = "mascot-bob",
    )
    val blink by transition.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec =
            infiniteRepeatable(
                animation =
                    keyframes {
                        durationMillis = 4600
                        0f at 0
                        1f at 45
                        0f at 100
                        0f at 4600
                    },
                repeatMode = RepeatMode.Restart,
            ),
        label = "mascot-blink",
    )
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(1700),
                repeatMode = RepeatMode.Reverse,
            ),
        label = "mascot-pulse",
    )
    val orbit by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(7200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
        label = "mascot-orbit",
    )
    val sparkle by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(900),
                repeatMode = RepeatMode.Reverse,
            ),
        label = "mascot-sparkle",
    )
    val bodyColor by animateColorAsState(targetValue = moodColor(mood), label = "mascot-body")
    val openEyes =
        mood != MascotMood.PROTECTED
    val eyeHeightFactor =
        (
            when (mood) {
                MascotMood.TIRED -> 0.55f
                MascotMood.WORRIED -> 1.12f
                else -> 1f
            }
        ) * (if (openEyes) 1f - blink * 0.92f else 1f)

    Canvas(
        modifier =
            Modifier
                .size(108.dp)
                .offset(y = bob.dp)
                .semantics { this.contentDescription = contentDescription },
    ) {
        drawMascot(mood, bodyColor, pulse, orbit, sparkle, eyeHeightFactor)
    }
}

private fun DrawScope.drawMascot(
    mood: MascotMood,
    bodyColor: Color,
    pulse: Float,
    orbit: Float,
    sparkle: Float,
    eyeHeightFactor: Float,
) {
    val unit = size.minDimension / 100f
    val centerX = size.width / 2f
    val centerY = size.height / 2f

    fun px(x: Float): Float = centerX + x * unit

    fun py(y: Float): Float = centerY + y * unit

    fun point(
        x: Float,
        y: Float,
    ): Offset = Offset(px(x), py(y))

    // Halo and breathing aura.
    drawCircle(color = bodyColor.copy(alpha = 0.10f), radius = 47f * unit, center = point(0f, 0f))
    drawCircle(
        color = bodyColor.copy(alpha = 0.16f),
        radius = (39f + pulse * 2f) * unit,
        center = point(0f, 0f),
    )
    val ringColor = if (mood == MascotMood.PROTECTED) Accent else bodyColor
    drawCircle(
        color = ringColor.copy(alpha = 0.35f),
        radius = (38f + pulse * 3f) * unit,
        center = point(0f, 0f),
        style = Stroke(width = 1.8f * unit),
    )

    // Rotating protective bubble while in outage guard mode.
    if (mood == MascotMood.PROTECTED) {
        rotate(degrees = orbit, pivot = point(0f, 0f)) {
            drawCircle(
                color = Accent.copy(alpha = 0.85f),
                radius = 45f * unit,
                center = point(0f, 0f),
                style =
                    Stroke(
                        width = 2.2f * unit,
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f * unit, 5f * unit), 0f),
                    ),
            )
        }
    }

    // Orbiting relay dots for reconnect / protection states.
    if (mood == MascotMood.DETERMINED || mood == MascotMood.PROTECTED) {
        val dotColor = if (mood == MascotMood.PROTECTED) Accent else bodyColor
        for (offsetAngle in listOf(0f, 180f)) {
            val radians = Math.toRadians((orbit + offsetAngle).toDouble())
            val dotCenter = point(cos(radians).toFloat() * 43f, sin(radians).toFloat() * 43f)
            drawCircle(color = dotColor.copy(alpha = 0.9f), radius = 3f * unit, center = dotCenter)
            drawCircle(color = Color.White.copy(alpha = 0.85f), radius = 1.2f * unit, center = dotCenter)
        }
    }

    // Headset pods.
    val podColor = lerp(bodyColor, Color(0xFF0B1520), 0.28f)
    drawCircle(color = podColor, radius = 7.5f * unit, center = point(-34f, 1f))
    drawCircle(color = podColor, radius = 7.5f * unit, center = point(34f, 1f))
    val podLight = lerp(bodyColor, Color.White, 0.45f)
    drawCircle(color = podLight, radius = 3f * unit, center = point(-35f, 1f))
    drawCircle(color = podLight, radius = 3f * unit, center = point(35f, 1f))

    // Antenna with glowing tip and signal arcs.
    drawLine(
        color = lerp(bodyColor, Color(0xFF0B1520), 0.35f),
        start = point(0f, -29f),
        end = point(0f, -40f),
        strokeWidth = 3.2f * unit,
        cap = StrokeCap.Round,
    )
    val antennaColor = if (mood == MascotMood.PROTECTED) Accent else bodyColor
    drawCircle(
        color = antennaColor.copy(alpha = 0.22f + pulse * 0.18f),
        radius = (9f + pulse * 2f) * unit,
        center = point(0f, -43f),
    )
    drawCircle(color = lerp(antennaColor, Color.White, 0.35f), radius = 4.6f * unit, center = point(0f, -43f))
    drawCircle(color = Color.White.copy(alpha = 0.75f), radius = 1.5f * unit, center = point(-1.2f, -44.3f))
    if (mood != MascotMood.PROTECTED) {
        val arcColor = bodyColor.copy(alpha = 0.5f)
        for (radius in listOf(9.5f, 14.5f)) {
            drawArc(
                color = arcColor,
                startAngle = -62f,
                sweepAngle = 52f,
                useCenter = false,
                topLeft = Offset(px(0f) - radius * unit, py(-43f) - radius * unit),
                size = Size(2f * radius * unit, 2f * radius * unit),
                style = Stroke(width = 1.6f * unit, cap = StrokeCap.Round),
            )
        }
    }

    // Body.
    val bodyTopLeft = point(-31f, -32f)
    val bodySize = Size(62f * unit, 64f * unit)
    val bodyCorner = CornerRadius(25f * unit, 25f * unit)
    drawRoundRect(
        brush =
            Brush.linearGradient(
                colors =
                    listOf(
                        lerp(bodyColor, Color.White, 0.25f),
                        bodyColor,
                        lerp(bodyColor, Color(0xFF0B1520), 0.35f),
                    ),
                start = point(-26f, -32f),
                end = point(24f, 34f),
            ),
        topLeft = bodyTopLeft,
        size = bodySize,
        cornerRadius = bodyCorner,
    )
    drawRoundRect(
        color = Color(0xFF0B1520).copy(alpha = 0.10f),
        topLeft = point(-27f, 12f),
        size = Size(54f * unit, 18f * unit),
        cornerRadius = CornerRadius(15f * unit, 15f * unit),
    )
    drawRoundRect(
        color = Color(0xFF071018).copy(alpha = 0.6f),
        topLeft = bodyTopLeft,
        size = bodySize,
        cornerRadius = bodyCorner,
        style = Stroke(width = 2.2f * unit),
    )
    rotate(degrees = -22f, pivot = point(-15f, -22f)) {
        drawOval(
            color = Color.White.copy(alpha = 0.28f),
            topLeft = point(-23f, -26f),
            size = Size(16f * unit, 7f * unit),
        )
    }

    // Cheeks.
    val blush = Color(0xFFFF7A9A).copy(alpha = 0.28f)
    drawOval(color = blush, topLeft = point(-25f, 4f), size = Size(10f * unit, 5.5f * unit))
    drawOval(color = blush, topLeft = point(15f, 4f), size = Size(10f * unit, 5.5f * unit))

    // Eyebrows for worried / determined expressions.
    val ink = Color(0xFF0B1520)
    if (mood == MascotMood.WORRIED) {
        drawLine(ink, point(-21f, -15f), point(-8f, -19f), strokeWidth = 2.4f * unit, cap = StrokeCap.Round)
        drawLine(ink, point(21f, -15f), point(8f, -19f), strokeWidth = 2.4f * unit, cap = StrokeCap.Round)
    } else if (mood == MascotMood.DETERMINED) {
        drawLine(ink, point(-21f, -20f), point(-8f, -15f), strokeWidth = 2.4f * unit, cap = StrokeCap.Round)
        drawLine(ink, point(21f, -20f), point(8f, -15f), strokeWidth = 2.4f * unit, cap = StrokeCap.Round)
    }

    // Eyes.
    val eyeCenters = listOf(-13f, 13f)
    val closedEyes = mood == MascotMood.PROTECTED || eyeHeightFactor < 0.22f
    if (closedEyes) {
        for (ex in eyeCenters) {
            val lid =
                Path().apply {
                    moveTo(px(ex - 6.5f), py(-6f))
                    quadraticTo(px(ex), py(-1.5f), px(ex + 6.5f), py(-6f))
                }
            drawPath(
                path = lid,
                color = ink,
                style = Stroke(width = 2.6f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    } else {
        val eyeHeight = 17f * eyeHeightFactor
        val basePupil =
            when (mood) {
                MascotMood.HAPPY -> 4.8f
                MascotMood.WORRIED -> 3.4f
                MascotMood.DETERMINED -> 4f
                else -> 4.2f
            }
        val pupilRadius = minOf(basePupil, (eyeHeight - 2f) * 0.44f).coerceAtLeast(1.4f)
        val pupilOffsetY =
            when (mood) {
                MascotMood.TIRED -> 1.2f
                MascotMood.WORRIED -> 0.6f
                else -> 0f
            }
        for (ex in eyeCenters) {
            drawOval(
                color = Color(0xFFF7FBFF),
                topLeft = point(ex - 7f, -6f - eyeHeight / 2f),
                size = Size(14f * unit, eyeHeight * unit),
            )
            drawOval(
                color = Color(0xFF071018).copy(alpha = 0.3f),
                topLeft = point(ex - 7f, -6f - eyeHeight / 2f),
                size = Size(14f * unit, eyeHeight * unit),
                style = Stroke(width = 1.2f * unit),
            )
            if (eyeHeight > 5.5f) {
                val pupilCenter = point(ex, -6f + pupilOffsetY)
                drawCircle(color = ink, radius = pupilRadius * unit, center = pupilCenter)
                drawCircle(
                    color = Color.White.copy(alpha = 0.95f),
                    radius = 1.35f * unit,
                    center = Offset(pupilCenter.x - 1.4f * unit, pupilCenter.y - 1.5f * unit),
                )
                if (mood == MascotMood.HAPPY) {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.8f),
                        radius = 0.7f * unit,
                        center = Offset(pupilCenter.x + 1.2f * unit, pupilCenter.y + 1.1f * unit),
                    )
                }
            }
            if (mood == MascotMood.TIRED) {
                drawLine(
                    color = ink.copy(alpha = 0.65f),
                    start = point(ex - 6.6f, -6f - eyeHeight / 2f + 1.2f),
                    end = point(ex + 6.6f, -6f - eyeHeight / 2f + 1.2f),
                    strokeWidth = 2.2f * unit,
                    cap = StrokeCap.Round,
                )
            }
        }
    }

    // Mouth.
    when (mood) {
        MascotMood.HAPPY -> {
            val smile =
                Path().apply {
                    moveTo(px(-11f), py(9f))
                    quadraticTo(px(0f), py(12f), px(11f), py(9f))
                    quadraticTo(px(9f), py(23f), px(0f), py(23f))
                    quadraticTo(px(-9f), py(23f), px(-11f), py(9f))
                    close()
                }
            drawPath(path = smile, color = ink)
            clipPath(smile) {
                drawOval(
                    color = Color(0xFFFF8FA3),
                    topLeft = point(-6f, 15f),
                    size = Size(12f * unit, 9f * unit),
                )
            }
        }
        MascotMood.CALM, MascotMood.READY -> {
            drawArc(
                color = ink,
                startAngle = 20f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = point(-9f, 8f),
                size = Size(18f * unit, 13f * unit),
                style = Stroke(width = 2.8f * unit, cap = StrokeCap.Round),
            )
        }
        MascotMood.TIRED -> {
            val mouth =
                Path().apply {
                    moveTo(px(-8f), py(14f))
                    quadraticTo(px(-4f), py(11f), px(0f), py(14f))
                    quadraticTo(px(4f), py(17f), px(8f), py(14f))
                }
            drawPath(
                path = mouth,
                color = ink,
                style = Stroke(width = 2.6f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
        MascotMood.WORRIED -> {
            drawArc(
                color = ink,
                startAngle = 200f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = point(-8f, 10f),
                size = Size(16f * unit, 11f * unit),
                style = Stroke(width = 2.6f * unit, cap = StrokeCap.Round),
            )
        }
        MascotMood.DETERMINED -> {
            drawLine(ink, point(-6f, 15f), point(6f, 15f), strokeWidth = 2.8f * unit, cap = StrokeCap.Round)
        }
        MascotMood.PROTECTED -> {
            drawOval(
                color = ink,
                topLeft = point(-3.2f, 11.5f),
                size = Size(6.4f * unit, 7f * unit),
            )
        }
    }

    // Mood extras.
    when (mood) {
        MascotMood.HAPPY -> {
            val sparkles =
                listOf(
                    Triple(-38f, -30f, 5.5f),
                    Triple(39f, -24f, 4.2f),
                    Triple(33f, 27f, 3.4f),
                )
            sparkles.forEachIndexed { index, (sx, sy, radius) ->
                val alpha = (0.5f + sparkle * 0.45f).coerceIn(0f, 1f) * if (index == 0) 1f else 0.85f
                drawPath(
                    path = starPath(point(sx, sy), radius * unit),
                    color = Color.White.copy(alpha = alpha),
                )
            }
        }
        MascotMood.WORRIED -> {
            val dropX = 27f
            val dropY = -21f + pulse * 1.5f
            val drop =
                Path().apply {
                    moveTo(px(dropX), py(dropY - 7f))
                    cubicTo(
                        px(dropX + 5f),
                        py(dropY - 1f),
                        px(dropX + 5f),
                        py(dropY + 4f),
                        px(dropX),
                        py(dropY + 5f),
                    )
                    cubicTo(
                        px(dropX - 5f),
                        py(dropY + 4f),
                        px(dropX - 5f),
                        py(dropY - 1f),
                        px(dropX),
                        py(dropY - 7f),
                    )
                    close()
                }
            drawPath(path = drop, color = Color(0xFF9ADFFF))
            drawCircle(
                color = Color.White.copy(alpha = 0.8f),
                radius = 1.2f * unit,
                center = point(dropX - 1.4f, dropY + 1.5f),
            )
        }
        MascotMood.PROTECTED -> {
            val badgeX = 31f
            val badgeY = 24f
            val shield =
                Path().apply {
                    moveTo(px(badgeX), py(badgeY - 8f))
                    lineTo(px(badgeX + 7f), py(badgeY - 5f))
                    lineTo(px(badgeX + 7f), py(badgeY + 1f))
                    quadraticTo(
                        px(badgeX + 5f),
                        py(badgeY + 6f),
                        px(badgeX),
                        py(badgeY + 8f),
                    )
                    quadraticTo(
                        px(badgeX - 5f),
                        py(badgeY + 6f),
                        px(badgeX - 7f),
                        py(badgeY + 1f),
                    )
                    lineTo(px(badgeX - 7f), py(badgeY - 5f))
                    close()
                }
            drawPath(path = shield, color = Accent)
            drawPath(
                path = shield,
                color = Color(0xFF071018).copy(alpha = 0.55f),
                style = Stroke(width = 1.4f * unit, join = StrokeJoin.Round),
            )
            val check =
                Path().apply {
                    moveTo(px(badgeX - 3.2f), py(badgeY))
                    lineTo(px(badgeX - 0.8f), py(badgeY + 2.6f))
                    lineTo(px(badgeX + 3.8f), py(badgeY - 2.6f))
                }
            drawPath(
                path = check,
                color = Color(0xFF071018),
                style = Stroke(width = 2f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
        else -> Unit
    }
}

private fun starPath(
    center: Offset,
    radius: Float,
): Path {
    val inner = radius * 0.28f
    return Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
}
