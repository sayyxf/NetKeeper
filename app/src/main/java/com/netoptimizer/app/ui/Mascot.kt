package com.netoptimizer.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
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

internal enum class MascotReaction {
    NONE,
    GIGGLE,
    WINK,
    SPARKLE,
    FOUNDER,
}

internal data class MascotTapResult(
    val nextTapCount: Int,
    val reaction: MascotReaction,
    val easterEgg: Boolean,
)

internal const val NETWORK_MASCOT_TEST_TAG = "netkeeper_mascot"

/** Taps 1-3 cycle through the three cute reactions; the 4th tap unlocks the hidden easter egg. */
internal fun mascotTap(currentTapCount: Int): MascotTapResult =
    when (currentTapCount) {
        0 -> MascotTapResult(1, MascotReaction.GIGGLE, false)
        1 -> MascotTapResult(2, MascotReaction.WINK, false)
        2 -> MascotTapResult(3, MascotReaction.SPARKLE, false)
        else -> MascotTapResult(0, MascotReaction.FOUNDER, true)
    }

internal fun mascotReactionMessageRes(reaction: MascotReaction): Int? =
    when (reaction) {
        MascotReaction.GIGGLE -> R.string.mascot_tap_1
        MascotReaction.WINK -> R.string.mascot_tap_2
        MascotReaction.SPARKLE -> R.string.mascot_tap_3
        MascotReaction.FOUNDER, MascotReaction.NONE -> null
    }

private fun reactionColor(reaction: MascotReaction): Color? =
    when (reaction) {
        MascotReaction.GIGGLE -> Color(0xFFFF9EC4)
        MascotReaction.WINK -> Color(0xFF7DE7FF)
        MascotReaction.SPARKLE -> Color(0xFFC6A4FF)
        MascotReaction.FOUNDER -> Color(0xFFFFD166)
        MascotReaction.NONE -> null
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
    modifier: Modifier = Modifier,
    reaction: MascotReaction = MascotReaction.NONE,
    reactionNonce: Int = 0,
    onTap: (() -> Unit)? = null,
    onTapLabel: String? = null,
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
    val bodyColor by animateColorAsState(
        targetValue = reactionColor(reaction) ?: moodColor(mood),
        label = "mascot-body",
    )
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

    val tapScale = remember { Animatable(1f) }
    val tapRotation = remember { Animatable(0f) }
    val burst = remember { Animatable(1f) }
    LaunchedEffect(reactionNonce) {
        if (reactionNonce > 0) {
            burst.snapTo(0f)
            burst.animateTo(
                targetValue = 1f,
                animationSpec =
                    tween(
                        durationMillis = if (reaction == MascotReaction.FOUNDER) 1100 else 520,
                        easing = LinearEasing,
                    ),
            )
        }
    }
    LaunchedEffect(reactionNonce) {
        if (reactionNonce > 0) {
            val swing = if (reaction == MascotReaction.FOUNDER) 8f else 6f
            tapScale.snapTo(0.9f)
            tapRotation.snapTo(0f)
            tapScale.animateTo(1.13f, tween(140, easing = FastOutSlowInEasing))
            tapRotation.animateTo(swing, tween(90))
            tapRotation.animateTo(-swing, tween(120))
            tapRotation.animateTo(0f, tween(120))
            tapScale.animateTo(1f, tween(180))
        }
    }
    val tapModifier =
        if (onTap != null) {
            Modifier.clickable(onClickLabel = onTapLabel, onClick = onTap)
        } else {
            Modifier
        }

    Canvas(
        modifier =
            modifier
                .size(108.dp)
                .offset(y = bob.dp)
                .graphicsLayer {
                    scaleX = tapScale.value
                    scaleY = tapScale.value
                    rotationZ = tapRotation.value
                }.then(tapModifier)
                .testTag(NETWORK_MASCOT_TEST_TAG)
                .semantics { this.contentDescription = contentDescription },
    ) {
        drawMascot(
            mood = mood,
            bodyColor = bodyColor,
            pulse = pulse,
            orbit = orbit,
            sparkle = sparkle,
            eyeHeightFactor = eyeHeightFactor,
            reaction = reaction,
            burstProgress = burst.value,
        )
    }
}

private fun DrawScope.drawMascot(
    mood: MascotMood,
    bodyColor: Color,
    pulse: Float,
    orbit: Float,
    sparkle: Float,
    eyeHeightFactor: Float,
    reaction: MascotReaction,
    burstProgress: Float,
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
    val ringColor = if (mood == MascotMood.PROTECTED && reaction == MascotReaction.NONE) Accent else bodyColor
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
    val blush =
        Color(0xFFFF7A9A).copy(
            alpha =
                when (reaction) {
                    MascotReaction.GIGGLE -> 0.52f
                    MascotReaction.WINK -> 0.38f
                    MascotReaction.SPARKLE -> 0.36f
                    MascotReaction.FOUNDER -> 0.4f
                    MascotReaction.NONE -> 0.28f
                },
        )
    val blushWidth = if (reaction == MascotReaction.GIGGLE) 11f else 10f
    val blushHeight = if (reaction == MascotReaction.GIGGLE) 6.2f else 5.5f
    drawOval(color = blush, topLeft = point(-25f, 4f), size = Size(blushWidth * unit, blushHeight * unit))
    drawOval(color = blush, topLeft = point(15f, 4f), size = Size(blushWidth * unit, blushHeight * unit))

    // Eyebrows for worried / determined expressions.
    val ink = Color(0xFF0B1520)
    if (reaction == MascotReaction.NONE) {
        if (mood == MascotMood.WORRIED) {
            drawLine(ink, point(-21f, -15f), point(-8f, -19f), strokeWidth = 2.4f * unit, cap = StrokeCap.Round)
            drawLine(ink, point(21f, -15f), point(8f, -19f), strokeWidth = 2.4f * unit, cap = StrokeCap.Round)
        } else if (mood == MascotMood.DETERMINED) {
            drawLine(ink, point(-21f, -20f), point(-8f, -15f), strokeWidth = 2.4f * unit, cap = StrokeCap.Round)
            drawLine(ink, point(21f, -20f), point(8f, -15f), strokeWidth = 2.4f * unit, cap = StrokeCap.Round)
        }
    }

    // Eyes.
    val eyeCenters = listOf(-13f, 13f)
    val closedEyes = mood == MascotMood.PROTECTED || eyeHeightFactor < 0.22f
    if (reaction == MascotReaction.GIGGLE || reaction == MascotReaction.FOUNDER) {
        for (ex in eyeCenters) {
            val happyLid =
                Path().apply {
                    moveTo(px(ex - 6.5f), py(-4f))
                    quadraticTo(px(ex), py(-12f), px(ex + 6.5f), py(-4f))
                }
            drawPath(
                path = happyLid,
                color = ink,
                style = Stroke(width = 2.8f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    } else if (reaction == MascotReaction.WINK) {
        // Left eye stays open while the right eye gives a cheeky wink.
        drawOval(
            color = Color(0xFFF7FBFF),
            topLeft = point(-13f - 7f, -6f - 8.5f),
            size = Size(14f * unit, 17f * unit),
        )
        drawOval(
            color = Color(0xFF071018).copy(alpha = 0.3f),
            topLeft = point(-13f - 7f, -6f - 8.5f),
            size = Size(14f * unit, 17f * unit),
            style = Stroke(width = 1.2f * unit),
        )
        drawCircle(color = ink, radius = 4.2f * unit, center = point(-13f, -6f))
        drawCircle(
            color = Color.White.copy(alpha = 0.95f),
            radius = 1.35f * unit,
            center = Offset(px(-13f) - 1.4f * unit, py(-6f) - 1.5f * unit),
        )
        val winkArc =
            Path().apply {
                moveTo(px(13f - 6.5f), py(-4f))
                quadraticTo(px(13f), py(-12f), px(13f + 6.5f), py(-4f))
            }
        drawPath(
            path = winkArc,
            color = ink,
            style = Stroke(width = 2.8f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    } else if (reaction == MascotReaction.SPARKLE) {
        for (ex in eyeCenters) {
            drawCircle(color = Color(0xFFFFF7CC).copy(alpha = 0.95f), radius = 9f * unit, center = point(ex, -6f))
            drawPath(path = starPath(point(ex, -6f), 9f * unit), color = Color(0xFFFFD166))
            drawPath(path = starPath(point(ex, -6f), 4.2f * unit), color = Color.White.copy(alpha = 0.95f))
        }
    } else if (closedEyes) {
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
    if (reaction != MascotReaction.NONE) {
        when (reaction) {
            MascotReaction.GIGGLE, MascotReaction.FOUNDER -> {
                val bigSmile =
                    Path().apply {
                        moveTo(px(-13f), py(8f))
                        quadraticTo(px(0f), py(13f), px(13f), py(8f))
                        quadraticTo(px(11f), py(25f), px(0f), py(25f))
                        quadraticTo(px(-11f), py(25f), px(-13f), py(8f))
                        close()
                    }
                drawPath(path = bigSmile, color = ink)
                clipPath(bigSmile) {
                    drawOval(
                        color = Color(0xFFFF8FA3),
                        topLeft = point(-7f, 16f),
                        size = Size(14f * unit, 10f * unit),
                    )
                }
            }
            MascotReaction.WINK -> {
                val smirk =
                    Path().apply {
                        moveTo(px(-8f), py(12f))
                        quadraticTo(px(1f), py(20f), px(11f), py(8f))
                    }
                drawPath(
                    path = smirk,
                    color = ink,
                    style = Stroke(width = 2.8f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
            MascotReaction.SPARKLE -> {
                drawOval(color = ink, topLeft = point(-4.5f, 11f), size = Size(9f * unit, 11f * unit))
                drawOval(
                    color = Color(0xFFFF8FA3),
                    topLeft = point(-2.6f, 17f),
                    size = Size(5.2f * unit, 4.2f * unit),
                )
            }
            MascotReaction.NONE -> Unit
        }
    } else {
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

    // Reaction extras.
    when (reaction) {
        MascotReaction.GIGGLE -> {
            drawHeart(center = point(38f, -33f - pulse * 2f), radius = 6.5f * unit, color = Color(0xFFFF7A9A))
            drawHeart(
                center = point(-39f, -25f - pulse * 1.5f),
                radius = 4.8f * unit,
                color = Color(0xFFFFA3BD).copy(alpha = 0.9f),
            )
        }
        MascotReaction.WINK -> {
            drawPath(
                path = starPath(point(39f, -28f), (4.4f + sparkle * 1.4f) * unit),
                color = Color.White.copy(alpha = 0.92f),
            )
            drawPath(path = starPath(point(-39f, 25f), 3.4f * unit), color = Accent.copy(alpha = 0.9f))
        }
        MascotReaction.SPARKLE -> {
            val sparkles = listOf(-37f to -33f, 38f to -31f, 40f to 24f, -39f to 29f)
            sparkles.forEachIndexed { index, (sx, sy) ->
                val radius = (3.4f + (index % 2) * 1.5f) * (0.85f + sparkle * 0.35f)
                drawPath(
                    path = starPath(point(sx, sy), radius * unit),
                    color = Color(0xFFFFF4B8).copy(alpha = 0.95f),
                )
            }
        }
        MascotReaction.FOUNDER -> {
            rotate(degrees = 16f, pivot = point(18f, -30f)) {
                val crown =
                    Path().apply {
                        moveTo(px(9f), py(-30f))
                        lineTo(px(27f), py(-30f))
                        lineTo(px(29f), py(-43f))
                        lineTo(px(22f), py(-37f))
                        lineTo(px(18f), py(-45f))
                        lineTo(px(14f), py(-37f))
                        lineTo(px(7f), py(-43f))
                        close()
                    }
                drawPath(path = crown, color = Color(0xFFFFD166))
                drawPath(
                    path = crown,
                    color = Color(0xFF7A5A12),
                    style = Stroke(width = 1.6f * unit, join = StrokeJoin.Round),
                )
                drawCircle(color = Color(0xFFFF7A9A), radius = 1.8f * unit, center = point(18f, -35.2f))
                drawCircle(color = Color(0xFF7DE7FF), radius = 1.2f * unit, center = point(12.5f, -33.2f))
                drawCircle(color = Color(0xFF7DE7FF), radius = 1.2f * unit, center = point(23.5f, -33.2f))
            }
            if (burstProgress < 1f) {
                val colors = listOf(Color(0xFFFFD166), Color(0xFFFF8FA3), Accent, Color(0xFFB6F5C8), Color(0xFFC6A4FF))
                val particles =
                    listOf(-42f to -38f, 40f to -34f, -44f to 8f, 43f to 12f, -30f to 40f, 30f to 41f, 6f to -42f, -10f to 43f)
                val spread = 0.7f + 0.3f * burstProgress
                particles.forEachIndexed { index, (dx, dy) ->
                    val alpha = (1f - burstProgress * 0.9f).coerceIn(0f, 1f)
                    val radius = ((2.6f - 1.3f * burstProgress).coerceAtLeast(0.5f)) * unit
                    drawCircle(
                        color = colors[index % colors.size].copy(alpha = alpha),
                        radius = radius,
                        center = point(dx * spread, dy * spread),
                    )
                }
            }
        }
        MascotReaction.NONE -> Unit
    }
}

private fun DrawScope.drawHeart(
    center: Offset,
    radius: Float,
    color: Color,
) {
    val path =
        Path().apply {
            moveTo(center.x, center.y + radius * 0.9f)
            cubicTo(
                center.x - radius * 1.4f,
                center.y - radius * 0.1f,
                center.x - radius * 0.8f,
                center.y - radius * 1.1f,
                center.x,
                center.y - radius * 0.35f,
            )
            cubicTo(
                center.x + radius * 0.8f,
                center.y - radius * 1.1f,
                center.x + radius * 1.4f,
                center.y - radius * 0.1f,
                center.x,
                center.y + radius * 0.9f,
            )
            close()
        }
    drawPath(path = path, color = color)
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
