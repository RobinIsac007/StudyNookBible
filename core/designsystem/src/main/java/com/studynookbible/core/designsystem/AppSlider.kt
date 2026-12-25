package com.studynookbible.core.designsystem

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * The app's one slider: a thick rounded track with a ringed thumb that swells while held.
 * With a [label] it heads itself with the label and the current [valueText] in a pill.
 * Short ranges tick under the finger as each whole value is passed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSlider(
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    modifier: Modifier = Modifier,
    label: String? = null,
    valueText: String = value.toString(),
) {
    val haptics = LocalHapticFeedback.current
    val ticks = range.last - range.first <= 30
    val interaction = remember { MutableInteractionSource() }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        if (label != null) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = CircleShape) {
                Text(
                    valueText,
                    Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
        Slider(
            value = value.toFloat(),
            onValueChange = {
                val next = it.roundToInt().coerceIn(range)
                if (next != value) {
                    if (ticks) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onValueChange(next)
                }
            },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            interactionSource = interaction,
            thumb = { Thumb(interaction) },
            track = { state ->
                val fraction = ((state.value - state.valueRange.start) / (state.valueRange.endInclusive - state.valueRange.start)).coerceIn(0f, 1f)
                Track(fraction)
            },
        )
    }
}

@Composable
private fun Thumb(interaction: MutableInteractionSource) {
    val pressed by interaction.collectIsPressedAsState()
    val dragged by interaction.collectIsDraggedAsState()
    val size by animateDpAsState(if (pressed || dragged) 28.dp else 22.dp, label = "thumb")
    Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(size)
                .shadow(3.dp, CircleShape)
                .background(MaterialTheme.colorScheme.primary, CircleShape)
                .border(4.dp, MaterialTheme.colorScheme.surface, CircleShape),
        )
    }
}

@Composable
private fun Track(fraction: Float) {
    Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
        Box(
            Modifier.height(10.dp)
                .layout { measurable, constraints ->
                    // Runs on under the thumb, so the fill never shows as a dot cut off from it near the start.
                    val width = ((constraints.maxWidth * fraction).roundToInt() + 11.dp.roundToPx()).coerceAtMost(constraints.maxWidth)
                    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                    layout(width, placeable.height) { placeable.place(0, 0) }
                }
                .background(MaterialTheme.colorScheme.primary, CircleShape),
        )
    }
}
