package com.chainhabits.app.ui.home

import com.chainhabits.app.domain.Cadence
import com.chainhabits.app.domain.Cluster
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
        cluster: Long? = null,
    ) = HabitRowState(
        habit =
            Habit(
                id = id,
                name = "h$id",
                cadence = cadence,
                polarity = polarity,
                createdOn = LocalDate.of(2026, 1, 1),
                clusterId = cluster,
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
            )
        assertEquals(listOf(PeriodSection.DAILY, PeriodSection.WEEKLY), sections.map { it.section })
        assertEquals(listOf(1L), sections[0].rows.map { it.habit.id })
    }

    @Test
    fun sectionsKeepTheUsersOrderAndDailyComesFirst() {
        val sections =
            groupIntoSections(
                listOf(row(1, weekly), row(2), row(3, weekly), row(4)),
            )
        assertEquals(PeriodSection.DAILY, sections[0].section)
        assertEquals(listOf(2L, 4L), sections[0].rows.map { it.habit.id })
        assertEquals(listOf(1L, 3L), sections[1].rows.map { it.habit.id })
    }

    @Test
    fun anEmptySectionIsDropped() {
        val sections = groupIntoSections(listOf(row(1), row(2)))
        assertEquals(listOf(PeriodSection.DAILY), sections.map { it.section })
    }

    @Test
    fun aCollapsedSectionStillCarriesItsRowsForTheSummary() {
        val sections = groupIntoSections(listOf(row(1), row(2, weekly)), collapsed = setOf("daily"))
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
            ).single()
        assertEquals(1, section.remainingToday)
        assertEquals("1 to do today", section.summary)
    }

    @Test
    fun aWeeklySectionIsDoneOnlyWhenEachQuotaIsMet() {
        val partway = groupIntoSections(listOf(row(1, weekly, count = 2))).single()
        assertEquals("1 to do this week", partway.summary)

        val met = groupIntoSections(listOf(row(1, weekly, count = 3))).single()
        assertEquals("all done this week", met.summary)
    }

    @Test
    fun aSectionWithNothingToDoHasNoSummary() {
        val section =
            groupIntoSections(
                listOf(row(1, polarity = Polarity.NEGATIVE), row(2, paused = true)),
            ).single()
        assertNull(section.summary)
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
        val section = groupIntoSections(listOf(row)).single()
        assertEquals(0, section.remainingToday)
    }

    @Test
    fun theStoredKeysAreStable() {
        // These are persisted: changing one silently expands what the user folded away.
        assertEquals("daily", PeriodSection.DAILY.key)
        assertEquals("weekly", PeriodSection.WEEKLY.key)
        assertEquals("other", UnclusteredSection.key)
        assertNull(ClusterSection.idFrom("daily"))
        assertNull(ClusterSection.idFrom(UnclusteredSection.key))
        assertEquals(12L, ClusterSection.idFrom(ClusterSection(Cluster(12, "x")).key))
    }

    // --- clusters ---

    private val learning = Cluster(id = 5, name = "Learning")
    private val cleaning = Cluster(id = 2, name = "House cleaning")

    @Test
    fun clustersReplaceDailyAndWeeklyOnceAHabitIsInOne() {
        val rows = listOf(row(1), row(2, weekly, cluster = 2), row(3, cluster = 5))
        val sections = groupIntoSections(rows, listOf(learning, cleaning))
        assertEquals(
            listOf(ClusterSection(learning), ClusterSection(cleaning), UnclusteredSection),
            sections.map { it.section },
        )
    }

    @Test
    fun clustersNobodyIsInLeaveDailyAndWeeklyAlone() {
        val sections = groupIntoSections(listOf(row(1), row(2, weekly)), listOf(learning))
        assertEquals(
            listOf(PeriodSection.DAILY, PeriodSection.WEEKLY),
            sections.map { it.section },
        )
    }

    @Test
    fun clustersAreFoldedUntilOpened() {
        val rows = listOf(row(1), row(2, cluster = 2), row(3, cluster = 5))
        val clusters = listOf(learning, cleaning)
        assertTrue(groupIntoSections(rows, clusters).all { it.collapsed })

        val opened = groupIntoSections(rows, clusters, opened = setOf("cluster-2", "other"))
        assertEquals(listOf(true, false, false), opened.map { it.collapsed })
    }

    @Test
    fun aMixedClusterCountsTodayAndThisWeekApart() {
        fun summary(vararg rows: HabitRowState) =
            groupIntoSections(rows.toList(), listOf(cleaning)).single().summary

        assertEquals(
            "2 to do today, 1 this week",
            summary(
                row(1, cluster = 2),
                row(2, cluster = 2),
                row(3, weekly, count = 1, cluster = 2),
            ),
        )
        assertEquals(
            "1 to do this week",
            summary(row(1, count = 1, cluster = 2), row(3, weekly, cluster = 2)),
        )
        assertEquals(
            "all done",
            summary(row(1, count = 1, cluster = 2), row(3, weekly, count = 3, cluster = 2)),
        )
    }

    @Test
    fun outstandingNamesTodaysFirstThenThisWeeksWithProgress() {
        val section =
            groupIntoSections(
                listOf(
                    row(1, weekly, count = 1, cluster = 2),
                    row(2, cluster = 2),
                    row(3, count = 1, cluster = 2),
                    row(4, weekly, count = 3, cluster = 2),
                    row(5, paused = true, cluster = 2),
                    row(6, polarity = Polarity.NEGATIVE, cluster = 2),
                    row(7, cluster = 2),
                ),
                listOf(cleaning),
            ).single()
        assertEquals(listOf("h2", "h7", "h1 1/3"), section.outstanding)
        // The names and the counts must never disagree.
        assertEquals(section.remainingToday + section.remainingThisWeek, section.outstanding.size)
    }

    @Test
    fun nothingIsOutstandingWhenAllIsDone() {
        val rows = listOf(row(1, count = 1), row(2, weekly, count = 3))
        assertTrue(groupIntoSections(rows).all { it.outstanding.isEmpty() })
    }

    // --- reordering ---

    private val sectionOf =
        mapOf(1L to "daily", 2L to "weekly", 3L to "daily")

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
