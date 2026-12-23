/* SPDX-License-Identifier: GPL-3.0-or-later */
package nl.tartaruzz.autoclicky.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import nl.tartaruzz.autoclicky.model.ActionKind
import nl.tartaruzz.autoclicky.model.TouchAction

/** A recording at a glance: a dot for each tap, a bar as long as it lasts for anything else. */
@Composable
fun Timeline(actions: List<TouchAction>, modifier: Modifier = Modifier, height: Dp = 12.dp, selected: Int? = null) {
    val color = MaterialTheme.colorScheme.primary
    val highlight = MaterialTheme.colorScheme.tertiary
    val track = MaterialTheme.colorScheme.outlineVariant

    Canvas(modifier.fillMaxWidth().height(height)) {
        val radius = size.height / 2 * 0.8f
        val total = (actions.lastOrNull()?.endMs ?: 0).coerceAtLeast(1)
        fun x(timeMs: Long) = radius + (size.width - 2 * radius) * timeMs / total
        val middle = size.height / 2

        drawLine(track, Offset(radius, middle), Offset(size.width - radius, middle), 1.5.dp.toPx(), StrokeCap.Round)

        fun draw(action: TouchAction, isSelected: Boolean) {
            val paint = if (isSelected) highlight else color
            val start = Offset(x(action.startMs), middle)
            if (action.kind == ActionKind.TAP) {
                drawCircle(paint, radius, start)
            } else {
                drawLine(paint, start, Offset(x(action.endMs), middle), radius * 2, StrokeCap.Round)
            }
        }
        actions.forEachIndexed { index, action -> if (index != selected) draw(action, false) }
        selected?.let(actions::getOrNull)?.let { draw(it, true) }
    }
}
