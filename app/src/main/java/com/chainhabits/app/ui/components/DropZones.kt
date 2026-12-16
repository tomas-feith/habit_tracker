package com.chainhabits.app.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo

/**
 * Where on screen a dragged row can be dropped, beyond the list positions [ReorderState]
 * already handles.
 *
 * Zones are found by the finger's position rather than by list index, because they need not
 * be in the list at all: a tray drawn over it has no index.
 */
class DropZones {
    private class Zone(
        val target: String?,
        val overlay: Boolean,
        val bounds: Rect,
    )

    private val zones = mutableMapOf<Any, Zone>()

    /** Places [owner]'s zone, replacing its previous one. A null [target] only blocks. */
    fun put(
        owner: Any,
        target: String?,
        overlay: Boolean,
        bounds: Rect,
    ) {
        zones[owner] = Zone(target, overlay, bounds)
    }

    fun remove(owner: Any) {
        zones.remove(owner)
    }

    /** The blocking overlay's bounds - the tray itself rather than its chips - if one is up. */
    fun overlay(): Rect? = zones.values.firstOrNull { it.overlay && it.target == null }?.bounds

    /**
     * The target under [finger] that [accepts] the drop, or null.
     *
     * An overlay hides whatever it covers: a finger between two chips of the tray is on the
     * tray, and must not drop the row into a card the user cannot see behind it.
     */
    fun at(
        finger: Offset,
        accepts: (String) -> Boolean,
    ): String? {
        val under = zones.values.filter { finger in it.bounds }
        return under
            .filter { it.overlay }
            .ifEmpty { under }
            .firstNotNullOfOrNull { zone -> zone.target?.takeIf(accepts) }
    }
}

/** Registers this element as a drop zone for as long as it is on screen. */
fun Modifier.dropZone(
    zones: DropZones,
    target: String?,
    overlay: Boolean = false,
): Modifier = this then DropZoneElement(zones, target, overlay)

private data class DropZoneElement(
    val zones: DropZones,
    val target: String?,
    val overlay: Boolean,
) : ModifierNodeElement<DropZoneNode>() {
    override fun create() = DropZoneNode(zones, target, overlay)

    override fun update(node: DropZoneNode) = node.update(zones, target, overlay)

    override fun InspectorInfo.inspectableProperties() {
        name = "dropZone"
        properties["target"] = target
    }
}

private class DropZoneNode(
    private var zones: DropZones,
    private var target: String?,
    private var overlay: Boolean,
) : Modifier.Node(),
    GlobalPositionAwareModifierNode {
    private var bounds: Rect? = null

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        bounds = coordinates.boundsInRoot()
        publish()
    }

    fun update(
        zones: DropZones,
        target: String?,
        overlay: Boolean,
    ) {
        if (this.zones !== zones) this.zones.remove(this)
        this.zones = zones
        this.target = target
        this.overlay = overlay
        // A recomposition need not move the element, so no new position may be coming.
        publish()
    }

    override fun onDetach() {
        zones.remove(this)
        bounds = null
    }

    private fun publish() {
        bounds?.let { zones.put(this, target, overlay, it) }
    }
}
