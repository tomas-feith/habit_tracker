package com.chainhabits.app.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PauseCircleOutline
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chainhabits.app.domain.Cadence
import com.chainhabits.app.domain.Polarity
import com.chainhabits.app.domain.Strictness
import com.chainhabits.app.ui.components.MosaicStrip
import com.chainhabits.app.ui.components.QuotaPips
import com.chainhabits.app.ui.components.ReorderState
import com.chainhabits.app.ui.components.rememberReorderState
import com.chainhabits.app.ui.components.reorderableItem
import com.chainhabits.app.ui.theme.MosaicTheme
import kotlinx.coroutines.delay
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.ui.text.intl.Locale as ComposeLocale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onAddHabit: () -> Unit,
    onOpenHabit: (Long) -> Unit,
    onOpenBackup: () -> Unit,
    onOpenStats: () -> Unit,
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Compose's locale rather than Locale.getDefault(), so the date re-formats if the
    // user changes language while the app is running.
    val locale = Locale.forLanguageTag(ComposeLocale.current.toLanguageTag())
    val dateFormat = remember(locale) { DateTimeFormatter.ofPattern("EEE d MMM", locale) }

    val listState = rememberLazyListState()
    val reorder =
        rememberReorderState(
            listState = listState,
            onMove = { from, to -> viewModel.moveHabit(from, to) },
            // Persist when the drag ends rather than on every swap mid-gesture.
            onDrop = { viewModel.commitOrder() },
        )

    // Held above the list rather than inside a card: a LazyColumn drops the state of any
    // row scrolled out of view, so a card that owned this would silently miss the rarest
    // event in the app precisely when the user happened to be looking elsewhere.
    val celebrating = rememberRecordCelebrations(state.rows, loaded = state.loaded)

    // Saveable so a rotation mid-selection does not throw the choice away.
    var pickingPauses by rememberSaveable { mutableStateOf(false) }

    // Without this the app keeps yesterday's date after being left open overnight, and
    // taps would be logged against the wrong day.
    LifecycleResumeEffect(Unit) {
        viewModel.refreshDate()
        onPauseOrDispose { }
    }

    if (pickingPauses) {
        PausePicker(
            rows = state.rows,
            initialSelection = state.pausedIds,
            initialReason = state.pauseReason.orEmpty(),
            onDismiss = { pickingPauses = false },
            onApply = { change ->
                pickingPauses = false
                viewModel.applyPauses(
                    paused = change.paused,
                    resumed = change.resumed,
                    reason = change.reason,
                    reasonEdited = change.reasonEdited,
                )
            },
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            HomeTopBar(
                state = state,
                dateFormat = dateFormat,
                onOpenBackup = onOpenBackup,
                onOpenStats = onOpenStats,
                onPickPauses = { pickingPauses = true },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddHabit,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Habit") },
            )
        },
    ) { padding ->
        if (state.loaded && state.rows.isEmpty()) {
            EmptyState(Modifier.padding(padding))
            return@Scaffold
        }

        HabitList(
            state = state,
            listState = listState,
            reorder = reorder,
            celebrating = celebrating,
            viewModel = viewModel,
            onOpenHabit = onOpenHabit,
            modifier = Modifier.padding(padding),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeTopBar(
    state: HomeUiState,
    dateFormat: DateTimeFormatter,
    onOpenBackup: () -> Unit,
    onOpenStats: () -> Unit,
    onPickPauses: () -> Unit,
) {
    TopAppBar(
        title = {
            Text("Today", style = MaterialTheme.typography.headlineLarge)
        },
        actions = {
            IconButton(onClick = onOpenBackup) {
                Icon(Icons.Default.Settings, contentDescription = "Backup")
            }
            if (state.rows.isNotEmpty()) {
                IconButton(onClick = onOpenStats) {
                    Icon(Icons.Default.BarChart, contentDescription = "Stats")
                }
                // Opens the picker rather than pausing everything outright. Going
                // away rarely suspends *all* of it - the gym stops, the reading
                // doesn't - and an all-or-nothing switch made the honest answer
                // (pause four of six, and say why) the slowest one available.
                IconButton(onClick = onPickPauses) {
                    Icon(
                        Icons.Default.PauseCircleOutline,
                        contentDescription = "Pause habits",
                    )
                }
            }
            Text(
                text = state.today.format(dateFormat),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 20.dp),
            )
        },
        colors =
            TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
            ),
    )
}

/** The banner, then each section's header and cards. */
@Composable
private fun HabitList(
    state: HomeUiState,
    listState: LazyListState,
    reorder: ReorderState,
    celebrating: Set<Long>,
    viewModel: HomeViewModel,
    onOpenHabit: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val atRisk = state.atRisk
        if (atRisk.isNotEmpty()) {
            item(key = "at-risk") { NeverMissTwiceBanner(atRisk) }
        }

        val sections = state.sections
        // A lone "Daily" over a list that is all daily says nothing the cards do not, and
        // folding away the only group would just empty the screen.
        val showHeaders = sections.size > 1
        sections.forEach { section ->
            if (showHeaders) {
                item(key = "section-${section.section.key}") {
                    SectionHeader(
                        section = section,
                        onToggle = {
                            viewModel.setSectionCollapsed(section.section, !section.collapsed)
                        },
                    )
                }
            }
            if (!showHeaders || !section.collapsed) {
                items(section.rows, key = { it.habit.id }) { row ->
                    HabitCard(
                        row = row,
                        dragging = reorder.draggingKey == row.habit.id,
                        celebrating = row.habit.id in celebrating,
                        onLog = { viewModel.logEvent(row.habit) },
                        onUndo = { viewModel.removeEvent(row.habit) },
                        onOpen = { onOpenHabit(row.habit.id) },
                        modifier = Modifier.reorderableItem(reorder, row.habit.id),
                    )
                }
            }
        }
    }
}

/**
 * The title over one group, and the switch that folds it away.
 *
 * Says how much in the group is still to do, so that folding it is tidying rather than
 * hiding: a collapsed Daily that still owes two habits says so.
 */
@Composable
private fun SectionHeader(
    section: SectionState,
    onToggle: () -> Unit,
) {
    val turn by animateFloatAsState(if (section.collapsed) -90f else 0f, label = "chevron")
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(
                    role = Role.Button,
                    onClickLabel = if (section.collapsed) "Expand" else "Collapse",
                    onClick = onToggle,
                ).semantics {
                    heading()
                    stateDescription = if (section.collapsed) "Collapsed" else "Expanded"
                }.padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Default.ExpandMore,
            // The row's state description already says which way it is folded.
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.rotate(turn),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = section.section.title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        sectionSummary(section)?.let { summary ->
            Text(
                text = summary,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** "2 to do today", "all done this week", or null when nothing in the group is a task. */
internal fun sectionSummary(section: SectionState): String? =
    when {
        !section.hasTasks -> null
        section.remaining == 0 -> "all done ${section.section.period}"
        else -> "${section.remaining} to do ${section.section.period}"
    }

/**
 * The picker's habit list: one tickable line each, with whatever it is already paused for.
 *
 * Bounded and scrolled rather than left to grow - past a dozen habits the list would push
 * the message field and the buttons off a short screen.
 */
@Composable
private fun PauseHabitList(
    rows: List<HabitRowState>,
    selected: Set<Long>,
    onToggle: (Long, Boolean) -> Unit,
) {
    Column(
        modifier =
            Modifier
                .heightIn(max = 240.dp)
                .verticalScroll(rememberScrollState()),
    ) {
        rows.forEach { row ->
            val checked = row.habit.id in selected
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        // One target for the whole line, labelled by the name it already
                        // shows - a bare checkbox reaches a screen reader as an unnamed
                        // control.
                        .toggleable(
                            value = checked,
                            role = Role.Checkbox,
                            onValueChange = { on -> onToggle(row.habit.id, on) },
                        ).padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = checked, onCheckedChange = null)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = row.habit.name,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    // Its own reason, because one shared field cannot show two answers -
                    // and without this a habit paused for something else looks like it is
                    // paused for whatever is in the box.
                    row.pauseReason?.let { existing ->
                        Text(
                            text = existing,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** What the picker submits. See [HomeViewModel.applyPauses] for why it is a change set. */
private data class PauseChange(
    val paused: Set<Long>,
    val resumed: Set<Long>,
    val reason: String?,
    val reasonEdited: Boolean,
)

/** A `Set` is not something a `Bundle` holds, so the selection survives rotation as a list. */
private val selectionSaver =
    listSaver<Set<Long>, Long>(save = { it.toList() }, restore = { it.toSet() })

/**
 * The pause picker: which habits are suspended, and why.
 *
 * States the whole selection rather than toggling, because "which habits" is the question
 * a break actually has an answer to. A trip pauses the gym and the cooking but not the
 * reading, and the previous all-or-nothing switch made that answer the slowest one
 * available - so it went unused and the misses got eaten instead.
 *
 * The message is one field for the whole selection, not one per habit: it is written once
 * per break ("On vacation", "Injured leg"), and asking for it six times would be asking
 * six times for the same sentence.
 */
@Composable
private fun PausePicker(
    rows: List<HabitRowState>,
    initialSelection: Set<Long>,
    initialReason: String,
    onDismiss: () -> Unit,
    onApply: (PauseChange) -> Unit,
) {
    // Seeded from what is already true, so opening and confirming the dialog unchanged is
    // a no-op rather than a mass resume.
    var selected by rememberSaveable(stateSaver = selectionSaver) {
        mutableStateOf(initialSelection)
    }

    // What was paused when the dialog opened, held rather than read back off the parameter.
    // [initialSelection] is live: a habit paused elsewhere while this sits open would show
    // up as one the user had unticked, and closing the dialog would resume it - which is
    // the very thing keeping a snapshot is meant to prevent.
    val opening by rememberSaveable(stateSaver = selectionSaver) {
        mutableStateOf(initialSelection)
    }
    var reason by rememberSaveable { mutableStateOf(initialReason) }

    // Whether the message came from the user or from the prefill. Only the user's own
    // writing is allowed to overwrite what a habit was already paused with.
    var reasonEdited by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pause habits") },
        text = {
            Column {
                Text(
                    text =
                        "Paused days carry no judgement: they are not misses and they do " +
                            "not break a chain.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Habits",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.weight(1f),
                    )
                    val all = selected.size == rows.size
                    TextButton(
                        onClick = {
                            selected =
                                if (all) {
                                    emptySet()
                                } else {
                                    rows.mapTo(mutableSetOf()) { it.habit.id }
                                }
                        },
                    ) { Text(if (all) "None" else "All") }
                }

                PauseHabitList(
                    rows = rows,
                    selected = selected,
                    onToggle = { id, on ->
                        selected = if (on) selected + id else selected - id
                    },
                )

                Spacer(Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = reason,
                    onValueChange = {
                        reason = it
                        reasonEdited = true
                    },
                    label = { Text("Why? (optional)") },
                    placeholder = { Text("On vacation") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onApply(
                        PauseChange(
                            paused = selected,
                            // What the user unticked, not everything that is no longer
                            // selected: see HomeViewModel.applyPauses.
                            resumed = opening - selected,
                            reason = reason.trim().ifEmpty { null },
                            reasonEdited = reasonEdited,
                        ),
                    )
                },
            ) { Text("Done") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

/**
 * The one nudge the app makes on its own.
 *
 * Shown only for standard habits sitting on exactly one miss - the moment where, per
 * Clear, the habit is actually in danger. A strict habit never appears here because its
 * chain has already broken rather than being at risk.
 */
@Composable
private fun NeverMissTwiceBanner(atRisk: List<HabitRowState>) {
    // Tinted from the mosaic's own "missed once" amber rather than a Material error
    // colour. A red banner would say "you failed", which is the opposite of the point:
    // one miss is recoverable, and the banner is meant to be a nudge, not an alarm.
    val colors = MosaicTheme.colors
    Card(
        colors = CardDefaults.cardColors(containerColor = colors.warningSurface),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = colors.missedOnce)
            Column {
                Text(
                    text = "Never miss twice",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text =
                        atRisk.joinToString(", ") { it.habit.name } +
                            if (atRisk.size == 1) {
                                " slipped once. The chain is still intact."
                            } else {
                                " slipped once. The chains are still intact."
                            },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun HabitCard(
    row: HabitRowState,
    dragging: Boolean,
    celebrating: Boolean,
    onLog: () -> Unit,
    onUndo: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lift by animateFloatAsState(if (dragging) 1.02f else 1f, label = "lift")
    val recordPulse = rememberRecordPulse(celebrating)

    Card(
        modifier =
            modifier
                .fillMaxWidth()
                .scale(lift)
                .clickable(onClick = onOpen),
        shape = RoundedCornerShape(20.dp),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
            ),
        elevation =
            CardDefaults.cardElevation(
                defaultElevation = if (dragging) 8.dp else 1.dp,
            ),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = row.habit.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(6.dp))
                    HeroCount(row, pulse = recordPulse)
                }
                Spacer(Modifier.width(12.dp))
                LogControl(row, onLog, onUndo)
            }

            Spacer(Modifier.height(12.dp))
            MosaicStrip(cells = row.cells)

            row.weeklyTarget?.let { target ->
                if (row.habit.showsQuotaPips) {
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        QuotaPips(done = row.currentCount, target = target)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = quotaLabel(row, target),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/**
 * The streak, as the loudest thing on the row.
 *
 * This number is the entire reward the app offers - the payoff for the habit itself is
 * months away - so it gets display type in the mosaic's own green rather than being
 * tucked into a grey caption.
 */
@Composable
private fun HeroCount(
    row: HabitRowState,
    pulse: Float,
) {
    val colors = MosaicTheme.colors
    val starting = row.headlineCount == 0

    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            text = "${row.headlineCount}",
            style = MaterialTheme.typography.displaySmall,
            color = if (starting) MaterialTheme.colorScheme.onSurfaceVariant else colors.done,
            // Scaled about its bottom-left so the flourish grows the number away from the
            // baseline it shares with the unit label, rather than shoving the label around.
            modifier =
                Modifier.graphicsLayer {
                    scaleX = pulse
                    scaleY = pulse
                    transformOrigin = TransformOrigin(0f, 1f)
                },
        )
        Spacer(Modifier.width(8.dp))
        Column(Modifier.padding(bottom = 6.dp)) {
            Text(
                text = row.headlineUnit.uppercase(Locale.ROOT),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            caption(row)?.let { caption ->
                Text(
                    text = caption.text,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (caption.isGood) colors.done else colors.missedOnce,
                    fontWeight = FontWeight.Medium,
                    // A pause reason is free text, so this one can be arbitrarily long.
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * The habits that have just gone past their best run, and should be congratulated for it.
 *
 * The payoff for a habit itself is months away, so the app owes something back at the moment
 * one is earned - the same argument that already buys [CheckTile] its spring, spent here on
 * the one event in the app that is genuinely rare.
 *
 * Fires on the *transition* into record territory rather than for as long as the record
 * stands: a run that is the longest ever today is still the longest ever tomorrow, and
 * something that celebrates every single day is not a celebration, it is a background
 * colour.
 *
 * Lives at screen scope for two reasons. The haptic is the half of the celebration that does
 * not need the row to be on screen, so firing it here means a record set while the user is
 * scrolled elsewhere is still felt rather than lost with the recycled card. And the record
 * already acknowledged is remembered across recycling, so scrolling a record-holding habit
 * away and back does not congratulate it twice.
 */
@Composable
private fun rememberRecordCelebrations(
    rows: List<HabitRowState>,
    loaded: Boolean,
): Set<Long> {
    val haptics = LocalHapticFeedback.current
    val acknowledged = remember { mutableSetOf<Long>() }
    var seeded by remember { mutableStateOf(false) }
    var pulsing by remember { mutableStateOf(emptySet<Long>()) }

    // Keyed by the ids rather than by the list, which is a new instance on every write to
    // any habit and would restart this effect constantly.
    val holders =
        remember(rows) {
            rows.filter { it.celebratesRecord }.mapTo(mutableSetOf()) { it.habit.id }
        }

    LaunchedEffect(holders, loaded) {
        // The first frame carries no rows yet, and treating that emptiness as "nobody holds
        // a record" would make every record look freshly set the moment the data arrived.
        if (!loaded) return@LaunchedEffect

        if (!seeded) {
            // Whatever already held a record when the screen opened was not set just now.
            seeded = true
            acknowledged += holders
            return@LaunchedEffect
        }

        // A habit that lost its record is armed again for the next one.
        acknowledged.retainAll(holders)

        val fresh = holders - acknowledged
        if (fresh.isEmpty()) return@LaunchedEffect
        acknowledged += fresh

        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        pulsing = fresh
        // Held briefly rather than cleared at once, so a card scrolled into view just after
        // the record landed still gets its flourish instead of appearing already finished.
        delay(RECORD_PULSE_WINDOW_MS)
        pulsing = emptySet()
    }
    return pulsing
}

/** The scale of one hero number, which swells when [celebrating] turns true. */
@Composable
private fun rememberRecordPulse(celebrating: Boolean): Float {
    val scale = remember { Animatable(1f) }

    LaunchedEffect(celebrating) {
        if (!celebrating) return@LaunchedEffect
        scale.snapTo(1f)
        scale.animateTo(RECORD_PULSE_SCALE, tween(RECORD_PULSE_RISE_MS))
        scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
    }
    return scale.value
}

/**
 * The control that logs an event.
 *
 * A positive habit gets a checkbox-style tap. A negative habit gets an explicit
 * "I slipped" button rather than a pre-checked box: tapping a checked box to record a
 * failure is backwards, and far too easy to hit by accident.
 */
@Composable
private fun LogControl(
    row: HabitRowState,
    onLog: () -> Unit,
    onUndo: () -> Unit,
) {
    val habit = row.habit
    val colors = MosaicTheme.colors

    when {
        // A paused habit offers nothing to log. Leaving a live control here would invite
        // taps that quietly restart judging a habit the user deliberately suspended.
        row.isPaused -> {
            Icon(
                Icons.Default.PauseCircleOutline,
                contentDescription = "Paused",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(28.dp),
            )
        }

        habit.polarity == Polarity.NEGATIVE -> {
            OutlinedButton(onClick = onLog, shape = RoundedCornerShape(14.dp)) {
                Text("I slipped")
            }
        }

        habit.cadence is Cadence.TimesPerWeek -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Weekly habits accumulate rather than toggle, so undo has to be explicit.
                if (row.currentCount > 0) {
                    OutlinedButton(
                        onClick = onUndo,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(10.dp, 4.dp),
                    ) { Text("-") }
                }
                OutlinedButton(onClick = onLog, shape = RoundedCornerShape(14.dp)) {
                    Text("Log one")
                }
            }
        }

        else -> {
            CheckTile(satisfied = row.isSatisfied, onClick = onLog, doneColor = colors.done)
        }
    }
}

/**
 * The tap target for a daily habit.
 *
 * Springs when it fills. The reward for a habit arrives months later, so the app owes you
 * something satisfying at the exact moment you act - that is the whole of Clear's fourth
 * law, and it costs one animation.
 */
@Composable
private fun CheckTile(
    satisfied: Boolean,
    onClick: () -> Unit,
    doneColor: androidx.compose.ui.graphics.Color,
) {
    val background by animateColorAsState(
        targetValue = if (satisfied) doneColor else MaterialTheme.colorScheme.surfaceContainerHigh,
        label = "tile",
    )
    val pop by animateFloatAsState(
        targetValue = if (satisfied) 1f else 0.88f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "pop",
    )

    val shape = RoundedCornerShape(16.dp)
    // Cards are near-white, so an unfilled tile needs a real outline or it disappears
    // into the card and stops reading as something you can tap.
    val outline by animateColorAsState(
        targetValue =
            if (satisfied) doneColor else MosaicTheme.colors.todayOutline.copy(alpha = 0.55f),
        label = "outline",
    )

    Box(
        modifier =
            Modifier
                .size(52.dp)
                .scale(pop)
                .clip(shape)
                .background(background)
                .border(2.dp, outline, shape)
                // Toggleable rather than clickable, and labelled in both states. An
                // unticked tile is an empty box drawing nothing, so before this it reached
                // a screen reader as an unlabelled button - the one control on the home
                // screen that actually does something, announced as nothing at all. The
                // checkbox role carries done-or-not, so the label stays the same either way.
                .toggleable(
                    value = satisfied,
                    role = Role.Checkbox,
                    onValueChange = { onClick() },
                ).semantics { contentDescription = "Done today" },
        contentAlignment = Alignment.Center,
    ) {
        if (satisfied) {
            Icon(
                Icons.Default.Check,
                // Already covered by the tile's own label; repeating it here would make
                // the row announce it twice.
                contentDescription = null,
                tint = MaterialTheme.colorScheme.surface,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

/**
 * The supporting line under the hero number.
 *
 * [isGood] rather than one colour for all of them: these were drawn uniformly in the
 * mosaic's amber, which made "clean" - unambiguously good news - read as a warning.
 */
private data class Caption(
    val text: String,
    val isGood: Boolean,
)

/** What to say under the hero number, when there is something worth saying. */
private fun caption(row: HabitRowState): Caption? =
    when {
        // Says why the row is quiet, so a paused habit does not read as a stalled one -
        // and in the user's own words when they left any, since "paused - injured leg"
        // answers the question "paused" only raises.
        row.isPaused -> {
            Caption(row.pauseReason?.let { "paused - $it" } ?: "paused", isGood = false)
        }

        row.stats.atRisk -> {
            Caption("don't miss twice", isGood = false)
        }

        // Outranks "clean" below, which is true of any unbroken run and so says less.
        row.isRecord -> {
            Caption("best ever", isGood = true)
        }

        row.headlineCount == 0 -> {
            Caption("starting over", isGood = false)
        }

        row.habit.strictness == Strictness.STRICT &&
            row.habit.polarity == Polarity.NEGATIVE -> {
            Caption("clean", isGood = true)
        }

        else -> {
            null
        }
    }

private fun quotaLabel(
    row: HabitRowState,
    target: Int,
): String =
    when {
        row.habit.polarity == Polarity.NEGATIVE -> {
            "$target per week allowed - ${row.currentCount} used"
        }

        row.currentCount > target -> {
            "${row.currentCount} of $target this week - over target"
        }

        else -> {
            "${row.currentCount} of $target this week"
        }
    }

/** How far the hero number swells when a record lands. */
private const val RECORD_PULSE_SCALE = 1.22f

/** Fast on the rise so it reads as a pop rather than a zoom; the spring handles the fall. */
private const val RECORD_PULSE_RISE_MS = 130

/** How long a fresh record stays worth animating, for a card scrolled into view just after. */
private const val RECORD_PULSE_WINDOW_MS = 1_500L

@Composable
private fun EmptyState(modifier: Modifier = Modifier) {
    val colors = MosaicTheme.colors
    Box(modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // A chain that trails off, which is exactly what the app is asking you to start.
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(6) { i ->
                    Box(
                        Modifier
                            .size(width = 22.dp, height = 14.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(colors.done.copy(alpha = 0.85f - i * 0.13f)),
                    )
                }
            }
            Spacer(Modifier.height(28.dp))
            Text("Start one chain", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(10.dp))
            Text(
                text =
                    "Pick something small enough that you can't talk yourself out of it. " +
                        "You can add more once this one sticks.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
