package com.lightradio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewModelScope
import com.thelightphone.sdk.InitialScreen
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.audio.DefaultLightAudio
import com.thelightphone.sdk.audio.LightAudio
import com.thelightphone.sdk.textentry.LightTextEditResult
import com.thelightphone.sdk.ui.LightIcon
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightScrollView
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightTheme
import com.thelightphone.sdk.ui.LightThemeController
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.LightTopBar
import com.thelightphone.sdk.ui.LightTopBarCenter
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HomeViewModel(audio: LightAudio, private val store: RadioStore) : LightViewModel<Unit>() {
    // Only one detached player may exist per tool, so this screen owns it and
    // every other screen hands back the station it picked.
    private val player = audio.newPlayer(radioPlayerSpec)

    private val _station = MutableStateFlow<Station?>(null)
    val station: StateFlow<Station?> = _station.asStateFlow()

    val favorites: StateFlow<List<Station>> =
        store.favorites.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val status: StateFlow<PlayStatus> =
        combine(player.isPlaying, player.playWhenReady, player.error) { playing, wantsToPlay, error ->
            playStatus(playing, wantsToPlay, error != null)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, PlayStatus.Stopped)

    val nowPlaying: StateFlow<String?> =
        combine(player.streamMetadata, _station, status) { metadata, station, status ->
            nowPlayingText(metadata, station?.name, tunedIn = status == PlayStatus.Playing || status == PlayStatus.Connecting)
        }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch { _station.value = store.lastStation() }
    }

    fun play(station: Station) {
        _station.value = station
        viewModelScope.launch {
            store.setLastStation(station)
            if (!player.awaitReady()) return@launch
            player.setMediaQueue(listOf(station.toAudioItem()))
            player.play()
        }
    }

    /** Live radio has nothing to resume, so stop drops the stream and play tunes in fresh. */
    fun togglePlay() {
        if (status.value == PlayStatus.Playing || status.value == PlayStatus.Connecting) {
            viewModelScope.launch { if (player.awaitReady()) player.stop() }
        } else {
            _station.value?.let(::play)
        }
    }

    fun toggleFavorite() {
        val current = _station.value ?: return
        viewModelScope.launch { store.toggleFavorite(current) }
    }

    override fun onCleared() {
        // Disconnect without stopping: the radio keeps playing after you leave.
        player.release()
        super.onCleared()
    }
}

@InitialScreen
class HomeScreen(private val sealedActivity: SealedLightActivity) :
    LightScreen<Unit, HomeViewModel>(sealedActivity) {

    override val viewModelClass = HomeViewModel::class.java
    override fun createViewModel() =
        HomeViewModel(DefaultLightAudio(sealedActivity), RadioStore(lightContext.dataStore))

    private fun pickFrom(title: String, queries: List<StationQuery>) =
        navigateTo({ MenuScreen(it, title, queries) }) { station: Station? -> station?.let(viewModel::play) }

    // The SDK can report the result while its editor is still on top of the
    // back stack; navigating then gets undone when the editor closes. So keep
    // the search and open results once this screen is showing again.
    private val pendingSearch = MutableStateFlow<String?>(null)

    private fun search() = editText(title = "Search stations", text = "", singleLine = true, submitLabel = "SEARCH") { result ->
        pendingSearch.value = searchTextFrom(result)
    }

    private fun openResults(text: String) =
        navigateTo({ StationListScreen(it, StationQuery.Search(text)) }) { station: Station? ->
            station?.let(viewModel::play)
        }

    @Composable
    override fun Content() {
        val colors by LightThemeController.colors.collectAsState()
        val station by viewModel.station.collectAsState()
        val status by viewModel.status.collectAsState()
        val nowPlaying by viewModel.nowPlaying.collectAsState()
        val favorites by viewModel.favorites.collectAsState()
        val isFavorite = station?.let { s -> favorites.any { it.id == s.id } } == true
        val tunedIn = status == PlayStatus.Playing || status == PlayStatus.Connecting
        val searchText by pendingSearch.collectAsState()

        LaunchedEffect(searchText) {
            searchText?.let { text ->
                pendingSearch.value = null
                openResults(text)
            }
        }

        LightTheme(colors = colors) {
            Column(Modifier.fillMaxSize().background(LightThemeTokens.colors.background)) {
                LightTopBar(center = LightTopBarCenter.Text("Radio"))
                LightScrollView(Modifier.weight(1f).padding(horizontal = 1f.gridUnitsAsDp())) {
                    // Now playing
                    LightText(
                        text = station?.name ?: "Pick a station",
                        variant = LightTextVariant.Heading,
                        maxLines = 2,
                    )
                    nowPlaying?.let {
                        LightText(text = it, variant = LightTextVariant.Copy, maxLines = 2)
                    }
                    if (station != null) {
                        LightText(text = status.label, variant = LightTextVariant.Detail, lighten = true)
                        Row(Modifier.padding(vertical = 1f.gridUnitsAsDp())) {
                            LightIcon(
                                icon = if (tunedIn) LightIcons.STOP else LightIcons.PLAY,
                                modifier = Modifier.padding(end = 2f.gridUnitsAsDp())
                                    .lightClickable { viewModel.togglePlay() },
                            )
                            LightIcon(
                                icon = if (isFavorite) LightIcons.STAR else LightIcons.STAR_OUTLINE,
                                modifier = Modifier.lightClickable { viewModel.toggleFavorite() },
                            )
                        }
                    }

                    // Find something
                    Spacer()
                    MenuRow("Search") { search() }
                    MenuRow("Bay Area") { pickFrom("Bay Area", Menus.local) }
                    MenuRow("Genres") { pickFrom("Genres", Menus.genres) }
                    MenuRow("Decades") { pickFrom("Decades", Menus.decades) }

                    // Favorites
                    Spacer()
                    LightText(text = "Favorites", variant = LightTextVariant.Subheading)
                    if (favorites.isEmpty()) {
                        LightText(
                            text = "Tap the star while a station plays to keep it here.",
                            variant = LightTextVariant.Detail,
                            lighten = true,
                        )
                    }
                    favorites.forEach { favorite ->
                        StationRow(favorite, selected = favorite.id == station?.id) { viewModel.play(favorite) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Spacer() = Column(Modifier.padding(top = 1.5f.gridUnitsAsDp())) {}

@Composable
internal fun MenuRow(label: String, onClick: () -> Unit) {
    LightText(
        text = label,
        variant = LightTextVariant.Copy,
        modifier = Modifier.fillMaxWidth().lightClickable(onClick = onClick)
            .padding(vertical = 0.75f.gridUnitsAsDp()),
    )
}

@Composable
internal fun StationRow(station: Station, selected: Boolean = false, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().lightClickable(onClick = onClick)
            .padding(vertical = 0.75f.gridUnitsAsDp()),
    ) {
        LightText(text = station.name, variant = LightTextVariant.Copy, underline = selected, maxLines = 2)
        station.detailLine().takeIf { it.isNotEmpty() }?.let {
            LightText(text = it, variant = LightTextVariant.Detail, lighten = true, maxLines = 1)
        }
    }
}

/** The search words, or null if the user backed out or typed only spaces. */
internal fun searchTextFrom(result: LightTextEditResult): String? =
    (result as? LightTextEditResult.Submitted)?.text?.trim()?.takeIf { it.isNotEmpty() }
