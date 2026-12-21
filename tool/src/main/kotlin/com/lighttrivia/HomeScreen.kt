package com.lighttrivia

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewModelScope
import com.thelightphone.sdk.InitialScreen
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class HomeViewModel(private val store: TriviaStore, private val readBank: () -> String) : LightViewModel<Unit>() {
    private val _bank = MutableStateFlow<QuestionBank?>(null)
    val bank: StateFlow<QuestionBank?> = _bank.asStateFlow()

    val progress: StateFlow<Progress?> =
        store.progress.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch { _bank.value = withContext(Dispatchers.Default) { parseBank(readBank()) } }
    }

    fun nextLevel() {
        val current = progress.value?.level ?: return
        val next = Level.entries[(current.ordinal + 1) % Level.entries.size]
        viewModelScope.launch { store.setLevel(next) }
    }
}

@InitialScreen
class HomeScreen(sealedActivity: SealedLightActivity) : LightScreen<Unit, HomeViewModel>(sealedActivity) {

    private val store by lazy { TriviaStore(lightContext.dataStore) }

    override val viewModelClass = HomeViewModel::class.java
    override fun createViewModel() =
        HomeViewModel(store) { lightContext.readAsset("questions.json").decodeToString() }

    @Composable
    override fun Content() {
        val bank by viewModel.bank.collectAsState()
        val progress by viewModel.progress.collectAsState()

        TriviaPage("Trivia", onBack = null) {
            val questions = bank
            val current = progress
            if (questions == null || current == null) {
                LightText(text = "Shuffling the cards…", variant = LightTextVariant.Copy, lighten = true)
                return@TriviaPage
            }
            val left = questions.unanswered(current.answered, level = current.level).values.sumOf { it.size }

            ChoiceRow("Quick mix", "$ROUND_SIZE questions from all over") {
                navigateTo({ PlayScreen(it, questions, store, category = null, level = current.level) })
            }
            ChoiceRow("Categories", "${questions.categories.size} to pick from") {
                navigateTo({ CategoryScreen(it, questions, store) })
            }
            ChoiceRow("Difficulty", current.level.label) { viewModel.nextLevel() }

            Gap()
            statsLine(current)?.let { LightText(text = it, variant = LightTextVariant.Detail) }
            LightText(text = "%,d new questions left".format(left), variant = LightTextVariant.Detail, lighten = true)
            LightText(
                text = "Questions: Open Trivia DB, CC BY-SA 4.0",
                variant = LightTextVariant.Detail,
                lighten = true,
            )
        }
    }
}
