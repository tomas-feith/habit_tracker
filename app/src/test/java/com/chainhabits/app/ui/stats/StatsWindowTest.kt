package com.chainhabits.app.ui.stats

import com.chainhabits.app.domain.Entry
import com.chainhabits.app.domain.EvaluatedHabit
import com.chainhabits.app.domain.Habit
import com.chainhabits.app.domain.HabitEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class StatsWindowTest {
    private val today = LocalDate.of(2026, 12, 9)

    private fun evaluated(
        createdDaysAgo: Long,
        loggedDaysAgo: Iterable<Long>,
    ): EvaluatedHabit {
        val habit = Habit(id = 1, name = "h", createdOn = today.minusDays(createdDaysAgo))
        val entries = loggedDaysAgo.map { Entry(1, today.minusDays(it), 1) }
        return EvaluatedHabit(habit, HabitEvaluator.timeline(habit, entries, today), emptyList())
    }

    @Test
    fun aRangedWindowIsWholeSettledWeeks() {
        val start = StatsViewModel.windowStart(emptyList(), StatsRange.THREE_MONTHS, today)
        assertEquals(HabitEvaluator.weekStart(today).minusWeeks(13), start)
    }

    @Test
    fun allTimeStartsAtTheOldestHabit() {
        val h = evaluated(createdDaysAgo = 40, loggedDaysAgo = emptyList())
        assertEquals(
            today.minusDays(40),
            StatsViewModel.windowStart(listOf(h), StatsRange.ALL, today),
        )
    }

    @Test
    fun theWindowIsComparedWithTheOneBeforeIt() {
        // Done throughout the last 3 months, nothing in the 3 before them.
        val h = evaluated(createdDaysAgo = 200, loggedDaysAgo = (0L..93L))
        val state = StatsViewModel.build(listOf(h), StatsRange.THREE_MONTHS, today)
        assertEquals(13, state.weeks.size)
        assertEquals(1f, state.change!!, 0.001f)
    }

    @Test
    fun allTimeHasNothingBeforeItToCompareWith() {
        val h = evaluated(createdDaysAgo = 60, loggedDaysAgo = (0L..60L))
        assertNull(StatsViewModel.build(listOf(h), StatsRange.ALL, today).change)
    }

    @Test
    fun theDeltaIsSaidInPoints() {
        assertEquals("Up 6 points on the period before.", consistencyDelta(0.06f))
        assertEquals("Down 10 points on the period before.", consistencyDelta(-0.1f))
        assertEquals("Level with the period before.", consistencyDelta(0f))
        assertNull(consistencyDelta(null))
    }
}
