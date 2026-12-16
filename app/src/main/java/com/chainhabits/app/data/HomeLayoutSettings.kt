package com.chainhabits.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * Which groups on the home screen the user has folded away.
 *
 * An interface so the home screen's tests can hold this in memory: a DataStore file is
 * one per process, and would carry one test's collapsed section into the next.
 */
interface CollapsedSections {
    /** The keys of the collapsed groups. Unknown keys are ignored by the reader. */
    val collapsed: Flow<Set<String>>

    suspend fun setCollapsed(
        key: String,
        collapsed: Boolean,
    )
}

/**
 * Kept out of the Room database for the same reason as [BackupSettings]: it is not
 * history, and restoring a backup should not rearrange the screen. Also left out of
 * Android's own backup, whose rules name the database and nothing else.
 */
private val Context.homeLayoutStore: DataStore<Preferences> by preferencesDataStore(
    name = "home_layout",
)

/**
 * Which clusters are unfolded right now.
 *
 * In memory on purpose, unlike [CollapsedSections]: clusters start folded every time the app
 * is opened, so what was unfolded last time is not worth remembering.
 */
class OpenClusters {
    private val keys = MutableStateFlow(emptySet<String>())

    val opened: StateFlow<Set<String>> = keys

    fun setOpen(
        key: String,
        open: Boolean,
    ) {
        keys.update { if (open) it + key else it - key }
    }

    fun foldAll() {
        keys.value = emptySet()
    }
}

class HomeLayoutSettings(
    private val context: Context,
) : CollapsedSections {
    private companion object {
        val COLLAPSED = stringSetPreferencesKey("collapsed_sections")
    }

    override val collapsed: Flow<Set<String>> =
        context.homeLayoutStore.data.map { it[COLLAPSED].orEmpty() }

    override suspend fun setCollapsed(
        key: String,
        collapsed: Boolean,
    ) {
        context.homeLayoutStore.edit {
            val current = it[COLLAPSED].orEmpty()
            it[COLLAPSED] = if (collapsed) current + key else current - key
        }
    }
}
