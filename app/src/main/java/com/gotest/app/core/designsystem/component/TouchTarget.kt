package com.gotest.app.core.designsystem.component

import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.ripple
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth

/**
 * Lays the element out at least [size] tall and wide, with what it draws centred inside. A tap modifier placed before
 * this one gets the whole area, so a 32dp button is still a 44dp target (WCAG 2.5.8, review T-7, T-16, R-7) while it
 * keeps the design's look.
 */
internal fun Modifier.minTouchTarget(size: Dp): Modifier =
    layout { measurable, constraints ->
        val min = size.roundToPx()
        val placeable = measurable.measure(constraints.copy(minHeight = 0))
        val width = constraints.constrainWidth(maxOf(placeable.width, min))
        val height = constraints.constrainHeight(maxOf(placeable.height, min))
        layout(width, height) {
            placeable.place((width - placeable.width) / 2, (height - placeable.height) / 2)
        }
    }

/**
 * [tap] (a clickable or selectable with [interaction] and no indication of its own) over at least [size], with the
 * ripple drawn only on the visible [shape] inside it.
 */
internal fun Modifier.touchTarget(
    tap: Modifier,
    size: Dp,
    shape: Shape,
    interaction: MutableInteractionSource,
): Modifier =
    then(tap)
        .minTouchTarget(size)
        .clip(shape)
        .indication(interaction, ripple())
