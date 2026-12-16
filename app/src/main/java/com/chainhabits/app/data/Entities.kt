package com.chainhabits.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.chainhabits.app.domain.Cadence
import com.chainhabits.app.domain.Cluster
import com.chainhabits.app.domain.ClusterColor
import com.chainhabits.app.domain.ClusterIcon
import com.chainhabits.app.domain.Habit
import com.chainhabits.app.domain.PastGoal
import com.chainhabits.app.domain.Pause
import com.chainhabits.app.domain.Polarity
import com.chainhabits.app.domain.Strictness
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/** Reminder times are stored as a minute-of-day integer rather than a formatted string. */
private const val MINUTES_PER_HOUR = 60

enum class CadenceType { DAILY, SPECIFIC_DAYS, TIMES_PER_WEEK }

/**
 * A user-made group of habits. See [Cluster].
 *
 * [color] and [icon] are plain strings rather than the enums, so that a value this build
 * does not know reads as the default instead of throwing out of the query behind every
 * screen.
 */
@Entity(tableName = "clusters")
data class ClusterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val color: String,
    val icon: String,
    val sortOrder: Int,
)

/** Deleting a cluster lets its habits go rather than taking them with it. */
@Entity(
    tableName = "habits",
    foreignKeys = [
        ForeignKey(
            entity = ClusterEntity::class,
            parentColumns = ["id"],
            childColumns = ["clusterId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("clusterId")],
)
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** Free text: why the habit matters, or what counts as done. Null when unset. */
    val note: String?,
    val polarity: Polarity,
    val strictness: Strictness,
    val cadenceType: CadenceType,
    /** Bitmask of [DayOfWeek.getValue] (Mon=1..Sun=7); only used by SPECIFIC_DAYS. */
    val cadenceDays: Int,
    /** Floor for positive habits, allowance for negative; only used by TIMES_PER_WEEK. */
    val cadenceTarget: Int,
    @ColumnInfo(name = "reminder_minute_of_day") val reminderMinuteOfDay: Int?,
    val createdOn: LocalDate,
    val archivedOn: LocalDate?,
    val sortOrder: Int,
    val clusterId: Long? = null,
)

/**
 * A logged event. Unique per (habit, date) - repeated logging on one day bumps [count]
 * rather than inserting rows, which is what a "3x per week" habit needs when you do two
 * workouts on a Saturday.
 */
@Entity(
    tableName = "entries",
    primaryKeys = ["habitId", "date"],
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("habitId"), Index("date")],
)
data class EntryEntity(
    val habitId: Long,
    val date: LocalDate,
    val count: Int,
)

/**
 * A suspended stretch for one habit. [end] is null while the pause is still running.
 *
 * Rows are kept after a pause finishes: they are what makes last summer's holiday still
 * render as dashes instead of quietly becoming a run of misses. The exception is a pause
 * that covered no day at all - see [HabitDao.endPause].
 */
@Entity(
    tableName = "pauses",
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("habitId")],
)
data class PauseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitId: Long,
    val start: LocalDate,
    val end: LocalDate?,
    /** Free text: why the habit is suspended ("On vacation"). Null when unset. */
    val reason: String? = null,
)

/**
 * A goal a habit used to have, in force through [lastDay]. See [PastGoal].
 *
 * The cadence columns mirror [HabitEntity]'s. Unique per (habit, [lastDay]): two goals
 * ending on the same day would leave one of them in force for no day at all.
 */
@Entity(
    tableName = "past_goals",
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["habitId", "lastDay"], unique = true)],
)
data class PastGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitId: Long,
    val lastDay: LocalDate,
    val cadenceType: CadenceType,
    val cadenceDays: Int,
    val cadenceTarget: Int,
)

fun PastGoalEntity.toDomain(): PastGoal =
    PastGoal(cadence = cadenceOf(cadenceType, cadenceDays, cadenceTarget), lastDay = lastDay)

fun PastGoal.toEntity(habitId: Long): PastGoalEntity =
    PastGoalEntity(
        habitId = habitId,
        lastDay = lastDay,
        cadenceType = cadence.type(),
        cadenceDays = cadence.daysColumn(),
        cadenceTarget = cadence.targetColumn(),
    )

private fun cadenceOf(
    type: CadenceType,
    days: Int,
    target: Int,
): Cadence =
    when (type) {
        CadenceType.DAILY -> Cadence.Daily
        CadenceType.SPECIFIC_DAYS -> Cadence.SpecificDays(days.toDaySet())
        CadenceType.TIMES_PER_WEEK -> Cadence.TimesPerWeek(target)
    }

private fun Cadence.type(): CadenceType =
    when (this) {
        is Cadence.Daily -> CadenceType.DAILY
        is Cadence.SpecificDays -> CadenceType.SPECIFIC_DAYS
        is Cadence.TimesPerWeek -> CadenceType.TIMES_PER_WEEK
    }

private fun Cadence.daysColumn(): Int = (this as? Cadence.SpecificDays)?.days?.toBitmask() ?: 0

private fun Cadence.targetColumn(): Int = (this as? Cadence.TimesPerWeek)?.target ?: 1

fun PauseEntity.toDomain(): Pause =
    Pause(id = id, habitId = habitId, start = start, end = end, reason = reason)

fun Pause.toEntity(): PauseEntity =
    PauseEntity(id = id, habitId = habitId, start = start, end = end, reason = reason)

/**
 * [pastGoals] has no default on purpose: a habit loaded without its history would judge
 * every past period against today's goal, which is the exact bug the history exists to
 * prevent, and it would do so silently.
 */
fun HabitEntity.toDomain(pastGoals: List<PastGoalEntity>): Habit =
    Habit(
        id = id,
        name = name,
        note = note,
        polarity = polarity,
        strictness = strictness,
        cadence = cadenceOf(cadenceType, cadenceDays, cadenceTarget),
        reminderTime =
            reminderMinuteOfDay?.let {
                LocalTime.of(it / MINUTES_PER_HOUR, it % MINUTES_PER_HOUR)
            },
        createdOn = createdOn,
        archivedOn = archivedOn,
        sortOrder = sortOrder,
        clusterId = clusterId,
        pastGoals = pastGoals.sortedBy { it.lastDay }.map { it.toDomain() },
    )

fun Habit.toEntity(): HabitEntity =
    HabitEntity(
        id = id,
        name = name,
        // Blank and null mean the same thing to the reader; store one of them.
        note = note?.trim()?.ifEmpty { null },
        polarity = polarity,
        strictness = strictness,
        cadenceType = cadence.type(),
        cadenceDays = cadence.daysColumn(),
        cadenceTarget = cadence.targetColumn(),
        reminderMinuteOfDay = reminderTime?.let { it.hour * MINUTES_PER_HOUR + it.minute },
        createdOn = createdOn,
        archivedOn = archivedOn,
        sortOrder = sortOrder,
        clusterId = clusterId,
    )

fun ClusterEntity.toDomain(): Cluster =
    Cluster(
        id = id,
        name = name,
        color = ClusterColor.of(color),
        icon = ClusterIcon.of(icon),
        sortOrder = sortOrder,
    )

fun Cluster.toEntity(): ClusterEntity =
    ClusterEntity(
        id = id,
        name = name.trim(),
        color = color.name,
        icon = icon.name,
        sortOrder = sortOrder,
    )

/**
 * Where a newly created habit goes: after everything that already exists.
 *
 * Habits are listed by `sortOrder, id`, and a drag rewrites the whole list as 0..n-1. A new
 * habit left at the default 0 therefore does not land at the bottom - it ties with whatever
 * the user dragged to the top and settles just below it, which reads as the list
 * rearranging itself for no reason.
 *
 * [existing] must be unfiltered. Archived habits keep their positions, and skipping them
 * would hand a new habit a number that is already taken.
 */
fun nextSortOrder(existing: List<HabitEntity>): Int =
    (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1

fun Set<DayOfWeek>.toBitmask(): Int = fold(0) { acc, d -> acc or (1 shl d.value) }

fun Int.toDaySet(): Set<DayOfWeek> =
    DayOfWeek.entries.filter { (this shr it.value) and 1 == 1 }.toSet()
