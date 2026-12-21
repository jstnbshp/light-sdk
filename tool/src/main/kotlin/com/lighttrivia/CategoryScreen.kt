package com.lighttrivia

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CategoryViewModel(private val bank: QuestionBank, private val store: TriviaStore) : LightViewModel<Unit>() {
    val progress: StateFlow<Progress?> = store.progress.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun startOver(category: String) {
        viewModelScope.launch { store.forget(bank.idsIn(category)) }
    }
}

class CategoryScreen(
    sealedActivity: SealedLightActivity,
    private val bank: QuestionBank,
    private val store: TriviaStore,
) : LightScreen<Unit, CategoryViewModel>(sealedActivity) {

    override val viewModelClass = CategoryViewModel::class.java
    override fun createViewModel() = CategoryViewModel(bank, store)

    @Composable
    override fun Content() {
        val progress by viewModel.progress.collectAsState()
        var confirming by remember { mutableStateOf<String?>(null) }

        TriviaPage("Categories", onBack = { goBack() }) {
            val current = progress ?: return@TriviaPage
            val left = remember(current) { bank.unanswered(current.answered, level = current.level).mapValues { it.value.size } }
            val leftAnyLevel = remember(current) { bank.unanswered(current.answered).keys }

            bank.categories.keys.sorted().forEach { name ->
                val count = left[name] ?: 0
                when {
                    count > 0 -> ChoiceRow(name, "$count left") {
                        navigateTo({ PlayScreen(it, bank, store, name, current.level) })
                    }
                    name in leftAnyLevel -> ChoiceRow(name, "No ${current.level.label.lowercase()} ones left") {}
                    confirming == name -> ChoiceRow(name, "Tap again to bring them all back") {
                        confirming = null
                        viewModel.startOver(name)
                    }
                    else -> ChoiceRow(name, "All answered! Tap to start over") { confirming = name }
                }
            }
        }
    }
}
