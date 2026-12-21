package com.lighttrivia

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class Progress(
    val answered: Set<String> = emptySet(),
    val right: Int = 0,
    val total: Int = 0,
    val best: Int = 0,
    val level: Level = Level.Any,
)

internal fun statsLine(progress: Progress): String? =
    if (progress.total == 0) null
    else "${progress.right * 100 / progress.total}% right" +
        if (progress.best > 0) " · best round ${progress.best}/$ROUND_SIZE" else ""

/** What's been answered and how it went, kept on the phone. */
class TriviaStore(private val dataStore: DataStore<Preferences>) {
    val progress: Flow<Progress> = dataStore.data.map { p ->
        Progress(
            answered = p[ANSWERED].orEmpty(),
            right = p[RIGHT] ?: 0,
            total = p[TOTAL] ?: 0,
            best = p[BEST] ?: 0,
            level = Level.entries.firstOrNull { it.name == p[LEVEL] } ?: Level.Any,
        )
    }

    suspend fun recordAnswer(id: String, correct: Boolean) {
        dataStore.edit {
            it[ANSWERED] = it[ANSWERED].orEmpty() + id
            it[TOTAL] = (it[TOTAL] ?: 0) + 1
            if (correct) it[RIGHT] = (it[RIGHT] ?: 0) + 1
        }
    }

    suspend fun recordRound(score: Int) {
        dataStore.edit { it[BEST] = maxOf(it[BEST] ?: 0, score) }
    }

    suspend fun setLevel(level: Level) {
        dataStore.edit { it[LEVEL] = level.name }
    }

    /** Puts these questions back in play. */
    suspend fun forget(ids: Set<String>) {
        dataStore.edit { it[ANSWERED] = it[ANSWERED].orEmpty() - ids }
    }

    private companion object {
        val ANSWERED = stringSetPreferencesKey("trivia_answered")
        val RIGHT = intPreferencesKey("trivia_right")
        val TOTAL = intPreferencesKey("trivia_total")
        val BEST = intPreferencesKey("trivia_best")
        val LEVEL = stringPreferencesKey("trivia_level")
    }
}
