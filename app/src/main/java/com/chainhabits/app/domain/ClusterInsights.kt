package com.chainhabits.app.domain

import java.time.LocalDate

/**
 * What clusters make it possible to ask, for the stats screen.
 *
 * Built on the same judged cells as [Insights], so a cluster's number is always the number
 * its habits' own mosaics add up to. A habit brings its whole history with it: clusters are
 * how habits are grouped now, not a record of how they were grouped then.
 */
object ClusterInsights {
    /** A change smaller than this is not worth naming as a rise or a slide. */
    const val CHANGE_MARGIN = 0.05f

    /** Judged weeks the stretch before needs, or the change is mostly about a bad fortnight. */
    const val MIN_PREVIOUS_WEEKS = 4

    /** Judged weeks a habit needs before it can be blamed for anything. */
    const val MIN_WEAK_LINK_WEEKS = 3

    /** How far below the rest of its cluster a habit must be to be holding it back. */
    const val WEAK_LINK_MARGIN = 0.15f

    /**
     * One entry per cluster with habits in it, in the user's order, unassigned habits last.
     *
     * Empty when no habit is in a cluster: "Other" alone is just everything, again.
     *
     * [previousFrom] starts the stretch just before [from] to compare with, or is null when
     * the window is all time and nothing came before it.
     */
    fun clusters(
        habits: List<EvaluatedHabit>,
        clusters: List<Cluster>,
        from: LocalDate,
        previousFrom: LocalDate?,
        today: LocalDate,
    ): List<ClusterStat> {
        val groups = habits.groupByCluster(clusters) { it.habit.clusterId }
        if (groups.none { it.cluster != null }) return emptyList()
        return groups.map { (cluster, members) ->
            ClusterStat(
                cluster = cluster,
                habits = members.size,
                average = Insights.weeklyConsistency(members, from, today).averageRate(),
                previousAverage =
                    previousFrom?.let { start ->
                        Insights
                            .weeklyConsistency(members, start, today)
                            .filter { it.weekStart.isBefore(HabitEvaluator.weekStart(from)) }
                            .takeIf { weeks ->
                                weeks.count { it.rate != null } >= MIN_PREVIOUS_WEEKS
                            }?.averageRate()
                    },
                // Habits left over from the clusters have nothing in common, so doing all of
                // them on one day means nothing, and nor does lagging behind them.
                sweeps = cluster?.let { sweeps(members, from, today) },
                weakLink = cluster?.let { weakLink(members, from, today) },
            )
        }
    }

    /**
     * How often everything due in the cluster got done.
     *
     * Counted in days over its daily habits, or in weeks when it has fewer than two of them.
     * The two are never mixed: a weekly habit is not done or missed on any one day.
     *
     * Only periods where at least two habits were judged count, since doing the only thing
     * due is not a sweep. Null when there were none.
     */
    fun sweeps(
        members: List<EvaluatedHabit>,
        from: LocalDate,
        today: LocalDate,
    ): Sweeps? {
        val daily = members.filter { !it.habit.isWeekly }
        val weekly = daily.size < 2
        val pool = if (weekly) members.filter { it.habit.isWeekly } else daily
        val periods =
            pool
                .flatMap { it.timeline.cells }
                .filter {
                    Insights.isJudged(it) && !it.date.isBefore(from) && !it.date.isAfter(today)
                }.groupBy { it.date }
                .values
                .filter { it.size >= 2 }
        if (periods.isEmpty()) return null
        return Sweeps(
            swept = periods.count { cells -> cells.all { it.state == CellState.DONE } },
            periods = periods.size,
            weekly = weekly,
        )
    }

    /** The habit that most drags its cluster down, or null when none clearly does. */
    fun weakLink(
        members: List<EvaluatedHabit>,
        from: LocalDate,
        today: LocalDate,
    ): WeakLink? {
        val rated =
            members.mapNotNull { member ->
                val weeks =
                    Insights
                        .weeklyConsistency(listOf(member), from, today)
                        .mapNotNull { it.rate }
                if (weeks.size < MIN_WEAK_LINK_WEEKS) {
                    null
                } else {
                    member.habit to weeks.average().toFloat()
                }
            }
        if (rated.size < 2) return null
        val worst = rated.minBy { it.second }
        val others = (rated - worst).map { it.second }.average().toFloat()
        return if (others - worst.second >= WEAK_LINK_MARGIN) {
            WeakLink(worst.first, worst.second, others)
        } else {
            null
        }
    }
}

/** Mean of the weeks that judged anything. Null when none did. */
fun List<WeekRate>.averageRate(): Float? =
    mapNotNull { it.rate }.takeIf { it.isNotEmpty() }?.average()?.toFloat()

/** One cluster over the window. [cluster] is null for the habits in none. */
data class ClusterStat(
    val cluster: Cluster?,
    val habits: Int,
    /** Null when nothing in it has settled yet. */
    val average: Float?,
    val previousAverage: Float?,
    val sweeps: Sweeps?,
    val weakLink: WeakLink?,
) {
    /** How far the average moved from the stretch before, or null with nothing to compare. */
    val change: Float?
        get() = if (average == null || previousAverage == null) null else average - previousAverage
}

data class Sweeps(
    val swept: Int,
    val periods: Int,
    /** Whether [periods] are weeks rather than days. */
    val weekly: Boolean,
) {
    val rate: Float get() = swept.toFloat() / periods
}

/** A habit that lags: its rate, and the average of the rest of its cluster. */
data class WeakLink(
    val habit: Habit,
    val rate: Float,
    val othersRate: Float,
)
