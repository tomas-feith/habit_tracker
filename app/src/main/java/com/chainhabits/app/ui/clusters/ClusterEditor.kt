package com.chainhabits.app.ui.clusters

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chainhabits.app.domain.Cluster
import com.chainhabits.app.domain.ClusterColor
import com.chainhabits.app.domain.ClusterIcon
import com.chainhabits.app.domain.Habit
import com.chainhabits.app.domain.MAX_CLUSTER_NAME_LENGTH
import com.chainhabits.app.domain.clusterNameProblem
import com.chainhabits.app.ui.components.selectionSaver
import com.chainhabits.app.ui.components.tint
import com.chainhabits.app.ui.components.vector
import com.chainhabits.app.ui.edit.takeChars

/**
 * Creates a cluster, or edits [initial] when there is one.
 *
 * [habits] is every habit that could be put in it, and is left empty where membership is
 * not what is being edited. [others] are the clusters besides this one, whose names are
 * taken.
 */
@Composable
fun ClusterEditor(
    initial: Cluster?,
    others: List<Cluster>,
    onDismiss: () -> Unit,
    onSave: (ClusterEdit) -> Unit,
    habits: List<Habit> = emptyList(),
    onDelete: (() -> Unit)? = null,
) {
    var name by rememberSaveable { mutableStateOf(initial?.name.orEmpty()) }
    var color by rememberSaveable {
        // The next unused colour, so that clusters made in a row are told apart for free.
        val used = others.map { it.color }
        mutableStateOf(
            initial?.color
                ?: ClusterColor.entries.firstOrNull { it !in used }
                ?: ClusterColor.BLUE,
        )
    }
    var icon by rememberSaveable { mutableStateOf(initial?.icon ?: ClusterIcon.LABEL) }

    val members = habits.filter { initial != null && it.clusterId == initial.id }
    // Held from when the editor opened: see ClusterEdit.
    val opening by rememberSaveable(stateSaver = selectionSaver) {
        mutableStateOf(members.mapTo(mutableSetOf()) { it.id })
    }
    var selected by rememberSaveable(stateSaver = selectionSaver) { mutableStateOf(opening) }

    val problem = clusterNameProblem(name, others.map { it.name })

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New cluster" else "Edit cluster") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.takeChars(MAX_CLUSTER_NAME_LENGTH) },
                    label = { Text("Name") },
                    placeholder = { Text("House cleaning") },
                    singleLine = true,
                    // An empty field says what it wants by being empty; only a clash needs
                    // words.
                    isError = problem != null && name.isNotBlank(),
                    supportingText =
                        problem?.takeIf { name.isNotBlank() }?.let { text -> { Text(text) } },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(16.dp))
                ColorPicker(color) { color = it }
                Spacer(Modifier.height(16.dp))
                IconPicker(icon, color.tint) { icon = it }
                if (habits.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Members(habits, selected, others) { id, on ->
                        selected = if (on) selected + id else selected - id
                    }
                }
                onDelete?.let {
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = it) {
                        Text("Delete cluster", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = problem == null,
                onClick = {
                    onSave(
                        ClusterEdit(
                            cluster =
                                Cluster(
                                    id = initial?.id ?: 0,
                                    name = name.trim(),
                                    color = color,
                                    icon = icon,
                                ),
                            add = selected - opening,
                            remove = opening - selected,
                        ),
                    )
                },
            ) { Text(if (initial == null) "Create" else "Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** "CLEANING" as "Cleaning": these names are only ever heard, by a screen reader. */
private fun spoken(constant: String): String =
    constant.lowercase().replaceFirstChar(Char::uppercase)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorPicker(
    selected: ClusterColor,
    onSelect: (ClusterColor) -> Unit,
) {
    val ring = MaterialTheme.colorScheme.onSurface
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ClusterColor.entries.forEach { option ->
            val chosen = option == selected
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .selectable(
                        selected = chosen,
                        role = Role.RadioButton,
                        onClick = { onSelect(option) },
                    ).semantics { contentDescription = spoken(option.name) }
                    .border(
                        BorderStroke(2.dp, if (chosen) ring else Color.Transparent),
                        CircleShape,
                    ).padding(6.dp)
                    .background(option.tint, CircleShape),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IconPicker(
    selected: ClusterIcon,
    tint: Color,
    onSelect: (ClusterIcon) -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ClusterIcon.entries.forEach { option ->
            val chosen = option == selected
            Box(
                Modifier
                    .size(40.dp)
                    .clip(shape)
                    .background(if (chosen) tint.copy(alpha = 0.2f) else Color.Transparent)
                    .selectable(
                        selected = chosen,
                        role = Role.RadioButton,
                        onClick = { onSelect(option) },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    option.vector,
                    contentDescription = spoken(option.name),
                    tint = if (chosen) tint else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

/** Every habit, tickable, saying which cluster it would be taken from. */
@Composable
private fun Members(
    habits: List<Habit>,
    selected: Set<Long>,
    others: List<Cluster>,
    onToggle: (Long, Boolean) -> Unit,
) {
    Text("Habits", style = MaterialTheme.typography.labelLarge)
    Spacer(Modifier.height(4.dp))
    habits.forEach { habit ->
        val checked = habit.id in selected
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .toggleable(
                        value = checked,
                        role = Role.Checkbox,
                        onValueChange = { onToggle(habit.id, it) },
                    ).padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = checked, onCheckedChange = null)
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    text = habit.name,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                others.firstOrNull { it.id == habit.clusterId }?.let { from ->
                    Text(
                        text = if (checked) "moves from ${from.name}" else "in ${from.name}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
