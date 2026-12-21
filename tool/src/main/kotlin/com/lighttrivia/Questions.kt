package com.lighttrivia

import kotlin.random.Random
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

internal const val ROUND_SIZE = 10

enum class Level(val label: String) { Any("Any"), Easy("Easy"), Medium("Medium"), Hard("Hard") }

/** One question as stored in questions.json. The first answer is the right one. */
@Serializable
data class Question(val id: String, val level: String, val text: String, val answers: List<String>)

@Serializable
data class QuestionBank(val categories: Map<String, List<Question>>) {
    /** Questions not answered yet, by category. [category] null means all of them. */
    fun unanswered(answered: Set<String>, category: String? = null, level: Level = Level.Any): Map<String, List<Question>> =
        categories.filterKeys { category == null || it == category }
            .mapValues { (_, questions) ->
                questions.filter { it.id !in answered && (level == Level.Any || it.level == level.name.lowercase()) }
            }
            .filterValues { it.isNotEmpty() }

    fun idsIn(category: String?): Set<String> =
        categories.filterKeys { category == null || it == category }.values.flatten().map { it.id }.toSet()
}

private val bankJson = Json { ignoreUnknownKeys = true }

internal fun parseBank(raw: String): QuestionBank = bankJson.decodeFromString(QuestionBank.serializer(), raw)

/** A question ready to show: its options shuffled, and where the right one landed. */
data class Card(val category: String, val question: Question, val options: List<String>, val correctIndex: Int)

/**
 * Deals up to [size] questions that haven't been answered. A mixed round takes
 * turns between categories, so the big ones (video games) don't crowd out the rest.
 */
internal fun QuestionBank.dealRound(
    answered: Set<String>,
    category: String?,
    level: Level,
    random: Random = Random.Default,
    size: Int = ROUND_SIZE,
): List<Card> {
    val piles = unanswered(answered, category, level)
        .map { (name, questions) -> name to ArrayDeque(questions.shuffled(random)) }
        .shuffled(random)
    val round = mutableListOf<Card>()
    while (round.size < size && piles.any { it.second.isNotEmpty() }) {
        for ((name, pile) in piles) {
            if (round.size == size) break
            val question = pile.removeFirstOrNull() ?: continue
            val options = question.answers.shuffled(random)
            round += Card(name, question, options, options.indexOf(question.answers.first()))
        }
    }
    return round
}
