package com.chainhabits.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * The stats screen's arithmetic, driven through the real evaluator.
 *
 * Built from entries and pauses rather than from hand-made cells, so what is pinned is what
 * the user would actually see: a hand-built cell list could encode a miss the evaluator
 * would never produce (a paused day, a part week) and the test would happily agree with it.
 */
class InsightsTest {
    // A Wednesday, so "last week" and "this week" are both unambiguous.
    private val today = LocalDate.of(2026, 12, 9)
    private var nextId = 1L

    private fun habit(
        createdDaysAgo: Long,
        cadence: Cadence = Cadence.Daily,
        polarity: Polarity = Polarity.POSITIVE,
        strictness: Strictness = Strictness.STANDARD,
    ) = Habit(
        id = nextId++,
        name = "h",
        cadence = cadence,
        polarity = polarity,
        strictness = strictness,
        createdOn = today.minusDays(createdDaysAgo),
    )

    private fun evaluated(
        habit: Habit,
        loggedDaysAgo: Iterable<Long>,
        pauses: List<Pause> = emptyList(),
    ): EvaluatedHabit {
        val entries = loggedDaysAgo.map { Entry(habit.id, today.minusDays(it), 1) }
        return EvaluatedHabit(habit, HabitEvaluator.timeline(habit, entries, today, pauses), pauses)
    }

    private fun daysAgo(n: Long): LocalDate = today.minusDays(n)

    // --- consistency ---

    @Test
    fun aWeekIsAveragedPerHabitNotPerPeriod() {
        val lastMonday = HabitEvaluator.weekStart(today).minusWeeks(1)
        val offset = { d: LocalDate -> ChronoUnit.DAYS.between(d, today) }
        // A daily habit done every day last week, and a 3x weekly habit that missed it.
        val daily = evaluated(habit(60), (0L..60L))
        val weekly = evaluated(habit(60, Cadence.TimesPerWeek(3)), listOf(offset(lastMonday)))

        val weeks = Insights.weeklyConsistency(listOf(daily, weekly), lastMonday, today)

        // One vote each: (100% + 0%) / 2. Pooling periods would have said 7 of 8.
        assertEquals(listOf(lastMonday), weeks.map { it.weekStart })
        assertEquals(0.5f, weeks.single().rate!!, 0.001f)
    }

    @Test
    fun theUnsettledCurrentWeekIsLeftOut() {
        val h = evaluated(habit(30), (0L..30L))
        val weeks = Insights.weeklyConsistency(listOf(h), daysAgo(30), today)
        assertTrue(weeks.none { it.weekStart == HabitEvaluator.weekStart(today) })
    }

    @Test
    fun aFullyPausedWeekHasNoRateRatherThanZero() {
        val lastMonday = HabitEvaluator.weekStart(today).minusWeeks(1)
        val pause = Pause(habitId = 0, start = lastMonday, end = lastMonday.plusDays(6))
        val h = habit(60)
        val e = evaluated(h, emptyList(), listOf(pause.copy(habitId = h.id)))
        assertNull(Insights.weeklyConsistency(listOf(e), lastMonday, today).single().rate)
    }

    // --- weekdays ---

    @Test
    fun aWeekdayThatLagsIsCalledOut() {
        val h = habit(70)
        // Done every day except Saturdays.
        val done = (1L..70L).filter { daysAgo(it).dayOfWeek != DayOfWeek.SATURDAY }
        val days = Insights.weekdays(listOf(evaluated(h, done)), daysAgo(70), today).overall

        val spot = Insights.weakSpot(days)!!
        assertEquals(DayOfWeek.SATURDAY, spot.day)
        assertEquals(0f, spot.rate, 0.001f)
    }

    @Test
    fun anEvenWeekHasNoWeakSpot() {
        val h = habit(70)
        val days = Insights.weekdays(listOf(evaluated(h, (1L..70L))), daysAgo(70), today).overall
        assertNull(Insights.weakSpot(days))
    }

    @Test
    fun tooFewSamplesAreNotAPattern() {
        // One missed Saturday out of one is not "Saturdays are your weak spot".
        val h = habit(8)
        val done = (1L..8L).filter { daysAgo(it).dayOfWeek != DayOfWeek.SATURDAY }
        val days = Insights.weekdays(listOf(evaluated(h, done)), daysAgo(8), today).overall
        assertNull(Insights.weakSpot(days))
    }

    @Test
    fun weeklyHabitsHaveNoWeekdays() {
        val h = evaluated(habit(30, Cadence.TimesPerWeek(2)), (1L..30L))
        val result = Insights.weekdays(listOf(h), daysAgo(30), today)
        assertTrue(result.perHabit.isEmpty())
        assertTrue(result.overall.all { it.judged == 0 })
    }

    // --- recovery ---

    @Test
    fun onlyTheFirstMissOfARunIsAnOccasion() {
        val h = habit(10)
        // Days ago: 10..8 done, 7 missed, 6 done (recovered), 5,4 missed (did not), 3..1 done.
        val done = listOf(10L, 9L, 8L, 6L, 3L, 2L, 1L)
        val r = Insights.recovery(evaluated(h, done), daysAgo(10))
        assertEquals(1, r.recovered)
        assertEquals(1, r.slipped)
        assertEquals(0.5f, r.rate!!, 0.001f)
    }

    @Test
    fun aMissStillAwaitingItsNextPeriodIsNotCounted() {
        // Yesterday missed, today still open: it has not had its chance yet.
        val r = Insights.recovery(evaluated(habit(5), listOf(5L, 4L, 3L, 2L)), daysAgo(5))
        assertEquals(0, r.occasions)
        assertNull(r.rate)
    }

    // --- streaks ---

    @Test
    fun streaksAreListedBestFirst() {
        val short = evaluated(habit(10), listOf(1L, 2L))
        val long = evaluated(habit(10), (1L..10L))
        val rows = Insights.streaks(listOf(short, long))
        assertEquals(listOf(10, 2), rows.map { it.best })
        assertTrue(rows.first().atBest)
    }

    @Test
    fun aStandardHabitsCurrentRunIsTheChainTheHomeScreenShows() {
        // One isolated miss 5 days ago: the chain survives it, the strict streak does not.
        val h = evaluated(habit(20), (1L..20L) - 5L)
        val row = Insights.streaks(listOf(h)).single()
        assertEquals(h.timeline.stats.headlineFor(h.habit), row.current)
        assertEquals(20, row.current)
        assertTrue(row.atBest)
    }

    @Test
    fun aCleanNegativeHabitIsNeverAheadOfItsOwnBest() {
        // Today is still open but provisionally clean, so it counts toward the current run;
        // the best has to count it too, or the screen says "114 now, best 113".
        val h = habit(10, polarity = Polarity.NEGATIVE, strictness = Strictness.STRICT)
        val row = Insights.streaks(listOf(evaluated(h, emptyList()))).single()
        assertEquals(row.current, row.best)
        assertTrue(row.atBest)
    }

    @Test
    fun aBrokenChainEndsTheLongestChain() {
        // 5 done, two misses (broken), then 3 done: the best chain is the first run.
        val h = evaluated(habit(10), listOf(10L, 9L, 8L, 7L, 6L, 3L, 2L, 1L))
        val row = Insights.streaks(listOf(h)).single()
        assertEquals(3, row.current)
        assertTrue(row.best >= 5)
    }

    // --- settling in ---

    @Test
    fun aHabitThatImprovedAfterItsFirstMonthSettledIn() {
        val h = habit(90)
        // Every other day for the first 30 days, then every day.
        val done = (61L..90L).filter { it % 2 == 0L } + (1L..60L)
        val s = Insights.settlingIn(evaluated(h, done))!!
        assertEquals(Trend.UP, s.trend)
        assertEquals(1f, s.later, 0.001f)
    }

    @Test
    fun aYoungHabitHasNothingToCompare() {
        assertNull(Insights.settlingIn(evaluated(habit(35), (1L..35L))))
    }

    // --- quota ---

    @Test
    fun overshootingMostWeeksFlagsTheTargetAsTooEasy() {
        val h = habit(70, Cadence.TimesPerWeek(2))
        // Every day: 7 a week against a target of 2.
        val fit = Insights.quotaFit(evaluated(h, (0L..70L)), daysAgo(70), today)!!
        assertEquals(0, fit.short)
        assertTrue(fit.over >= Insights.MIN_QUOTA_WEEKS)
        assertTrue(fit.tooEasy)
    }

    @Test
    fun negativeWeeklyHabitsHaveNoQuotaFit() {
        val h = habit(70, Cadence.TimesPerWeek(2), polarity = Polarity.NEGATIVE)
        assertNull(Insights.quotaFit(evaluated(h, emptyList()), daysAgo(70), today))
    }

    // --- slip gaps ---

    @Test
    fun gapsCountTheCleanDaysBetweenSlips() {
        val h = habit(30, polarity = Polarity.NEGATIVE)
        // Slips 20, 15 and 5 days ago: gaps of 4 and 9, then 5 clean days to today.
        val g = Insights.slipGaps(evaluated(h, listOf(20L, 15L, 5L)), today)!!
        assertEquals(listOf(4, 9), g.gaps)
        assertEquals(5, g.current)
        // The 10 days from creation to the first slip are the longest clean run.
        assertEquals(10, g.longest)
        assertEquals(6.5f, g.average!!, 0.001f)
    }

    @Test
    fun pausedDaysDoNotLengthenAGap() {
        val h = habit(30, polarity = Polarity.NEGATIVE)
        val pause = Pause(habitId = h.id, start = daysAgo(14), end = daysAgo(10))
        val g = Insights.slipGaps(evaluated(h, listOf(20L, 5L), listOf(pause)), today)!!
        // 14 days between them, five of which were paused.
        assertEquals(listOf(9), g.gaps)
    }

    @Test
    fun widerGapsLaterReadAsGrowing() {
        val h = habit(100, polarity = Polarity.NEGATIVE)
        val g = Insights.slipGaps(evaluated(h, listOf(90L, 88L, 86L, 70L, 50L)), today)!!
        assertEquals(Trend.UP, g.trend)
    }

    @Test
    fun aPositiveHabitHasNoSlips() {
        assertNull(Insights.slipGaps(evaluated(habit(10), emptyList()), today))
    }

    // --- pauses ---

    @Test
    fun aSharedBreakCountsCalendarDaysOnce() {
        val a = habit(60)
        val b = habit(60)
        val trip = { id: Long ->
            Pause(habitId = id, start = daysAgo(20), end = daysAgo(14), reason = "Trip")
        }
        val summary =
            Insights.pauses(
                listOf(
                    evaluated(a, emptyList(), listOf(trip(a.id))),
                    evaluated(b, emptyList(), listOf(trip(b.id))),
                ),
                today,
            )
        assertEquals(7, summary.totalDays)
        assertEquals(ReasonDays("Trip", days = 7, habits = 2), summary.byReason.single())
    }

    @Test
    fun anOpenPauseCountsOnlyTheDaysElapsed() {
        val h = habit(40)
        val p = Pause(habitId = h.id, start = daysAgo(19))
        val summary = Insights.pauses(listOf(evaluated(h, emptyList(), listOf(p))), today)
        assertEquals(20, summary.totalDays)
        val row = summary.perHabit.single()
        assertTrue("half its life paused", row.isHeavy)
        assertNull(summary.byReason.single().reason)
    }

    @Test
    fun aShortPauseOnAnOldHabitIsNotHeavy() {
        val h = habit(200)
        val p = Pause(habitId = h.id, start = daysAgo(10), end = daysAgo(5))
        val summary = Insights.pauses(listOf(evaluated(h, emptyList(), listOf(p))), today)
        assertFalse(summary.perHabit.single().isHeavy)
    }
}
