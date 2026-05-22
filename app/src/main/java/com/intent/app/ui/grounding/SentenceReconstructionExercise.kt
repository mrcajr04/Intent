package com.intent.app.ui.grounding

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private data class WordChipState(val word: String, val originalIndex: Int)

/**
 * Mindful word-puzzle that asks the user to tap scrambled tiles in their original
 * sentence order. Any out-of-order tap instantly flashes the progress area red,
 * resets the selection index to zero, and reshuffles the tiles to defeat muscle memory.
 * Calls [onComplete] when every word is placed correctly in sequence.
 */
@Composable
fun SentenceReconstructionExercise(
    intentionText: String,
    onComplete: () -> Unit
) {
    val words = remember(intentionText) {
        intentionText.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    }

    // A single-word sentence can't be reconstructed; skip the exercise.
    if (words.size <= 1) {
        LaunchedEffect(Unit) { onComplete() }
        return
    }

    fun makeChips() = words.mapIndexed { i, w -> WordChipState(w, i) }.shuffled()

    var chips by remember { mutableStateOf(makeChips()) }
    var selectedCount by remember { mutableIntStateOf(0) }
    var flashError by remember { mutableStateOf(false) }

    // On error: hold the red flash for 360 ms, then reshuffle and reset.
    LaunchedEffect(flashError) {
        if (flashError) {
            delay(360)
            chips = makeChips()
            selectedCount = 0
            flashError = false
        }
    }

    val reconstructionBg by animateColorAsState(
        targetValue = if (flashError) Color(0x50FF3B3B) else Color(0x18FFFFFF),
        animationSpec = tween(120),
        label = "flashBg"
    )
    val reconstructionTextColor by animateColorAsState(
        targetValue = if (flashError) Color(0xFFFF6B6B) else Color.White,
        animationSpec = tween(120),
        label = "flashText"
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Reconstruct your intention",
            color = Color.White.copy(alpha = 0.5f),
            fontSize = 12.sp,
            letterSpacing = 0.8.sp
        )

        // Progress area — shows correctly placed words so far, flashes red on mistakes.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(reconstructionBg)
                .padding(horizontal = 12.dp, vertical = 14.dp)
                .heightIn(min = 48.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (selectedCount == 0 && !flashError) {
                Text(
                    text = "tap words in order below...",
                    color = Color.White.copy(alpha = 0.28f),
                    fontSize = 13.sp,
                    fontStyle = FontStyle.Italic
                )
            } else {
                Text(
                    text = words.take(selectedCount).joinToString(" "),
                    color = reconstructionTextColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Light,
                    lineHeight = 21.sp
                )
            }
        }

        // Scrambled word chips — greys out after correct placement.
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            chips.forEach { chip ->
                val isUsed = chip.originalIndex < selectedCount
                WordTile(
                    word = chip.word,
                    isUsed = isUsed,
                    enabled = !isUsed && !flashError,
                    onClick = {
                        if (chip.originalIndex == selectedCount) {
                            selectedCount++
                            if (selectedCount == words.size) onComplete()
                        } else {
                            flashError = true
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun WordTile(
    word: String,
    isUsed: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = if (isUsed) Color(0x15FFFFFF) else Color(0x35FFFFFF),
        animationSpec = tween(200),
        label = "tileBg"
    )
    val textAlpha by animateFloatAsState(
        targetValue = if (isUsed) 0.25f else 0.95f,
        animationSpec = tween(200),
        label = "tileAlpha"
    )

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .clickable(
                enabled = enabled,
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = word,
            color = Color.White.copy(alpha = textAlpha),
            fontSize = 13.sp,
            fontWeight = if (isUsed) FontWeight.Light else FontWeight.Normal
        )
    }
}
