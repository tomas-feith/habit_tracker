package com.chainhabits.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * The cluster queries.
 *
 * [HabitDao] extends this rather than standing beside it, because a restore has to replace
 * clusters and habits in a single transaction.
 */
@Dao
interface ClusterDao {
    @Query("SELECT * FROM clusters ORDER BY sortOrder, id")
    fun observeClusters(): Flow<List<ClusterEntity>>

    @Query("SELECT * FROM clusters ORDER BY sortOrder, id")
    suspend fun allClusters(): List<ClusterEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM clusters WHERE id = :id)")
    suspend fun clusterExists(id: Long): Boolean

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCluster(cluster: ClusterEntity): Long

    @Update
    suspend fun updateCluster(cluster: ClusterEntity)

    @Query("DELETE FROM clusters WHERE id = :id")
    suspend fun deleteCluster(id: Long)

    @Query("DELETE FROM clusters")
    suspend fun deleteAllClusters()

    @Query("UPDATE clusters SET sortOrder = :order WHERE id = :id")
    suspend fun setClusterSortOrder(
        id: Long,
        order: Int,
    )

    /** One transaction, for the same reason as [HabitDao.applyOrder]. */
    @Transaction
    suspend fun applyClusterOrder(idsInOrder: List<Long>) {
        idsInOrder.forEachIndexed { index, id -> setClusterSortOrder(id, index) }
    }

    @Query("UPDATE habits SET clusterId = :clusterId WHERE id = :habitId")
    suspend fun assignHabit(
        habitId: Long,
        clusterId: Long,
    )

    /** Only if it is still in [clusterId]: it may have been moved elsewhere meanwhile. */
    @Query("UPDATE habits SET clusterId = NULL WHERE id = :habitId AND clusterId = :clusterId")
    suspend fun releaseHabit(
        habitId: Long,
        clusterId: Long,
    )

    /**
     * Moves a habit into [clusterId], or out of every cluster when null, landing last.
     *
     * Last in the whole order is last in any one cluster of it. Keeping the old position
     * would drop the habit somewhere in the middle of its new group for no visible reason.
     */
    @Query(
        "UPDATE habits SET clusterId = :clusterId, " +
            "sortOrder = (SELECT MAX(sortOrder) + 1 FROM habits) WHERE id = :habitId",
    )
    suspend fun moveHabitToCluster(
        habitId: Long,
        clusterId: Long?,
    )

    /**
     * Creates or updates [cluster] together with the membership changes made alongside it.
     *
     * A new cluster (id 0) goes after the existing ones. An existing one keeps its stored
     * position, which a form has no business carrying. Returns the cluster's id.
     */
    @Transaction
    suspend fun saveCluster(
        cluster: ClusterEntity,
        add: Collection<Long>,
        remove: Collection<Long>,
    ): Long {
        val existing = allClusters()
        val stored = existing.firstOrNull { it.id == cluster.id }
        val id =
            if (stored == null) {
                val last = existing.maxOfOrNull { it.sortOrder } ?: -1
                insertCluster(cluster.copy(id = 0, sortOrder = last + 1))
            } else {
                updateCluster(cluster.copy(sortOrder = stored.sortOrder))
                stored.id
            }
        add.forEach { assignHabit(it, id) }
        remove.forEach { releaseHabit(it, id) }
        return id
    }
}
