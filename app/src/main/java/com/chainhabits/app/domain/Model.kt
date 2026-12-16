package com.chainhabits.app.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/**
 * Whether the habit is something you want to do or something you want to avoid.
 *
 * This determines the default state of an untouched period at rollover:
 * a [POSITIVE] habit you never logged is a miss, a [NEGATIVE] habit you never logged is
 * a success. It does *not* change how the mosaic reads - a solid cell always means "a
 * good day" for both.
 */
enum class Polarity {
    /** You log completions. "Cook healthy food." */
    POSITIVE,

    /** You log slips. "Don't buy McDonald's." */
    NEGATIVE,
}

/**
 * How harshly a miss is treated.
 *
 * [STANDARD] follows Clear's "never miss twice": an isolated miss is noise, two in a row
 * is the start of a new habit. [STRICT] is for habits where the single instance is itself
 * the harm rather than a data point in a trend.
 */
enum class Strictness {
    STANDARD,
    STRICT,
}

sealed interface Cadence {
    /** Every day counts. */
    data object Daily : Cadence

    /** Only the named days count; the rest render as "not scheduled". */
    data class SpecificDays(
        val days: Set<DayOfWeek>,
    ) : Cadence

    /**
     * The week is the unit of success, not the day. No individual day can be a failure.
     *
     * For a [Polarity.POSITIVE] habit the target is a floor ("workout at least 3x/week");
     * for a [Polarity.NEGATIVE] habit it is an allowance ("eat out at most 2x/week").
     */
    data class TimesPerWeek(
        val target: Int,
    ) : Cadence
}

data class Habit(
    val id: Long = 0,
    val name: String,
    /**
     * Free text the user attached to the habit: why it matters, or what counts as done.
     *
     * Null rather than empty when absent, so "never written" and "written then cleared"
     * collapse to one state and the UI only has one case to hide.
     */
    val note: String? = null,
    val polarity: Polarity = Polarity.POSITIVE,
    val strictness: Strictness = Strictness.STANDARD,
    val cadence: Cadence = Cadence.Daily,
    val reminderTime: LocalTime? = null,
    val createdOn: LocalDate,
    val archivedOn: LocalDate? = null,
    val sortOrder: Int = 0,
    /** The [Cluster] it belongs to, or null for none. */
    val clusterId: Long? = null,
    /**
     * Goals this habit had before [cadence], oldest first. See [PastGoal].
     *
     * Not a column on the habit: it is loaded alongside it, and written only by
     * [GoalHistory.afterEdit] when the goal changes.
     */
    val pastGoals: List<PastGoal> = emptyList(),
) {
    val isWeekly: Boolean get() = cadence is Cadence.TimesPerWeek

    /**
     * The goal [date] is judged against: whichever past goal was in force then, or the
     * current one for anything after the last of them.
     */
    fun cadenceOn(date: LocalDate): Cadence =
        pastGoals.firstOrNull { !date.isAfter(it.lastDay) }?.cadence ?: cadence

    /** Weekly habits with a target of 1 show a plain check, not a one-pip progress row. */
    val showsQuotaPips: Boolean
        get() = (cadence as? Cadence.TimesPerWeek)?.let { it.target > 1 } ?: false
}

/**
 * A goal a habit used to have, in force through [lastDay] inclusive.
 *
 * Kept as history for the same reason pauses are: raising "2x a week" to "3x a week" is a
 * decision about the future, and re-judging every past week against the new number would
 * turn weeks that met the goal of the time into misses and break chains that never broke.
 *
 * Each past goal starts the day after the previous one's [lastDay] (or when the habit was
 * created), so a list of them sorted by [lastDay] is the whole story.
 */
data class PastGoal(
    val cadence: Cadence,
    val lastDay: LocalDate,
)

/**
 * One logged event on a date.
 *
 * For a [Polarity.POSITIVE] habit an event is a completion; for a [Polarity.NEGATIVE]
 * habit it is a slip. [count] lets a times-per-week habit record several on one day.
 */
data class Entry(
    val habitId: Long,
    val date: LocalDate,
    val count: Int,
)

/**
 * A stretch where a habit is deliberately suspended.
 *
 * Paused periods settle as [PeriodStatus.NOT_SCHEDULED], which already carries no judgement:
 * they neither count as misses nor break a chain, and the chain simply continues across the
 * gap. That is the whole point - a week of holiday is not a week of failure, and a tracker
 * that treats it as one is a tracker people quit.
 *
 * Pauses are kept as history rather than as two columns on the habit, because clearing them
 * when a pause ends would retroactively turn those days back into misses and could break a
 * chain that was never actually broken.
 */
data class Pause(
    val id: Long = 0,
    val habitId: Long,
    val start: LocalDate,
    /** Null while the pause is still running - "paused until I say otherwise". */
    val end: LocalDate? = null,
    /**
     * Why the habit is suspended, in the user's own words: "On vacation", "Injured leg".
     *
     * Carried on the pause rather than on the habit because it belongs to this stretch and
     * not to the habit itself - next month's pause has its own reason, and last summer's
     * should still read "On vacation" when you look back at the gap it left.
     */
    val reason: String? = null,
) {
    val isOpenEnded: Boolean get() = end == null

    fun covers(date: LocalDate): Boolean =
        !date.isBefore(start) && (end == null || !date.isAfter(end))

    /** True when the pause touches any day in [from]..[to] inclusive. */
    fun overlaps(
        from: LocalDate,
        to: LocalDate,
    ): Boolean = !start.isAfter(to) && (end == null || !end.isBefore(from))
}

/**
 * What one week asks of a weekly habit, once its paused days are taken out.
 *
 * Produced by [HabitEvaluator.weekGoal], so the mosaic, the "2 of 3" and the reminder cannot
 * disagree about the number.
 */
data class WeekGoal(
    /** A positive habit's floor, scaled to the days left; a negative habit's full allowance. */
    val count: Int,
    /** True when a positive habit falling short of [count] would not be a miss. */
    val shortfallForgiven: Boolean,
)

/** Whether a single settled period met its bar. */
enum class PeriodStatus {
    GOOD,
    MISSED,

    /** The habit wasn't scheduled for this period. Carries no judgement either way. */
    NOT_SCHEDULED,

    /** Today, or the current week: not settled yet, so not yet judged. */
    PENDING,
}

/** How a mosaic cell should be drawn. */
enum class CellState {
    /** A good day (or week). Solid. */
    DONE,

    /** One miss, chain still intact. Quiet amber - noise, not failure. */
    MISSED_ONCE,

    /** Chain broken: a second consecutive miss, or any miss on a strict habit. */
    BROKEN,

    /** Not scheduled. Faint dash. */
    NOT_SCHEDULED,

    /** The current, unsettled period. Drawn with an outline. */
    PENDING,
}

/** One cell of the mosaic: a day for daily habits, a week for times-per-week habits. */
data class Cell(
    /** The date, or for weekly habits the Monday that starts the week. */
    val date: LocalDate,
    val state: CellState,
    /** Events logged in this period. Drives the "2 of 3 this week" readout. */
    val count: Int = 0,
)

data class HabitStats(
    /**
     * Consecutive good periods, counting back from now. Resets on any miss.
     * This is the honest number, and the headline for [Strictness.STRICT] habits where
     * "days since" is the whole point.
     */
    val currentStreak: Int,
    /**
     * Periods back to the last *broken* chain, tolerating isolated single misses.
     * The headline for [Strictness.STANDARD] habits, so one sick day doesn't wipe the
     * board and take your motivation with it.
     */
    val chainLength: Int,
    val longestStreak: Int,
    /**
     * The longest run that has already *ended*, which is the record the run in progress is
     * trying to beat.
     *
     * Distinct from [longestStreak], which includes the live run and therefore equals
     * [currentStreak] for as long as the habit is at its best - making "am I setting a
     * record" unanswerable from it. Zero for a habit that has never broken a run, where
     * there is no previous best because there is no previous run.
     */
    val previousBest: Int,
    /** Good periods as a fraction of scheduled, settled periods. */
    val completionRate: Float,
    /**
     * True when the last settled period was a miss and one more would break the chain.
     * Drives the "never miss twice" banner. Always false for strict habits, where a miss
     * has already broken the chain rather than putting it at risk.
     */
    val atRisk: Boolean,
)

/**
 * The number a habit leads with, wherever it is shown.
 *
 * Strict habits lead with the honest streak, where "days since" is the whole point;
 * standard habits lead with the chain, which survives an isolated miss so one sick day
 * doesn't wipe the board and take the motivation with it.
 *
 * Shared rather than re-derived per surface: the home row, the widget row and the reminder
 * copy all quote this number at the user, and three copies of the rule is three chances for
 * the notification to claim a different streak from the one on the screen behind it.
 */
fun HabitStats.headlineFor(habit: Habit): Int =
    if (habit.strictness == Strictness.STRICT) currentStreak else chainLength

/**
 * The shortest run that counts as a record.
 *
 * A habit that has never broken a run has a [HabitStats.previousBest] of zero, so without a
 * floor its very first period would qualify - and "your best ever" on day one is true,
 * worthless, and reads as sarcasm. The floor is deliberately low: the first real run is the
 * most meaningful one a habit ever has, and it should not have to wait for a broken chain
 * to be acknowledged.
 */
private const val RECORD_FLOOR = 3

/**
 * True when the current run has gone past the longest this habit has ever managed.
 *
 * Strictly greater than [HabitStats.previousBest] rather than compared against
 * [HabitStats.longestStreak]: the latter counts the live run, so it equals
 * [HabitStats.currentStreak] throughout a record-holding run and can never express
 * "beaten". Merely equalling an old best is not a record either, which is the other thing
 * that comparison got wrong.
 */
val HabitStats.isRecord: Boolean
    get() = currentStreak >= RECORD_FLOOR && currentStreak > previousBest
