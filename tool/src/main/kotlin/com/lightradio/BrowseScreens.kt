package com.lightradio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewModelScope
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.LightBarButton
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@Composable
private fun RadioPage(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    val colors by LightThemeController.colors.collectAsState()
    LightTheme(colors = colors) {
        Column(Modifier.fillMaxSize().background(LightThemeTokens.colors.background)) {
            LightTopBar(
                leftButton = LightBarButton.LightIcon(LightIcons.BACK, onClick = onBack),
                center = LightTopBarCenter.Text(title),
            )
            LightScrollView(Modifier.weight(1f).padding(horizontal = 1f.gridUnitsAsDp())) { content() }
        }
    }
}

/** A short fixed list of choices, e.g. genres; returns the station picked below it. */
class MenuScreen(
    sealedActivity: SealedLightActivity,
    private val title: String,
    private val queries: List<StationQuery>,
) : SimpleLightScreen<Station?>(sealedActivity) {

    @Composable
    override fun Content() = RadioPage(title, onBack = { goBack(null) }) {
        queries.forEach { query ->
            MenuRow(query.title) {
                navigateTo({ StationListScreen(it, query) }) { station: Station? ->
                    if (station != null) goBack(station)
                }
            }
        }
    }
}

class StationListViewModel(
    private val query: StationQuery,
    private val directory: StationDirectory,
) : LightViewModel<Station?>() {

    sealed interface State {
        data object Loading : State
        data class Loaded(val stations: List<Station>) : State
        data object Failed : State
    }

    private val _state = MutableStateFlow<State>(State.Loading)
    val state: StateFlow<State> = _state.asStateFlow()

    init { load() }

    fun load() {
        _state.value = State.Loading
        viewModelScope.launch {
            _state.value = runCatching { directory.find(query) }
                .fold(onSuccess = { State.Loaded(it) }, onFailure = { State.Failed })
        }
    }

    override fun onCleared() {
        directory.close()
        super.onCleared()
    }
}

/** Stations matching one query. Picking one returns it to the screen that asked. */
class StationListScreen(
    sealedActivity: SealedLightActivity,
    private val query: StationQuery,
) : LightScreen<Station?, StationListViewModel>(sealedActivity) {

    override val viewModelClass = StationListViewModel::class.java
    override fun createViewModel() = StationListViewModel(query, StationDirectory())

    @Composable
    override fun Content() {
        val state by viewModel.state.collectAsState()
        RadioPage(query.title, onBack = { goBack(null) }) {
            when (val s = state) {
                StationListViewModel.State.Loading ->
                    LightText(text = "Finding stations…", variant = LightTextVariant.Copy, lighten = true)

                StationListViewModel.State.Failed -> {
                    LightText(
                        text = "Couldn't reach the station directory.",
                        variant = LightTextVariant.Copy,
                    )
                    MenuRow("Try again") { viewModel.load() }
                }

                is StationListViewModel.State.Loaded ->
                    if (s.stations.isEmpty()) {
                        LightText(text = "No stations found.", variant = LightTextVariant.Copy, lighten = true)
                    } else {
                        s.stations.forEach { station -> StationRow(station) { goBack(station) } }
                    }
            }
        }
    }
}
