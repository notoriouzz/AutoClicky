/* SPDX-License-Identifier: GPL-3.0-or-later */
package nl.tartaruzz.autoclicky.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import nl.tartaruzz.autoclicky.R
import nl.tartaruzz.autoclicky.model.Playback
import nl.tartaruzz.autoclicky.model.Recording

private val SPEEDS = listOf(0.5f, 1f, 1.5f, 2f, 4f)
private val REPEATS = listOf(1, 5, 10, 50, Playback.ENDLESS)
private val PAUSES = listOf(0L, 500L, 1_000L, 5_000L, 30_000L)

/** How a recording is played. The compact version is for the floating bar and leaves out what is rarely changed. */
@Composable
fun PlaybackChoices(playback: Playback, isCompact: Boolean, onChange: (Playback) -> Unit) {
    Choices(stringResource(R.string.speed), SPEEDS, playback.speed, { "${number(it)}×" }) {
        onChange(playback.copy(speed = it))
    }
    Choices(
        stringResource(R.string.repeat), REPEATS, playback.repeat, { repeatLabel(it) },
        // There is no keyboard above other apps.
        extra = {
            if (!isCompact) NumberField(
                label = stringResource(R.string.times),
                value = playback.repeat.toLong(),
                range = 1L..Recording.MAX_REPEAT,
                modifier = Modifier.width(110.dp),
            ) { onChange(playback.copy(repeat = it.toInt())) }
        },
    ) { onChange(playback.copy(repeat = it)) }
    if (isCompact) return

    Choices(
        stringResource(R.string.pause_between), PAUSES, playback.loopPauseMs,
        { stringResource(R.string.seconds, number(it / 1_000f)) },
    ) { onChange(playback.copy(loopPauseMs = it)) }

    val none = Playback().let { it.jitterPx to it.jitterMs }
    Choices(
        stringResource(R.string.variation), listOf(none, 8 to 80L, 20 to 250L), playback.jitterPx to playback.jitterMs,
        { stringResource(if (it == none) R.string.off else if (it.first < 20) R.string.small else R.string.large) },
        description = stringResource(R.string.variation_text),
    ) { onChange(playback.copy(jitterPx = it.first, jitterMs = it.second)) }
}

@Composable
fun <T> Choices(
    title: String,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    description: String? = null,
    extra: @Composable () -> Unit = {},
    onSelect: (T) -> Unit,
) {
    Column(Modifier.padding(top = 12.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge)
        if (description != null) {
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            options.forEach { option ->
                FilterChip(
                    selected = option == selected,
                    onClick = { onSelect(option) },
                    label = { Text(label(option)) },
                )
            }
            extra()
        }
    }
}
