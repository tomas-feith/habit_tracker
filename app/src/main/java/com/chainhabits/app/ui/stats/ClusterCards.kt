package com.chainhabits.app.ui.stats

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.chainhabits.app.domain.Cluster
import com.chainhabits.app.domain.ClusterInsights
import com.chainhabits.app.domain.ClusterStat
import com.chainhabits.app.ui.components.ClusterBadge
import kotlin.math.abs
import kotlin.math.roundToInt

internal val ClusterStat.title: String get() = cluster?.name ?: "Other"

/** Narrows the whole screen to one cluster. Drawn only when there is more than one group. */
@Composable
internal fun ClusterChips(
    groups: List<Cluster?>,
    selected: ClusterFilter,
    onSelect: (ClusterFilter) -> Unit,
) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(
            selected = selected == ClusterFilter.All,
            onClick = { onSelect(ClusterFilter.All) },
            label = { Text("All habits") },
        )
        groups.forEach { cluster ->
            val filter = ClusterFilter.Only(cluster?.id)
            FilterChip(
                selected = selected == filter,
                onClick = { onSelect(filter) },
                label = { Text(cluster?.name ?: "Other") },
                leadingIcon = { ClusterBadge(cluster, size = 20.dp) },
            )
        }
    }
}

/** The clusters side by side, best first, and which way each is heading. */
@Composable
internal fun ClusterConsistencyCard(state: StatsUiState) {
    StatCard("By cluster", "Average of what was due, ${state.range.phrase}") {
        val rated =
            state.clusterStats.filter { it.average != null }.sortedByDescending { it.average }
        if (rated.isEmpty()) {
            Note("No settled weeks yet. This fills in from your first full week.")
            return@StatCard
        }
        clusterHeadline(rated)?.let {
            Note(it)
            Spacer(Modifier.height(8.dp))
        }
        rated.forEach { stat ->
            val average = stat.average ?: 0f
            MeterRow(stat.title, average, percent(average) + changeSuffix(stat.change))
        }
    }
}

/** ", up 6", or nothing when it did not move or there is nothing to compare with. */
internal fun changeSuffix(change: Float?): String {
    val points = ((change ?: 0f) * 100).roundToInt()
    return when {
        points > 0 -> ", up $points"
        points < 0 -> ", down ${-points}"
        else -> ""
    }
}

/**
 * The cluster that moved furthest, when one moved enough to mention.
 *
 * A slide is named ahead of a rise of the same size or smaller, because it is the one there
 * is something to do about.
 */
internal fun clusterHeadline(stats: List<ClusterStat>): String? {
    val moved =
        stats
            .filter { abs(it.change ?: 0f) >= ClusterInsights.CHANGE_MARGIN }
            .sortedBy { it.change }
            .maxByOrNull { abs(it.change ?: 0f) } ?: return null
    val change = moved.change ?: return null
    val points = (abs(change) * 100).roundToInt()
    return if (change < 0) {
        "${moved.title} is slipping: down $points points on the period before."
    } else {
        "${moved.title} is improving: up $points points on the period before."
    }
}

@Composable
internal fun SweepsCard(state: StatsUiState) {
    StatCard("Clean sweeps", "Everything due in a cluster done, ${state.range.phrase}") {
        state.clusterStats.forEach { stat ->
            stat.sweeps?.let { sweeps ->
                val unit = if (sweeps.weekly) "week" else "day"
                MeterRow(
                    name = stat.title,
                    fraction = sweeps.rate,
                    figure = "${sweeps.swept} of ${plural(sweeps.periods, unit)}",
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Note("Counts the days, or weeks, when at least two of its habits were due.")
    }
}

@Composable
internal fun WeakLinksCard(state: StatsUiState) {
    StatCard("Holding a cluster back", "Habits well behind the rest, ${state.range.phrase}") {
        state.clusterStats.forEach { stat ->
            stat.weakLink?.let { link ->
                Column(Modifier.padding(vertical = 4.dp)) {
                    NamedRow(link.habit.name, percent(link.rate))
                    Note("The rest of ${stat.title} averages ${percent(link.othersRate)}.")
                }
            }
        }
    }
}
