package com.chainhabits.app.data

import com.chainhabits.app.domain.Cluster
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Reads and writes clusters. Reached as [HabitRepository.clusters].
 *
 * Every write reports through [onDataChanged] like the habit writes do, because the widget
 * lists habits in cluster order.
 */
class ClusterRepository(
    private val dao: ClusterDao,
    private val onDataChanged: suspend () -> Unit,
) {
    /** Every cluster in the user's order, empty ones included. */
    fun observe(): Flow<List<Cluster>> =
        dao.observeClusters().map { list -> list.map { it.toDomain() } }

    /**
     * Saves [cluster], creating it when its id is 0, and returns its id.
     *
     * [add] and [remove] are what the user ticked and unticked, not the whole membership, so
     * a habit they never touched stays where it is.
     */
    suspend fun save(
        cluster: Cluster,
        add: Collection<Long> = emptyList(),
        remove: Collection<Long> = emptyList(),
    ): Long = dao.saveCluster(cluster.toEntity(), add, remove).also { onDataChanged() }

    /** Deletes the cluster. Its habits stay, unassigned, with all of their history. */
    suspend fun delete(id: Long) {
        dao.deleteCluster(id)
        onDataChanged()
    }

    suspend fun applyOrder(idsInOrder: List<Long>) {
        dao.applyClusterOrder(idsInOrder)
        onDataChanged()
    }

    /** Puts a habit at the end of [clusterId], or outside every cluster when null. */
    suspend fun moveHabit(
        habitId: Long,
        clusterId: Long?,
    ) {
        dao.moveHabitToCluster(habitId, clusterId)
        onDataChanged()
    }
}
