package com.chainhabits.app.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.chainhabits.app.domain.Cluster
import com.chainhabits.app.domain.ClusterColor
import com.chainhabits.app.domain.ClusterIcon
import com.chainhabits.app.domain.Habit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** Cluster writes against a real database: the foreign key and the SQL are the point. */
@RunWith(AndroidJUnit4::class)
class ClusterRepositoryTest {
    private lateinit var db: HabitDatabase
    private lateinit var repository: HabitRepository

    private val day: LocalDate = LocalDate.parse("2026-08-16")

    @Before
    fun open() {
        db =
            Room
                .inMemoryDatabaseBuilder(
                    InstrumentationRegistry.getInstrumentation().targetContext,
                    HabitDatabase::class.java,
                ).build()
        repository = HabitRepository(db.habitDao())
    }

    @After
    fun close() {
        db.close()
    }

    private suspend fun habit(
        name: String,
        cluster: Long? = null,
    ) = repository.addHabit(Habit(name = name, createdOn = day, clusterId = cluster))

    private suspend fun clusterOf(id: Long) = repository.getHabit(id)?.clusterId

    @Test
    fun deletingAClusterKeepsItsHabitsAndTheirHistory() =
        runBlocking {
            val cluster = repository.clusters.save(Cluster(name = "Learning"))
            val id = habit("Read", cluster)
            repository.logEvent(repository.getHabit(id)!!, day)

            repository.clusters.delete(cluster)

            assertNull(clusterOf(id))
            assertEquals(1, repository.entriesFor(id, day).size)
        }

    @Test
    fun editingOrArchivingAHabitKeepsItsCluster() =
        runBlocking {
            val cluster = repository.clusters.save(Cluster(name = "Learning"))
            val id = habit("Read", cluster)

            repository.updateHabit(repository.getHabit(id)!!.copy(name = "Read more"), day)
            assertEquals(cluster, clusterOf(id))

            repository.archiveHabit(repository.getHabit(id)!!, day)
            assertEquals(cluster, clusterOf(id))
        }

    @Test
    fun savingAHabitIntoADeletedClusterLeavesItUnassigned() =
        runBlocking {
            val id = habit("Read", cluster = 99)
            assertNull(clusterOf(id))

            repository.updateHabit(repository.getHabit(id)!!.copy(clusterId = 42), day)
            assertNull(clusterOf(id))
        }

    @Test
    fun savingAppliesOnlyTheMembershipThatChanged() =
        runBlocking {
            val learning = repository.clusters.save(Cluster(name = "Learning"))
            val cleaning = repository.clusters.save(Cluster(name = "Cleaning"))
            val read = habit("Read", learning)
            val spanish = habit("Spanish", learning)
            val mop = habit("Mop", cleaning)

            // Moved away while the editor was open: releasing it must not undo that.
            repository.clusters.moveHabit(spanish, cleaning)
            repository.clusters.save(
                Cluster(id = learning, name = "Study"),
                add = listOf(mop),
                remove = listOf(spanish),
            )

            assertEquals(learning, clusterOf(read))
            assertEquals(learning, clusterOf(mop))
            assertEquals(cleaning, clusterOf(spanish))
        }

    @Test
    fun renamingAClusterKeepsItsPlaceAndItsMembers() =
        runBlocking {
            val first = repository.clusters.save(Cluster(name = "A"))
            val second = repository.clusters.save(Cluster(name = "B"))
            val id = habit("Read", second)

            repository.clusters.save(Cluster(id = second, name = "C"))

            assertEquals(
                listOf(first, second),
                repository.clusters
                    .observe()
                    .first()
                    .map { it.id },
            )
            assertEquals(second, clusterOf(id))
        }

    @Test
    fun aMovedHabitLandsLast() =
        runBlocking {
            val cluster = repository.clusters.save(Cluster(name = "Learning"))
            val first = habit("Read")
            val second = habit("Spanish", cluster)

            repository.clusters.moveHabit(first, cluster)

            assertEquals(
                listOf(second, first),
                repository.observeHabits().first().map { it.id },
            )
            repository.clusters.moveHabit(first, null)
            assertNull(clusterOf(first))
        }

    @Test
    fun aBackupRestoresClustersOverDifferentOnes() =
        runBlocking {
            val saved =
                Cluster(
                    name = "Learning",
                    color = ClusterColor.PINK,
                    icon = ClusterIcon.LEARNING,
                )
            val cluster = repository.clusters.save(saved)
            val id = habit("Read", cluster)
            val backup = repository.exportBackup("now")

            repository.clusters.delete(cluster)
            repository.clusters.save(Cluster(name = "Something else"))
            repository.restoreBackup(backup)

            assertEquals(
                listOf(saved.copy(id = cluster)),
                repository.clusters.observe().first(),
            )
            assertEquals(cluster, clusterOf(id))
        }
}
