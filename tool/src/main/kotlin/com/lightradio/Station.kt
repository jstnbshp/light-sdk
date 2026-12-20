package com.lightradio

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A playable internet radio station. */
@Serializable
data class Station(
    val id: String,
    val name: String,
    val streamUrl: String,
    val country: String = "",
    val tags: List<String> = emptyList(),
    val codec: String = "",
    val bitrate: Int = 0,
)

/** One short line under a station's name, e.g. "US · jazz · 128 kbps". */
fun Station.detailLine(): String =
    listOfNotNull(
        country.takeIf { it.isNotBlank() },
        tags.firstOrNull(),
        bitrate.takeIf { it > 0 }?.let { "$it kbps" },
    ).joinToString(" · ")

/** A station as the Radio Browser directory (radio-browser.info) describes it. */
@Serializable
internal data class DirectoryStation(
    @SerialName("stationuuid") val uuid: String = "",
    val name: String = "",
    val url: String = "",
    @SerialName("url_resolved") val urlResolved: String = "",
    @SerialName("countrycode") val countryCode: String = "",
    val tags: String = "",
    val codec: String = "",
    val bitrate: Int = 0,
    @SerialName("lastcheckok") val lastCheckOk: Int = 1,
    val hls: Int = 0,
)

private val directoryJson = Json { ignoreUnknownKeys = true; coerceInputValues = true }

/** Parses a directory response, dropping stations this player cannot use. */
internal fun parseDirectoryStations(body: String): List<Station> =
    directoryJson.decodeFromString<List<DirectoryStation>>(body).toStations()

internal fun List<DirectoryStation>.toStations(): List<Station> =
    mapNotNull { it.toStationOrNull() }
        .distinctBy { it.name.lowercase() to it.streamUrl }

internal fun DirectoryStation.toStationOrNull(): Station? {
    val stream = urlResolved.trim().ifBlank { url.trim() }
    val cleanName = name.replace(Regex("\\s+"), " ").trim()
    return when {
        uuid.isBlank() || cleanName.isBlank() -> null
        !stream.startsWith("http://") && !stream.startsWith("https://") -> null
        // The directory's last check failed: the stream is probably down.
        lastCheckOk == 0 -> null
        // HLS playlists need a media source the SDK doesn't allow tools to add.
        hls == 1 || stream.substringBefore('?').endsWith(".m3u8") -> null
        else -> Station(
            id = uuid,
            name = cleanName,
            streamUrl = stream,
            country = countryCode.trim().uppercase(),
            tags = tags.split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }.take(3),
            codec = codec.trim(),
            bitrate = bitrate.coerceAtLeast(0),
        )
    }
}

/** What to ask the directory for. */
sealed interface StationQuery {
    val title: String

    data class Search(val text: String) : StationQuery {
        override val title get() = "\"${text.trim()}\""
    }

    data class Tag(val tag: String, override val title: String = tag.replaceFirstChar { it.uppercase() }) : StationQuery

    data class Region(val state: String, val countryCode: String, override val title: String = state) : StationQuery
}

internal const val RESULT_LIMIT = 50

/** Query parameters for the directory's /json/stations/search endpoint. */
internal fun StationQuery.parameters(): List<Pair<String, String>> {
    val common = listOf(
        "hidebroken" to "true",
        "reverse" to "true",
        "limit" to RESULT_LIMIT.toString(),
    )
    return when (this) {
        is StationQuery.Search -> listOf("name" to text.trim(), "order" to "clickcount")
        is StationQuery.Tag -> listOf("tag" to tag, "tagExact" to "true", "order" to "votes")
        is StationQuery.Region -> listOf("state" to state, "countrycode" to countryCode, "order" to "clickcount")
    } + common
}

/** Fixed, short menus: no feeds, nothing to scroll forever. */
object Menus {
    val genres = listOf(
        "jazz", "classical", "news", "talk", "rock", "indie", "hip hop", "soul",
        "electronic", "ambient", "country", "folk", "blues", "reggae", "latin", "world",
    ).map { StationQuery.Tag(it) }

    /** A nod to Radiooooo: pick a decade. */
    val decades = listOf("50s", "60s", "70s", "80s", "90s", "00s")
        .map { StationQuery.Tag(it, title = "The $it") }

    val local = listOf(
        StationQuery.Region("California", "US"),
        StationQuery.Tag("san francisco", title = "San Francisco"),
        StationQuery.Tag("berkeley", title = "Berkeley"),
        StationQuery.Tag("san jose", title = "San Jose"),
    )
}
