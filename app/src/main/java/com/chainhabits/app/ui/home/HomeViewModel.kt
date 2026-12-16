package com.chainhabits.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.chainhabits.app.HabitApplication
import com.chainhabits.app.data.CollapsedSections
import com.chainhabits.app.data.HabitRepository
import com.chainhabits.app.data.OpenClusters
import com.chainhabits.app.domain.Cell
import com.chainhabits.app.domain.Cluster
import com.chainhabits.app.domain.Habit
import com.chainhabits.app.domain.HabitEvaluator
import com.chainhabits.app.domain.HabitStats
import com.chainhabits.app.domain.Polarity
import com.chainhabits.app.domain.headlineFor
import com.chainhabits.app.domain.isRecord
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class HabitRowState(
    val habit: Habit,
    val cells: List<Cell>,
    val stats: HabitStats,
    /** Events logged in the current period - "2 of 3 this week", or today's count. */
    val currentCount: Int,
    /** This week's quota with its paused days taken out, or null for a daily habit. */
    val weeklyTarget: Int? = null,
    /** True while a pause is running: the habit is suspended, not merely undone. */
    val isPaused: Boolean = false,
    /** Why it is paused, in the user's words. Null when not paused, or when unsaid. */
    val pauseReason: String? = null,
) {
    /** Whether the habit's bar for the current period is already met. */
    val isSatisfied: Boolean
        get() = weeklyTarget?.let { currentCount >= it } ?: (currentCount > 0)

    /** The number the row leads with. See [headlineFor]. */
    val headlineCount: Int get() = stats.headlineFor(habit)

    /**
     * True when this run has gone past the habit's longest ever.
     *
     * Paused habits are excluded because a record held by a suspended habit is not being
     * set by anything the user is doing, and celebrating it would be celebrating nothing.
     */
    val isRecord: Boolean get() = stats.isRecord && !isPaused

    /**
     * Whether reaching that record is worth a flourish, as opposed to just worth saying.
     *
     * Positive habits only. A negative habit is never *done* - a clean period is the default
     * and the streak grows by the calendar rolling over - so its record lands at midnight
     * rather than in response to anything the user did, and a phone buzzing to congratulate
     * someone for time passing is a celebration of nothing. The caption still says "best
     * ever", because that part is simply true.
     */
    val celebratesRecord: Boolean get() = isRecord && habit.polarity == Polarity.POSITIVE

    /** "days" or "weeks", singular when the count is one. */
    val headlineUnit: String
        get() {
            val unit = if (habit.isWeekly) "week" else "day"
            return if (headlineCount == 1) unit else "${unit}s"
        }
}

data class HomeUiState(
    val rows: List<HabitRowState> = emptyList(),
    /** The habits as the database orders them, which a drag in progress may differ from. */
    val storedOrder: List<Long> = emptyList(),
    val today: LocalDate = LocalDate.now(),
    val loaded: Boolean = false,
    /** Every cluster in the user's order, including ones with no habit in them. */
    val clusters: List<Cluster> = emptyList(),
    /** The Daily and Weekly groups the user has folded away, by key. */
    val collapsed: Set<String> = emptySet(),
    /** The clusters the user has unfolded, by key. */
    val opened: Set<String> = emptySet(),
) {
    /** [rows] split into clusters, or into Daily and Weekly, each in the user's order. */
    val sections: List<SectionState>
        get() = groupIntoSections(rows, clusters, collapsed, opened)

    /**
     * Habits one miss away from a broken chain. Drives the never-miss-twice banner.
     *
     * Paused habits are excluded: nagging someone about a habit they deliberately suspended
     * is exactly the noise the pause was meant to stop.
     */
    val atRisk: List<HabitRowState> get() = rows.filter { it.stats.atRisk && !it.isPaused }

    /** The habits currently suspended, which is what the pause picker opens showing. */
    val pausedIds: Set<Long>
        get() = rows.filter { it.isPaused }.mapTo(mutableSetOf()) { it.habit.id }

    /**
     * The reason to open the picker prefilled with, when the paused habits agree on one.
     *
     * Deliberately null when two paused habits give different reasons: there is one field
     * for the whole selection, and showing one of the two answers would present a guess as
     * the current state. Nothing is overwritten either way - the field only rewrites what
     * the user actually types into it.
     */
    val pauseReason: String?
        get() =
            rows
                .filter { it.isPaused }
                .map { it.pauseReason }
                .distinct()
                .singleOrNull()
}

class HomeViewModel(
    private val repository: HabitRepository,
    private val collapsedSections: CollapsedSections,
    private val openClusters: OpenClusters,
) : ViewModel() {
    /** Bumped on resume so the app rolls over correctly if left open past midnight. */
    private val today = MutableStateFlow(LocalDate.now())

    /**
     * The order the user is currently dragging the habits into.
     *
     * Applied optimistically so the list follows the finger, and only written to the
     * database when the drag ends - persisting on every swap would round-trip through
     * Room mid-gesture and fight the animation.
     */
    private val orderOverride = MutableStateFlow<DraggedOrder?>(null)

    /**
     * An [order] made by dragging habits that were stored in the order [from].
     *
     * It stands only until the stored order changes, whether because this one was saved or
     * because a habit was added, moved or restored. Kept any longer it would outrank all of
     * those, and a habit added since, being absent from it, could not be dragged at all.
     */
    private data class DraggedOrder(
        val from: List<Long>,
        val order: List<Long>,
    )

    private fun DraggedOrder?.over(stored: List<Long>): List<Long>? =
        this?.takeIf { it.from == stored }?.order

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<HomeUiState> =
        combine(
            today.flatMapLatest { day ->
                // All of it, not a trailing window: lifetime stats are computed from
                // habit.createdOn, so a windowed query would invent misses for any habit
                // older than the window. A personal tracker's entry table stays tiny.
                repository
                    .observeHabitData(HabitEvaluator.BEGINNING_OF_TIME)
                    .map { it to day }
            },
            orderOverride,
            repository.clusters.observe(),
            collapsedSections.collapsed,
            openClusters.opened,
        ) { (pairs, day), order, clusters, collapsed, opened ->
            buildState(pairs, day, order)
                .copy(clusters = clusters, collapsed = collapsed, opened = opened)
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            HomeUiState(),
        )

    private fun buildState(
        data: List<HabitRepository.HabitData>,
        day: LocalDate,
        dragged: DraggedOrder?,
    ): HomeUiState {
        val rows =
            data.map { (habit, entries, pauses) ->
                // Evaluate the whole history once, then slice. Evaluating the visible window
                // directly would restart the never-miss-twice counter at the window edge.
                val timeline = HabitEvaluator.timeline(habit, entries, day, pauses)
                HabitRowState(
                    habit = habit,
                    cells = timeline.since(HabitEvaluator.inlineWindowStart(habit, day)),
                    stats = timeline.stats,
                    currentCount = timeline.currentCount,
                    weeklyTarget = timeline.currentGoal?.count,
                    isPaused = pauses.any { it.isOpenEnded },
                    pauseReason = pauses.firstOrNull { it.isOpenEnded }?.reason,
                )
            }
        val stored = rows.map { it.habit.id }
        return HomeUiState(
            rows = rows.inOrder(dragged.over(stored)),
            storedOrder = stored,
            today = day,
            loaded = true,
        )
    }

    private fun List<HabitRowState>.inOrder(order: List<Long>?): List<HabitRowState> =
        if (order == null) this else sortedBy { order.indexOf(it.habit.id) }

    fun refreshDate() {
        today.value = LocalDate.now()
    }

    fun logEvent(habit: Habit) =
        viewModelScope.launch {
            repository.logEvent(habit, today.value)
        }

    fun removeEvent(habit: Habit) =
        viewModelScope.launch {
            repository.removeEvent(habit, today.value)
        }

    fun setPaused(
        habit: Habit,
        paused: Boolean,
    ) = viewModelScope.launch {
        if (paused) {
            repository.pauseHabit(habit.id, today.value)
        } else {
            repository.resumeHabit(habit.id, today.value)
        }
    }

    /**
     * What the pause picker submits: the ticked habits, the ones it unticked, and why.
     *
     * [resumed] is what the *user* unticked rather than everything paused that is no longer
     * selected. The dialog holds a snapshot from the moment it opened, and the database can
     * move under it - the widget logs, a reminder fires, midnight rolls over - so treating
     * the snapshot as the whole truth would resume a habit somebody else had just paused.
     * Habits the user never touched are left exactly as they are.
     *
     * [reasonEdited] is likewise the difference between "the user wrote this" and "the
     * field happened to be prefilled with it": only the former rewrites the message on a
     * habit that was already paused.
     */
    fun applyPauses(
        paused: Set<Long>,
        resumed: Set<Long>,
        reason: String?,
        reasonEdited: Boolean,
    ) = viewModelScope.launch {
        repository.setPaused(
            pause = paused,
            resume = resumed,
            on = today.value,
            reason = reason?.trim()?.ifEmpty { null },
            rewriteReason = reasonEdited,
        )
    }

    fun setSectionCollapsed(
        section: HomeSection,
        collapsed: Boolean,
    ) {
        if (section is PeriodSection) {
            viewModelScope.launch { collapsedSections.setCollapsed(section.key, collapsed) }
        } else {
            openClusters.setOpen(section.key, open = !collapsed)
        }
    }

    /**
     * Moves the dragged habit to the position currently held by [toKey].
     *
     * Returns whether it moved, because the drag uses the answer to decide whether the row
     * under the finger has changed places. See [moveWithinSection] for what is refused.
     */
    fun moveHabit(
        fromKey: Long,
        toKey: Long,
    ): Boolean {
        val stored = uiState.value.storedOrder
        val current = orderOverride.value.over(stored) ?: stored
        val moved = moveWithinSection(current, fromKey, toKey, ::sectionKeyOf) ?: return false
        orderOverride.value = DraggedOrder(from = stored, order = moved)
        return true
    }

    private fun sectionKeyOf(habitId: Long): String? =
        uiState.value.sections
            .firstOrNull { section -> section.rows.any { it.habit.id == habitId } }
            ?.section
            ?.key

    /**
     * Whether dropping the habit on the section named [key] would move it.
     *
     * Not onto its own section, and never onto Daily or Weekly: which of those a habit is in
     * follows from its goal, and a drag must not rewrite that.
     */
    fun canDropInto(
        habitId: Long,
        key: String,
    ): Boolean =
        (key == UnclusteredSection.key || ClusterSection.idFrom(key) != null) &&
            sectionKeyOf(habitId) != key

    /** Moves the habit to the end of the section named [key]. */
    fun dropInto(
        habitId: Long,
        key: String,
    ) = viewModelScope.launch {
        // Dropped, along with whatever the card swapped with on its way out. Kept, it would
        // go on outranking the new position the habit is about to be stored at.
        orderOverride.value = null
        repository.clusters.moveHabit(habitId, ClusterSection.idFrom(key))
    }

    /** Writes the dragged order to the database once the gesture finishes. */
    fun commitOrder() =
        viewModelScope.launch {
            orderOverride.value.over(uiState.value.storedOrder)?.let { repository.applyOrder(it) }
        }

    companion object {
        /** How long the flow stays warm after the screen goes away. */
        private const val STOP_TIMEOUT_MS = 5_000L

        val Factory =
            viewModelFactory {
                initializer {
                    val app =
                        this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                            as HabitApplication
                    HomeViewModel(app.repository, app.homeLayout, app.openClusters)
                }
            }
    }
}
