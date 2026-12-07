package com.chainhabits.app.ui.home

import com.chainhabits.app.domain.CellState
import com.chainhabits.app.domain.Habit
import com.chainhabits.app.domain.Polarity

/**
 * The groups the home screen splits habits into.
 *
 * By the period a habit is judged over rather than by its cadence type: a specific-days
 * habit is still settled day by day, so it sits with the daily ones. That is the same line
 * [Habit.isWeekly] draws everywhere else in the app.
 *
 * [key] is what gets persisted, spelled out rather than taken from the enum's name so that
 * renaming a constant cannot silently expand a section somebody had folded away.
 */
enum class HomeSection(
    val key: String,
    val title: String,
    /** How the header finishes "2 to do ...". */
    val period: String,
) {
    DAILY(key = "daily", title = "Daily", period = "today"),
    WEEKLY(key = "weekly", title = "Weekly", period = "this week"),
    ;

    companion object {
        fun of(habit: Habit): HomeSection = if (habit.isWeekly) WEEKLY else DAILY

        fun fromKey(key: String): HomeSection? = entries.firstOrNull { it.key == key }
    }
}

/** One group as the screen draws it: a header, and its rows unless it is folded away. */
data class SectionState(
    val section: HomeSection,
    /** Every row in the group, collapsed or not, so the header can still summarise it. */
    val rows: List<HabitRowState>,
    val collapsed: Boolean,
) {
    /**
     * Positive habits still short of their bar for the current period.
     *
     * The point of the number is that folding a group away must not hide that something in
     * it is still waiting. See [isTask] for what is left out.
     */
    val remaining: Int get() = rows.count { it.isTask && !it.isSatisfied }

    /** Whether there is anything [remaining] could be counted against. */
    val hasTasks: Boolean get() = rows.any { it.isTask }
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
 * Empty sections are dropped. When only one remains it is still returned, and the screen
 * decides whether a lone header is worth drawing.
 */
fun groupIntoSections(
    rows: List<HabitRowState>,
    collapsed: Set<HomeSection>,
): List<SectionState> {
    val bySection = rows.groupBy { HomeSection.of(it.habit) }
    return HomeSection.entries.mapNotNull { section ->
        bySection[section]?.let { SectionState(section, it, collapsed = section in collapsed) }
    }
}

/**
 * [order] with [fromKey] moved to where [toKey] stands, or null if the move is not allowed.
 *
 * Refused across sections. The sections are views over one stored order, so a drag from
 * Daily onto a Weekly habit would shuffle the stored order without the dragged card ever
 * leaving its own group - the card would stay put and the rows behind the header would
 * reshuffle out of sight.
 *
 * Working on the whole order rather than on the section is sound because every habit in
 * between keeps its relative place: the moved id lands immediately after [toKey] when
 * moving down and immediately before it when moving up, in the section as in the whole.
 */
fun moveWithinSection(
    order: List<Long>,
    fromKey: Long,
    toKey: Long,
    sectionOf: (Long) -> HomeSection?,
): List<Long>? {
    val from = order.indexOf(fromKey)
    val to = order.indexOf(toKey)
    if (from < 0 || to < 0 || from == to) return null
    val section = sectionOf(fromKey) ?: return null
    if (sectionOf(toKey) != section) return null
    return order.toMutableList().apply { add(to, removeAt(from)) }
}
