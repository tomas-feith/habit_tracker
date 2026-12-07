package com.chainhabits.app.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.chainhabits.app.domain.Insights
import com.chainhabits.app.domain.WeekRate
import com.chainhabits.app.domain.WeekdayRate
import com.chainhabits.app.ui.theme.MosaicTheme
import java.time.DayOfWeek
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import kotlin.math.roundToInt

// Mark specs, fixed across every chart here: 2dp lines, bars no thicker than 24dp with a
// 4dp rounded data end and a square baseline, 8dp markers ringed in the surface colour, and
// gridlines faint enough to recede behind the data.
private val LINE = 2.dp
private val BAR_MAX = 24.dp
private val BAR_CORNER = 4.dp
private val MARKER = 8.dp
private val RING = 2.dp
private val GUTTER = 36.dp
private const val GRID_ALPHA = 0.25f

/**
 * Weekly completion as one line, 0-100%.
 *
 * Gaps stay gaps: a week with nothing judged (everything paused, say) breaks the line rather
 * than being drawn as zero, which would turn a holiday into a crash.
 *
 * Tap or drag to read any week; it opens on the latest one.
 */
@Composable
fun ConsistencyChart(weeks: List<WeekRate>) {
    val colors = MosaicTheme.colors
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val surface = MaterialTheme.colorScheme.surfaceContainer
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = ink)
    val measurer = rememberTextMeasurer()
    val locale = currentLocale()
    val format = remember(locale) { DateTimeFormatter.ofPattern("d MMM", locale) }

    var selected by remember(weeks) {
        mutableStateOf(weeks.indexOfLast { it.rate != null }.takeIf { it >= 0 })
    }

    val readout =
        selected?.let { weeks.getOrNull(it) }?.let { w ->
            "Week of ${w.weekStart.format(format)}: " +
                (w.rate?.let { percent(it) } ?: "nothing due")
        }
    Text(readout.orEmpty(), style = MaterialTheme.typography.labelMedium)
    Spacer(Modifier.height(6.dp))

    val summary = consistencySummary(weeks)
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(140.dp)
            .semantics { contentDescription = summary }
            .pointerInput(weeks) {
                detectTapGestures { selected = geometry(weeks.size).indexAt(it.x) }
            }.pointerInput(weeks) {
                detectHorizontalDragGestures { change, _ ->
                    selected = geometry(weeks.size).indexAt(change.position.x)
                }
            },
    ) {
        val g = geometry(weeks.size)
        // Recessive gridlines at 0, 50 and 100%, labelled in the gutter.
        listOf(0f, 0.5f, 1f).forEach { level ->
            val gy = g.y(level)
            drawLine(
                ink.copy(alpha = GRID_ALPHA),
                Offset(g.left, gy),
                Offset(size.width, gy),
                1.dp.toPx(),
            )
            val text = measurer.measure(percent(level), labelStyle)
            drawText(text, topLeft = Offset(0f, gy - text.size.height / 2f))
        }
        drawWeeks(weeks, g, colors.done, surface)
        // Crosshair and marker on the week being read.
        selected?.let { i ->
            val sx = g.x(i)
            drawLine(ink.copy(alpha = 0.5f), Offset(sx, g.top), Offset(sx, g.bottom), 1.dp.toPx())
            weeks.getOrNull(i)?.rate?.let { drawMarker(Offset(sx, g.y(it)), colors.done, surface) }
        }
    }
}

private fun consistencySummary(weeks: List<WeekRate>): String {
    val rated = weeks.mapNotNull { it.rate }
    if (rated.isEmpty()) return "No settled weeks."
    return "Weekly consistency over ${weeks.size} weeks, lowest ${percent(rated.min())}, " +
        "highest ${percent(rated.max())}, latest ${percent(rated.last())}."
}

/** Where things go on the consistency chart, shared by the drawing and the touch handling. */
private class PlotGeometry(
    val left: Float,
    val top: Float,
    val bottom: Float,
    private val right: Float,
    private val count: Int,
) {
    private val step: Float = if (count > 1) (right - left) / (count - 1) else 0f

    /** A lone week sits in the middle rather than pinned against the axis. */
    fun x(i: Int): Float = if (count > 1) left + step * i else (left + right) / 2

    fun y(rate: Float): Float = bottom - (bottom - top) * rate

    /** The week nearest [px], or null when there are none. */
    fun indexAt(px: Float): Int? =
        when {
            count == 0 -> null
            count == 1 -> 0
            else -> ((px - left) / step).roundToInt().coerceIn(0, count - 1)
        }
}

private fun Density.geometryFor(
    width: Float,
    height: Float,
    count: Int,
) = PlotGeometry(
    left = GUTTER.toPx(),
    top = MARKER.toPx(),
    bottom = height - MARKER.toPx(),
    // Inset by a marker, so the dot on the latest week is not cut in half by the edge.
    right = width - MARKER.toPx(),
    count = count,
)

private fun PointerInputScope.geometry(count: Int) =
    geometryFor(size.width.toFloat(), size.height.toFloat(), count)

private fun DrawScope.geometry(count: Int) = geometryFor(size.width, size.height, count)

/** The line, broken wherever a week judged nothing. */
private fun DrawScope.drawWeeks(
    weeks: List<WeekRate>,
    g: PlotGeometry,
    color: Color,
    surface: Color,
) {
    var path: Path? = null
    weeks.forEachIndexed { i, w ->
        val rate = w.rate
        if (rate == null) {
            path?.let { drawLinePath(it, color) }
            path = null
        } else {
            val p = Offset(g.x(i), g.y(rate))
            path = (path ?: Path().apply { moveTo(p.x, p.y) }).apply { lineTo(p.x, p.y) }
            // A lone week between two gaps has no line to show it, so it gets a dot.
            val alone =
                weeks.getOrNull(i - 1)?.rate == null && weeks.getOrNull(i + 1)?.rate == null
            if (alone) drawMarker(p, color, surface)
        }
    }
    path?.let { drawLinePath(it, color) }
}

private fun DrawScope.drawLinePath(
    path: Path,
    color: Color,
) = drawPath(
    path,
    color,
    style = Stroke(width = LINE.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
)

/** An 8dp dot ringed in the surface colour, so it stands clear of the line beneath it. */
private fun DrawScope.drawMarker(
    at: Offset,
    color: Color,
    surface: Color,
) {
    drawCircle(surface, radius = MARKER.toPx() / 2 + RING.toPx(), center = at)
    drawCircle(color, radius = MARKER.toPx() / 2, center = at)
}

/**
 * Completion by weekday, one column each, Monday first.
 *
 * One hue, with the weak spot (if there is one) picked out in the mosaic's amber: the chart
 * exists to answer "which day", so that day is the one that gets the colour. Days with too
 * few judged days to mean anything are drawn faint. Tap a column for its figure.
 */
@Composable
fun WeekdayBars(
    days: List<WeekdayRate>,
    weak: DayOfWeek?,
) {
    val colors = MosaicTheme.colors
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val locale = currentLocale()
    var selected by remember(days) { mutableStateOf<DayOfWeek?>(null) }

    val readout =
        selected?.let { day ->
            days.first { it.day == day }.let { d ->
                d.rate?.let {
                    "${dayName(
                        day,
                        locale,
                    )}: ${percent(it)} of ${plural(d.judged, "day")}"
                }
                    ?: "${dayName(day, locale)}: nothing due"
            }
        } ?: "Tap a day for its figure."
    val summary =
        days.joinToString(", ", prefix = "Completion by weekday: ") { d ->
            "${dayName(d.day, locale)} ${d.rate?.let { percent(it) } ?: "no data"}"
        }

    Text(readout, style = MaterialTheme.typography.labelMedium)
    Spacer(Modifier.height(6.dp))
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(110.dp)
            .semantics { contentDescription = summary }
            .pointerInput(days) {
                detectTapGestures { tap ->
                    val slot = size.width / days.size.toFloat()
                    selected = days.getOrNull((tap.x / slot).toInt())?.day
                }
            },
    ) {
        val slot = size.width / days.size
        val barW = minOf(BAR_MAX.toPx(), slot * 0.6f)
        val baseline = size.height
        drawLine(
            ink.copy(alpha = GRID_ALPHA),
            Offset(0f, baseline),
            Offset(size.width, baseline),
            1.dp.toPx(),
        )

        days.forEachIndexed { i, d ->
            val rate = d.rate ?: return@forEachIndexed
            val h = (baseline - BAR_CORNER.toPx()) * rate
            if (h <= 0f) return@forEachIndexed
            val left = slot * i + (slot - barW) / 2
            val base =
                when {
                    d.day == weak -> colors.missedOnce
                    else -> colors.done
                }
            val color =
                when {
                    d.judged < Insights.MIN_WEEKDAY_SAMPLE -> base.copy(alpha = 0.35f)
                    selected != null && selected != d.day -> base.copy(alpha = 0.6f)
                    else -> base
                }
            drawBar(left, baseline - h, barW, h, color)
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        days.forEach { d ->
            Text(
                d.day.getDisplayName(TextStyle.NARROW, locale),
                style = MaterialTheme.typography.labelSmall,
                color = ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** A column with a rounded data end and a square foot on the baseline. */
private fun DrawScope.drawBar(
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    color: Color,
) {
    val corner = CornerRadius(minOf(BAR_CORNER.toPx(), height))
    val path =
        Path().apply {
            addRoundRect(
                RoundRect(
                    left = left,
                    top = top,
                    right = left + width,
                    bottom = top + height,
                    topLeftCornerRadius = corner,
                    topRightCornerRadius = corner,
                    bottomLeftCornerRadius = CornerRadius.Zero,
                    bottomRightCornerRadius = CornerRadius.Zero,
                ),
            )
        }
    drawPath(path, color)
}

/** A name and figure over a thin bar showing [fraction] of the track. */
@Composable
fun MeterRow(
    name: String,
    fraction: Float,
    figure: String,
) {
    val fill = MosaicTheme.colors.done
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Column(Modifier.padding(vertical = 4.dp)) {
        NamedRow(name, figure)
        Canvas(Modifier.fillMaxWidth().height(8.dp)) {
            val r = CornerRadius(size.height / 2)
            drawRoundRect(track, cornerRadius = r)
            val w = size.width * fraction.coerceIn(0f, 1f)
            if (w >
                0f
            ) {
                drawRoundRect(
                    fill,
                    size = Size(maxOf(w, size.height), size.height),
                    cornerRadius = r,
                )
            }
        }
    }
}

/**
 * Before and after on one 0-100% track: a grey dot for the first month, a coloured one for
 * since, joined by a line. Green when it went up or held, amber when it fell.
 */
@Composable
fun DumbbellRow(
    name: String,
    early: Float,
    later: Float,
) {
    val colors = MosaicTheme.colors
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val surface = MaterialTheme.colorScheme.surfaceContainer
    val after = if (later >= early) colors.done else colors.missedOnce
    Column(Modifier.padding(vertical = 4.dp)) {
        NamedRow(name, "${percent(early)} to ${percent(later)}")
        Canvas(Modifier.fillMaxWidth().height(16.dp)) {
            val pad = MARKER.toPx()
            val cy = size.height / 2
            val x = { rate: Float -> pad + (size.width - 2 * pad) * rate }
            drawLine(
                ink.copy(alpha = GRID_ALPHA),
                Offset(pad, cy),
                Offset(size.width - pad, cy),
                1.dp.toPx(),
            )
            drawLine(
                after,
                Offset(x(early), cy),
                Offset(x(later), cy),
                LINE.toPx(),
                cap = StrokeCap.Round,
            )
            drawMarker(Offset(x(early), cy), ink, surface)
            drawMarker(Offset(x(later), cy), after, surface)
        }
    }
}
