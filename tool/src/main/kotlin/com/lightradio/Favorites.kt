package com.lightradio

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

internal const val MAX_FAVORITES = 30

private val storeJson = Json { ignoreUnknownKeys = true }
private val stationList = ListSerializer(Station.serializer())

internal fun encodeStations(stations: List<Station>): String = storeJson.encodeToString(stationList, stations)

/** Bad or old data reads as empty rather than crashing the tool. */
internal fun decodeStations(raw: String?): List<Station> =
    raw?.let { runCatching { storeJson.decodeFromString(stationList, it) }.getOrNull() } ?: emptyList()

internal fun decodeStation(raw: String?): Station? =
    raw?.let { runCatching { storeJson.decodeFromString(Station.serializer(), it) }.getOrNull() }

/** Adds the station at the top, or removes it if it's already a favorite. */
internal fun List<Station>.toggled(station: Station): List<Station> =
    if (any { it.id == station.id }) filterNot { it.id == station.id }
    else (listOf(station) + this).take(MAX_FAVORITES)

/** Favorites and the last station played, kept in the tool's own DataStore. */
class RadioStore(private val dataStore: DataStore<Preferences>) {
    val favorites: Flow<List<Station>> = dataStore.data.map { decodeStations(it[FAVORITES]) }

    suspend fun toggleFavorite(station: Station) {
        dataStore.edit { it[FAVORITES] = encodeStations(decodeStations(it[FAVORITES]).toggled(station)) }
    }

    suspend fun lastStation(): Station? = decodeStation(dataStore.data.first()[LAST_STATION])

    suspend fun setLastStation(station: Station) {
        dataStore.edit { it[LAST_STATION] = storeJson.encodeToString(Station.serializer(), station) }
    }

    private companion object {
        val FAVORITES = stringPreferencesKey("radio_favorites")
        val LAST_STATION = stringPreferencesKey("radio_last_station")
    }
}
