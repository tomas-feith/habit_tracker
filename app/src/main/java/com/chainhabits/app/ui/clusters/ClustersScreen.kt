package com.chainhabits.app.ui.clusters

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chainhabits.app.domain.Cluster
import com.chainhabits.app.ui.components.ClusterBadge
import com.chainhabits.app.ui.components.rememberReorderState
import com.chainhabits.app.ui.components.reorderableItem

/** Stands for "the editor is open on a cluster that does not exist yet". Real ids start at 1. */
private const val NEW_CLUSTER = 0L

/** Create, rename, reorder, fill and delete clusters. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClustersScreen(
    onBack: () -> Unit,
    viewModel: ClustersViewModel = viewModel(factory = ClustersViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Ids rather than clusters, so both survive a rotation.
    var editing by rememberSaveable { mutableStateOf<Long?>(null) }
    var deleting by rememberSaveable { mutableStateOf<Long?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Clusters") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { editing = NEW_CLUSTER },
                // The button hides its own text from screen readers, so the icon has to speak.
                icon = { Icon(Icons.Default.Add, contentDescription = "New cluster") },
                text = { Text("Cluster") },
            )
        },
    ) { padding ->
        ClusterList(state, viewModel, onEdit = { editing = it }, Modifier.padding(padding))
    }

    // Nothing is drawn until the data is in: after a rotation the editor would otherwise
    // open once on an empty state and remember that as what it started from.
    if (!state.loaded) return

    editing?.let { id ->
        val cluster = state.clusters.firstOrNull { it.id == id }
        // Keyed, so going from one cluster to another never inherits the first one's draft.
        key(id) {
            ClusterEditor(
                initial = cluster,
                others = state.clusters.filter { it.id != id },
                habits = state.habits,
                onDismiss = { editing = null },
                onSave = {
                    editing = null
                    viewModel.save(it)
                },
                onDelete = cluster?.let { { deleting = it.id } },
            )
        }
    }

    state.clusters.firstOrNull { it.id == deleting }?.let { cluster ->
        DeleteDialog(
            cluster = cluster,
            onDismiss = { deleting = null },
            onConfirm = {
                deleting = null
                editing = null
                viewModel.delete(cluster)
            },
        )
    }
}

@Composable
private fun ClusterList(
    state: ClustersUiState,
    viewModel: ClustersViewModel,
    onEdit: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val reorder =
        rememberReorderState(
            listState = listState,
            order = state.clusters.map { it.id },
            onMove = viewModel::move,
            onDrop = { viewModel.commitOrder() },
        )
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (state.loaded) {
            item(key = "help") {
                Text(
                    text =
                        if (state.clusters.isEmpty()) {
                            "Group habits that belong together, like \"Personal hygiene\" or " +
                                "\"Learning\". The home screen then shows one line per cluster " +
                                "until you open it."
                        } else {
                            "This is the order they appear in. Hold and drag to change it."
                        },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(state.clusters, key = { it.id }) { cluster ->
            ClusterCard(
                cluster = cluster,
                size = state.sizeOf(cluster),
                lifted = reorder.draggingKey == cluster.id,
                onClick = { onEdit(cluster.id) },
                modifier = Modifier.reorderableItem(reorder, cluster.id),
            )
        }
    }
}

@Composable
private fun ClusterCard(
    cluster: Cluster,
    size: Int,
    lifted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors =
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = if (lifted) 8.dp else 1.dp),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            ClusterBadge(cluster)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    cluster.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    when (size) {
                        0 -> "No habits yet"
                        1 -> "1 habit"
                        else -> "$size habits"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DeleteDialog(
    cluster: Cluster,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete \"${cluster.name}\"?") },
        text = { Text("Its habits stay, with all of their history. They move to Other.") },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Delete", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
