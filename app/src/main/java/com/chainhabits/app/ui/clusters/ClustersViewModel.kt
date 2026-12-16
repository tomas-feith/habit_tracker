package com.chainhabits.app.ui.clusters

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.chainhabits.app.HabitApplication
import com.chainhabits.app.data.HabitRepository
import com.chainhabits.app.domain.Cluster
import com.chainhabits.app.domain.Habit
import com.chainhabits.app.ui.home.moveWithinSection
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * What the editor submits. Membership is a change set rather than the final list, for the
 * reason the pause picker's is: a habit the user never touched must stay where it is.
 */
data class ClusterEdit(
    val cluster: Cluster,
    val add: Set<Long> = emptySet(),
    val remove: Set<Long> = emptySet(),
)

data class ClustersUiState(
    val loaded: Boolean = false,
    val clusters: List<Cluster> = emptyList(),
    val habits: List<Habit> = emptyList(),
) {
    fun sizeOf(cluster: Cluster): Int = habits.count { it.clusterId == cluster.id }
}

class ClustersViewModel(
    private val repository: HabitRepository,
) : ViewModel() {
    /** The order being dragged into, as on the home screen: written only on release. */
    private val orderOverride = MutableStateFlow<List<Long>?>(null)

    val uiState: StateFlow<ClustersUiState> =
        combine(
            repository.clusters.observe(),
            repository.observeHabits(),
            orderOverride,
        ) { clusters, habits, order ->
            ClustersUiState(
                loaded = true,
                // A cluster made since the drag is not in the order, and belongs at the end.
                clusters =
                    if (order == null) {
                        clusters
                    } else {
                        clusters.sortedBy { cluster ->
                            order.indexOf(cluster.id).takeIf { it >= 0 } ?: Int.MAX_VALUE
                        }
                    },
                habits = habits,
            )
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            ClustersUiState(),
        )

    fun move(
        fromKey: Long,
        toKey: Long,
    ): Boolean {
        val current = uiState.value.clusters.map { it.id }
        // One list with no sections in it, so every move is within the same one.
        val moved = moveWithinSection(current, fromKey, toKey) { "" } ?: return false
        orderOverride.value = moved
        return true
    }

    fun commitOrder() =
        viewModelScope.launch {
            orderOverride.value?.let { repository.clusters.applyOrder(it) }
        }

    fun save(edit: ClusterEdit) =
        viewModelScope.launch {
            repository.clusters.save(edit.cluster, add = edit.add, remove = edit.remove)
        }

    fun delete(cluster: Cluster) =
        viewModelScope.launch {
            repository.clusters.delete(cluster.id)
        }

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L

        val Factory =
            viewModelFactory {
                initializer {
                    val app =
                        this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                            as HabitApplication
                    ClustersViewModel(app.repository)
                }
            }
    }
}
