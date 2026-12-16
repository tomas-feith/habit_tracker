package com.chainhabits.app.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Aggregates across habits, for the stats screen.
 *
 * Pure, like [HabitEvaluator], and computed entirely from evaluated [Timeline]s rather than
 * from raw entries. That is what keeps these numbers in step with the mosaic: a day the
 * mosaic forgives (paused, not scheduled, a part week) is not judged here either, so a stat
 * can never call something a miss that the rest of the app does not.
 *
 * Judged means settled and scheduled: [CellState.DONE], [CellState.MISSED_ONCE] or
 * [CellState.BROKEN]. The open period is never judged, so nothing here moves while today is
 * still in play.
 */
object Insights {
    private const val DAYS_PER_WEEK = 7L

    /** The stretch at the start of a habit's life compared with everything after it. */
    const val EARLY_DAYS = 30L

    /** Fewer judged weekdays than this and a weekday's rate is noise, not a weak spot. */
    const val MIN_WEEKDAY_SAMPLE = 4

    /** How far below the other days a weekday must fall to be called a weak spot. */
    const val WEAK_SPOT_MARGIN = 0.10f

    /** Judged periods needed on each side of [EARLY_DAYS] before comparing them. */
    const val MIN_DAILY_SAMPLE = 10
    const val MIN_WEEKLY_SAMPLE = 3

    /** A change in completion rate smaller than this is "steady", not a trend. */
    const val SETTLING_MARGIN = 0.10f

    /** Judged weeks before a quota can be called too easy. */
    const val MIN_QUOTA_WEEKS = 4

    /** Gaps needed before saying whether they are growing. */
    const val MIN_GAPS_FOR_TREND = 4

    /** How much the recent gaps must differ from the earlier ones to count as a trend. */
    const val GAP_TREND_RATIO = 1.2f

    /** A habit paused for more than this share of its life is flagged. */
    const val HEAVY_PAUSE_SHARE = 0.25f

    /** ...but only once it has been alive long enough for the share to mean something. */
    const val MIN_LIFE_FOR_PAUSE_FLAG = 28

    /** Judged weeks a habit needs in a stretch before it can be compared with another. */
    const val MIN_COMPARED_WEEKS = 4

    fun isJudged(cell: Cell): Boolean =
        cell.state == CellState.DONE ||
            cell.state == CellState.MISSED_ONCE ||
            cell.state == CellState.BROKEN

    private fun isMiss(cell: Cell): Boolean =
        cell.state == CellState.MISSED_ONCE || cell.state == CellState.BROKEN

    // --- 1. Consistency over time ---------------------------------------------------------

    /**
     * Each settled week's completion rate across every habit, oldest first, from the week
     * containing [from] through last week.
     *
     * The current week is left out because it is not settled, and a half-week next to full
     * ones would read as a slump every Monday.
     *
     * Each habit gets one vote per week (its own rate that week) rather than one per period.
     * Pooling periods would give a daily habit seven times the say of a weekly one, and the
     * line would then mostly describe whichever habits happen to be daily.
     */
    fun weeklyConsistency(
        habits: List<EvaluatedHabit>,
        from: LocalDate,
        today: LocalDate,
    ): List<WeekRate> {
        val lastWeek = HabitEvaluator.weekStart(today).minusWeeks(1)
        var week = HabitEvaluator.weekStart(from)
        val out = mutableListOf<WeekRate>()
        while (!week.isAfter(lastWeek)) {
            val rates = habits.mapNotNull { rateInWeek(it, week) }
            out += WeekRate(week, if (rates.isEmpty()) null else rates.average().toFloat())
            week = week.plusWeeks(1)
        }
        return out
    }

    /**
     * How far consistency moved between [previousFrom]..[from] and [from]..[today], or null
     * when no habit has enough of both to say.
     *
     * Each habit is compared with itself, and only habits that were going in both stretches
     * count. Comparing the two overall averages instead says a cluster is slipping the moment
     * a hard new habit joins it, when nothing already in it got any worse.
     */
    fun consistencyChange(
        habits: List<EvaluatedHabit>,
        previousFrom: LocalDate,
        from: LocalDate,
        today: LocalDate,
    ): Float? {
        val start = HabitEvaluator.weekStart(from)
        val changes =
            habits.mapNotNull { habit ->
                val (before, since) =
                    weeklyConsistency(listOf(habit), previousFrom, today)
                        .filter { it.rate != null }
                        .partition { it.weekStart.isBefore(start) }
                if (minOf(before.size, since.size) < MIN_COMPARED_WEEKS) return@mapNotNull null
                val now = since.averageRate() ?: return@mapNotNull null
                before.averageRate()?.let { now - it }
            }
        return changes.takeIf { it.isNotEmpty() }?.average()?.toFloat()
    }

    private fun rateInWeek(
        habit: EvaluatedHabit,
        week: LocalDate,
    ): Double? {
        val end = week.plusDays(DAYS_PER_WEEK - 1)
        val judged =
            habit.timeline.cells.filter {
                isJudged(it) && !it.date.isBefore(week) && !it.date.isAfter(end)
            }
        if (judged.isEmpty()) return null
        return judged.count { it.state == CellState.DONE }.toDouble() / judged.size
    }

    // --- 2. Day of week -------------------------------------------------------------------

    /**
     * Completion by weekday over [from]..[today], overall and per habit.
     *
     * Weekly habits are left out: their unit is the week, and no single day of one can be
     * done or missed, so they have nothing to say about Saturdays.
     */
    fun weekdays(
        habits: List<EvaluatedHabit>,
        from: LocalDate,
        today: LocalDate,
    ): WeekdayBreakdown {
        val daily = habits.filter { !it.habit.isWeekly }
        val perHabit =
            daily.map { h ->
                val judged =
                    h.timeline.cells.filter {
                        isJudged(it) && !it.date.isBefore(from) && !it.date.isAfter(today)
                    }
                HabitWeekdays(h.habit, tallyWeekdays(judged))
            }
        val overall =
            DayOfWeek.entries.map { day ->
                WeekdayRate(
                    day = day,
                    good = perHabit.sumOf { it.days.first { d -> d.day == day }.good },
                    judged = perHabit.sumOf { it.days.first { d -> d.day == day }.judged },
                )
            }
        return WeekdayBreakdown(overall, perHabit)
    }

    private fun tallyWeekdays(judged: List<Cell>): List<WeekdayRate> {
        val byDay = judged.groupBy { it.date.dayOfWeek }
        return DayOfWeek.entries.map { day ->
            val cells = byDay[day].orEmpty()
            WeekdayRate(day, good = cells.count { it.state == CellState.DONE }, judged = cells.size)
        }
    }

    /**
     * The weekday that lags the others, or null when none clearly does.
     *
     * "Clearly" is two conditions: enough judged days on every compared weekday that one
     * bad Saturday is not a pattern, and a gap of [WEAK_SPOT_MARGIN] to the rest. Without
     * the second, some day is always the lowest and the screen would always accuse one.
     */
    fun weakSpot(days: List<WeekdayRate>): WeakSpot? {
        val sampled = days.filter { it.judged >= MIN_WEEKDAY_SAMPLE }
        if (sampled.size < 2) return null
        val worst = sampled.minBy { it.good.toFloat() / it.judged }
        val others = sampled - worst
        val othersRate = others.sumOf { it.good }.toFloat() / others.sumOf { it.judged }
        val worstRate = worst.good.toFloat() / worst.judged
        return if (othersRate - worstRate >= WEAK_SPOT_MARGIN) {
            WeakSpot(worst.day, worstRate, othersRate)
        } else {
            null
        }
    }

    // --- 3. Recovery ----------------------------------------------------------------------

    /**
     * After a first miss, how often the very next judged period was done.
     *
     * Only the *first* miss of a run counts as an occasion, since the second miss is the
     * failure to recover rather than a new chance to. A miss whose next period has not been
     * judged yet is left out: it has not had its chance.
     */
    fun recovery(
        habit: EvaluatedHabit,
        from: LocalDate,
    ): Recovery {
        val judged = habit.timeline.cells.filter { isJudged(it) }
        var recovered = 0
        var slipped = 0
        for (i in judged.indices) {
            val cell = judged[i]
            val firstMiss = isMiss(cell) && (i == 0 || !isMiss(judged[i - 1]))
            val next = judged.getOrNull(i + 1)
            if (!firstMiss || next == null || cell.date.isBefore(from)) continue
            if (next.state == CellState.DONE) recovered++ else slipped++
        }
        return Recovery(habit.habit, recovered, slipped)
    }

    // --- 4. Streaks -----------------------------------------------------------------------

    /**
     * Every habit's current and best run, best first.
     *
     * "Current" is the number the home screen leads with ([headlineFor]): the chain for a
     * standard habit, the strict streak for a strict one. Quoting the strict streak here
     * instead had the journal at "105 days" on the home screen and "1 day" on this one.
     * "Best" is the best of that same measure, and never less than the run in progress -
     * a negative habit's open day counts toward its current run before it is settled.
     */
    fun streaks(habits: List<EvaluatedHabit>): List<StreakRow> =
        habits
            .map {
                val stats = it.timeline.stats
                val current = stats.headlineFor(it.habit)
                val best =
                    if (it.habit.strictness == Strictness.STRICT) {
                        stats.longestStreak
                    } else {
                        longestChain(it)
                    }
                StreakRow(habit = it.habit, current = current, best = maxOf(best, current))
            }.sortedByDescending { it.best }

    /**
     * The longest chain a standard habit ever had, counted the way the home screen counts
     * its live one: an isolated miss stays in the chain, a broken period ends it.
     */
    private fun longestChain(habit: EvaluatedHabit): Int {
        val negative = habit.habit.polarity == Polarity.NEGATIVE
        var run = 0
        var best = 0
        for (cell in habit.timeline.cells) {
            when (cell.state) {
                CellState.DONE, CellState.MISSED_ONCE -> {
                    run++
                }

                CellState.BROKEN -> {
                    run = 0
                }

                CellState.PENDING -> {
                    if (negative) run++
                }

                CellState.NOT_SCHEDULED -> {}
            }
            best = maxOf(best, run)
        }
        return best
    }

    // --- 5. Habit age vs reliability ------------------------------------------------------

    /**
     * Completion in a habit's first [EARLY_DAYS] days against everything since.
     *
     * Null for a habit without enough judged periods on both sides to compare, which
     * includes every habit younger than about two months.
     */
    fun settlingIn(habit: EvaluatedHabit): SettlingIn? {
        val cutoff = habit.habit.createdOn.plusDays(EARLY_DAYS)
        val judged = habit.timeline.cells.filter { isJudged(it) }
        val (early, later) = judged.partition { it.date.isBefore(cutoff) }
        val minimum = if (habit.habit.isWeekly) MIN_WEEKLY_SAMPLE else MIN_DAILY_SAMPLE
        if (early.size < minimum || later.size < minimum) return null
        return SettlingIn(habit.habit, early.completionRate(), later.completionRate())
    }

    // --- 6. Weekly quota fit --------------------------------------------------------------

    /**
     * How a positive weekly habit's judged weeks in [from]..[today] compare with each week's
     * own goal: short of it, exactly on it, or past it.
     *
     * Against the goal that week actually had - a past goal, or the quota scaled down by a
     * pause - rather than today's target, so raising the bar does not retroactively turn
     * old overshoots into weeks that were exactly met. Null for any other kind of habit.
     */
    fun quotaFit(
        habit: EvaluatedHabit,
        from: LocalDate,
        today: LocalDate,
    ): QuotaFit? {
        val h = habit.habit
        if (!h.isWeekly || h.polarity != Polarity.POSITIVE) return null
        val inWindow =
            habit.timeline.cells.filter {
                isJudged(it) &&
                    !it.date.plusDays(DAYS_PER_WEEK - 1).isBefore(from) &&
                    !it.date.isAfter(today)
            }
        var short = 0
        var met = 0
        var over = 0
        var total = 0
        for (cell in inWindow) {
            val goal = HabitEvaluator.weekGoal(h, cell.date, habit.pauses)?.count ?: cell.count
            when {
                cell.count < goal -> short++
                cell.count == goal -> met++
                else -> over++
            }
            total += cell.count
        }
        val weeks = short + met + over
        return QuotaFit(
            habit = h,
            short = short,
            met = met,
            over = over,
            averagePerWeek = if (weeks == 0) null else total.toFloat() / weeks,
        )
    }

    // --- 7. Gaps between slips ------------------------------------------------------------

    /**
     * For a negative habit: how many live days pass between slips, and whether that is
     * growing.
     *
     * Counted in live days, with paused days taken out. A slip-free week spent on holiday
     * with the habit paused was not a week of resisting anything, and counting it would
     * flatter the gap the pause happened to fall in.
     *
     * Null for a positive habit, where a "slip" is not a thing that gets logged.
     */
    fun slipGaps(
        habit: EvaluatedHabit,
        today: LocalDate,
    ): SlipGaps? {
        if (habit.habit.polarity != Polarity.NEGATIVE) return null
        val slipDays =
            habit.timeline.dayCells
                .filter { it.count > 0 && !it.date.isAfter(today) }
                .map { it.date }
        val live = { from: LocalDate, to: LocalDate -> liveDays(from, to, habit.pauses) }

        val gaps = slipDays.zipWithNext { a, b -> live(a.plusDays(1), b.minusDays(1)) }
        val current =
            live(slipDays.lastOrNull()?.plusDays(1) ?: habit.habit.createdOn, today)
        // The stretch before the first slip is a real clean run, so it can be the longest;
        // it is left out of the average because the habit's start cut it short.
        val opening =
            slipDays.firstOrNull()?.let { live(habit.habit.createdOn, it.minusDays(1)) } ?: 0
        return SlipGaps(
            habit = habit.habit,
            slips = slipDays.size,
            gaps = gaps,
            current = current,
            longest = maxOf(gaps.maxOrNull() ?: 0, current, opening),
        )
    }

    /** Days in [from]..[to] inclusive that no pause covers. Zero for an empty range. */
    private fun liveDays(
        from: LocalDate,
        to: LocalDate,
        pauses: List<Pause>,
    ): Int {
        if (to.isBefore(from)) return 0
        val span = ChronoUnit.DAYS.between(from, to) + 1
        return (0 until span).count { offset ->
            val day = from.plusDays(offset)
            pauses.none { it.covers(day) }
        }
    }

    // --- 8. Pauses ------------------------------------------------------------------------

    /**
     * How much time has gone to pauses, and what for.
     *
     * Days are counted per calendar day, not per habit: a week away with four habits paused
     * is seven days of being away, not twenty-eight. Each pause is clipped to the habit's
     * life and to today, so an open pause counts what has elapsed rather than forever.
     */
    fun pauses(
        habits: List<EvaluatedHabit>,
        today: LocalDate,
    ): PauseSummary {
        data class Span(
            val habit: Habit,
            val reason: String?,
            val days: List<LocalDate>,
        )

        val spans =
            habits
                .flatMap { h ->
                    h.pauses.map { p ->
                        val start = maxOf(p.start, h.habit.createdOn)
                        val end = minOf(p.end ?: today, today)
                        val days =
                            if (end.isBefore(start)) {
                                emptyList()
                            } else {
                                (0..ChronoUnit.DAYS.between(start, end)).map { start.plusDays(it) }
                            }
                        Span(h.habit, p.reason?.trim()?.ifEmpty { null }, days)
                    }
                }.filter { it.days.isNotEmpty() }

        val byReason =
            spans
                .groupBy { it.reason }
                .map { (reason, group) ->
                    ReasonDays(
                        reason = reason,
                        days = group.flatMap { it.days }.toSet().size,
                        habits = group.map { it.habit.id }.toSet().size,
                    )
                }.sortedByDescending { it.days }

        val perHabit =
            habits
                .map { h ->
                    val life = (ChronoUnit.DAYS.between(h.habit.createdOn, today) + 1).toInt()
                    val paused =
                        spans.filter { it.habit.id == h.habit.id }.flatMap { it.days }.toSet()
                    HabitPaused(h.habit, pausedDays = paused.size, lifeDays = life)
                }.filter { it.pausedDays > 0 }
                .sortedByDescending { it.share }

        return PauseSummary(
            totalDays = spans.flatMap { it.days }.toSet().size,
            byReason = byReason,
            perHabit = perHabit,
        )
    }
}

/** One habit's whole evaluated history, with the pauses that shaped it. */
data class EvaluatedHabit(
    val habit: Habit,
    val timeline: Timeline,
    val pauses: List<Pause>,
)

/** One settled week's completion across all habits. Null when nothing was judged. */
data class WeekRate(
    val weekStart: LocalDate,
    val rate: Float?,
)

/** Mean of the weeks that judged anything. Null when none did. */
fun List<WeekRate>.averageRate(): Float? =
    mapNotNull { it.rate }.takeIf { it.isNotEmpty() }?.average()?.toFloat()

data class WeekdayRate(
    val day: DayOfWeek,
    val good: Int,
    val judged: Int,
) {
    val rate: Float? get() = if (judged == 0) null else good.toFloat() / judged
}

data class HabitWeekdays(
    val habit: Habit,
    val days: List<WeekdayRate>,
)

data class WeekdayBreakdown(
    val overall: List<WeekdayRate>,
    val perHabit: List<HabitWeekdays>,
)

/** A weekday that lags: its rate, and the rate of all the other days pooled. */
data class WeakSpot(
    val day: DayOfWeek,
    val rate: Float,
    val othersRate: Float,
)

/** [habit] is null for the total across habits. */
data class Recovery(
    val habit: Habit?,
    val recovered: Int,
    val slipped: Int,
) {
    val occasions: Int get() = recovered + slipped
    val rate: Float? get() = if (occasions == 0) null else recovered.toFloat() / occasions

    operator fun plus(other: Recovery): Recovery =
        Recovery(null, recovered + other.recovered, slipped + other.slipped)
}

data class StreakRow(
    val habit: Habit,
    val current: Int,
    val best: Int,
) {
    /** Running at its best right now. */
    val atBest: Boolean get() = best > 0 && current == best
}

data class SettlingIn(
    val habit: Habit,
    val early: Float,
    val later: Float,
) {
    val trend: Trend
        get() =
            when {
                later - early >= Insights.SETTLING_MARGIN -> Trend.UP
                early - later >= Insights.SETTLING_MARGIN -> Trend.DOWN
                else -> Trend.STEADY
            }
}

enum class Trend { UP, DOWN, STEADY }

data class QuotaFit(
    val habit: Habit,
    val short: Int,
    val met: Int,
    val over: Int,
    val averagePerWeek: Float?,
) {
    val weeks: Int get() = short + met + over

    /** Overshot in at least half its weeks: the target may be lower than the habit. */
    val tooEasy: Boolean get() = weeks >= Insights.MIN_QUOTA_WEEKS && over * 2 >= weeks
}

data class SlipGaps(
    val habit: Habit,
    val slips: Int,
    /** Live days between consecutive slips, oldest first. */
    val gaps: List<Int>,
    /** Live days since the last slip, or since the habit began if it never slipped. */
    val current: Int,
    /** Longest clean stretch: between slips, before the first one, or the current one. */
    val longest: Int,
) {
    val average: Float? get() = if (gaps.isEmpty()) null else gaps.average().toFloat()

    /**
     * Recent half of the gaps against the earlier half. Up means slips are getting further
     * apart, which for a negative habit is the good direction.
     */
    val trend: Trend?
        get() {
            if (gaps.size < Insights.MIN_GAPS_FOR_TREND) return null
            val half = gaps.size / 2
            val earlier = gaps.take(half).average()
            val recent = gaps.takeLast(half).average()
            return when {
                recent >= earlier * Insights.GAP_TREND_RATIO -> Trend.UP
                earlier >= recent * Insights.GAP_TREND_RATIO -> Trend.DOWN
                else -> Trend.STEADY
            }
        }
}

/** [reason] is null for pauses where none was given. */
data class ReasonDays(
    val reason: String?,
    val days: Int,
    val habits: Int,
)

data class HabitPaused(
    val habit: Habit,
    val pausedDays: Int,
    val lifeDays: Int,
) {
    val share: Float get() = pausedDays.toFloat() / lifeDays

    val isHeavy: Boolean
        get() = lifeDays >= Insights.MIN_LIFE_FOR_PAUSE_FLAG && share > Insights.HEAVY_PAUSE_SHARE
}

data class PauseSummary(
    /** Calendar days on which at least one habit was paused. */
    val totalDays: Int,
    val byReason: List<ReasonDays>,
    val perHabit: List<HabitPaused>,
)
