package com.chainhabits.app.ui.home

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isOff
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.chainhabits.app.data.CollapsedSections
import com.chainhabits.app.data.HabitDatabase
import com.chainhabits.app.data.HabitRepository
import com.chainhabits.app.data.OpenClusters
import com.chainhabits.app.domain.Cadence
import com.chainhabits.app.domain.Cluster
import com.chainhabits.app.domain.Habit
import com.chainhabits.app.domain.Polarity
import com.chainhabits.app.domain.Strictness
import com.chainhabits.app.ui.holdAtEdge
import com.chainhabits.app.ui.theme.HabitTrackerTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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
import java.util.concurrent.atomic.AtomicInteger

/**
 * The home screen, driven end to end against a real database.
 *
 * A real repository rather than a stubbed view model: what is worth pinning here is that a
 * tap reaches storage and comes back through the flow as a changed tile, and a stub would
 * assert only that the screen calls the function the screen calls.
 */
@RunWith(AndroidJUnit4::class)
class HomeScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var db: HabitDatabase
    private lateinit var repository: HabitRepository

    /** Writes that have finished, rather than merely become visible to a reader. */
    private val saves = AtomicInteger()

    private val today: LocalDate = LocalDate.now()

    @Before
    fun open() {
        db =
            Room
                .inMemoryDatabaseBuilder(
                    InstrumentationRegistry.getInstrumentation().targetContext,
                    HabitDatabase::class.java,
                ).build()
        repository = HabitRepository(db.habitDao()) { saves.incrementAndGet() }
    }

    @After
    fun close() {
        db.close()
    }

    private fun add(
        name: String,
        cadence: Cadence = Cadence.Daily,
        polarity: Polarity = Polarity.POSITIVE,
        strictness: Strictness = Strictness.STANDARD,
        createdDaysAgo: Long = 30,
        cluster: Long? = null,
    ): Long =
        runBlocking {
            repository.addHabit(
                Habit(
                    name = name,
                    polarity = polarity,
                    strictness = strictness,
                    cadence = cadence,
                    createdOn = today.minusDays(createdDaysAgo),
                    clusterId = cluster,
                ),
            )
        }

    private var opened: Long? = null

    /** In memory, so one test's folded section does not carry into the next. */
    private class FakeCollapsedSections : CollapsedSections {
        private val keys = MutableStateFlow(emptySet<String>())

        override val collapsed: StateFlow<Set<String>> = keys

        override suspend fun setCollapsed(
            key: String,
            collapsed: Boolean,
        ) {
            keys.value = if (collapsed) keys.value + key else keys.value - key
        }
    }

    private val sections = FakeCollapsedSections()
    private val openClusters = OpenClusters()

    private fun show() {
        // Built outside setContent: constructing a view model inside a composable is a
        // lint error, and it would also be rebuilt on every recomposition.
        val model = HomeViewModel(repository, sections, openClusters)
        compose.setContent {
            HabitTrackerTheme {
                HomeScreen(
                    onAddHabit = {},
                    onOpenHabit = { opened = it },
                    onOpenBackup = {},
                    onOpenStats = {},
                    viewModel = model,
                )
            }
        }
    }

    /** Waits for text that arrives via a database flow rather than the click itself. */
    private fun awaitText(text: String) =
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }

    private fun tileCount(): Int =
        compose.onAllNodesWithContentDescription("Done today").fetchSemanticsNodes().size

    /**
     * Waits for the tile itself to settle, not for the row that caused it.
     *
     * Waiting on the database and then asserting on the tile is a race: the write lands
     * first and the flow, the view model and the recomposition all happen after it. A fast
     * phone hides that and a CI emulator does not.
     */
    private fun awaitTile(on: Boolean) =
        compose.waitUntil(TIMEOUT) {
            compose
                .onAllNodes(hasContentDescription("Done today") and if (on) isOn() else isOff())
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

    @Test
    fun anEmptyLibraryInvitesTheFirstHabit() {
        show()
        awaitText("Start one chain")
        compose.onNodeWithText("Start one chain").assertExists()
    }

    @Test
    fun aHabitShowsItsNameAndItsChain() {
        val id = add("Read")
        runBlocking {
            val habit = repository.getHabit(id)!!
            repository.logEvent(habit, today.minusDays(1))
            repository.logEvent(habit, today)
        }

        show()
        awaitText("Read")
        compose.onNodeWithText("Read").assertExists()
        // Two consecutive good days, today included.
        compose.onNodeWithText("2").assertExists()
        compose.onNodeWithText("DAYS").assertExists()
    }

    @Test
    fun tappingTheTileLogsTodayAndTappingAgainUndoesIt() {
        add("Read")
        show()
        awaitText("Read")

        compose.onNodeWithContentDescription("Done today").assertIsOff()

        compose.onNodeWithContentDescription("Done today").performClick()
        awaitTile(on = true)
        assertEquals(
            "the tap must reach storage, not just the tile",
            1,
            runBlocking { loggedToday() },
        )

        // A daily habit toggles: the same tap undoes it.
        compose.onNodeWithContentDescription("Done today").performClick()
        awaitTile(on = false)
        assertEquals(0, runBlocking { loggedToday() })
    }

    private suspend fun loggedToday(): Int =
        db
            .habitDao()
            .allEntries()
            .filter { it.date == today }
            .sumOf { it.count }

    @Test
    fun aNegativeHabitOffersASlipButtonRatherThanACheckbox() {
        add("No takeaway", polarity = Polarity.NEGATIVE)
        show()
        awaitText("No takeaway")

        // Tapping a checked box to record a failure is backwards, and far too easy to hit.
        compose.onNodeWithText("I slipped").assertExists()
        assertEquals("a negative habit must not show a tick tile", 0, tileCount())
    }

    @Test
    fun aWeeklyHabitAccumulatesInsteadOfToggling() {
        add("Workout", cadence = Cadence.TimesPerWeek(3))
        show()
        awaitText("Workout")

        compose.onNodeWithText("Log one").performClick()
        awaitText("1 of 3 this week")
        compose.onNodeWithText("Log one").performClick()
        awaitText("2 of 3 this week")

        // The fourth workout in a 3x week is a fourth workout, not an undo of the third.
        assertEquals(2, runBlocking { loggedToday() })
    }

    @Test
    fun theNeverMissTwiceBannerAppearsAfterASingleMiss() {
        val id = add("Read", createdDaysAgo = 10)
        runBlocking {
            // Good until the day before yesterday, then one miss. Yesterday is the last
            // settled period, so the chain is intact but at risk.
            val habit = repository.getHabit(id)!!
            (2L..9L).forEach { repository.logEvent(habit, today.minusDays(it)) }
        }

        show()
        awaitText("Never miss twice")
        compose.onNodeWithText("don't miss twice").assertExists()
    }

    @Test
    fun aPausedHabitReadsAsSuspendedAndOffersNothingToLog() {
        val id = add("Read")
        runBlocking { repository.pauseHabit(id, today) }

        show()
        awaitText("paused")
        // Leaving a live control would invite taps that quietly restart judging a habit
        // the user deliberately suspended.
        assertEquals(0, tileCount())
    }

    @Test
    fun tappingTheCardOpensThatHabit() {
        val id = add("Read")
        show()
        awaitText("Read")

        compose.onNodeWithText("Read").performClick()

        assertEquals(id, opened)
    }

    @Test
    fun theMosaicIsDescribedRatherThanLeftAsABareCanvas() {
        // Created today, so the strip holds exactly one cell and the summary is exact.
        val id = add("Read", createdDaysAgo = 0)
        runBlocking { repository.logEvent(repository.getHabit(id)!!, today) }

        show()
        awaitText("Read")

        // The strip is a Canvas, so without this the app's entire progress display is
        // invisible to a screen reader.
        compose
            .onNodeWithContentDescription("1 good and 0 missed over the last 1 recorded periods")
            .assertExists()
    }

    /**
     * The picker pauses what was chosen and nothing else.
     *
     * The point of it: going away rarely suspends everything - the gym stops, the reading
     * does not - and the switch this replaced could only say "all" or "none".
     */
    @Test
    fun thePickerPausesOnlyTheHabitsChosen() {
        val read = add("Read")
        add("Workout")
        show()
        awaitText("Read")

        compose.onNodeWithContentDescription("Pause habits").performClick()
        awaitText("Pause habits")
        pickerRow("Read").performClick()
        compose.onNodeWithText("Done").performClick()

        awaitText("paused")
        assertEquals(listOf(read), runBlocking { db.habitDao().pausedHabitIds() })
    }

    @Test
    fun thePickerRecordsWhyAndTheRowSaysIt() {
        add("Read")
        show()
        awaitText("Read")

        compose.onNodeWithContentDescription("Pause habits").performClick()
        awaitText("Pause habits")
        compose.onNodeWithText("All").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("On vacation")
        compose.onNodeWithText("Done").performClick()

        // The reason is the whole point of the field: "paused" alone only raises the
        // question it already has the answer to.
        awaitText("paused - On vacation")
    }

    @Test
    fun unpickingAHabitInThePickerResumesIt() {
        val id = add("Read")
        runBlocking { repository.pauseHabit(id, today, "On vacation") }
        show()
        awaitText("paused - On vacation")

        compose.onNodeWithContentDescription("Pause habits").performClick()
        awaitText("Pause habits")
        // It opens showing what is already true, so resuming is unticking.
        pickerRow("Read").performClick()
        compose.onNodeWithText("Done").performClick()

        // The tile coming back is the habit being judged again, which is the real change.
        awaitTile(on = false)
        assertNull(runBlocking { db.habitDao().pausedHabitIds().firstOrNull() })
    }

    /**
     * A habit paused while the dialog sits open must not be resumed by closing it.
     *
     * The dialog holds a snapshot from the moment it opened - the widget, a reminder or
     * midnight can all move the database under it - so it applies what the user actually
     * ticked and unticked rather than treating that snapshot as the whole truth.
     */
    @Test
    fun thePickerLeavesHabitsTheUserNeverTouchedAlone() {
        val read = add("Read")
        val workout = add("Workout")
        show()
        awaitText("Read")

        compose.onNodeWithContentDescription("Pause habits").performClick()
        awaitText("Pause habits")
        pickerRow("Read").performClick()

        // Something else pauses Workout while the dialog is open.
        runBlocking { repository.pauseHabit(workout, today, "Injured leg") }

        compose.onNodeWithText("Done").performClick()
        compose.waitUntil(TIMEOUT) {
            runBlocking { db.habitDao().pausedHabitIds() }.size == 2
        }

        assertEquals(
            setOf(read, workout),
            runBlocking { db.habitDao().pausedHabitIds() }.toSet(),
        )
        // Untouched means untouched: its own message is still on it.
        assertEquals("Injured leg", runBlocking { db.habitDao().openPauseFor(workout) }?.reason)
        compose.onNodeWithText("Pause habits").assertDoesNotExist()
    }

    /**
     * The picker's line for one habit.
     *
     * Matched on being toggleable, because the card behind the dialog carries the same
     * name and only the picker's line is a checkbox.
     */
    private fun pickerRow(name: String) = compose.onNode(hasText(name) and isToggleable())

    // --- The record caption -------------------------------------------------------
    //
    // Driven through the real evaluator rather than a stubbed HabitStats, because the bug
    // these cover was in how the stats were *derived*: longestStreak counts the run in
    // progress, so a hand-built stats object would happily assert a record the real
    // evaluator could never produce.
    //
    // Only the caption is covered. The other half of the celebration - the pulse on the
    // hero number and its haptic - carries no semantics and is invisible to this harness.
    // That is also why the caption exists: it is the part of the flourish a screen reader
    // can reach.

    /** Logs [days] as offsets back from today, so the runs read the way they are described. */
    private fun log(
        id: Long,
        days: Iterable<Long>,
    ) = runBlocking {
        val habit = repository.getHabit(id)!!
        days.forEach { repository.logEvent(habit, today.minusDays(it)) }
    }

    @Test
    fun aRunPastItsPreviousBestIsCalledTheBestEver() {
        val id = add("Read", createdDaysAgo = 20)
        // A five-day run that ends in two misses, then fourteen days up to today.
        log(id, (16L..20L))
        log(id, (0L..13L))

        show()
        awaitText("Read")

        // 14 beats the 5 that already ended, so this is genuinely a new best.
        compose.onNodeWithText("14").assertIsDisplayed()
        compose.onNodeWithText("best ever").assertIsDisplayed()
    }

    @Test
    fun merelyEquallingThePreviousBestIsNotCalledTheBestEver() {
        val id = add("Read", createdDaysAgo = 20)
        // A five-day run that ended, and a five-day run in progress. Exactly equal.
        log(id, (16L..20L))
        log(id, (0L..4L))

        show()
        awaitText("Read")
        compose.onNodeWithText("5").assertIsDisplayed()

        // The bug this pins: longestStreak includes the live run, so it reads 5 here just
        // as it does when the record really is being broken. Comparing against it called
        // this a record.
        compose.onNodeWithText("best ever").assertDoesNotExist()
    }

    @Test
    fun theFirstDayOfABrandNewHabitIsNotCalledTheBestEver() {
        val id = add("Read", createdDaysAgo = 0)
        log(id, listOf(0L))

        show()
        awaitText("Read")
        compose.onNodeWithText("1").assertIsDisplayed()

        // Trivially the best it has ever done, and worth nothing.
        compose.onNodeWithText("best ever").assertDoesNotExist()
    }

    @Test
    fun aFirstRunIsCalledTheBestEverOnceItIsWorthSaying() {
        val id = add("Read", createdDaysAgo = 2)
        log(id, (0L..2L))

        show()
        awaitText("Read")

        // Nothing broken behind it, so there is no previous best to beat - the floor is
        // what makes this the first moment worth marking.
        compose.onNodeWithText("3").assertIsDisplayed()
        compose.onNodeWithText("best ever").assertIsDisplayed()
    }

    @Test
    fun aNegativeHabitIsStillToldWhenItIsAtItsBest() {
        // Never slipped since it was created, so every settled day is clean.
        add("No takeaway", polarity = Polarity.NEGATIVE, strictness = Strictness.STRICT)

        show()
        awaitText("No takeaway")

        // The caption is not gated on polarity even though the flourish is: a negative
        // habit's record arrives at midnight rather than in response to anything the user
        // did, which is a reason not to buzz about it, not a reason to hide it.
        compose.onNodeWithText("best ever").assertIsDisplayed()
    }

    @Test
    fun aNegativeHabitRebuildingAfterASlipReadsAsCleanRatherThanBest() {
        val id = add("No takeaway", polarity = Polarity.NEGATIVE, strictness = Strictness.STRICT)
        log(id, listOf(1L))

        show()
        awaitText("No takeaway")

        // Yesterday's slip ended a long clean run, so the day since it is nowhere near a
        // record and the row falls back to saying what it is rather than what it achieved.
        compose.onNodeWithText("clean").assertIsDisplayed()
        compose.onNodeWithText("best ever").assertDoesNotExist()
    }

    @Test
    fun aPausedHabitIsNotCongratulatedForStandingStill() {
        val id = add("Read", createdDaysAgo = 20)
        log(id, (0L..13L))
        runBlocking { repository.pauseHabit(id, today) }

        show()
        awaitText("paused")

        // A record held by a suspended habit is not being set by anything the user is
        // doing, so there is nothing to celebrate.
        compose.onNodeWithText("best ever").assertDoesNotExist()
    }

    // --- Daily and Weekly sections -------------------------------------------------

    @Test
    fun aListOfOnlyDailyHabitsHasNoSectionHeader() {
        add("Read")
        show()
        awaitText("Read")

        compose.onNodeWithText("Daily").assertDoesNotExist()
    }

    @Test
    fun mixedHabitsAreGroupedUnderDailyAndWeekly() {
        add("Read")
        add("Workout", cadence = Cadence.TimesPerWeek(3))
        show()
        awaitText("Workout")

        compose.onNodeWithText("Daily").assertExists()
        compose.onNodeWithText("Weekly").assertExists()
        compose.onNodeWithText("1 to do today").assertExists()
    }

    @Test
    fun collapsingASectionHidesItsHabitsButKeepsItsSummary() {
        add("Read")
        add("Workout", cadence = Cadence.TimesPerWeek(3))
        show()
        awaitText("Read")

        compose.onNodeWithText("Daily").performClick()
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithText("Read").fetchSemanticsNodes().isEmpty()
        }
        assertEquals(setOf("daily"), sections.collapsed.value)
        // Folded away is not forgotten: the header still says what is outstanding.
        compose.onNodeWithText("1 to do today").assertExists()
        compose.onNodeWithText("Workout").assertExists()

        compose.onNodeWithText("Daily").performClick()
        awaitText("Read")
    }

    // --- clusters ------------------------------------------------------------------

    private fun addCluster(name: String): Long =
        runBlocking { repository.clusters.save(Cluster(name = name)) }

    private fun gone(text: String) =
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty()
        }

    @Test
    fun clustersOpenFoldedAndSayWhatIsStillToDo() {
        val learning = addCluster("Learning")
        add("Read", cluster = learning)
        add("Course", cadence = Cadence.TimesPerWeek(2), cluster = learning)
        add("Walk")
        show()
        awaitText("Learning")

        compose.onNodeWithText("Read").assertDoesNotExist()
        compose.onNodeWithText("1 to do today, 1 this week").assertExists()
        // And by name, today's first.
        compose.onNodeWithText("Read, Course 0/2").assertExists()
        compose.onNodeWithText("Other").assertExists()
        compose.onNodeWithText("Daily").assertDoesNotExist()

        compose.onNodeWithText("Learning").performClick()
        awaitText("Read")
        // Open, the rows say it, not the tile.
        compose.onNodeWithText("Read, Course 0/2").assertDoesNotExist()
        // Only the one that was tapped: "Walk" is still just a name on the folded Other.
        compose.onAllNodesWithText("Walk").assertCountEquals(1)
        compose.onNode(hasText("Walk") and hasText("Other")).assertExists()

        // What leaving the app does.
        openClusters.foldAll()
        gone("Read")
    }

    @Test
    fun thePickerPausesAWholeCluster() {
        val cleaning = addCluster("House cleaning")
        val mop = add("Mop", cluster = cleaning)
        val dust = add("Dust", cluster = cleaning)
        add("Read")
        show()
        awaitText("House cleaning")

        compose.onNodeWithContentDescription("Pause habits").performClick()
        awaitText("Pause habits")
        pickerRow("House cleaning").performClick()
        compose.onNodeWithText("Done").performClick()

        compose.waitUntil(TIMEOUT) {
            runBlocking { db.habitDao().pausedHabitIds() }.toSet() == setOf(mop, dust)
        }
    }

    @Test
    fun draggingAHabitOntoAClusterMovesItThere() {
        val learning = addCluster("Learning")
        addCluster("Empty one")
        add("Spanish", cluster = learning)
        val read = add("Read")
        show()
        awaitText("Other")
        compose.onNodeWithText("Other").performClick()
        awaitText("Read")

        dragOnto("Read") { compose.onAllNodesWithText("Learning")[0].fetchSemanticsNode() }

        compose.waitUntil(TIMEOUT) {
            runBlocking { repository.getHabit(read) }?.clusterId == learning
        }
    }

    @Test
    fun anEmptyClusterCanBeFilledFromTheTray() {
        // It has no header to drop on, so the tray is the only way in.
        val empty = addCluster("Empty one")
        val read = add("Read")
        show()
        awaitText("Read")
        compose.onNodeWithText("Empty one").assertDoesNotExist()

        dragOnto("Read") { compose.onNodeWithText("Empty one").fetchSemanticsNode() }

        compose.waitUntil(TIMEOUT) {
            runBlocking { repository.getHabit(read) }?.clusterId == empty
        }
    }

    @Test
    fun aLongPressLetGoInPlaceMovesNothing() {
        addCluster("Empty one")
        val read = add("Read")
        show()
        awaitText("Read")

        compose.onNodeWithText("Read").performTouchInput {
            down(center)
            advanceEventTime(LONG_PRESS_MS)
            up()
        }
        compose.waitForIdle()

        assertNull(runBlocking { repository.getHabit(read) }?.clusterId)
        compose.onNodeWithText("Drop on a cluster to move it").assertDoesNotExist()
    }

    /**
     * A card held at the bottom edge is carried to the end of a list several screens long.
     *
     * In one drag, with the finger still: what is on screen when the drag starts is only the
     * first few, so nothing but the list scrolling under it can get the card there.
     */
    @Test
    fun aCardHeldAtTheEdgeTravelsToTheEndOfTheListAndBack() {
        val ids = (1..LONG_LIST).map { add("Habit $it") }
        show()
        awaitText("Habit 1")

        // A row that has been touched reports a cancelled drag when it scrolls away, which
        // must not be mistaken for the one in progress.
        compose.onNodeWithText("Habit 2").performClick()

        holdAtEdge("Habit 1", down = true)
        assertEquals(ids.drop(1) + ids.first(), order())

        holdAtEdge("Habit 1", down = false)
        assertEquals(ids, order())
    }

    /** With clusters there is a tray over one end of the list, which must not be in the way. */
    @Test
    fun aCardInAClusterTravelsTheWholeListPastTheTray() {
        val cluster = addCluster("Learning")
        val ids = (1..LONG_LIST).map { add("Habit $it", cluster = cluster) }
        show()
        awaitText("Learning")
        compose.onNodeWithText("Learning").performClick()
        awaitText("Habit 1")

        holdAtEdge("Habit 1", down = true)
        assertEquals(ids.drop(1) + ids.first(), order())
        holdAtEdge("Habit 1", down = false)
        assertEquals(ids, order())
    }

    /** The order from an earlier drag must not go on deciding what can be moved. */
    @Test
    fun aHabitAddedAfterADragCanBeDraggedToo() {
        val first = add("Habit 1")
        val second = add("Habit 2")
        show()
        awaitText("Habit 2")
        holdAtEdge("Habit 1", down = true)
        assertEquals(listOf(second, first), order())

        val added = add("Habit 3")
        awaitText("Habit 3")
        holdAtEdge("Habit 3", down = false)
        assertEquals(listOf(added, second, first), order())
    }

    private fun order(): List<Long> =
        runBlocking { repository.observeHabits().first() }.map { it.id }

    /** Drags [name] to one end of the screen, holds it there, and waits for the save. */
    private fun holdAtEdge(
        name: String,
        down: Boolean,
    ) {
        val before = saves.get()
        compose.holdAtEdge(name, down)
        compose.waitUntil(TIMEOUT) { saves.get() > before }
        compose.onNodeWithText(name).assertIsDisplayed()
        assertEquals("one drop is one save", before + 1, saves.get())
    }

    /**
     * Holds the card named [name], then carries it to [target].
     *
     * The target is looked up only once the drag is under way, because the tray does not
     * exist before that.
     */
    private fun dragOnto(
        name: String,
        target: () -> SemanticsNode,
    ) {
        val card = compose.onNodeWithText(name)
        val origin = card.fetchSemanticsNode().boundsInRoot
        card.performTouchInput {
            down(center)
            advanceEventTime(LONG_PRESS_MS)
            // Past the touch slop, so the drag is recognised.
            moveBy(Offset(0f, 1f))
        }
        compose.waitForIdle()
        awaitText("Drop on a cluster to move it")

        val step = (target().boundsInRoot.center - origin.center) / DRAG_STEPS.toFloat()
        repeat(DRAG_STEPS) {
            card.performTouchInput { moveBy(step) }
            compose.waitForIdle()
        }
        card.performTouchInput { up() }
    }

    private companion object {
        const val LONG_PRESS_MS = 1_000L
        const val DRAG_STEPS = 10
        const val LONG_LIST = 12
        const val TIMEOUT = 5_000L
    }
}
