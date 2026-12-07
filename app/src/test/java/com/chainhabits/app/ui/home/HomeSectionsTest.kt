package com.chainhabits.app.ui.home

import com.chainhabits.app.domain.Cadence
import com.chainhabits.app.domain.Habit
import com.chainhabits.app.domain.HabitEvaluator
import com.chainhabits.app.domain.HabitStats
import com.chainhabits.app.domain.Polarity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class HomeSectionsTest {
    private val stats =
        HabitStats(
            currentStreak = 0,
            chainLength = 0,
            longestStreak = 0,
            previousBest = 0,
            completionRate = 0f,
            atRisk = false,
        )

    private fun row(
        id: Long,
        cadence: Cadence = Cadence.Daily,
        polarity: Polarity = Polarity.POSITIVE,
        count: Int = 0,
        paused: Boolean = false,
    ) = HabitRowState(
        habit =
            Habit(
                id = id,
                name = "h$id",
                cadence = cadence,
                polarity = polarity,
                createdOn = LocalDate.of(2026, 1, 1),
            ),
        cells = emptyList(),
        stats = stats,
        currentCount = count,
        weeklyTarget = (cadence as? Cadence.TimesPerWeek)?.target,
        isPaused = paused,
    )

    private val weekly = Cadence.TimesPerWeek(3)

    @Test
    fun specificDaysHabitsSitWithTheDailyOnes() {
        // Settled day by day, so they belong with Daily whatever the cadence type says.
        val sections =
            groupIntoSections(
                listOf(row(1, Cadence.SpecificDays(setOf(DayOfWeek.MONDAY))), row(2, weekly)),
                collapsed = emptySet(),
            )
        assertEquals(listOf(HomeSection.DAILY, HomeSection.WEEKLY), sections.map { it.section })
        assertEquals(listOf(1L), sections[0].rows.map { it.habit.id })
    }

    @Test
    fun sectionsKeepTheUsersOrderAndDailyComesFirst() {
        val sections =
            groupIntoSections(
                listOf(row(1, weekly), row(2), row(3, weekly), row(4)),
                collapsed = emptySet(),
            )
        assertEquals(HomeSection.DAILY, sections[0].section)
        assertEquals(listOf(2L, 4L), sections[0].rows.map { it.habit.id })
        assertEquals(listOf(1L, 3L), sections[1].rows.map { it.habit.id })
    }

    @Test
    fun anEmptySectionIsDropped() {
        val sections = groupIntoSections(listOf(row(1), row(2)), collapsed = emptySet())
        assertEquals(listOf(HomeSection.DAILY), sections.map { it.section })
    }

    @Test
    fun aCollapsedSectionStillCarriesItsRowsForTheSummary() {
        val sections = groupIntoSections(listOf(row(1), row(2, weekly)), setOf(HomeSection.DAILY))
        assertTrue(sections[0].collapsed)
        assertEquals(1, sections[0].rows.size)
        assertEquals(false, sections[1].collapsed)
    }

    @Test
    fun remainingCountsOnlyPositiveActiveUnfinishedHabits() {
        val section =
            groupIntoSections(
                listOf(
                    row(1),
                    row(2, count = 1),
                    row(3, paused = true),
                    // A negative habit with nothing logged is clean, not outstanding.
                    row(4, polarity = Polarity.NEGATIVE),
                ),
                collapsed = emptySet(),
            ).single()
        assertEquals(1, section.remaining)
        assertEquals("1 to do today", sectionSummary(section))
    }

    @Test
    fun aWeeklySectionIsDoneOnlyWhenEachQuotaIsMet() {
        val partway = groupIntoSections(listOf(row(1, weekly, count = 2)), emptySet()).single()
        assertEquals("1 to do this week", sectionSummary(partway))

        val met = groupIntoSections(listOf(row(1, weekly, count = 3)), emptySet()).single()
        assertEquals("all done this week", sectionSummary(met))
    }

    @Test
    fun aSectionWithNothingToDoHasNoSummary() {
        val section =
            groupIntoSections(
                listOf(row(1, polarity = Polarity.NEGATIVE), row(2, paused = true)),
                emptySet(),
            ).single()
        assertNull(sectionSummary(section))
    }

    @Test
    fun aHabitNotDueTodayIsNotStillToDoToday() {
        // Built through the real evaluator, as the home screen builds it.
        val today = LocalDate.of(2026, 12, 7) // a Monday
        val habit =
            Habit(
                id = 1,
                name = "Gym",
                cadence = Cadence.SpecificDays(setOf(DayOfWeek.TUESDAY)),
                createdOn = today.minusDays(30),
            )
        val timeline = HabitEvaluator.timeline(habit, emptyList(), today)
        val row =
            HabitRowState(
                habit = habit,
                cells = timeline.cells,
                stats = timeline.stats,
                currentCount = timeline.currentCount,
            )
        val section = groupIntoSections(listOf(row), emptySet()).single()
        assertEquals(0, section.remaining)
    }

    @Test
    fun theStoredKeysAreStable() {
        // These are persisted: changing one silently expands what the user folded away.
        assertEquals("daily", HomeSection.DAILY.key)
        assertEquals("weekly", HomeSection.WEEKLY.key)
        assertNull(HomeSection.fromKey("monthly"))
    }

    // --- reordering ---

    private val sectionOf =
        mapOf(1L to HomeSection.DAILY, 2L to HomeSection.WEEKLY, 3L to HomeSection.DAILY)

    @Test
    fun movingDownWithinASectionLandsAfterTheTarget() {
        assertEquals(
            listOf(2L, 3L, 1L),
            moveWithinSection(listOf(1L, 2L, 3L), 1, 3, sectionOf::get),
        )
    }

    @Test
    fun movingUpWithinASectionLandsBeforeTheTarget() {
        assertEquals(
            listOf(3L, 1L, 2L),
            moveWithinSection(listOf(1L, 2L, 3L), 3, 1, sectionOf::get),
        )
    }

    @Test
    fun aMoveIntoTheOtherSectionIsRefused() {
        assertNull(moveWithinSection(listOf(1L, 2L, 3L), 1, 2, sectionOf::get))
    }

    @Test
    fun aMoveOntoItselfOrAnUnknownHabitIsRefused() {
        assertNull(moveWithinSection(listOf(1L, 2L, 3L), 1, 1, sectionOf::get))
        assertNull(moveWithinSection(listOf(1L, 2L, 3L), 1, 9, sectionOf::get))
    }
}
