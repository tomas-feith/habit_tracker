package com.chainhabits.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Driven through the real evaluator, for the reason given in [InsightsTest]. */
class ClusterInsightsTest {
    // A Wednesday.
    private val today = LocalDate.of(2026, 12, 9)
    private val from = HabitEvaluator.weekStart(today).minusWeeks(4)
    private var nextId = 1L

    private val cleaning = Cluster(id = 1, name = "House cleaning")
    private val learning = Cluster(id = 2, name = "Learning")

    private fun habit(
        loggedDaysAgo: Iterable<Long>,
        cluster: Cluster? = cleaning,
        cadence: Cadence = Cadence.Daily,
        createdDaysAgo: Long = 100,
        pauses: (Long) -> List<Pause> = { emptyList() },
    ): EvaluatedHabit {
        val habit =
            Habit(
                id = nextId++,
                name = "h$nextId",
                cadence = cadence,
                createdOn = today.minusDays(createdDaysAgo),
                clusterId = cluster?.id,
            )
        val entries = loggedDaysAgo.map { Entry(habit.id, today.minusDays(it), 1) }
        val paused = pauses(habit.id)
        return EvaluatedHabit(habit, HabitEvaluator.timeline(habit, entries, today, paused), paused)
    }

    private val always = 0L..100L
    private val never = emptyList<Long>()

    private fun stats(vararg habits: EvaluatedHabit) =
        ClusterInsights.clusters(
            habits.toList(),
            listOf(cleaning, learning),
            from,
            from.minusWeeks(4),
            today,
        )

    @Test
    fun eachClusterIsAveragedOverItsOwnHabits() {
        val result = stats(habit(always), habit(never), habit(always, learning), habit(never, null))
        assertEquals(listOf(cleaning, learning, null), result.map { it.cluster })
        assertEquals(listOf(0.5f, 1f, 0f), result.map { it.average })
    }

    @Test
    fun withNoHabitInAClusterThereIsNothingToSay() {
        assertTrue(stats(habit(always, null), habit(never, null)).isEmpty())
    }

    @Test
    fun theChangeComparesWithTheStretchJustBefore() {
        // Everything in the window, nothing in the four weeks before it.
        val inWindow = (0L..100L).filter { !today.minusDays(it).isBefore(from) }
        assertEquals(1f, stats(habit(inWindow)).single().change!!, 0.001f)
    }

    @Test
    fun aNewHabitDoesNotMakeItsClusterLookLikeItIsSlipping() {
        // Never done, but also not there in the stretch before. Nothing else changed.
        val result = stats(habit(always), habit(never, createdDaysAgo = 25)).single()
        assertEquals(0f, result.change!!, 0.001f)
        assertTrue(result.average!! < 1f)
    }

    @Test
    fun aClusterOfOnlyNewHabitsHasNothingToCompare() {
        assertNull(stats(habit(never, createdDaysAgo = 25)).single().change)
    }

    @Test
    fun aShortStretchBeforeIsNotCompared() {
        val h = habit(always)
        val result =
            ClusterInsights.clusters(listOf(h), listOf(cleaning), from, from.minusWeeks(3), today)
        assertNotNull(result.single().average)
        assertNull(result.single().change)
    }

    @Test
    fun aSweepNeedsEveryHabitDoneThatDay() {
        // Judged days run from `from` through yesterday, plus today because both are done.
        val sweeps =
            ClusterInsights.sweeps(
                listOf(habit(always), habit(always.filter { it != 3L && it != 5L })),
                from,
                today,
            )!!
        assertEquals(2, sweeps.periods - sweeps.swept)
        assertEquals(false, sweeps.weekly)
    }

    @Test
    fun aDayWithOnlyOneHabitDueIsNotASweep() {
        // The second habit is paused throughout, so no day ever has two to do.
        val paused =
            habit(never, pauses = { id ->
                listOf(Pause(habitId = id, start = today.minusDays(100), end = null))
            })
        assertNull(ClusterInsights.sweeps(listOf(habit(always), paused), from, today))
    }

    @Test
    fun aClusterOfWeeklyHabitsIsSweptByTheWeek() {
        val once = Cadence.TimesPerWeek(1)
        // The daily habit is alone in its kind, so it is left out rather than mixed in.
        val sweeps =
            ClusterInsights.sweeps(
                listOf(habit(always, cadence = once), habit(always, cadence = once), habit(never)),
                from,
                today,
            )!!
        assertTrue(sweeps.weekly)
        assertEquals(sweeps.periods, sweeps.swept)
        assertTrue(sweeps.periods in 4..5)
    }

    @Test
    fun theWeakLinkIsTheHabitWellBehindTheRest() {
        val laggard = habit(never)
        val link =
            ClusterInsights.weakLink(listOf(habit(always), laggard, habit(always)), from, today)
        assertEquals(laggard.habit, link?.habit)
        assertEquals(1f, link!!.othersRate, 0.001f)
    }

    @Test
    fun habitsThatKeepPaceHaveNoWeakLink() {
        val almost = habit(always.filter { it != 10L })
        assertNull(ClusterInsights.weakLink(listOf(habit(always), almost), from, today))
        assertNull(ClusterInsights.weakLink(listOf(habit(never)), from, today))
    }

    @Test
    fun unassignedHabitsAreAveragedButNotCompared() {
        val other = stats(habit(always), habit(always, null), habit(never, null)).last()
        assertNull(other.cluster)
        assertNotNull(other.average)
        assertNull(other.sweeps)
        assertNull(other.weakLink)
    }
}
