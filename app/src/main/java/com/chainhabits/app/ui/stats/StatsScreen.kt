package com.chainhabits.app.ui.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chainhabits.app.domain.Insights
import com.chainhabits.app.domain.Trend
import com.chainhabits.app.ui.theme.MosaicTheme
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt
import androidx.compose.ui.text.intl.Locale as ComposeLocale

/**
 * Aggregates across every active habit.
 *
 * Each card says which window it covers, because two kinds of number share the screen: the
 * time-based ones follow the range chips, and the lifetime ones (streaks, settling in, slip
 * gaps, pauses) would be meaningless cut to three months.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    onBack: () -> Unit,
    viewModel: StatsViewModel = viewModel(factory = StatsViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LifecycleResumeEffect(Unit) {
        viewModel.refreshDate()
        onPauseOrDispose { }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Stats", style = MaterialTheme.typography.headlineLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
            )
        },
    ) { padding ->
        if (state.loaded && state.habitCount == 0) {
            Box(Modifier.fillMaxSize().padding(padding).padding(32.dp), Alignment.Center) {
                Text(
                    "Stats appear once you are tracking a habit.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            return@Scaffold
        }
        StatsList(
            state = state,
            onRange = viewModel::setRange,
            onFilter = viewModel::setFilter,
            modifier = Modifier.padding(padding),
        )
    }
}

@Composable
private fun StatsList(
    state: StatsUiState,
    onRange: (StatsRange) -> Unit,
    onFilter: (ClusterFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "range") { RangeChips(state.range, onRange) }
        if (state.groups.size > 1) {
            item(key = "clusters") { ClusterChips(state.groups, state.filter, onFilter) }
        }
        item(key = "consistency") { ConsistencyCard(state) }
        // Comparing clusters needs at least two; the other cards speak for one as well.
        if (state.clusterStats.size > 1) {
            item(key = "by-cluster") { ClusterConsistencyCard(state) }
        }
        if (state.clusterStats.any { it.sweeps != null }) {
            item(key = "sweeps") { SweepsCard(state) }
        }
        if (state.clusterStats.any { it.weakLink != null }) {
            item(key = "weak-links") { WeakLinksCard(state) }
        }
        item(key = "weekdays") { WeekdayCard(state) }
        item(key = "recovery") { RecoveryCard(state) }
        item(key = "streaks") { StreaksCard(state) }
        item(key = "settling") { SettlingCard(state) }
        if (state.quotas.isNotEmpty()) item(key = "quotas") { QuotaCard(state) }
        if (state.slipGaps.isNotEmpty()) item(key = "slips") { SlipGapsCard(state) }
        item(key = "pauses") { PausesCard(state) }
    }
}

@Composable
private fun RangeChips(
    selected: StatsRange,
    onRange: (StatsRange) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatsRange.entries.forEach { range ->
            FilterChip(
                selected = range == selected,
                onClick = { onRange(range) },
                label = { Text(range.label) },
            )
        }
    }
}

// --- shared pieces ----------------------------------------------------------------------

/** A titled card, with the window it covers under the title. */
@Composable
internal fun StatCard(
    title: String,
    window: String,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors =
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                window,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

/** The one number a card leads with, in the mosaic's green, and what it means. */
@Composable
internal fun HeroFigure(
    value: String,
    caption: String,
) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            value,
            style = MaterialTheme.typography.displaySmall,
            color = MosaicTheme.colors.done,
        )
        Spacer(Modifier.width(10.dp))
        Text(
            caption,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 6.dp),
        )
    }
}

@Composable
internal fun Note(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** A habit's name with a figure on the right. */
@Composable
internal fun NamedRow(
    name: String,
    figure: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            name,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            figure,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

internal fun percent(rate: Float): String = "${(rate * 100).roundToInt()}%"

/**
 * The locale Compose is currently rendering in, as a [Locale].
 *
 * Read through the composition rather than from Locale.getDefault(), so day names and
 * decimals re-render if the user switches language while the screen is open.
 */
@Composable
@ReadOnlyComposable
internal fun currentLocale(): Locale = Locale.forLanguageTag(ComposeLocale.current.toLanguageTag())

internal fun dayName(
    day: DayOfWeek,
    locale: Locale,
    plural: Boolean = false,
): String {
    val name = day.getDisplayName(TextStyle.FULL, locale)
    return if (plural) "${name}s" else name
}

internal fun plural(
    n: Int,
    unit: String,
): String = if (n == 1) "$n $unit" else "$n ${unit}s"

// --- 1. Consistency ---------------------------------------------------------------------

@Composable
private fun ConsistencyCard(state: StatsUiState) {
    StatCard("Consistency", "Week by week, ${state.range.phrase}") {
        val average = state.average
        if (average == null) {
            Note("No settled weeks yet. This fills in from your first full week.")
            return@StatCard
        }
        HeroFigure(percent(average), "of what was due, on average")
        consistencyDelta(average, state.previousAverage)?.let {
            Spacer(Modifier.height(2.dp))
            Note(it)
        }
        Spacer(Modifier.height(12.dp))
        ConsistencyChart(state.weeks)
        Spacer(Modifier.height(8.dp))
        Note("Each habit counts once a week, so a daily habit does not outvote a weekly one.")
    }
}

/** "Up 6 points on the 6 months before." Null when there is nothing to compare with. */
internal fun consistencyDelta(
    average: Float,
    previous: Float?,
): String? {
    if (previous == null) return null
    val points = ((average - previous) * 100).roundToInt()
    return when {
        points > 0 -> "Up $points points on the period before."
        points < 0 -> "Down ${-points} points on the period before."
        else -> "Level with the period before."
    }
}

// --- 2. Weekdays ------------------------------------------------------------------------

@Composable
private fun WeekdayCard(state: StatsUiState) {
    val locale = currentLocale()
    StatCard("By day of week", "Daily habits, ${state.range.phrase}") {
        if (state.weekdays.all { it.judged == 0 }) {
            Note("Nothing to compare yet: weekly habits are judged by the week, not the day.")
            return@StatCard
        }
        val spot = state.weakSpot
        if (spot != null) {
            Note(
                "${dayName(spot.day, locale, plural = true)} are your weak spot: " +
                    "${percent(spot.rate)} against ${percent(spot.othersRate)} on other days.",
            )
        } else {
            Note("No day clearly lags the others.")
        }
        Spacer(Modifier.height(12.dp))
        WeekdayBars(state.weekdays, weak = spot?.day)
        if (state.habitWeakSpots.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            state.habitWeakSpots.forEach { (habit, s) ->
                NamedRow(
                    habit.name,
                    "${dayName(s.day, locale)}: ${percent(s.rate)} vs ${percent(s.othersRate)}",
                )
            }
        }
    }
}

// --- 3. Recovery ------------------------------------------------------------------------

@Composable
private fun RecoveryCard(state: StatsUiState) {
    StatCard("Bouncing back", "After a first miss, ${state.range.phrase}") {
        val rate = state.recovery.rate
        if (rate == null) {
            Note("No misses to recover from. Nothing to see here, in the best way.")
            return@StatCard
        }
        HeroFigure(
            percent(rate),
            "back on track the very next time (${state.recovery.recovered} of " +
                "${state.recovery.occasions})",
        )
        Spacer(Modifier.height(8.dp))
        state.recoveryByHabit.forEach { r ->
            MeterRow(
                name = r.habit?.name.orEmpty(),
                fraction = r.rate ?: 0f,
                figure = "${r.recovered} of ${r.occasions}",
            )
        }
    }
}

// --- 4. Streaks -------------------------------------------------------------------------

@Composable
private fun StreaksCard(state: StatsUiState) {
    StatCard("Streaks", "Current run against the best ever, all time") {
        recordLine(state)?.let {
            Note(it)
            Spacer(Modifier.height(8.dp))
        }
        state.streaks.forEach { row ->
            val unit = if (row.habit.isWeekly) "week" else "day"
            // Name and figures on separate lines: side by side, the figures squeezed long
            // names down to "Cook ne...".
            Column(Modifier.padding(vertical = 4.dp)) {
                Text(
                    row.habit.name,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (row.atBest) {
                    TrendLine("${plural(row.current, unit)} - at its best", good = true)
                } else {
                    Note("${plural(row.current, unit)} now, best ${plural(row.best, unit)}")
                }
            }
        }
    }
}

/** Who holds the longest run, said per unit because days and weeks do not compare. */
private fun recordLine(state: StatsUiState): String? {
    val parts =
        listOf(false, true).mapNotNull { weekly ->
            state.streaks
                .filter { it.habit.isWeekly == weekly && it.best > 0 }
                .maxByOrNull { it.best }
                ?.let { "${it.habit.name}, ${plural(it.best, if (weekly) "week" else "day")}" }
        }
    return if (parts.isEmpty()) null else "Longest run: " + parts.joinToString(" and ")
}

// --- 5. Settling in ---------------------------------------------------------------------

@Composable
private fun SettlingCard(state: StatsUiState) {
    StatCard("Settling in", "First ${Insights.EARLY_DAYS} days against everything since") {
        if (state.settling.isEmpty()) {
            Note("Habits need about two months of history before this means anything.")
            return@StatCard
        }
        val up = state.settling.count { it.trend == Trend.UP }
        val down = state.settling.count { it.trend == Trend.DOWN }
        val steady = state.settling.size - up - down
        Note("$up settled in, $down faded, $steady held steady.")
        Spacer(Modifier.height(8.dp))
        state.settling.forEach { s -> DumbbellRow(s.habit.name, s.early, s.later) }
        if (state.tooNewToSettle > 0) {
            Spacer(Modifier.height(4.dp))
            Note("${plural(state.tooNewToSettle, "habit")} too new to compare yet.")
        }
    }
}

// --- 6. Quotas --------------------------------------------------------------------------

@Composable
private fun QuotaCard(state: StatsUiState) {
    val locale = currentLocale()
    StatCard("Weekly quotas", "Positive weekly habits, ${state.range.phrase}") {
        state.quotas.forEach { q ->
            Column(Modifier.padding(vertical = 4.dp)) {
                NamedRow(
                    q.habit.name,
                    q.averagePerWeek
                        ?.let {
                            "%.1f a week".format(locale, it)
                        }.orEmpty(),
                )
                Note("Short ${q.short}, met ${q.met}, over ${q.over} of ${plural(q.weeks, "week")}")
                if (q.tooEasy) {
                    Text(
                        "Over target most weeks. Worth raising the goal?",
                        style = MaterialTheme.typography.labelMedium,
                        color = MosaicTheme.colors.done,
                    )
                }
            }
        }
    }
}

// --- 7. Slip gaps -----------------------------------------------------------------------

@Composable
private fun SlipGapsCard(state: StatsUiState) {
    val locale = currentLocale()
    StatCard("Between slips", "Habits you are avoiding, all time, paused days left out") {
        state.slipGaps.forEach { g ->
            Column(Modifier.padding(vertical = 4.dp)) {
                NamedRow(g.habit.name, "${plural(g.current, "day")} clean now")
                val detail =
                    when {
                        g.slips == 0 -> {
                            "No slips yet."
                        }

                        g.average == null -> {
                            "One slip so far. Longest clean run ${plural(g.longest, "day")}."
                        }

                        else -> {
                            // Gaps count the clean days between slips, so this says that
                            // rather than "a slip every N days", which would be off by one.
                            "%.1f clean days between slips on average, longest run %s."
                                .format(locale, g.average, plural(g.longest, "day"))
                        }
                    }
                Note(detail)
                when (g.trend) {
                    Trend.UP -> {
                        TrendLine("Slips are getting further apart.", good = true)
                    }

                    Trend.DOWN -> {
                        TrendLine("Slips are getting closer together.", good = false)
                    }

                    Trend.STEADY -> {
                        Note("The gaps are holding steady.")
                    }

                    null -> {}
                }
            }
        }
    }
}

@Composable
private fun TrendLine(
    text: String,
    good: Boolean,
) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = if (good) MosaicTheme.colors.done else MosaicTheme.colors.missedOnce,
    )
}

// --- 8. Pauses --------------------------------------------------------------------------

@Composable
private fun PausesCard(state: StatsUiState) {
    StatCard("Pauses", "All time") {
        val p = state.pauses
        if (p.totalDays == 0) {
            Note("Nothing has ever been paused.")
            return@StatCard
        }
        HeroFigure(
            p.totalDays.toString(),
            if (p.totalDays ==
                1
            ) {
                "day with something paused"
            } else {
                "days with something paused"
            },
        )
        Spacer(Modifier.height(8.dp))
        val most = p.byReason.maxOf { it.days }
        p.byReason.forEach { r ->
            MeterRow(
                name = r.reason ?: "No reason given",
                fraction = r.days.toFloat() / most,
                figure = "${plural(r.days, "day")}, ${plural(r.habits, "habit")}",
            )
        }
        p.perHabit.filter { it.isHeavy }.forEach { h ->
            Spacer(Modifier.height(4.dp))
            TrendLine(
                "${h.habit.name} has been paused ${percent(h.share)} of its life.",
                good = false,
            )
        }
    }
}
