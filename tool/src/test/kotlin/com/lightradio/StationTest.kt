package com.lightradio

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StationTest {
    private fun dir(
        uuid: String = "u1", name: String = "KXYZ", url: String = "http://x/stream",
        resolved: String = "", ok: Int = 1, hls: Int = 0, tags: String = "", cc: String = "us", bitrate: Int = 0,
    ) = DirectoryStation(uuid, name, url, resolved, cc, tags, "MP3", bitrate, ok, hls)

    @Test fun prefersResolvedUrl() =
        assertEquals("https://r/s", dir(resolved = " https://r/s ").toStationOrNull()?.streamUrl)

    @Test fun fallsBackToPlainUrl() =
        assertEquals("http://x/stream", dir().toStationOrNull()?.streamUrl)

    @Test fun dropsBrokenHlsAndNonHttpStations() {
        assertNull(dir(ok = 0).toStationOrNull())
        assertNull(dir(hls = 1).toStationOrNull())
        assertNull(dir(url = "https://x/live.m3u8?t=1").toStationOrNull())
        assertNull(dir(url = "rtsp://x").toStationOrNull())
        assertNull(dir(uuid = "").toStationOrNull())
        assertNull(dir(name = "   ").toStationOrNull())
    }

    @Test fun cleansNameTagsAndCountry() {
        val s = dir(name = "  Jazz \n  FM ", tags = " Jazz, Smooth ,,bebop,swing", cc = "us").toStationOrNull()!!
        assertEquals("Jazz FM", s.name)
        assertEquals(listOf("jazz", "smooth", "bebop"), s.tags)
        assertEquals("US", s.country)
    }

    @Test fun detailLineSkipsMissingParts() {
        assertEquals("US · jazz · 128 kbps", Station("1", "A", "http://a", "US", listOf("jazz"), bitrate = 128).detailLine())
        assertEquals("", Station("1", "A", "http://a").detailLine())
    }

    @Test fun parsesDirectoryJsonAndDedupes() {
        val body = """[
          {"stationuuid":"a","name":"KCSM","url":"http://k/1","url_resolved":"http://k/1","countrycode":"US","tags":"jazz","bitrate":128,"lastcheckok":1,"hls":0,"extra":"ignored"},
          {"stationuuid":"b","name":"kcsm","url":"http://k/1","lastcheckok":1},
          {"stationuuid":"c","name":"Down","url":"http://d","lastcheckok":0},
          {"stationuuid":"d","name":"Nulls","url":"https://n","bitrate":null,"tags":null}
        ]"""
        assertEquals(listOf("KCSM", "Nulls"), parseDirectoryStations(body).map { it.name })
    }

    @Test fun queryParameters() {
        val search = StationQuery.Search("  kqed ").parameters().toMap()
        assertEquals("kqed", search["name"])
        assertEquals("true", search["hidebroken"])
        assertEquals(RESULT_LIMIT.toString(), search["limit"])
        assertEquals("true", StationQuery.Tag("jazz").parameters().toMap()["tagExact"])
        val region = StationQuery.Region("California", "US").parameters().toMap()
        assertEquals("California" to "US", region["state"] to region["countrycode"])
    }

    @Test fun menusAreShortAndTitled() {
        assertTrue(Menus.genres.size <= 20)
        assertEquals("Jazz", Menus.genres.first().title)
        assertEquals("The 80s", Menus.decades.first { it.tag == "80s" }.title)
    }
}
