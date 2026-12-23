/* SPDX-License-Identifier: GPL-3.0-or-later */
package nl.tartaruzz.autoclicky.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FabPosition
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.tartaruzz.autoclicky.AutoClickyApplication
import nl.tartaruzz.autoclicky.R
import nl.tartaruzz.autoclicky.model.Recording
import nl.tartaruzz.autoclicky.shell.ShizukuStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    app: AutoClickyApplication,
    onOpen: (Recording) -> Unit,
    onPrepare: (Recording) -> Unit,
    onRecord: () -> Unit,
    onSettings: () -> Unit,
) {
    val recordings by app.store.recordings.collectAsState()
    val automation by app.automation.collectAsState()
    val settings by app.settings.settings.collectAsState()
    val shizuku by app.shizuku.status.collectAsState()
    val isServiceOn = automation != null

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(painterResource(R.drawable.ic_logo), null, Modifier.size(32.dp))
                        Text(stringResource(R.string.app_name), Modifier.padding(start = 12.dp))
                    }
                },
                actions = {
                    IconAction(R.drawable.ic_settings, stringResource(R.string.settings), onClick = onSettings)
                },
            )
        },
        floatingActionButton = {
            if (isServiceOn) ExtendedFloatingActionButton(
                text = { Text(stringResource(R.string.new_recording)) },
                icon = { Icon(painterResource(R.drawable.ic_record), null) },
                onClick = onRecord,
                containerColor = MaterialTheme.colorScheme.tertiary,
                contentColor = MaterialTheme.colorScheme.onTertiary,
            )
        },
        floatingActionButtonPosition = FabPosition.Center,
    ) { insets ->
        LazyColumn(
            modifier = Modifier.padding(insets),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!isServiceOn) item { ServiceCard() }
            if (isServiceOn && shizuku != ShizukuStatus.READY && !settings.exactHintHidden) item {
                InfoCard(stringResource(R.string.exact_off_title), stringResource(R.string.exact_off_text)) {
                    TextButton(onClick = onSettings) { Text(stringResource(R.string.set_up)) }
                    TextButton(onClick = { app.settings.change { it.copy(exactHintHidden = true) } }) {
                        Text(stringResource(R.string.not_now))
                    }
                }
            }
            if (isServiceOn) item {
                SwitchRow(
                    stringResource(R.string.floating_bar), stringResource(R.string.floating_bar_text), settings.barVisible,
                    Modifier.padding(horizontal = 4.dp),
                ) { on -> app.settings.change { it.copy(barVisible = on) } }
            }
            val loaded = recordings
            if (loaded != null && loaded.isEmpty()) item {
                Column(Modifier.padding(horizontal = 4.dp, vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.empty_title), style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.empty_text), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(loaded.orEmpty(), key = { it.id }) { recording ->
                RecordingCard(recording, isServiceOn, onOpen = { onOpen(recording) }, onPrepare = { onPrepare(recording) })
            }
        }
    }
}

@Composable
private fun ServiceCard() {
    val context = LocalContext.current
    InfoCard(stringResource(R.string.service_off_title), stringResource(R.string.service_off_text)) {
        Button(onClick = { context.open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) {
            Text(stringResource(R.string.open_settings))
        }
    }
}

@Composable
private fun InfoCard(title: String, text: String, actions: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(text, style = MaterialTheme.typography.bodyMedium)
            Row { actions() }
        }
    }
}

@Composable
private fun RecordingCard(recording: Recording, canPrepare: Boolean, onOpen: () -> Unit, onPrepare: () -> Unit) {
    Card(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        recording.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        listOf(
                            pluralStringResource(R.plurals.action_count, recording.actions.size, recording.actions.size),
                            clock(recording.durationMs),
                            repeatLabel(recording.playback.repeat),
                        ).joinToString("  ·  "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Button(onClick = onPrepare, enabled = canPrepare) { Text(stringResource(R.string.prepare)) }
            }
            Timeline(recording.actions, Modifier.padding(top = 10.dp, end = 4.dp))
        }
    }
}
