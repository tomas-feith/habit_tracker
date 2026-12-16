package com.chainhabits.app.data

import com.chainhabits.app.domain.Polarity
import com.chainhabits.app.domain.Strictness
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate

/** Identifies a payload as ours; anything else is refused rather than half-read. */
const val BACKUP_FORMAT = "chainhabits-backup"

/** The highest payload version this build understands. */
const val BACKUP_VERSION = 1

/**
 * A backup of everything the app knows.
 *
 * This exists because nothing else can rebuild it. There is no server, and Android's own
 * backup is opportunistic: it runs on Google's schedule, cannot be triggered, and cannot be
 * verified. The one time it was needed it restored the history incompletely.
 *
 * Habits, entries, pauses, past goals and clusters are the whole of the stored state.
 * Streaks, chain lengths and the mosaic are all derived by
 * [com.chainhabits.app.domain.HabitEvaluator] at read time, so storing them would be storing
 * a cached answer that could disagree with its inputs.
 *
 * Entities are serialised rather than domain types: they are the storage truth, they map to
 * columns one to one, and a restore has to reproduce rows rather than reconstruct meaning.
 */
private val backupJson =
    Json {
        prettyPrint = true

        // Written even where a value equals its declared default, so the file states what it
        // means rather than relying on the reader defaulting the same way. Without this an
        // entry with count 0 or a habit with sortOrder 0 loses the field entirely.
        encodeDefaults = true

        // A field added by a later writer must not stop an older reader; `version` already
        // gates the breaking changes.
        ignoreUnknownKeys = true

        isLenient = false
    }

@Serializable
private data class BackupEnvelope(
    val format: String? = null,
    val version: Int = 0,
    val exportedAt: String = "",
    val habits: List<HabitPayload> = emptyList(),
    val entries: List<EntryPayload> = emptyList(),
    val pauses: List<PausePayload> = emptyList(),
    /**
     * Absent from files written before goals had a history, which restore as habits that
     * always had their current goal - what those builds showed anyway. Additive, so it
     * needs no version bump: an older reader skips it as an unknown key.
     */
    val pastGoals: List<PastGoalPayload> = emptyList(),
    /** Additive like [pastGoals]: an older file restores with every habit unassigned. */
    val clusters: List<ClusterPayload> = emptyList(),
)

@Serializable
private data class HabitPayload(
    val id: Long,
    val name: String,
    val note: String? = null,
    val polarity: String,
    val strictness: String,
    val cadenceType: String,
    val cadenceDays: Int = 0,
    val cadenceTarget: Int = 1,
    val reminderMinuteOfDay: Int? = null,
    val createdOn: String,
    val archivedOn: String? = null,
    val sortOrder: Int = 0,
    val clusterId: Long? = null,
)

@Serializable
private data class ClusterPayload(
    val id: Long,
    val name: String,
    val color: String = "",
    val icon: String = "",
    val sortOrder: Int = 0,
)

@Serializable
private data class EntryPayload(
    val habitId: Long,
    val date: String,
    val count: Int,
)

@Serializable
private data class PausePayload(
    val id: Long,
    val habitId: Long,
    val start: String,
    val end: String? = null,
    val reason: String? = null,
)

@Serializable
private data class PastGoalPayload(
    val habitId: Long,
    val lastDay: String,
    val cadenceType: String,
    val cadenceDays: Int = 0,
    val cadenceTarget: Int = 1,
)

/** The outcome of reading a backup file. */
sealed interface RestoreResult {
    data class Success(
        val habits: List<HabitEntity>,
        val entries: List<EntryEntity>,
        val pauses: List<PauseEntity>,
        val pastGoals: List<PastGoalEntity>,
        val clusters: List<ClusterEntity>,
    ) : RestoreResult

    /** [reason] is written to be shown to the user as-is. */
    data class Failure(
        val reason: String,
    ) : RestoreResult
}

fun buildBackup(
    habits: List<HabitEntity>,
    entries: List<EntryEntity>,
    pauses: List<PauseEntity>,
    exportedAt: String,
    pastGoals: List<PastGoalEntity> = emptyList(),
    clusters: List<ClusterEntity> = emptyList(),
): String =
    backupJson.encodeToString(
        BackupEnvelope(
            format = BACKUP_FORMAT,
            version = BACKUP_VERSION,
            exportedAt = exportedAt,
            habits = habits.map { it.toPayload() },
            entries = entries.map { EntryPayload(it.habitId, it.date.toString(), it.count) },
            pauses =
                pauses.map {
                    PausePayload(
                        it.id,
                        it.habitId,
                        it.start.toString(),
                        it.end?.toString(),
                        it.reason,
                    )
                },
            pastGoals =
                pastGoals.map {
                    PastGoalPayload(
                        it.habitId,
                        it.lastDay.toString(),
                        it.cadenceType.name,
                        it.cadenceDays,
                        it.cadenceTarget,
                    )
                },
            clusters =
                clusters.map { ClusterPayload(it.id, it.name, it.color, it.icon, it.sortOrder) },
        ),
    )

/** A filename that sorts chronologically. */
fun backupFileName(today: LocalDate): String = "habits-$today.json"

/**
 * Parse a backup.
 *
 * Every failure returns a [RestoreResult.Failure] rather than throwing: all of them are
 * reachable by picking the wrong file from the document picker, and none is a programming
 * error.
 */
@Suppress("ReturnCount")
fun parseBackup(text: String): RestoreResult {
    val payload =
        runCatching { backupJson.decodeFromString<BackupEnvelope>(text) }.getOrNull()
            ?: return RestoreResult.Failure("That file is not readable as Habits data.")

    if (payload.format != BACKUP_FORMAT) {
        return RestoreResult.Failure("That file is not a Habits backup.")
    }

    if (payload.version > BACKUP_VERSION) {
        return RestoreResult.Failure(
            "That backup was written by a newer version of the app " +
                "(format ${payload.version}).",
        )
    }

    if (payload.habits.isEmpty()) {
        return RestoreResult.Failure("That backup contains no habits.")
    }

    val clusters =
        payload.clusters.map { ClusterEntity(it.id, it.name, it.color, it.icon, it.sortOrder) }
    val clusterIds = clusters.map { it.id }.toSet()

    // A habit naming a cluster the file does not contain is restored unassigned: which group
    // it sat in is not worth refusing a history over.
    val habits =
        runCatching {
            payload.habits.map { habit ->
                habit.toEntity().let {
                    it.copy(
                        clusterId = it.clusterId?.takeIf(clusterIds::contains),
                    )
                }
            }
        }.getOrNull()
            ?: return RestoreResult.Failure("That backup has a habit this version cannot read.")

    // Entries and pauses belonging to no habit are dropped rather than failing the restore.
    // A foreign key would reject them anyway, and losing an orphan row is better than
    // losing the whole history to one bad reference.
    val ids = habits.map { it.id }.toSet()

    val entries =
        runCatching {
            payload.entries
                .filter { it.habitId in ids }
                .map { EntryEntity(it.habitId, LocalDate.parse(it.date), it.count) }
        }.getOrNull()
            ?: return RestoreResult.Failure("That backup has an entry this version cannot read.")

    val pauses =
        runCatching {
            payload.pauses
                .filter { it.habitId in ids }
                .map {
                    PauseEntity(
                        it.id,
                        it.habitId,
                        LocalDate.parse(it.start),
                        it.end?.let(LocalDate::parse),
                        it.reason,
                    )
                }
        }.getOrNull()
            ?: return RestoreResult.Failure("That backup has a pause this version cannot read.")

    // Ids are not carried: nothing refers to a past goal, so the database can number them.
    val pastGoals =
        runCatching {
            payload.pastGoals
                .filter { it.habitId in ids }
                .map {
                    PastGoalEntity(
                        habitId = it.habitId,
                        lastDay = LocalDate.parse(it.lastDay),
                        cadenceType = CadenceType.valueOf(it.cadenceType),
                        cadenceDays = it.cadenceDays,
                        cadenceTarget = it.cadenceTarget,
                    )
                }
        }.getOrNull()
            ?: return RestoreResult.Failure(
                "That backup has a past goal this version cannot read.",
            )

    firstDuplicate(clusters.map { it.id })?.let {
        return RestoreResult.Failure("That backup lists cluster $it twice.")
    }
    validate(habits, entries, pauses, pastGoals)?.let { return it }

    return RestoreResult.Success(habits, entries, pauses, pastGoals, clusters)
}

/**
 * The checks the payload's shape cannot make, run against the rows that would actually be
 * written. Returns null when the backup is sound.
 *
 * A file can decode perfectly and still be impossible to restore - two habits sharing an
 * id, the same day logged twice, a negative count. None of that comes out of [buildBackup];
 * it comes from a hand-edited or concatenated file. Without these checks the ABORT conflict
 * strategy on `habits` and `pauses` throws out of the restore instead of returning a
 * [RestoreResult.Failure], and the duplicate-day case is worse still: `entries` uses
 * REPLACE, so it would restore silently with one of the two counts picked arbitrarily.
 */
@Suppress("ReturnCount")
private fun validate(
    habits: List<HabitEntity>,
    entries: List<EntryEntity>,
    pauses: List<PauseEntity>,
    pastGoals: List<PastGoalEntity>,
): RestoreResult.Failure? {
    firstDuplicate(habits.map { it.id })?.let {
        return RestoreResult.Failure(
            "That backup lists habit $it twice. Restoring it would mean guessing which " +
                "one you meant.",
        )
    }

    firstDuplicate(pauses.map { it.id })?.let {
        return RestoreResult.Failure("That backup lists pause $it twice.")
    }

    firstDuplicate(entries.map { it.habitId to it.date })?.let { (_, date) ->
        return RestoreResult.Failure(
            "That backup logs $date twice for the same habit, with no way to tell which " +
                "count is right.",
        )
    }

    // The table is unique on this pair, so a duplicate would throw out of the restore.
    firstDuplicate(pastGoals.map { it.habitId to it.lastDay })?.let { (_, day) ->
        return RestoreResult.Failure(
            "That backup ends two goals on $day for the same habit, with no way to tell " +
                "which one was in force.",
        )
    }

    // Nothing in the app can write one: every path deletes the row at zero or below. A
    // negative would subtract from a real day, because the evaluator sums counts.
    entries.firstOrNull { it.count < 0 }?.let {
        return RestoreResult.Failure("That backup has a negative count on ${it.date}.")
    }

    return null
}

/** The first value that appears more than once, or null when all are distinct. */
private fun <T> firstDuplicate(values: List<T>): T? {
    val seen = mutableSetOf<T>()
    return values.firstOrNull { !seen.add(it) }
}

private fun HabitEntity.toPayload(): HabitPayload =
    HabitPayload(
        id = id,
        name = name,
        note = note,
        polarity = polarity.name,
        strictness = strictness.name,
        cadenceType = cadenceType.name,
        cadenceDays = cadenceDays,
        cadenceTarget = cadenceTarget,
        reminderMinuteOfDay = reminderMinuteOfDay,
        createdOn = createdOn.toString(),
        archivedOn = archivedOn?.toString(),
        sortOrder = sortOrder,
        clusterId = clusterId,
    )

private fun HabitPayload.toEntity(): HabitEntity =
    HabitEntity(
        id = id,
        name = name,
        note = note,
        polarity = Polarity.valueOf(polarity),
        strictness = Strictness.valueOf(strictness),
        cadenceType = CadenceType.valueOf(cadenceType),
        cadenceDays = cadenceDays,
        cadenceTarget = cadenceTarget,
        reminderMinuteOfDay = reminderMinuteOfDay,
        createdOn = LocalDate.parse(createdOn),
        archivedOn = archivedOn?.let(LocalDate::parse),
        sortOrder = sortOrder,
        clusterId = clusterId,
    )
