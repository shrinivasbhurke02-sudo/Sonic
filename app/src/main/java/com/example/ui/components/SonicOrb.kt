package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.VoiceUiState
import com.example.ui.theme.SonicBlue
import com.example.ui.theme.SonicObsidian
import kotlin.math.sin

@Composable
fun SonicOrb(
    voiceState: VoiceUiState,
    audioLevel: Float,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 186.dp
) {
    val infinite = rememberInfiniteTransition(label = "sonic_orb")

    val rotationOuter by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (voiceState is VoiceUiState.Processing) 2400 else 11000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "outer_rot"
    )
    val rotationInner by infinite.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (voiceState is VoiceUiState.Processing) 1800 else 7500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "inner_rot"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_pulse"
    )
    val wavePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    val smoothedLevel by animateFloatAsState(
        targetValue = when (voiceState) {
            VoiceUiState.Listening -> audioLevel.coerceIn(0.15f, 1f)
            VoiceUiState.Speaking -> 0.55f + (pulse * 0.35f)
            VoiceUiState.Processing -> 0.35f + (pulse * 0.25f)
            else -> 0.08f
        },
        animationSpec = spring(stiffness = 380f),
        label = "level"
    )

    val activeTint = when (voiceState) {
        is VoiceUiState.Error -> MaterialTheme.colorScheme.error
        VoiceUiState.Listening -> accentColor
        VoiceUiState.Speaking -> SonicBlue
        VoiceUiState.Processing -> accentColor
        VoiceUiState.Idle -> accentColor
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .testTag("sonic_orb_button")
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = this.size.width
            val h = this.size.height
            val center = Offset(w / 2f, h / 2f)
            val baseRadius = (minOf(w, h) / 2f) * 0.86f

            // Ambient radial halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        activeTint.copy(alpha = 0.28f + smoothedLevel * 0.25f),
                        SonicBlue.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = baseRadius * (1.05f + pulse * 0.10f)
                ),
                radius = baseRadius * 1.15f,
                center = center
            )

            // Outer segmented Jarvis arc ring
            rotate(degrees = rotationOuter, pivot = center) {
                val stroke = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                val arcRect = Size(baseRadius * 1.82f, baseRadius * 1.82f)
                val topLeft = Offset(center.x - arcRect.width / 2f, center.y - arcRect.height / 2f)
                drawArc(
                    color = activeTint.copy(alpha = 0.72f),
                    startAngle = 0f,
                    sweepAngle = 78f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcRect,
                    style = stroke
                )
                drawArc(
                    color = SonicBlue.copy(alpha = 0.65f),
                    startAngle = 115f,
                    sweepAngle = 92f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcRect,
                    style = stroke
                )
                drawArc(
                    color = activeTint.copy(alpha = 0.45f),
                    startAngle = 240f,
                    sweepAngle = 82f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcRect,
                    style = stroke
                )
            }

            // Inner counter-rotating arc ring
            rotate(degrees = rotationInner, pivot = center) {
                val innerR = baseRadius * 0.76f
                val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                val arcSize = Size(innerR * 2f, innerR * 2f)
                val topLeft = Offset(center.x - innerR, center.y - innerR)
                for (i in 0 until 4) {
                    drawArc(
                        color = activeTint.copy(alpha = if (i % 2 == 0) 0.55f else 0.25f),
                        startAngle = i * 90f + 12f,
                        sweepAngle = 56f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = stroke
                    )
                }
            }

            // Core glowing sphere
            val coreRadius = baseRadius * (0.58f + smoothedLevel * 0.08f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        activeTint.copy(alpha = 0.45f),
                        SonicBlue.copy(alpha = 0.22f),
                        SonicObsidian.copy(alpha = 0.92f)
                    ),
                    center = center,
                    radius = coreRadius
                ),
                radius = coreRadius,
                center = center
            )
            drawCircle(
                color = activeTint.copy(alpha = 0.85f),
                radius = coreRadius,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )

            // Reactive vertical waveform bars when listening or speaking
            if (voiceState is VoiceUiState.Listening || voiceState is VoiceUiState.Speaking || voiceState is VoiceUiState.Processing) {
                val barCount = 9
                val barWidth = 3.5.dp.toPx()
                val gap = 4.5.dp.toPx()
                val totalWidth = (barCount * barWidth) + ((barCount - 1) * gap)
                var x = center.x - (totalWidth / 2f)
                for (i in 0 until barCount) {
                    val distanceFromCenter = kotlin.math.abs(i - barCount / 2) / (barCount / 2f)
                    val envelope = (1f - distanceFromCenter * 0.65f)
                    val wave = (sin(wavePhase + i * 0.72f) + 1f) * 0.5f
                    val barH = (coreRadius * 0.95f) * (0.22f + wave * smoothedLevel) * envelope
                    drawRoundRect(
                        color = if (i % 2 == 0) activeTint else Color.White.copy(alpha = 0.9f),
                        topLeft = Offset(x, center.y - barH / 2f),
                        size = Size(barWidth, barH),
                        cornerRadius = CornerRadius(barWidth, barWidth)
                    )
                    x += barWidth + gap
                }
            }
        }

        if (voiceState is VoiceUiState.Idle || voiceState is VoiceUiState.Error) {
            Icon(
                imageVector = Icons.Rounded.Mic,
                contentDescription = stringResource(R.string.cd_sonic_orb),
                tint = activeTint,
                modifier = Modifier.size(34.dp)
            )
        } else if (voiceState is VoiceUiState.Speaking) {
            // Invisible semantic overlay for accessibility when waveform is active
            Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Stop,
                    contentDescription = stringResource(R.string.cd_interrupt_speech),
                    tint = Color.Transparent,
                    modifier = Modifier.size(20.dp)
                )
            }
        } else if (voiceState is VoiceUiState.Processing) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = stringResource(R.string.cd_sonic_orb),
                tint = Color.Transparent,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
