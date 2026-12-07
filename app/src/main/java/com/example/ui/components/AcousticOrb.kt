package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.SettingsVoice
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.MidnightElevated
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ZakiAmber
import com.example.ui.theme.ZakiBlueAccent
import com.example.ui.theme.ZakiCyan
import com.example.voice.ListeningMode

@Composable
fun AcousticOrb(
    listeningMode: ListeningMode,
    rmsLevel: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "orb_pulse")
    val pulsePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_phase"
    )

    val animatedRms by animateFloatAsState(
        targetValue = rmsLevel.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 400f),
        label = "rms_anim"
    )

    val accentColor by animateColorAsState(
        targetValue = when (listeningMode) {
            ListeningMode.ACTIVE_LISTENING -> ZakiCyan
            ListeningMode.WAKE_STANDBY -> ZakiBlueAccent
            ListeningMode.PROCESSING -> ZakiAmber
            ListeningMode.SPEAKING -> ZakiAmber
            ListeningMode.IDLE -> ZakiCyan.copy(alpha = 0.85f)
        },
        label = "orb_color"
    )

    val isActive = listeningMode != ListeningMode.IDLE

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(188.dp)
    ) {
        Canvas(modifier = Modifier.size(188.dp)) {
            val center = this.center
            val baseRadius = size.minDimension * 0.28f

            if (isActive) {
                val ring1Radius = baseRadius + (size.minDimension * 0.18f * pulsePhase) + (animatedRms * 18f)
                val ring1Alpha = (1f - pulsePhase) * 0.55f
                drawCircle(
                    color = accentColor.copy(alpha = ring1Alpha),
                    radius = ring1Radius,
                    center = center,
                    style = Stroke(width = 3.dp.toPx())
                )

                val secondPhase = (pulsePhase + 0.5f) % 1f
                val ring2Radius = baseRadius + (size.minDimension * 0.18f * secondPhase)
                val ring2Alpha = (1f - secondPhase) * 0.35f
                drawCircle(
                    color = accentColor.copy(alpha = ring2Alpha),
                    radius = ring2Radius,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
            } else {
                drawCircle(
                    color = accentColor.copy(alpha = 0.22f),
                    radius = baseRadius + 12.dp.toPx(),
                    center = center,
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }

            // Ambient radial glow behind the orb
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = if (isActive) 0.32f else 0.14f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = size.minDimension * 0.48f
                ),
                radius = size.minDimension * 0.48f,
                center = center
            )
        }

        val interactionSource = remember { MutableInteractionSource() }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(104.dp)
                .clip(CircleShape)
                .background(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            accentColor,
                            MidnightElevated
                        )
                    )
                )
                .clickable(
                    interactionSource = interactionSource,
                    indication = ripple(bounded = true, color = Color.White),
                    role = Role.Button,
                    onClick = onClick
                )
                .testTag("mic_orb_button")
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(ObsidianBg.copy(alpha = 0.88f))
            ) {
                val icon = when (listeningMode) {
                    ListeningMode.ACTIVE_LISTENING -> Icons.Default.GraphicEq
                    ListeningMode.WAKE_STANDBY -> Icons.Default.SettingsVoice
                    ListeningMode.PROCESSING -> Icons.Default.GraphicEq
                    ListeningMode.SPEAKING -> Icons.AutoMirrored.Filled.VolumeUp
                    ListeningMode.IDLE -> Icons.Default.Mic
                }
                Icon(
                    imageVector = icon,
                    contentDescription = stringResource(R.string.cd_mic_orb),
                    tint = accentColor,
                    modifier = Modifier.size(40.dp)
                )
            }
        }
    }
}
