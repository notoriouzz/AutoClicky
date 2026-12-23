/* SPDX-License-Identifier: GPL-3.0-or-later */
package nl.tartaruzz.autoclicky

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.tartaruzz.autoclicky.model.Recording
import nl.tartaruzz.autoclicky.model.RecordingStore
import nl.tartaruzz.autoclicky.ui.AutoClickyTheme
import nl.tartaruzz.autoclicky.ui.DetailScreen
import nl.tartaruzz.autoclicky.ui.HomeScreen
import nl.tartaruzz.autoclicky.ui.SettingsScreen
import java.io.IOException

class MainActivity : ComponentActivity() {
    private val app get() = application as AutoClickyApplication

    /** Kept while the file picker is open, which may outlive this activity. */
    private var exportId: String? = null

    private val importFile = registerForActivityResult(OpenDocument()) { uri -> if (uri != null) import(uri) }
    private val exportFile = registerForActivityResult(CreateDocument("application/json")) { uri -> if (uri != null) export(uri) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        exportId = savedInstanceState?.getString(EXPORT_ID)
        enableEdgeToEdge()
        setContent { AutoClickyTheme { Screens() } }
    }

    override fun onStart() {
        super.onStart()
        app.isOpen.value = true
    }

    override fun onStop() {
        app.isOpen.value = false
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        app.shizuku.refresh()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(EXPORT_ID, exportId)
    }

    /** Home, the settings, or the details of the recording with this id. */
    @Composable
    private fun Screens() {
        var screen by rememberSaveable { mutableStateOf(HOME) }
        val recordings by app.store.recordings.collectAsState()
        val opened = recordings?.firstOrNull { it.id == screen }

        BackHandler(enabled = screen != HOME) { screen = HOME }
        when {
            screen == SETTINGS -> SettingsScreen(
                app = app,
                // Some file managers don't know the type of a JSON file.
                onImport = { importFile.launch(arrayOf("*/*")) },
                onBack = { screen = HOME },
            )
            opened != null -> DetailScreen(
                app = app,
                recording = opened,
                onEdit = { edit -> store { update(opened.id, edit) } },
                onDelete = {
                    screen = HOME
                    store { delete(opened.id) }
                },
                onExport = {
                    exportId = opened.id
                    exportFile.launch(opened.name.replace(Regex("[^\\p{L}\\p{N} _-]"), "-") + ".json")
                },
                onPrepare = { prepare(opened) },
                onBack = { screen = HOME },
            )
            else -> HomeScreen(
                app = app,
                onOpen = { screen = it.id },
                onPrepare = ::prepare,
                onRecord = ::record,
                onSettings = { screen = SETTINGS },
            )
        }
    }

    /** Playing starts with the floating bar, because the user first has to go to the app it is meant for. */
    private fun prepare(recording: Recording) {
        app.settings.change { it.copy(currentId = recording.id, barVisible = true) }
        // Not moveTaskToBack: that shows whichever app happened to be open before.
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun record() {
        val automation = app.automation.value ?: return
        app.settings.change { it.copy(barVisible = true) }
        moveTaskToBack(true)
        automation.record()
    }

    /** Runs in the scope of the app: an edit is saved even when the screen closes right after it. */
    private fun store(change: suspend RecordingStore.() -> Unit) {
        app.scope.launch {
            try {
                app.store.change()
            } catch (_: IOException) {
                showMessage(R.string.save_failed)
            }
        }
    }

    private fun import(uri: Uri) {
        app.scope.launch {
            val text = withContext(Dispatchers.IO) {
                try {
                    contentResolver.openInputStream(uri)?.use { it.readNBytes(RecordingStore.MAX_IMPORT_BYTES + 1) }
                        ?.takeIf { it.size <= RecordingStore.MAX_IMPORT_BYTES }?.decodeToString()
                } catch (_: IOException) {
                    null
                } catch (_: SecurityException) {
                    null
                }
            }
            val imported = withContext(Dispatchers.Default) { text?.let(RecordingStore::decode) }
                ?: return@launch showMessage(R.string.import_failed)
            store {
                // A new id, so an import never replaces a recording.
                save(imported.copy(id = RecordingStore.newId(), createdAtMs = System.currentTimeMillis()))
                showMessage(R.string.imported)
            }
        }
    }

    private fun export(uri: Uri) {
        val recording = app.store.find(exportId) ?: return showMessage(R.string.export_failed)
        app.scope.launch {
            val isWritten = withContext(Dispatchers.IO) {
                try {
                    contentResolver.openOutputStream(uri, "wt")?.use { it.write(RecordingStore.encode(recording).toByteArray()) } != null
                } catch (_: IOException) {
                    false
                } catch (_: SecurityException) {
                    false
                }
            }
            showMessage(if (isWritten) R.string.exported else R.string.export_failed)
        }
    }

    private fun showMessage(@StringRes text: Int) = Toast.makeText(app, text, Toast.LENGTH_LONG).show()

    private companion object {
        const val HOME = "home"
        const val SETTINGS = "settings"
        const val EXPORT_ID = "exportId"
    }
}
