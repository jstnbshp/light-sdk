package com.lightradio

import com.thelightphone.sdk.audio.LightStreamMetadata
import com.thelightphone.sdk.textentry.LightTextEditResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FavoritesAndPlaybackTest {
    private fun station(id: String) = Station(id, "Station $id", "http://s/$id")

    @Test fun toggleAddsToTopThenRemoves() {
        val list = listOf(station("a"))
        val added = list.toggled(station("b"))
        assertEquals(listOf("b", "a"), added.map { it.id })
        assertEquals(listOf("a"), added.toggled(station("b")).map { it.id })
    }

    @Test fun favoritesAreCapped() {
        val full = (1..MAX_FAVORITES).map { station("$it") }
        val after = full.toggled(station("new"))
        assertEquals(MAX_FAVORITES, after.size)
        assertEquals("new", after.first().id)
    }

    @Test fun storageRoundTripsAndSurvivesBadData() {
        val list = listOf(station("a"), station("b").copy(tags = listOf("jazz"), bitrate = 64))
        assertEquals(list, decodeStations(encodeStations(list)))
        assertEquals(emptyList(), decodeStations("not json"))
        assertEquals(emptyList(), decodeStations(null))
        assertNull(decodeStation("{"))
    }

    @Test fun statusFollowsPlayerState() {
        assertEquals(PlayStatus.Failed, playStatus(isPlaying = true, playWhenReady = true, hasError = true))
        assertEquals(PlayStatus.Playing, playStatus(isPlaying = true, playWhenReady = true, hasError = false))
        assertEquals(PlayStatus.Connecting, playStatus(isPlaying = false, playWhenReady = true, hasError = false))
        assertEquals(PlayStatus.Stopped, playStatus(isPlaying = false, playWhenReady = false, hasError = false))
    }

    @Test fun nowPlayingHidesEmptyAndRepeatedTitles() {
        assertEquals("Miles Davis - So What", nowPlayingText(LightStreamMetadata(" Miles Davis -  So What ", null), "KCSM"))
        assertNull(nowPlayingText(LightStreamMetadata("", null), "KCSM"))
        assertNull(nowPlayingText(LightStreamMetadata(" - ", null), "KCSM"))
        assertNull(nowPlayingText(LightStreamMetadata("kcsm", null), "KCSM"))
        assertNull(nowPlayingText(null, "KCSM"))
    }

    // Regression: after Stop, the last song title stayed on screen as if still playing.
    @Test fun nowPlayingHiddenWhenStopped() {
        val meta = LightStreamMetadata("Charley Fresh - Happy Christmas Rude Boy", null)
        assertNull(nowPlayingText(meta, "SomaFM", tunedIn = false))
        assertEquals("Charley Fresh - Happy Christmas Rude Boy", nowPlayingText(meta, "SomaFM", tunedIn = true))
    }

    @Test fun audioItemUsesStationIdentity() {
        val item = station("a").toAudioItem()
        assertEquals("a", item.id)
        assertEquals("Station a", item.metadata.title)
    }

    @Test fun searchTextOnlyFromRealSubmissions() {
        assertEquals("kqed", searchTextFrom(LightTextEditResult.Submitted("  kqed ")))
        assertNull(searchTextFrom(LightTextEditResult.Submitted("   ")))
        assertNull(searchTextFrom(LightTextEditResult.Cancelled))
    }
}
