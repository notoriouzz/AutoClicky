/* SPDX-License-Identifier: GPL-3.0-or-later */
package nl.tartaruzz.autoclicky.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FabPosition
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.tartaruzz.autoclicky.AutoClickyApplication
import nl.tartaruzz.autoclicky.R
import nl.tartaruzz.autoclicky.model.ActionKind
import nl.tartaruzz.autoclicky.model.Recording
import nl.tartaruzz.autoclicky.model.TouchAction
import nl.tartaruzz.autoclicky.model.duplicated
import nl.tartaruzz.autoclicky.model.gapBefore
import nl.tartaruzz.autoclicky.model.movedTo
import nl.tartaruzz.autoclicky.model.swappedWithNext
import nl.tartaruzz.autoclicky.model.withDuration
import nl.tartaruzz.autoclicky.model.withGapBefore
import nl.tartaruzz.autoclicky.model.withGapsUpTo
import nl.tartaruzz.autoclicky.model.without

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    app: AutoClickyApplication,
    recording: Recording,
    onEdit: ((Recording) -> Recording) -> Unit,
    onDelete: () -> Unit,
    onExport: () -> Unit,
    onPrepare: () -> Unit,
    onBack: () -> Unit,
) {
    val isServiceOn = app.automation.collectAsState().value != null
    val actions = recording.actions
    var selected by rememberSaveable { mutableStateOf<Int?>(null) }
    var undo by remember { mutableStateOf(emptyList<List<TouchAction>>()) }
    var isRenaming by rememberSaveable { mutableStateOf(false) }
    var isDeleting by rememberSaveable { mutableStateOf(false) }

    fun editActions(select: Int? = selected, edit: (List<TouchAction>) -> List<TouchAction>) {
        undo = (undo + listOf(actions)).takeLast(UNDO_STEPS)
        selected = select
        onEdit { it.copy(actions = edit(it.actions)) }
    }

    if (isRenaming) RenameDialog(recording.name, onDismiss = { isRenaming = false }) { name ->
        isRenaming = false
        onEdit { it.copy(name = name) }
    }
    if (isDeleting) AlertDialog(
        onDismissRequest = { isDeleting = false },
        title = { Text(stringResource(R.string.delete_title)) },
        text = { Text(stringResource(R.string.delete_text, recording.name)) },
        confirmButton = { TextButton(onClick = onDelete) { Text(stringResource(R.string.delete)) } },
        dismissButton = { TextButton(onClick = { isDeleting = false }) { Text(stringResource(R.string.cancel)) } },
    )

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconAction(R.drawable.ic_back, stringResource(R.string.back), onClick = onBack) },
                title = {
                    Text(
                        recording.name,
                        Modifier.clickable(onClickLabel = stringResource(R.string.rename)) { isRenaming = true },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                    if (undo.isNotEmpty()) IconAction(R.drawable.ic_undo, stringResource(R.string.undo)) {
                        val previous = undo.last()
                        undo = undo.dropLast(1)
                        selected = null
                        onEdit { it.copy(actions = previous) }
                    }
                    IconAction(R.drawable.ic_edit, stringResource(R.string.rename)) { isRenaming = true }
                    IconAction(R.drawable.ic_export, stringResource(R.string.export), onClick = onExport)
                    IconAction(R.drawable.ic_delete, stringResource(R.string.delete)) { isDeleting = true }
                },
            )
        },
        floatingActionButton = {
            if (isServiceOn) ExtendedFloatingActionButton(
                onClick = onPrepare,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) { Text(stringResource(R.string.prepare)) }
        },
        floatingActionButtonPosition = FabPosition.Center,
    ) { insets ->
        LazyColumn(
            modifier = Modifier.padding(insets).imePadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item {
                Timeline(actions, Modifier.padding(vertical = 8.dp), height = 28.dp, selected = selected)
                PlaybackChoices(recording.playback, isCompact = false) { changed -> onEdit { it.copy(playback = changed) } }
            }
            item {
                Row(Modifier.padding(top = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.actions), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    if (actions.indices.any { actions.gapBefore(it) > SHORT_GAP_MS }) {
                        TextButton(onClick = { editActions { it.withGapsUpTo(SHORT_GAP_MS) } }) {
                            Text(stringResource(R.string.shorten_pauses))
                        }
                    }
                }
            }
            itemsIndexed(actions) { index, action ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        ActionRow(index, action) { selected = if (selected == index) null else index }
                        if (selected == index) ActionEditor(recording, index, ::editActions)
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionRow(index: Int, action: TouchAction, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 52.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("${index + 1}", Modifier.widthIn(min = 32.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        val name = when (action.kind) {
            ActionKind.TAP -> stringResource(R.string.tap)
            ActionKind.LONG_PRESS -> stringResource(R.string.long_press)
            ActionKind.SWIPE -> stringResource(R.string.swipe)
            ActionKind.MULTI_TOUCH -> stringResource(R.string.multi_touch, action.fingers.size)
        }
        Text(name, Modifier.weight(1f))
        Text(
            stringResource(R.string.seconds, preciseSeconds(action.startMs)),
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ActionEditor(
    recording: Recording,
    index: Int,
    onEdit: (select: Int?, edit: (List<TouchAction>) -> List<TouchAction>) -> Unit,
) {
    val actions = recording.actions
    val action = actions[index]

    // A screen that turned while recording has positions outside the first orientation.
    val width = maxOf(recording.width, action.first.x + 1)
    val height = maxOf(recording.height, action.first.y + 1)
    fun move(x: Int, y: Int) = onEdit(index) { list ->
        list.mapIndexed { i, it -> if (i == index) it.movedTo(x, y, width, height) else it }
    }

    Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val half = Modifier.weight(1f)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NumberField(stringResource(R.string.wait_before), actions.gapBefore(index), 0L..MAX_FIELD_MS, half) { ms ->
                onEdit(index) { it.withGapBefore(index, ms) }
            }
            NumberField(stringResource(R.string.duration), action.durationMs, 1L..MAX_FIELD_MS, half) { ms ->
                onEdit(index) { it.withDuration(index, ms) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NumberField(stringResource(R.string.position_x), action.first.x.toLong(), 0L..width - 1, half) {
                move(it.toInt(), action.first.y)
            }
            NumberField(stringResource(R.string.position_y), action.first.y.toLong(), 0L..height - 1, half) {
                move(action.first.x, it.toInt())
            }
        }
        Row {
            IconAction(R.drawable.ic_up, stringResource(R.string.move_up), enabled = index > 0) {
                onEdit(index - 1) { it.swappedWithNext(index - 1) }
            }
            IconAction(R.drawable.ic_down, stringResource(R.string.move_down), enabled = index < actions.lastIndex) {
                onEdit(index + 1) { it.swappedWithNext(index) }
            }
            IconAction(R.drawable.ic_copy, stringResource(R.string.duplicate)) {
                onEdit(index + 1) { it.duplicated(index) }
            }
            // A recording without actions can't be played, that is what deleting the recording is for.
            IconAction(R.drawable.ic_delete, stringResource(R.string.delete), enabled = actions.size > 1) {
                onEdit(null) { it.without(index) }
            }
        }
    }
}

@Composable
private fun RenameDialog(name: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(Recording.MAX_NAME) },
                label = { Text(stringResource(R.string.name)) },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(text.trim()) }, enabled = text.isNotBlank()) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

private const val UNDO_STEPS = 50
private const val SHORT_GAP_MS = 1_000L
private const val MAX_FIELD_MS = 3_600_000L
