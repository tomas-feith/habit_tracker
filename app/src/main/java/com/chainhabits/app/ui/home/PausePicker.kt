package com.chainhabits.app.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chainhabits.app.ui.components.selectionSaver

/**
 * The picker's habit list: one tickable line each, with whatever it is already paused for.
 *
 * Under clusters each group gets a line of its own that ticks all of it, because a trip
 * suspends "House cleaning", not seven habits that happen to be chores.
 *
 * Bounded and scrolled rather than left to grow - past a dozen habits the list would push
 * the message field and the buttons off a short screen.
 */
@Composable
private fun PauseHabitList(
    sections: List<SectionState>,
    selected: Set<Long>,
    onToggle: (Set<Long>, Boolean) -> Unit,
) {
    Column(
        modifier =
            Modifier
                .heightIn(max = 240.dp)
                .verticalScroll(rememberScrollState()),
    ) {
        sections.forEach { section ->
            val grouped = section.section !is PeriodSection
            if (grouped) PauseGroupLine(section, selected, onToggle)
            section.rows.forEach { row ->
                PauseHabitLine(
                    row = row,
                    checked = row.habit.id in selected,
                    onToggle = { on -> onToggle(setOf(row.habit.id), on) },
                    modifier = Modifier.padding(start = if (grouped) 24.dp else 0.dp),
                )
            }
        }
    }
}

/** Ticks or clears a whole cluster. Half-ticked means some of it, and a tap completes it. */
@Composable
private fun PauseGroupLine(
    section: SectionState,
    selected: Set<Long>,
    onToggle: (Set<Long>, Boolean) -> Unit,
) {
    val ids = section.rows.mapTo(mutableSetOf()) { it.habit.id }
    val state =
        when (ids.count { it in selected }) {
            0 -> ToggleableState.Off
            ids.size -> ToggleableState.On
            else -> ToggleableState.Indeterminate
        }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .triStateToggleable(
                    state = state,
                    role = Role.Checkbox,
                    onClick = { onToggle(ids, state != ToggleableState.On) },
                ).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TriStateCheckbox(state = state, onClick = null)
        Spacer(Modifier.width(8.dp))
        Text(
            text = section.section.title,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PauseHabitLine(
    row: HabitRowState,
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                // One target for the whole line, labelled by the name it already shows - a
                // bare checkbox reaches a screen reader as an unnamed control.
                .toggleable(value = checked, role = Role.Checkbox, onValueChange = onToggle)
                .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Spacer(Modifier.width(8.dp))
        Column {
            Text(
                text = row.habit.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // Its own reason, because one shared field cannot show two answers - and without
            // this a habit paused for something else looks like it is paused for whatever is
            // in the box.
            row.pauseReason?.let { existing ->
                Text(
                    text = existing,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** What the picker submits. See [HomeViewModel.applyPauses] for why it is a change set. */
internal data class PauseChange(
    val paused: Set<Long>,
    val resumed: Set<Long>,
    val reason: String?,
    val reasonEdited: Boolean,
)

/**
 * The pause picker: which habits are suspended, and why.
 *
 * States the whole selection rather than toggling, because "which habits" is the question
 * a break actually has an answer to. A trip pauses the gym and the cooking but not the
 * reading, and the previous all-or-nothing switch made that answer the slowest one
 * available - so it went unused and the misses got eaten instead.
 *
 * The message is one field for the whole selection, not one per habit: it is written once
 * per break ("On vacation", "Injured leg"), and asking for it six times would be asking
 * six times for the same sentence.
 */
@Composable
internal fun PausePicker(
    sections: List<SectionState>,
    initialSelection: Set<Long>,
    initialReason: String,
    onDismiss: () -> Unit,
    onApply: (PauseChange) -> Unit,
) {
    val rows = sections.flatMap { it.rows }

    // Seeded from what is already true, so opening and confirming the dialog unchanged is
    // a no-op rather than a mass resume.
    var selected by rememberSaveable(stateSaver = selectionSaver) {
        mutableStateOf(initialSelection)
    }

    // What was paused when the dialog opened, held rather than read back off the parameter.
    // [initialSelection] is live: a habit paused elsewhere while this sits open would show
    // up as one the user had unticked, and closing the dialog would resume it - which is
    // the very thing keeping a snapshot is meant to prevent.
    val opening by rememberSaveable(stateSaver = selectionSaver) {
        mutableStateOf(initialSelection)
    }
    var reason by rememberSaveable { mutableStateOf(initialReason) }

    // Whether the message came from the user or from the prefill. Only the user's own
    // writing is allowed to overwrite what a habit was already paused with.
    var reasonEdited by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pause habits") },
        text = {
            Column {
                Text(
                    text =
                        "Paused days carry no judgement: they are not misses and they do " +
                            "not break a chain.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Habits",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.weight(1f),
                    )
                    val all = selected.size == rows.size
                    TextButton(
                        onClick = {
                            selected =
                                if (all) {
                                    emptySet()
                                } else {
                                    rows.mapTo(mutableSetOf()) { it.habit.id }
                                }
                        },
                    ) { Text(if (all) "None" else "All") }
                }

                PauseHabitList(
                    sections = sections,
                    selected = selected,
                    onToggle = { ids, on ->
                        selected = if (on) selected + ids else selected - ids
                    },
                )

                Spacer(Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = reason,
                    onValueChange = {
                        reason = it
                        reasonEdited = true
                    },
                    label = { Text("Why? (optional)") },
                    placeholder = { Text("On vacation") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onApply(
                        PauseChange(
                            paused = selected,
                            // What the user unticked, not everything that is no longer
                            // selected: see HomeViewModel.applyPauses.
                            resumed = opening - selected,
                            reason = reason.trim().ifEmpty { null },
                            reasonEdited = reasonEdited,
                        ),
                    )
                },
            ) { Text("Done") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
