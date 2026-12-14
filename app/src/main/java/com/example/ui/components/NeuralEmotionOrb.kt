package com.example.ui.components

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.EmotionalProfile
import com.example.ui.theme.SoftIndigo
import com.example.ui.theme.accentColor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Iron Man J.A.R.V.I.S.-inspired holographic Arc Reactor & Emotional Neural Core.
 * Renders concentric rotating targeting arcs, degree calibration ticks, reactive
 * audio harmonic rings, and a plasma reactor core keyed to emotional telemetry.
 */
@Composable
fun NeuralEmotionOrb(
    emotion: EmotionalProfile,
    isListening: Boolean,
    isSpeaking: Boolean,
    audioLevel: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 156.dp
) {
    val targetAccent = emotion.tone.accentColor()
    val accentColor by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = tween(durationMillis = 600),
        label = "jarvisAccent"
    )
    val levelBoost by animateFloatAsState(
        targetValue = if (isListening) (0.28f + audioLevel * 0.72f) else if (isSpeaking) 0.58f else 0.12f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 320f),
        label = "jarvisLevel"
    )

    val transition = rememberInfiniteTransition(label = "jarvisMotion")
    val outerAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isListening || isSpeaking) 5200 else 11000,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "jarvisOuterAngle"
    )
    val innerAngle by transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isListening || isSpeaking) 3600 else 7800,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "jarvisInnerAngle"
    )
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isListening || isSpeaking) 1900 else 4000,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "jarvisPhase"
    )
    val breathe by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "jarvisBreathe"
    )

    val interactionSource = remember { MutableInteractionSource() }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .testTag("neural_emotion_orb")
            .semantics {
                contentDescription = "J.A.R.V.I.S. holographic core feeling ${emotion.tone.label}. Tap to toggle voice command."
            }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = false, color = accentColor),
                onClick = onClick
            )
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val baseRadius = this.size.minDimension * 0.34f * breathe

            // 1. Ambient holographic reactor glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.38f + levelBoost * 0.25f),
                        SoftIndigo.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = baseRadius * 1.55f
                ),
                radius = baseRadius * 1.55f,
                center = center
            )

            // 2. Outer HUD 36-tick holographic calibration ring
            val tickInner = baseRadius * 1.32f
            val tickOuter = baseRadius * 1.41f
            for (t in 0 until 36) {
                val deg = t * 10f + outerAngle * 0.25f
                val rad = deg * (PI.toFloat() / 180f)
                val major = t % 3 == 0
                val rEnd = if (major) tickOuter * 1.03f else tickOuter
                drawLine(
                    color = accentColor.copy(alpha = if (major) 0.72f else 0.28f),
                    start = Offset(center.x + cos(rad) * tickInner, center.y + sin(rad) * tickInner),
                    end = Offset(center.x + cos(rad) * rEnd, center.y + sin(rad) * rEnd),
                    strokeWidth = if (major) 1.8.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // 3. Rotating Stark targeting quadrant arcs
            val quadRadius = baseRadius * 1.21f
            val quadTopLeft = Offset(center.x - quadRadius, center.y - quadRadius)
            val quadSize = Size(quadRadius * 2f, quadRadius * 2f)
            for (q in 0 until 4) {
                drawArc(
                    color = accentColor.copy(alpha = 0.85f),
                    startAngle = outerAngle + q * 90f,
                    sweepAngle = 48f,
                    useCenter = false,
                    topLeft = quadTopLeft,
                    size = quadSize,
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Butt)
                )
            }

            // 4. Counter-rotating segmented telemetry ring (8 Reactor Coils)
            val segRadius = baseRadius * 0.96f
            val segTopLeft = Offset(center.x - segRadius, center.y - segRadius)
            val segSize = Size(segRadius * 2f, segRadius * 2f)
            for (s in 0 until 8) {
                drawArc(
                    color = if (s % 2 == 0) accentColor.copy(alpha = 0.7f) else SoftIndigo.copy(alpha = 0.55f),
                    startAngle = innerAngle + s * 45f,
                    sweepAngle = 24f,
                    useCenter = false,
                    topLeft = segTopLeft,
                    size = segSize,
                    style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Butt)
                )
            }

            // 5. Reactive harmonic acoustic waveform ring
            val wavePath = Path()
            val segments = 96
            val amplitude = baseRadius * (0.04f + levelBoost * 0.16f)
            for (i in 0..segments) {
                val theta = (i.toFloat() / segments) * (2f * PI.toFloat())
                val harmonic = sin(theta * 6f + phase * 2f) * 0.6f + cos(theta * 3f - phase) * 0.4f
                val r = baseRadius * 0.78f + harmonic * amplitude
                val x = center.x + cos(theta) * r
                val y = center.y + sin(theta) * r
                if (i == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
            }
            wavePath.close()
            drawPath(
                path = wavePath,
                color = accentColor.copy(alpha = 0.85f),
                style = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round)
            )

            // 6. Luminous Arc Reactor center & inverted triangle core
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.95f),
                        accentColor.copy(alpha = 0.92f),
                        accentColor.copy(alpha = 0.22f)
                    ),
                    center = center,
                    radius = baseRadius * 0.50f
                ),
                radius = baseRadius * 0.50f,
                center = center
            )

            val triRadius = baseRadius * 0.34f
            val triPath = Path()
            for (v in 0 until 3) {
                val a = (innerAngle * 0.5f + 90f + v * 120f) * (PI.toFloat() / 180f)
                val vx = center.x + cos(a) * triRadius
                val vy = center.y + sin(a) * triRadius
                if (v == 0) triPath.moveTo(vx, vy) else triPath.lineTo(vx, vy)
            }
            triPath.close()
            drawPath(
                path = triPath,
                color = Color.White.copy(alpha = 0.9f),
                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
            )

            // 7. Orbiting synaptic HUD nodes
            for (node in 0 until 6) {
                val angle = phase + node * (PI.toFloat() / 3f)
                val orbitR = baseRadius * 1.10f
                val nx = center.x + cos(angle) * orbitR
                val ny = center.y + sin(angle) * orbitR
                drawCircle(
                    color = if (node % 2 == 0) accentColor else Color.White.copy(alpha = 0.85f),
                    radius = (2.4f + levelBoost * 2.0f).dp.toPx(),
                    center = Offset(nx, ny)
                )
            }
        }
    }
}
