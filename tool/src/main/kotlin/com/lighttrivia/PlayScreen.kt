package com.lighttrivia

import android.view.KeyEvent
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
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.lifecycle.viewModelScope
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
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
import com.thelightphone.sdk.ui.lightClickable
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One round in progress. Pure, so the rules can be tested without a phone. */
data class Round(val cards: List<Card>, val index: Int = 0, val picked: Int? = null, val score: Int = 0) {
    val card: Card? get() = cards.getOrNull(index)
    val finished: Boolean get() = index >= cards.size

    /** Only the first pick counts. */
    fun pick(option: Int): Round {
        val current = card ?: return this
        if (picked != null || option !in current.options.indices) return this
        return copy(picked = option, score = if (option == current.correctIndex) score + 1 else score)
    }

    fun next(): Round = if (picked == null) this else copy(index = index + 1, picked = null)
}

class PlayViewModel(
    private val bank: QuestionBank,
    private val store: TriviaStore,
    private val category: String?,
    private val level: Level,
) : LightViewModel<Unit>() {
    private val _round = MutableStateFlow<Round?>(null)
    val round: StateFlow<Round?> = _round.asStateFlow()

    // Kept here too, so a new round can't deal a question whose save is still in flight.
    private val answeredNow = mutableSetOf<String>()

    init { deal() }

    fun deal() {
        viewModelScope.launch {
            val answered = store.progress.first().answered + answeredNow
            _round.value = Round(bank.dealRound(answered, category, level))
        }
    }

    fun pick(option: Int) {
        val before = _round.value ?: return
        val after = before.pick(option)
        val card = before.card
        if (after === before || card == null) return
        _round.value = after
        answeredNow += card.question.id
        save { store.recordAnswer(card.question.id, correct = option == card.correctIndex) }
    }

    fun next() {
        val after = _round.value?.next() ?: return
        if (after.finished && _round.value?.finished == false) save { store.recordRound(after.score) }
        _round.value = after
    }

    /** Leaving the screen mustn't lose the answer. */
    private fun save(block: suspend () -> Unit) {
        viewModelScope.launch { withContext(NonCancellable) { block() } }
    }

    /** Number keys pick an answer; 0 moves on. Enter goes to whatever has focus (see NEXT). */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean = when (keyCode) {
        in KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_4 -> { pick(keyCode - KeyEvent.KEYCODE_1); true }
        KeyEvent.KEYCODE_0, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_CENTER -> { next(); true }
        else -> super.onKeyDown(keyCode, event)
    }
}

class PlayScreen(
    sealedActivity: SealedLightActivity,
    private val bank: QuestionBank,
    private val store: TriviaStore,
    private val category: String?,
    private val level: Level,
) : LightScreen<Unit, PlayViewModel>(sealedActivity) {

    override val viewModelClass = PlayViewModel::class.java
    override fun createViewModel() = PlayViewModel(bank, store, category, level)

    @Composable
    override fun Content() {
        val round by viewModel.round.collectAsState()
        val current = round ?: return TriviaPage(category ?: "Quick mix", onBack = { goBack() }) {}
        val card = current.card
        when {
            current.cards.isEmpty() -> TriviaPage(category ?: "Quick mix", onBack = { goBack() }) {
                LightText(text = "You've answered every one of these.", variant = LightTextVariant.Copy)
                LightText(
                    text = "Try another difficulty, or start a finished category over from Categories.",
                    variant = LightTextVariant.Detail,
                    lighten = true,
                )
            }
            card == null -> TriviaPage(category ?: "Quick mix", onBack = { goBack() }) {
                LightText(text = "${current.score} / ${current.cards.size}", variant = LightTextVariant.Title)
                LightText(text = verdict(current.score, current.cards.size), variant = LightTextVariant.Copy)
                Gap()
                ChoiceRow("Play again", "All new questions") { viewModel.deal() }
                ChoiceRow("Done") { goBack() }
            }
            else -> QuestionPage(current, card)
        }
    }

    @Composable
    private fun QuestionPage(round: Round, card: Card) {
        val colors by LightThemeController.colors.collectAsState()
        val nextFocus = remember { FocusRequester() }
        // On a keypad, Enter presses whatever has focus, which by default is the
        // back arrow and would quit the round. Once there's an answer, aim it at NEXT.
        LaunchedEffect(round.index, round.picked) { if (round.picked != null) nextFocus.requestFocus() }

        LightTheme(colors = colors) {
            Column(Modifier.fillMaxSize().background(LightThemeTokens.colors.background)) {
                LightTopBar(
                    leftButton = LightBarButton.LightIcon(LightIcons.BACK, onClick = { goBack() }),
                    center = LightTopBarCenter.Text("${round.index + 1} of ${round.cards.size}"),
                )
                // A fresh scroll position for every question.
                key(card.question.id) {
                    LightScrollView(Modifier.weight(1f).padding(horizontal = 1f.gridUnitsAsDp())) {
                        LightText(
                            text = "${card.category} · ${card.question.level}",
                            variant = LightTextVariant.Detail,
                            lighten = true,
                        )
                        LightText(text = card.question.text, variant = LightTextVariant.Copy)
                        Gap()
                        card.options.forEachIndexed { i, option -> OptionRow(round, card, i, option) }
                    }
                }
                // Always in the same place, so moving on never needs a scroll.
                Row(
                    Modifier.fillMaxWidth()
                        .focusRequester(nextFocus)
                        .lightClickable(enabled = round.picked != null) { viewModel.next() }
                        .padding(horizontal = 1f.gridUnitsAsDp(), vertical = 1f.gridUnitsAsDp()),
                ) {
                    LightText(
                        text = when (round.picked) {
                            null -> "Pick an answer"
                            card.correctIndex -> "Correct!"
                            else -> "Not quite"
                        },
                        variant = LightTextVariant.Copy,
                        lighten = round.picked == null,
                        modifier = Modifier.weight(1f),
                    )
                    if (round.picked != null) {
                        LightText(
                            text = if (round.index + 1 == round.cards.size) "SCORE" else "NEXT",
                            variant = LightTextVariant.Copy,
                            underline = true,
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun OptionRow(round: Round, card: Card, index: Int, option: String) {
        val done = round.picked != null
        val correct = index == card.correctIndex
        LightText(
            text = "${index + 1}  $option",
            variant = LightTextVariant.Copy,
            lighten = done && !correct,
            underline = done && correct,
            strikethrough = round.picked == index && !correct,
            modifier = Modifier.fillMaxWidth()
                .lightClickable(enabled = !done) { viewModel.pick(index) }
                .padding(vertical = 0.6f.gridUnitsAsDp()),
        )
    }
}

internal fun verdict(score: Int, of: Int): String = when {
    of == 0 -> ""
    score == of -> "Perfect round!"
    score * 10 >= of * 7 -> "Nicely done."
    score * 10 >= of * 4 -> "Not bad."
    else -> "Tough round."
}
