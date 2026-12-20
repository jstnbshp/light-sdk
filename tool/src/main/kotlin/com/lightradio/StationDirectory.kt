package com.lightradio

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess

/**
 * Looks up stations in Radio Browser, a free, community-run directory
 * (https://www.radio-browser.info). It has several mirrors, so a failed
 * request moves on to the next one.
 */
class StationDirectory(
    private val mirrors: List<String> = DEFAULT_MIRRORS,
) {
    private val client = HttpClient(OkHttp) {
        install(HttpTimeout) {
            requestTimeoutMillis = 10_000
            connectTimeoutMillis = 6_000
        }
    }

    suspend fun find(query: StationQuery): List<Station> {
        var lastError: Exception? = null
        for (host in mirrors) {
            try {
                val response = client.get("https://$host/json/stations/search") {
                    header("User-Agent", USER_AGENT)
                    query.parameters().forEach { (key, value) -> parameter(key, value) }
                }
                if (response.status.isSuccess()) return parseDirectoryStations(response.bodyAsText())
                lastError = IllegalStateException("HTTP ${response.status.value} from $host")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("No directory mirrors configured")
    }

    fun close() = client.close()

    companion object {
        const val USER_AGENT = "LightRadio/0.1 (Light Phone tool)"
        val DEFAULT_MIRRORS = listOf(
            "all.api.radio-browser.info",
            "de1.api.radio-browser.info",
            "de2.api.radio-browser.info",
            "fi1.api.radio-browser.info",
        )
    }
}
