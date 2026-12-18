package com.chainhabits.app.ui.home

import com.chainhabits.app.domain.CellState
import com.chainhabits.app.domain.Cluster
import com.chainhabits.app.domain.Habit
import com.chainhabits.app.domain.Polarity
import com.chainhabits.app.domain.groupByCluster

/**
 * One of the groups the home screen splits habits into: the user's clusters once any habit
 * is in one, and Daily and Weekly until then.
 *
 * [key] identifies the group in the list, in the fold state and as a drop target. It is
 * spelled out rather than taken from a constant's name because some of them are persisted.
 */
sealed interface HomeSection {
    val key: String
    val title: String
}

/**
 * The groups used while there are no clusters.
 *
 * By the period a habit is judged over rather than by its cadence type: a specific-days
 * habit is still settled day by day, so it sits with the daily ones. That is the same line
 * [Habit.isWeekly] draws everywhere else in the app.
 */
enum class PeriodSection(
    override val key: String,
    override val title: String,
) : HomeSection {
    DAILY(key = "daily", title = "Daily"),
    WEEKLY(key = "weekly", title = "Weekly"),
    ;

    companion object {
        fun of(habit: Habit): PeriodSection = if (habit.isWeekly) WEEKLY else DAILY
    }
}

data class ClusterSection(
    val cluster: Cluster,
) : HomeSection {
    override val key: String get() = "$PREFIX${cluster.id}"
    override val title: String get() = cluster.name

    companion object {
        private const val PREFIX = "cluster-"

        /** The cluster a key names, or null when it names some other kind of section. */
        fun idFrom(key: String): Long? =
            if (key.startsWith(PREFIX)) key.removePrefix(PREFIX).toLongOrNull() else null
    }
}

/** Habits in no cluster, once there are clusters to not be in. */
data object UnclusteredSection : HomeSection {
    override val key = "other"
    override val title = "Other"
}

/** One group as the screen draws it: a header, and its rows unless it is folded away. */
data class SectionState(
    val section: HomeSection,
    /** Every row in the group, collapsed or not, so the header can still summarise it. */
    val rows: List<HabitRowState>,
    val collapsed: Boolean,
) {
    private val tasks: List<HabitRowState> get() = rows.filter { it.isTask }

    /**
     * Positive habits still short of their bar for today.
     *
     * The point of the number is that folding a group away must not hide that something in
     * it is still waiting. See [isTask] for what is left out.
     */
    val remainingToday: Int get() = tasks.count { !it.habit.isWeekly && !it.isSatisfied }

    /** The same for this week's habits, which are not late until Sunday. */
    val remainingThisWeek: Int get() = tasks.count { it.habit.isWeekly && !it.isSatisfied }

    /**
     * What [remainingToday] and [remainingThisWeek] count, by name: today's first, then this
     * week's with how far along each is ("Course 1/3"), each in the user's order.
     *
     * Today's lead because they are the ones that lapse tonight.
     */
    val outstanding: List<String>
        get() {
            val (week, today) = tasks.filterNot { it.isSatisfied }.partition { it.habit.isWeekly }
            return today.map { it.habit.name } +
                week.map { row ->
                    row.weeklyTarget?.let { "${row.habit.name} ${row.currentCount}/$it" }
                        ?: row.habit.name
                }
        }

    /**
     * "2 to do today, 1 this week", "all done today", or null when nothing here is a task.
     *
     * The two periods are never added together: "3 to do" would say a habit with until
     * Sunday to run is as pressing as one that ends tonight.
     */
    val summary: String?
        get() {
            val today = remainingToday
            val week = remainingThisWeek
            return when {
                tasks.isEmpty() -> null
                today > 0 && week > 0 -> "$today to do today, $week this week"
                today > 0 -> "$today to do today"
                week > 0 -> "$week to do this week"
                tasks.all { it.habit.isWeekly } -> "all done this week"
                tasks.none { it.habit.isWeekly } -> "all done today"
                else -> "all done"
            }
        }
}

/**
 * Whether the current period asks anything of this habit.
 *
 * Negative habits are not tasks: "not yet satisfied" means "not slipped" for them, which is
 * the good outcome. Paused habits are asked nothing. Nor is a specific-days habit on one of
 * its off days: its current cell is unscheduled, and counting it made a Tuesday-only habit
 * read as "1 to do today" every Monday.
 */
private val HabitRowState.isTask: Boolean
    get() =
        habit.polarity == Polarity.POSITIVE &&
            !isPaused &&
            cells.lastOrNull()?.state != CellState.NOT_SCHEDULED

/**
 * Splits [rows], already in the user's order, into sections in that same order.
 *
 * Empty sections are dropped. When only one period section remains it is still returned, and
 * the screen decides whether a lone header is worth drawing.
 *
 * The two kinds fold in opposite directions. Period sections are open unless [collapsed]
 * names them; clusters are folded unless [opened] does, because getting a long list out of
 * the way is what they are for.
 */
fun groupIntoSections(
    rows: List<HabitRowState>,
    clusters: List<Cluster> = emptyList(),
    collapsed: Set<String> = emptySet(),
    opened: Set<String> = emptySet(),
): List<SectionState> {
    val groups = rows.groupByCluster(clusters) { it.habit.clusterId }
    if (groups.any { it.cluster != null }) {
        return groups.map { (cluster, members) ->
            val section = cluster?.let(::ClusterSection) ?: UnclusteredSection
            SectionState(section, members, collapsed = section.key !in opened)
        }
    }
    val byPeriod = rows.groupBy { PeriodSection.of(it.habit) }
    return PeriodSection.entries.mapNotNull { section ->
        byPeriod[section]?.let { SectionState(section, it, collapsed = section.key in collapsed) }
    }
}

/**
 * [order] with [fromKey] moved to where [toKey] stands, or null if the move is not allowed.
 *
 * Refused across sections. The sections are views over one stored order, so a drag from one
 * onto a habit in another would shuffle the stored order without the dragged card ever
 * leaving its own group. Changing cluster is a drop, not a reorder: see
 * [HomeViewModel.dropInto].
 *
 * Working on the whole order rather than on the section is sound because every habit in
 * between keeps its relative place: the moved id lands immediately after [toKey] when
 * moving down and immediately before it when moving up, in the section as in the whole.
 */
fun moveWithinSection(
    order: List<Long>,
    fromKey: Long,
    toKey: Long,
    sectionOf: (Long) -> String?,
): List<Long>? {
    val from = order.indexOf(fromKey)
    val to = order.indexOf(toKey)
    if (from < 0 || to < 0 || from == to) return null
    val section = sectionOf(fromKey) ?: return null
    if (sectionOf(toKey) != section) return null
    return order.toMutableList().apply { add(to, removeAt(from)) }
}
