package com.chainhabits.app.ui.clusters

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.chainhabits.app.data.HabitDatabase
import com.chainhabits.app.data.HabitRepository
import com.chainhabits.app.domain.Cluster
import com.chainhabits.app.domain.Habit
import com.chainhabits.app.ui.holdAtEdge
import com.chainhabits.app.ui.theme.HabitTrackerTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class ClustersScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var db: HabitDatabase
    private lateinit var repository: HabitRepository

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

    private fun add(
        name: String,
        cluster: Long? = null,
    ): Long =
        runBlocking {
            repository.addHabit(
                Habit(name = name, createdOn = LocalDate.now(), clusterId = cluster),
            )
        }

    private fun addCluster(name: String): Long =
        runBlocking { repository.clusters.save(Cluster(name = name)) }

    private fun clusterOf(habit: Long): Long? =
        runBlocking { repository.getHabit(habit) }?.clusterId

    private fun show() {
        val model = ClustersViewModel(repository)
        compose.setContent {
            HabitTrackerTheme { ClustersScreen(onBack = {}, viewModel = model) }
        }
    }

    private fun awaitText(text: String) =
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }

    private fun nameField() = compose.onNode(hasSetTextAction())

    private fun member(name: String) = compose.onNode(hasText(name) and isToggleable())

    @Test
    fun aNewClusterTakesTheHabitsTickedForIt() {
        val mop = add("Mop")
        val read = add("Read")
        show()
        compose.onNodeWithContentDescription("New cluster").performClick()
        awaitText("New cluster")

        nameField().performTextInput("House cleaning")
        member("Mop").performScrollTo().performClick()
        compose.onNodeWithText("Create").performClick()

        awaitText("1 habit")
        compose.onNodeWithText("House cleaning").assertExists()
        assertEquals(1L, clusterOf(mop))
        assertNull(clusterOf(read))
    }

    @Test
    fun aNameAlreadyTakenIsRefused() {
        addCluster("Learning")
        show()
        awaitText("Learning")
        compose.onNodeWithContentDescription("New cluster").performClick()
        awaitText("New cluster")

        compose.onNodeWithText("Create").assertIsNotEnabled()
        nameField().performTextInput("learning")
        compose.onNodeWithText("You already have a \"learning\".").assertExists()
        compose.onNodeWithText("Create").assertIsNotEnabled()
    }

    @Test
    fun deletingAClusterAsksFirstAndKeepsTheHabits() {
        val cluster = addCluster("Learning")
        val read = add("Read", cluster)
        show()
        awaitText("Learning")
        compose.onNodeWithText("Learning").performClick()
        awaitText("Edit cluster")
        compose.onNodeWithText("Delete cluster").performScrollTo().performClick()
        awaitText("Delete \"Learning\"?")
        assertEquals(cluster, clusterOf(read))

        compose.onNodeWithText("Delete").performClick()
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithText("Learning").fetchSemanticsNodes().isEmpty()
        }
        assertNull(clusterOf(read))
    }

    /** The same dragging as the home screen, but with no tray and a list of its own. */
    @Test
    fun aClusterHeldAtTheEdgeTravelsToTheEndOfTheListAndBack() {
        val ids = (1..LONG_LIST).map { addCluster("Cluster $it") }
        show()
        awaitText("Cluster 1")

        compose.holdAtEdge("Cluster 1", down = true)
        awaitOrder(ids.drop(1) + ids.first())
        compose.holdAtEdge("Cluster 1", down = false)
        awaitOrder(ids)
    }

    private fun awaitOrder(expected: List<Long>) {
        val seen = {
            runBlocking {
                repository.clusters
                    .observe()
                    .first()
                    .map { it.id }
            }
        }
        runCatching { compose.waitUntil(TIMEOUT) { seen() == expected } }
        assertEquals(expected, seen())
    }

    private companion object {
        const val LONG_LIST = 20
        const val TIMEOUT = 5_000L
    }
}
