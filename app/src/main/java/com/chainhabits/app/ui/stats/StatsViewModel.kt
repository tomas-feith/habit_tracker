package com.chainhabits.app.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.chainhabits.app.HabitApplication
import com.chainhabits.app.data.HabitRepository
import com.chainhabits.app.domain.Cluster
import com.chainhabits.app.domain.ClusterInsights
import com.chainhabits.app.domain.ClusterStat
import com.chainhabits.app.domain.EvaluatedHabit
import com.chainhabits.app.domain.Habit
import com.chainhabits.app.domain.HabitEvaluator
import com.chainhabits.app.domain.Insights
import com.chainhabits.app.domain.PauseSummary
import com.chainhabits.app.domain.QuotaFit
import com.chainhabits.app.domain.Recovery
import com.chainhabits.app.domain.SettlingIn
import com.chainhabits.app.domain.SlipGaps
import com.chainhabits.app.domain.StreakRow
import com.chainhabits.app.domain.WeakSpot
import com.chainhabits.app.domain.WeekRate
import com.chainhabits.app.domain.WeekdayRate
import com.chainhabits.app.domain.averageRate
import com.chainhabits.app.domain.groupByCluster
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

/** The window the time-based stats look back over. Lifetime stats ignore it. */
enum class StatsRange(
    val label: String,
    /** Null for the habit's whole life. */
    val weeks: Long?,
    /** How the window is named in a sentence: "over the last 6 months". */
    val phrase: String,
) {
    THREE_MONTHS("3M", 13, "the last 3 months"),
    SIX_MONTHS("6M", 26, "the last 6 months"),
    YEAR("1Y", 52, "the last year"),
    ALL("All", null, "all time"),
}

/** Whose habits the screen is about. */
sealed interface ClusterFilter {
    data object All : ClusterFilter

    /** One cluster, or the habits in none when [clusterId] is null. */
    data class Only(
        val clusterId: Long?,
    ) : ClusterFilter
}

data class HabitWeakSpot(
    val habit: Habit,
    val spot: WeakSpot,
)

data class StatsUiState(
    val loaded: Boolean = false,
    val range: StatsRange = StatsRange.SIX_MONTHS,
    val habitCount: Int = 0,
    /** What can be filtered by, null being the unassigned habits. Empty without clusters. */
    val groups: List<Cluster?> = emptyList(),
    val filter: ClusterFilter = ClusterFilter.All,
    /** The clusters on screen: all of them, or the one filtered to. */
    val clusterStats: List<ClusterStat> = emptyList(),
    // 1. Consistency
    val weeks: List<WeekRate> = emptyList(),
    val average: Float? = null,
    /** The same length of time just before the window. Null for [StatsRange.ALL]. */
    val previousAverage: Float? = null,
    // 2. Weekdays
    val weekdays: List<WeekdayRate> = emptyList(),
    val weakSpot: WeakSpot? = null,
    val habitWeakSpots: List<HabitWeakSpot> = emptyList(),
    // 3. Recovery
    val recovery: Recovery = Recovery(null, 0, 0),
    val recoveryByHabit: List<Recovery> = emptyList(),
    // 4. Streaks
    val streaks: List<StreakRow> = emptyList(),
    // 5. Settling in
    val settling: List<SettlingIn> = emptyList(),
    /** Habits without enough history on both sides of their first month to compare. */
    val tooNewToSettle: Int = 0,
    // 6. Quotas
    val quotas: List<QuotaFit> = emptyList(),
    // 7. Slips
    val slipGaps: List<SlipGaps> = emptyList(),
    // 8. Pauses
    val pauses: PauseSummary = PauseSummary(0, emptyList(), emptyList()),
)

class StatsViewModel(
    repository: HabitRepository,
) : ViewModel() {
    private val range = MutableStateFlow(StatsRange.SIX_MONTHS)
    private val today = MutableStateFlow(LocalDate.now())
    private val filter = MutableStateFlow<ClusterFilter>(ClusterFilter.All)

    val uiState: StateFlow<StatsUiState> =
        combine(
            // Whole history, for the same reason as the home screen: stats are evaluated
            // from createdOn, so a windowed query would invent misses.
            repository.observeHabitData(HabitEvaluator.BEGINNING_OF_TIME),
            repository.clusters.observe(),
            range,
            today,
            filter,
        ) { data, clusters, range, day, filter ->
            val habits =
                data.map { (habit, entries, pauses) ->
                    EvaluatedHabit(
                        habit,
                        HabitEvaluator.timeline(habit, entries, day, pauses),
                        pauses,
                    )
                }
            build(habits, range, day, clusters, filter)
        }
            // Evaluating every habit's whole history is the one heavy thing in the app.
            .flowOn(Dispatchers.Default)
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                StatsUiState(),
            )

    fun setRange(value: StatsRange) {
        range.value = value
    }

    fun setFilter(value: ClusterFilter) {
        filter.value = value
    }

    fun refreshDate() {
        today.value = LocalDate.now()
    }

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L

        val Factory =
            viewModelFactory {
                initializer {
                    val app =
                        this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                            as HabitApplication
                    StatsViewModel(app.repository)
                }
            }

        /** Where [range] starts: a whole number of weeks back, or the oldest habit's start. */
        fun windowStart(
            habits: List<EvaluatedHabit>,
            range: StatsRange,
            today: LocalDate,
        ): LocalDate {
            val thisWeek = HabitEvaluator.weekStart(today)
            return range.weeks?.let { thisWeek.minusWeeks(it) }
                ?: habits.minOfOrNull { it.habit.createdOn }
                ?: today
        }

        /**
         * The whole screen, for the habits [filter] leaves in.
         *
         * A filter naming a cluster that no longer has any habits falls back to all of them,
         * rather than leaving a blank screen with no chip selected to explain it.
         */
        fun build(
            all: List<EvaluatedHabit>,
            range: StatsRange,
            today: LocalDate,
            clusters: List<Cluster> = emptyList(),
            filter: ClusterFilter = ClusterFilter.All,
        ): StatsUiState {
            val grouped = all.groupByCluster(clusters) { it.habit.clusterId }
            val chosen =
                (filter as? ClusterFilter.Only)?.let { only ->
                    grouped.firstOrNull { it.cluster?.id == only.clusterId }
                }
            val habits = chosen?.members ?: all
            val from = windowStart(habits, range, today)
            // Weeks before any habit existed are dropped rather than drawn as a gap, so a
            // six-month window over four months of habits does not open on blank space.
            val weeks =
                Insights.weeklyConsistency(habits, from, today).dropWhile { it.rate == null }
            val previous =
                range.weeks?.let { n ->
                    Insights
                        .weeklyConsistency(habits, from.minusWeeks(n), today)
                        .filter { it.weekStart.isBefore(from) }
                }
            val weekdays = Insights.weekdays(habits, from, today)
            val recoveries = habits.map { Insights.recovery(it, from) }
            val settling = habits.mapNotNull { Insights.settlingIn(it) }

            return StatsUiState(
                loaded = true,
                range = range,
                habitCount = habits.size,
                groups = grouped.map { it.cluster }.takeIf { it.any { c -> c != null } }.orEmpty(),
                filter = if (chosen == null) ClusterFilter.All else filter,
                clusterStats =
                    ClusterInsights.clusters(
                        habits = habits,
                        clusters = clusters,
                        from = from,
                        previousFrom = range.weeks?.let { from.minusWeeks(it) },
                        today = today,
                    ),
                weeks = weeks,
                average = weeks.averageRate(),
                previousAverage = previous?.averageRate(),
                weekdays = weekdays.overall,
                weakSpot = Insights.weakSpot(weekdays.overall),
                habitWeakSpots =
                    weekdays.perHabit.mapNotNull { h ->
                        Insights.weakSpot(h.days)?.let { HabitWeakSpot(h.habit, it) }
                    },
                recovery = recoveries.fold(Recovery(null, 0, 0)) { a, b -> a + b },
                recoveryByHabit = recoveries.filter { it.occasions > 0 },
                streaks = Insights.streaks(habits),
                settling = settling,
                tooNewToSettle = habits.size - settling.size,
                quotas =
                    habits
                        .mapNotNull { Insights.quotaFit(it, from, today) }
                        .filter { it.weeks > 0 },
                slipGaps = habits.mapNotNull { Insights.slipGaps(it, today) },
                pauses = Insights.pauses(habits, today),
            )
        }
    }
}
