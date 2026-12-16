package com.chainhabits.app.ui.stats

import com.chainhabits.app.domain.Cluster
import com.chainhabits.app.domain.ClusterStat
import com.chainhabits.app.domain.EvaluatedHabit
import com.chainhabits.app.domain.Habit
import com.chainhabits.app.domain.HabitEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ClusterStatsTest {
    private val today = LocalDate.of(2026, 12, 9)
    private val learning = Cluster(id = 4, name = "Learning")

    private fun evaluated(
        id: Long,
        cluster: Long?,
    ): EvaluatedHabit {
        val habit =
            Habit(id = id, name = "h$id", createdOn = today.minusDays(60), clusterId = cluster)
        return EvaluatedHabit(
            habit,
            HabitEvaluator.timeline(habit, emptyList(), today),
            emptyList(),
        )
    }

    private val habits = listOf(evaluated(1, 4), evaluated(2, null), evaluated(3, null))

    private fun build(filter: ClusterFilter) =
        StatsViewModel.build(habits, StatsRange.ALL, today, listOf(learning), filter)

    @Test
    fun aFilterNarrowsTheWholeScreenButNotTheChoices() {
        val state = build(ClusterFilter.Only(4))
        assertEquals(1, state.habitCount)
        assertEquals(listOf(1L), state.streaks.map { it.habit.id })
        assertEquals(listOf(learning, null), state.groups)

        assertEquals(2, build(ClusterFilter.Only(null)).habitCount)
        assertEquals(3, build(ClusterFilter.All).habitCount)
    }

    @Test
    fun aFilterOnAClusterThatIsGoneShowsEverything() {
        val state = build(ClusterFilter.Only(99))
        assertEquals(3, state.habitCount)
        assertEquals(ClusterFilter.All, state.filter)
    }

    @Test
    fun withoutClustersThereIsNothingToFilterBy() {
        val state = StatsViewModel.build(habits, StatsRange.ALL, today)
        assertTrue(state.groups.isEmpty())
        assertTrue(state.clusterStats.isEmpty())
    }

    private fun stat(
        name: String,
        average: Float,
        previous: Float?,
    ) = ClusterStat(Cluster(name = name), 2, average, previous?.let { average - it }, null, null)

    @Test
    fun theHeadlineNamesTheBiggestMoveAndPrefersASlide() {
        assertEquals(
            "A is slipping: down 25 points on the period before.",
            clusterHeadline(listOf(stat("B", 0.75f, 0.5f), stat("A", 0.5f, 0.75f))),
        )
        assertEquals(
            "B is improving: up 50 points on the period before.",
            clusterHeadline(listOf(stat("A", 0.5f, 0.75f), stat("B", 0.75f, 0.25f))),
        )
        assertNull(clusterHeadline(listOf(stat("A", 0.5f, 0.52f), stat("B", 0.5f, null))))
    }

    @Test
    fun theChangeIsSaidOnlyWhenThereIsOne() {
        assertEquals(", up 6", changeSuffix(0.06f))
        assertEquals(", down 10", changeSuffix(-0.1f))
        assertEquals("", changeSuffix(0.001f))
        assertEquals("", changeSuffix(null))
    }
}
