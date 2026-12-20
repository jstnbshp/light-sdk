package com.lightradio

import com.thelightphone.sdk.audio.LightAudioItem
import com.thelightphone.sdk.audio.LightAudioPlayback
import com.thelightphone.sdk.audio.LightAudioSource
import com.thelightphone.sdk.audio.LightAudioUsage
import com.thelightphone.sdk.audio.LightMediaMetadata
import com.thelightphone.sdk.audio.LightPlayerSpec
import com.thelightphone.sdk.audio.LightStreamDisplay
import com.thelightphone.sdk.audio.LightStreamMetadata

enum class PlayStatus(val label: String) {
    Stopped("Stopped"),
    Connecting("Tuning in…"),
    Playing("Playing"),
    Failed("Couldn't play this station"),
}

/**
 * While a stream buffers, isPlaying is false but playWhenReady stays true,
 * which is how "tuning in" differs from "stopped".
 */
internal fun playStatus(isPlaying: Boolean, playWhenReady: Boolean, hasError: Boolean): PlayStatus = when {
    hasError -> PlayStatus.Failed
    isPlaying -> PlayStatus.Playing
    playWhenReady -> PlayStatus.Connecting
    else -> PlayStatus.Stopped
}

/**
 * The song or show the station is announcing, if any. Hidden once stopped:
 * the stream's last title would otherwise linger as if still playing.
 */
internal fun nowPlayingText(metadata: LightStreamMetadata?, stationName: String?, tunedIn: Boolean = true): String? =
    metadata?.takeIf { tunedIn }?.title
        ?.replace(Regex("\\s+"), " ")
        ?.trim()
        ?.takeIf { it.isNotEmpty() && it != "-" && !it.equals(stationName, ignoreCase = true) }

/**
 * Detached, so the music keeps going when you leave the tool; the lock screen
 * shows the live song title with the station name as the artist.
 */
internal val radioPlayerSpec = LightPlayerSpec(
    usage = LightAudioUsage.Music,
    playback = LightAudioPlayback.Detached,
    streamDisplay = LightStreamDisplay.IcyTitle,
)

internal fun Station.toAudioItem() = LightAudioItem(
    source = LightAudioSource.UrlSource(streamUrl),
    metadata = LightMediaMetadata(title = name, artist = name),
    id = id,
    usage = LightAudioUsage.Music,
)
