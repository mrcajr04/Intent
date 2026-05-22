package com.intent.app.ui.grounding

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private enum class BreathPhase { INHALE, HOLD, EXHALE }

/**
 * Rhythmic breathing coach that cycles through Inhale → Hold → Exhale phases,
 * each 4 seconds long. An animated gradient circle scales with the breath.
 * Calls [onComplete] after [totalCycles] full cycles.
 */
@Composable
fun BreathingExercise(
    onComplete: () -> Unit,
    totalCycles: Int = 3
) {
    // Start contracted so the first Inhale visibly expands the circle.
    var phase by remember { mutableStateOf(BreathPhase.EXHALE) }
    var counter by remember { mutableIntStateOf(4) }
    var cyclesRemaining by remember { mutableIntStateOf(totalCycles) }

    LaunchedEffect(Unit) {
        while (cyclesRemaining > 0) {
            phase = BreathPhase.INHALE
            for (i in 4 downTo 1) { counter = i; delay(1000L) }
            phase = BreathPhase.HOLD
            for (i in 4 downTo 1) { counter = i; delay(1000L) }
            phase = BreathPhase.EXHALE
            for (i in 4 downTo 1) { counter = i; delay(1000L) }
            cyclesRemaining--
        }
        onComplete()
    }

    val scaleTarget = if (phase == BreathPhase.EXHALE) 0.35f else 1.0f
    val scaleDuration = when (phase) {
        BreathPhase.INHALE -> 3700
        BreathPhase.HOLD   -> 80
        BreathPhase.EXHALE -> 3700
    }
    val scale by animateFloatAsState(
        targetValue = scaleTarget,
        animationSpec = tween(scaleDuration, easing = FastOutSlowInEasing),
        label = "breathScale"
    )

    val circleCenter by animateColorAsState(
        targetValue = when (phase) {
            BreathPhase.INHALE -> Color(0xFF5B8AFF)
            BreathPhase.HOLD   -> Color(0xFF8B7FFF)
            BreathPhase.EXHALE -> Color(0xFF3B4FAA)
        },
        animationSpec = tween(1800),
        label = "circleColor"
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Text(
            text = when (phase) {
                BreathPhase.INHALE -> "Inhale"
                BreathPhase.HOLD   -> "Hold"
                BreathPhase.EXHALE -> "Exhale"
            },
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Light,
            letterSpacing = 4.sp
        )

        Box(
            modifier = Modifier
                .size(180.dp)
                .scale(scale)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            circleCenter,
                            circleCenter.copy(alpha = 0.45f),
                            Color.Transparent
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "$counter",
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 42.sp,
                fontWeight = FontWeight.Thin
            )
        }

        Text(
            text = when (phase) {
                BreathPhase.INHALE -> "breathe in gently..."
                BreathPhase.HOLD   -> "hold with ease..."
                BreathPhase.EXHALE -> "release slowly..."
            },
            color = Color.White.copy(alpha = 0.45f),
            fontSize = 12.sp,
            letterSpacing = 0.8.sp
        )

        Text(
            text = "cycle ${(totalCycles - cyclesRemaining + 1).coerceAtMost(totalCycles)} of $totalCycles",
            color = Color.White.copy(alpha = 0.3f),
            fontSize = 11.sp
        )
    }
}
