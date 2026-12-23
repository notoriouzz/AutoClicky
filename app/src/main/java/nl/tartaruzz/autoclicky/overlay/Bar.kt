/* SPDX-License-Identifier: GPL-3.0-or-later */
package nl.tartaruzz.autoclicky.overlay

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import nl.tartaruzz.autoclicky.AutoClickyApplication
import nl.tartaruzz.autoclicky.R
import nl.tartaruzz.autoclicky.model.Playback
import nl.tartaruzz.autoclicky.model.Recording
import nl.tartaruzz.autoclicky.play.Playing
import nl.tartaruzz.autoclicky.record.RecorderState
import nl.tartaruzz.autoclicky.service.Automation
import nl.tartaruzz.autoclicky.ui.AutoClickyTheme
import nl.tartaruzz.autoclicky.ui.Cobalt
import nl.tartaruzz.autoclicky.ui.OnRecordRed
import nl.tartaruzz.autoclicky.ui.PlaybackChoices
import nl.tartaruzz.autoclicky.ui.RecordRed
import nl.tartaruzz.autoclicky.ui.RelayAmber
import nl.tartaruzz.autoclicky.ui.clock
import nl.tartaruzz.autoclicky.ui.repeatLabel

/** The floating bar. Always dark, because it has to stand out above any app. */
@Composable
fun Bar(app: AutoClickyApplication, automation: Automation, onDrag: (Float, Float) -> Unit) {
    val recorder by automation.recorder.state.collectAsState()
    val playing by automation.player.playing.collectAsState()

    AutoClickyTheme(dark = true) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            val drag = Modifier.pointerInput(Unit) {
                detectDragGestures { change, amount ->
                    change.consume()
                    onDrag(amount.x, amount.y)
                }
            }
            Box(drag) {
                val nowPlaying = playing
                when (val state = recorder) {
                    is RecorderState.Starting -> StartingBar(state, onCancel = automation.recorder::stop)
                    is RecorderState.Recording -> RecordingBar(state, automation)
                    RecorderState.Idle -> if (nowPlaying != null) PlayingBar(nowPlaying) else IdleBar(app, automation)
                }
            }
        }
    }
}

@Composable
private fun IdleBar(app: AutoClickyApplication, automation: Automation) {
    val settings by app.settings.settings.collectAsState()
    val recordings = app.store.recordings.collectAsState().value.orEmpty()
    val current = recordings.firstOrNull { it.id == settings.currentId } ?: recordings.firstOrNull()
    val message by automation.message.collectAsState()
    var isExpanded by remember { mutableStateOf(false) }

    Column(if (isExpanded) Modifier.width(332.dp) else Modifier) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Image(
                painterResource(R.drawable.ic_logo),
                contentDescription = stringResource(R.string.move_bar),
                modifier = Modifier.padding(horizontal = 6.dp).size(32.dp),
            )
            BarButton(R.drawable.ic_record, stringResource(R.string.record), RecordRed, OnRecordRed) { automation.record() }
            if (current != null) {
                BarButton(R.drawable.ic_play, stringResource(R.string.play), Cobalt) { automation.play(current) }
                BarButton(
                    if (isExpanded) R.drawable.ic_up else R.drawable.ic_list,
                    stringResource(if (isExpanded) R.string.hide_list else R.string.show_list),
                ) { isExpanded = !isExpanded }
            }
            BarButton(R.drawable.ic_close, stringResource(R.string.hide_bar)) {
                app.settings.change { it.copy(barVisible = false) }
            }
        }
        message?.let {
            Text(
                stringResource(it),
                Modifier
                    .widthIn(max = 300.dp)
                    .padding(start = 18.dp, end = 18.dp, bottom = 14.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        if (message == null && !isExpanded && current != null) {
            Text(
                stringResource(R.string.ready, current.name),
                Modifier.widthIn(max = 264.dp).padding(start = 18.dp, end = 18.dp, bottom = 10.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (isExpanded && current != null) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
                Text(current.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                PlaybackChoices(current.playback, isCompact = true) { changed ->
                    app.scope.launch { app.store.update(current.id) { it.copy(playback = changed) } }
                }
            }
            LazyColumn(Modifier.heightIn(max = 220.dp).padding(bottom = 12.dp)) {
                items(recordings.filter { it.id != current.id }, key = { it.id }) { recording ->
                    RecordingRow(recording) { automation.play(recording) }
                }
            }
        }
    }
}

@Composable
private fun RecordingRow(recording: Recording, onPlay: () -> Unit) {
    val label = stringResource(R.string.play)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = label, role = Role.Button, onClick = onPlay)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(recording.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(repeatLabel(recording.playback.repeat), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Icon(painterResource(R.drawable.ic_play), null, Modifier.padding(start = 10.dp).size(20.dp))
    }
}

@Composable
private fun StartingBar(state: RecorderState.Starting, onCancel: () -> Unit) {
    StatusRow {
        Dot(RecordRed)
        if (state.seconds > 0) {
            Text(state.seconds.toString(), style = MaterialTheme.typography.headlineMedium)
        } else {
            Text(stringResource(R.string.getting_ready))
        }
        BarButton(R.drawable.ic_close, stringResource(R.string.cancel), onClick = onCancel)
    }
}

@Composable
private fun RecordingBar(state: RecorderState.Recording, automation: Automation) {
    var elapsedMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            elapsedMs = automation.recorder.elapsedMs
            delay(200)
        }
    }
    StatusRow {
        // Amber: the app underneath responds later than usual.
        Dot(
            when {
                state.isPaused -> MaterialTheme.colorScheme.outline
                state.isExact -> RecordRed
                else -> RelayAmber
            }
        )
        Column {
            Text(clock(elapsedMs), style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"))
            Text(
                pluralStringResource(R.plurals.action_count, state.actions, state.actions),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        BarButton(
            if (state.isPaused) R.drawable.ic_record else R.drawable.ic_pause,
            stringResource(if (state.isPaused) R.string.resume else R.string.pause),
            onClick = automation.recorder::togglePause,
        )
        BarButton(R.drawable.ic_stop, stringResource(R.string.stop), RecordRed, OnRecordRed, automation.recorder::stop)
    }
}

@Composable
private fun PlayingBar(playing: Playing) {
    StatusRow {
        Icon(painterResource(R.drawable.ic_play), null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.padding(vertical = 8.dp).padding(end = 12.dp)) {
            val total = if (playing.total == Playback.ENDLESS) "∞" else playing.total.toString()
            Text("${playing.pass} / $total", style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.touch_to_stop),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StatusRow(content: @Composable () -> Unit) {
    Row(
        modifier = Modifier.padding(start = 18.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) { content() }
}

@Composable
private fun Dot(color: Color) = Box(Modifier.size(12.dp).background(color, CircleShape))

/** The touch target is 48 dp, the visible circle a little smaller. */
@Composable
private fun BarButton(
    @DrawableRes icon: Int,
    label: String,
    fill: Color = Color.Transparent,
    tint: Color = Color.White,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(40.dp).background(fill, CircleShape), contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), label, Modifier.size(22.dp), tint = tint)
        }
    }
}
