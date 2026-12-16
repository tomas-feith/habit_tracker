package com.chainhabits.app.widget

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.chainhabits.app.data.HabitDatabase
import com.chainhabits.app.data.HabitRepository
import com.chainhabits.app.domain.Cluster
import com.chainhabits.app.domain.Habit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** The widget cannot be driven from a test, but the rows it draws and its refreshes can. */
@RunWith(AndroidJUnit4::class)
class WidgetOrderTest {
    private lateinit var db: HabitDatabase
    private lateinit var repository: HabitRepository
    private var refreshes = 0

    private val today: LocalDate = LocalDate.now()

    @Before
    fun open() {
        db =
            Room
                .inMemoryDatabaseBuilder(
                    InstrumentationRegistry.getInstrumentation().targetContext,
                    HabitDatabase::class.java,
                ).build()
        repository = HabitRepository(db.habitDao()) { refreshes++ }
    }

    @After
    fun close() {
        db.close()
    }

    private suspend fun add(
        name: String,
        cluster: Long? = null,
    ) = repository.addHabit(Habit(name = name, createdOn = today, clusterId = cluster))

    private suspend fun names() = repository.observeWidgetRows(today).first().map { it.name }

    @Test
    fun rowsFollowTheClusterOrderAndEveryChangeToItRefreshes() =
        runBlocking {
            val learning = repository.clusters.save(Cluster(name = "Learning"))
            val cleaning = repository.clusters.save(Cluster(name = "Cleaning"))
            val walk = add("Walk")
            add("Mop", cleaning)
            add("Read", learning)
            add("Dust", cleaning)
            assertEquals(listOf("Read", "Mop", "Dust", "Walk"), names())

            refreshes = 0
            repository.clusters.applyOrder(listOf(cleaning, learning))
            assertEquals(listOf("Mop", "Dust", "Read", "Walk"), names())
            repository.clusters.moveHabit(walk, cleaning)
            assertEquals(listOf("Mop", "Dust", "Walk", "Read"), names())
            repository.clusters.delete(cleaning)
            assertEquals(listOf("Read", "Mop", "Dust", "Walk"), names())
            assertEquals(3, refreshes)
        }
}
