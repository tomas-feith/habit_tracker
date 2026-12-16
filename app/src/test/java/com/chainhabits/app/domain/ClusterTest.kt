package com.chainhabits.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ClusterTest {
    private val cleaning = Cluster(id = 7, name = "House cleaning")
    private val learning = Cluster(id = 3, name = "Learning")

    private fun group(
        vararg habits: Pair<String, Long?>,
        clusters: List<Cluster> = listOf(cleaning, learning),
    ) = habits
        .toList()
        .groupByCluster(clusters) { it.second }
        .map { g -> g.cluster?.name to g.members.map { it.first } }

    @Test
    fun clustersComeInTheirOwnOrderWithUnassignedLast() {
        assertEquals(
            listOf(
                "House cleaning" to listOf("Mop"),
                "Learning" to listOf("Read", "Spanish"),
                null to listOf("Walk"),
            ),
            group("Walk" to null, "Read" to 3L, "Mop" to 7L, "Spanish" to 3L),
        )
    }

    @Test
    fun anEmptyClusterIsDropped() {
        assertEquals(listOf("Learning" to listOf("Read")), group("Read" to 3L))
    }

    @Test
    fun aHabitNamingAnUnknownClusterIsUnassignedRatherThanLost() {
        assertEquals(listOf(null to listOf("Read", "Walk")), group("Read" to 99L, "Walk" to null))
    }

    @Test
    fun withoutClustersEverythingIsOneUnassignedGroup() {
        assertEquals(
            listOf(null to listOf("A", "B")),
            group("A" to null, "B" to null, clusters = emptyList()),
        )
    }

    @Test
    fun namesMustBePresentAndDistinctIgnoringCase() {
        assertNotNull(clusterNameProblem("  ", emptyList()))
        assertNotNull(clusterNameProblem(" learning ", listOf("Learning")))
        assertNull(clusterNameProblem("Fitness", listOf("Learning")))
    }

    @Test
    fun anUnknownColourOrIconFallsBackToTheDefault() {
        assertEquals(ClusterColor.BLUE, ClusterColor.of("CHARTREUSE"))
        assertEquals(ClusterIcon.LABEL, ClusterIcon.of(""))
        assertEquals(ClusterColor.PINK, ClusterColor.of("PINK"))
    }
}
