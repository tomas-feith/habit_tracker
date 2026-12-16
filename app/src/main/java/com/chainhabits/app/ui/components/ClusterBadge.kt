package com.chainhabits.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Shower
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.chainhabits.app.domain.Cluster
import com.chainhabits.app.domain.ClusterColor
import com.chainhabits.app.domain.ClusterIcon

val ClusterIcon.vector: ImageVector
    get() =
        when (this) {
            ClusterIcon.LABEL -> Icons.AutoMirrored.Filled.Label
            ClusterIcon.HYGIENE -> Icons.Default.Shower
            ClusterIcon.CLEANING -> Icons.Default.CleaningServices
            ClusterIcon.LEARNING -> Icons.Default.School
            ClusterIcon.FITNESS -> Icons.Default.FitnessCenter
            ClusterIcon.FOOD -> Icons.Default.Restaurant
            ClusterIcon.HEALTH -> Icons.Default.Favorite
            ClusterIcon.MIND -> Icons.Default.SelfImprovement
            ClusterIcon.WORK -> Icons.Default.Work
            ClusterIcon.MONEY -> Icons.Default.AttachMoney
            ClusterIcon.SOCIAL -> Icons.Default.Group
            ClusterIcon.CREATIVE -> Icons.Default.Palette
        }

/** The colour to draw this in: a deep tone on the light theme, a pale one on the dark. */
val ClusterColor.tint: Color
    @Composable
    get() {
        val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
        return when (this) {
            ClusterColor.BLUE -> if (dark) Color(0xFF8AB8F0) else Color(0xFF2B62A8)
            ClusterColor.INDIGO -> if (dark) Color(0xFFA9AEF2) else Color(0xFF4A4FAE)
            ClusterColor.VIOLET -> if (dark) Color(0xFFCBA6EE) else Color(0xFF7A45A8)
            ClusterColor.PINK -> if (dark) Color(0xFFF0A3C8) else Color(0xFFAD3A73)
            ClusterColor.CYAN -> if (dark) Color(0xFF7CCFE0) else Color(0xFF17708A)
            ClusterColor.SLATE -> if (dark) Color(0xFFB3BDC7) else Color(0xFF55616D)
        }
    }

/** A cluster's icon on a tile of its own colour. Null is the unassigned group. */
@Composable
fun ClusterBadge(
    cluster: Cluster?,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
) {
    val tint = cluster?.color?.tint ?: MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier
            .size(size)
            .background(tint.copy(alpha = 0.16f), RoundedCornerShape(size * 0.3f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            cluster?.icon?.vector ?: Icons.Default.Inbox,
            // The cluster's name is always beside it.
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(size * 0.55f),
        )
    }
}
