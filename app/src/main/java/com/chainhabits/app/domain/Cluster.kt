package com.chainhabits.app.domain

/**
 * A group the user made for their habits: "Personal hygiene", "House cleaning".
 *
 * Presentation only. Nothing about how a habit is judged depends on its cluster, so moving
 * a habit between clusters, or deleting one, can never touch a chain.
 */
data class Cluster(
    val id: Long = 0,
    val name: String,
    val color: ClusterColor = ClusterColor.BLUE,
    val icon: ClusterIcon = ClusterIcon.LABEL,
    val sortOrder: Int = 0,
)

/**
 * The colours a cluster can have.
 *
 * No green, amber or clay: those are the mosaic's words for done, missed once and broken,
 * and a cluster wearing one would look like it was reporting a result.
 *
 * The constant's name is what gets stored, so renaming one silently recolours the clusters
 * that use it.
 */
enum class ClusterColor {
    BLUE,
    INDIGO,
    VIOLET,
    PINK,
    CYAN,
    SLATE,
    ;

    companion object {
        /** Lenient, so a colour from a newer build degrades rather than crashing the list. */
        fun of(name: String): ClusterColor = entries.firstOrNull { it.name == name } ?: BLUE
    }
}

/** The icons a cluster can have. Stored by name, like [ClusterColor]. */
enum class ClusterIcon {
    LABEL,
    HYGIENE,
    CLEANING,
    LEARNING,
    FITNESS,
    FOOD,
    HEALTH,
    MIND,
    WORK,
    MONEY,
    SOCIAL,
    CREATIVE,
    ;

    companion object {
        fun of(name: String): ClusterIcon = entries.firstOrNull { it.name == name } ?: LABEL
    }
}

/** Long enough for "Personal hygiene", short enough for a header and a chip. */
const val MAX_CLUSTER_NAME_LENGTH = 30

/**
 * Why [name] cannot be used next to the [taken] names, or null when it can.
 *
 * Duplicates are refused ignoring case: two headers reading "Learning" and "learning" would
 * leave no way to tell which one a habit was being moved into.
 */
fun clusterNameProblem(
    name: String,
    taken: Collection<String>,
): String? {
    val trimmed = name.trim()
    return when {
        trimmed.isEmpty() -> "Give the cluster a name."
        taken.any { it.equals(trimmed, ignoreCase = true) } -> "You already have a \"$trimmed\"."
        else -> null
    }
}

/** The members of one cluster, or of none when [cluster] is null. */
data class ClusterGroup<T>(
    val cluster: Cluster?,
    val members: List<T>,
)

/**
 * Splits this list into [clusters], in their order, with everything unassigned last.
 *
 * The one definition of that order, shared by the home screen, the widget and the stats so
 * they cannot disagree. Members keep the order they came in, and empty clusters are
 * dropped. An id naming no known cluster counts as unassigned: deleting a cluster reaches
 * the habits and the clusters as two separate updates, and between them it would otherwise
 * make the habit vanish.
 */
fun <T> List<T>.groupByCluster(
    clusters: List<Cluster>,
    clusterIdOf: (T) -> Long?,
): List<ClusterGroup<T>> {
    val byId = clusters.associateBy { it.id }
    val members = groupBy { item -> clusterIdOf(item)?.let(byId::get)?.id }
    return (clusters + null).mapNotNull { cluster ->
        members[cluster?.id]?.let { ClusterGroup(cluster, it) }
    }
}
