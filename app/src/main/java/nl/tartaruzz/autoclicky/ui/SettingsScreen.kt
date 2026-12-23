/* SPDX-License-Identifier: GPL-3.0-or-later */
package nl.tartaruzz.autoclicky.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import nl.tartaruzz.autoclicky.AutoClickyApplication
import nl.tartaruzz.autoclicky.BuildConfig
import nl.tartaruzz.autoclicky.R
import nl.tartaruzz.autoclicky.shell.ShizukuGate
import nl.tartaruzz.autoclicky.shell.ShizukuStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(app: AutoClickyApplication, onImport: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val settings by app.settings.settings.collectAsState()
    val shizuku by app.shizuku.status.collectAsState()
    var showLicense by rememberSaveable { mutableStateOf(false) }

    if (showLicense) LicenseDialog { showLicense = false }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconAction(R.drawable.ic_back, stringResource(R.string.back), onClick = onBack) },
                title = { Text(stringResource(R.string.settings)) },
            )
        },
    ) { insets ->
        Column(Modifier.padding(insets).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 32.dp)) {
            ShizukuCard(shizuku, app.shizuku)

            Text(stringResource(R.string.recording), Modifier.padding(top = 24.dp), style = MaterialTheme.typography.titleLarge)
            Choices(
                stringResource(R.string.countdown), listOf(0, 3, 5, 10), settings.countdownSeconds,
                { if (it == 0) stringResource(R.string.off) else stringResource(R.string.seconds, it.toString()) },
            ) { seconds -> app.settings.change { it.copy(countdownSeconds = seconds) } }
            SwitchRow(stringResource(R.string.show_touches), stringResource(R.string.show_touches_text), settings.showTouches) { on ->
                app.settings.change { it.copy(showTouches = on) }
            }
            SwitchRow(stringResource(R.string.trim_silence), stringResource(R.string.trim_silence_text), settings.trimSilence) { on ->
                app.settings.change { it.copy(trimSilence = on) }
            }
            SwitchRow(stringResource(R.string.volume_stops), stringResource(R.string.volume_stops_text), settings.volumeStops) { on ->
                app.settings.change { it.copy(volumeStops = on) }
            }

            Text(stringResource(R.string.recordings), Modifier.padding(top = 24.dp), style = MaterialTheme.typography.titleLarge)
            Text(
                stringResource(R.string.import_text),
                Modifier.padding(top = 4.dp, bottom = 4.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(onClick = onImport) { Text(stringResource(R.string.import_file)) }

            Text(stringResource(R.string.about), Modifier.padding(top = 24.dp), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.version, BuildConfig.VERSION_NAME), Modifier.padding(top = 8.dp))
            Text(
                stringResource(R.string.about_text),
                Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow {
                TextButton(onClick = { showLicense = true }) { Text(stringResource(R.string.license)) }
                TextButton(onClick = { context.openUrl(SOURCE_URL) }) { Text(stringResource(R.string.source_code)) }
                TextButton(onClick = { context.openUrl(SUPPORT_URL) }) { Text(stringResource(R.string.support)) }
            }
        }
    }
}

/** Shows how recording works right now, and the one thing to do next for exact recording. */
@Composable
private fun ShizukuCard(status: ShizukuStatus, gate: ShizukuGate) {
    val context = LocalContext.current
    fun openShizuku() {
        context.packageManager.getLaunchIntentForPackage(ShizukuGate.PACKAGE)?.let(context::open)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.method), style = MaterialTheme.typography.labelLarge)
            Text(
                stringResource(if (status == ShizukuStatus.READY) R.string.method_exact else R.string.method_relay),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                stringResource(
                    when (status) {
                        ShizukuStatus.READY -> R.string.shizuku_ready
                        ShizukuStatus.NOT_INSTALLED -> R.string.shizuku_not_installed
                        ShizukuStatus.NOT_RUNNING -> R.string.shizuku_not_running
                        ShizukuStatus.NO_PERMISSION -> R.string.shizuku_no_permission
                    }
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            when (status) {
                ShizukuStatus.READY -> Unit
                ShizukuStatus.NOT_INSTALLED ->
                    Button(onClick = { context.openUrl(SHIZUKU_URL) }) { Text(stringResource(R.string.get_shizuku)) }
                ShizukuStatus.NOT_RUNNING -> Button(onClick = ::openShizuku) { Text(stringResource(R.string.open_shizuku)) }
                ShizukuStatus.NO_PERMISSION ->
                    Button(onClick = { if (!gate.requestPermission()) openShizuku() }) { Text(stringResource(R.string.allow)) }
            }
        }
    }
}

@Composable
private fun LicenseDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val paragraphs = remember {
        context.resources.openRawResource(R.raw.gpl_3_0).bufferedReader().use { it.readText() }.split(Regex("\\r?\\n\\s*\\r?\\n"))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.license)) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(paragraphs) { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.back)) } },
    )
}

private const val SHIZUKU_URL = "https://shizuku.rikka.app/download/"
private const val SOURCE_URL = "https://github.com/notoriouzz/AutoClicky"
private const val SUPPORT_URL = "https://ko-fi.com/tartaruzz"
