package com.chainhabits.app.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chainhabits.app.domain.Cluster
import com.chainhabits.app.ui.components.ClusterBadge
import com.chainhabits.app.ui.components.DropZones
import com.chainhabits.app.ui.components.dropZone

private val TRAY_CLEARANCE = 56.dp

/**
 * The title over one group, and the switch that folds it away.
 *
 * Says how much in the group is still to do, so that folding it is tidying rather than
 * hiding: a collapsed cluster that still owes two habits says so.
 *
 * [dropHere] is true while a dragged habit is held over the section and would land in it.
 */
@Composable
internal fun SectionHeader(
    section: SectionState,
    dropHere: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val toggle =
        Modifier
            .clickable(
                role = Role.Button,
                onClickLabel = if (section.collapsed) "Expand" else "Collapse",
                onClick = onToggle,
            ).semantics {
                heading()
                stateDescription = if (section.collapsed) "Collapsed" else "Expanded"
            }
    when (val kind = section.section) {
        is PeriodSection -> PeriodHeader(section, modifier, toggle)
        is ClusterSection -> ClusterHeader(section, kind.cluster, dropHere, modifier, toggle)
        UnclusteredSection -> ClusterHeader(section, null, dropHere, modifier, toggle)
    }
}

@Composable
private fun PeriodHeader(
    section: SectionState,
    modifier: Modifier,
    toggle: Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .then(toggle)
                .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Chevron(section.collapsed)
        Spacer(Modifier.width(6.dp))
        Text(
            text = section.section.title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        section.summary?.let { Summary(it) }
    }
}

/**
 * A cluster's header: a tile of its own rather than a line of text, since folded clusters
 * are all there is on the screen when the app opens.
 */
@Composable
private fun ClusterHeader(
    section: SectionState,
    cluster: Cluster?,
    dropHere: Boolean,
    modifier: Modifier,
    toggle: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (dropHere) colors.primaryContainer else colors.surfaceContainer,
        border = if (dropHere) BorderStroke(2.dp, colors.primary) else null,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = toggle.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ClusterBadge(cluster)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = section.section.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                section.summary?.let { Summary(it) }
                // Open, the rows themselves are right below and say the same.
                val outstanding = section.outstanding
                if (section.collapsed && outstanding.isNotEmpty()) {
                    Outstanding(outstanding)
                }
            }
            Chevron(section.collapsed)
        }
    }
}

@Composable
private fun Summary(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** The names behind the count, so a folded cluster can be read without opening it. */
@Composable
private fun Outstanding(names: List<String>) {
    Text(
        text = names.joinToString(", "),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = 2.dp),
    )
}

@Composable
private fun Chevron(collapsed: Boolean) {
    val turn by animateFloatAsState(if (collapsed) -90f else 0f, label = "chevron")
    Icon(
        Icons.Default.ExpandMore,
        // The row's state description already says which way it is folded.
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.rotate(turn),
    )
}

/**
 * Somewhere to drop a dragged habit for every cluster it could move to.
 *
 * The headers take drops too, but with a cluster unfolded the next header can be several
 * screens away, and an empty cluster has no header at all. This puts all of them in reach of
 * any drag.
 *
 * It stands clear of the end of the screen it is at, by [TRAY_CLEARANCE]: a row held there
 * scrolls the list, and flush against the end the tray would be in the way of that.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ClusterTray(
    state: HomeUiState,
    habitId: Long,
    hovered: String?,
    zones: DropZones,
    modifier: Modifier = Modifier,
) {
    val current =
        state.sections.firstOrNull { s -> s.rows.any { it.habit.id == habitId } }?.section
    val targets =
        buildList<HomeSection> {
            state.clusters.mapTo(this) { ClusterSection(it) }
            if (current is ClusterSection) add(UnclusteredSection)
        }.filter { it.key != current?.key }
    if (targets.isEmpty()) return

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 8.dp,
        // A zone with no target, so that letting go between two chips does nothing.
        modifier =
            modifier
                .padding(horizontal = 12.dp, vertical = TRAY_CLEARANCE)
                .fillMaxWidth()
                .dropZone(zones, null, overlay = true),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text("Drop on a cluster to move it", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                targets.forEach { target ->
                    TrayChip(
                        target = target,
                        hovered = hovered == target.key,
                        modifier = Modifier.dropZone(zones, target.key, overlay = true),
                    )
                }
            }
        }
    }
}

@Composable
private fun TrayChip(
    target: HomeSection,
    hovered: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (hovered) colors.primaryContainer else colors.surfaceContainer,
        border = BorderStroke(2.dp, if (hovered) colors.primary else colors.outlineVariant),
        modifier = modifier,
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ClusterBadge((target as? ClusterSection)?.cluster, size = 24.dp)
            Spacer(Modifier.width(8.dp))
            Text(target.title, style = MaterialTheme.typography.labelLarge)
        }
    }
}
