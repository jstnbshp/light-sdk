package com.lighttrivia

import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TriviaTest {
    private fun q(id: String, level: String = "easy") = Question(id, level, "Question $id?", listOf("right", "a", "b", "c"))
    private val bank = QuestionBank(
        mapOf(
            "Big" to (1..100).map { q("big$it", if (it % 2 == 0) "easy" else "hard") },
            "Small" to (1..5).map { q("small$it") },
            "Art" to (1..5).map { q("art$it") },
        ),
    )
    private val shipped = parseBank(File("src/main/assets/questions.json").readText())

    @Test fun neverRepeatsUntilEverythingIsAnswered() {
        val answered = mutableSetOf<String>()
        while (true) {
            val round = bank.dealRound(answered, category = null, level = Level.Any)
            if (round.isEmpty()) break
            round.forEach { assertTrue("repeated ${it.question.id}", answered.add(it.question.id)) }
        }
        assertEquals(110, answered.size)
    }

    @Test fun mixedRoundSpreadsAcrossCategories() {
        val counts = bank.dealRound(emptySet(), null, Level.Any, Random(1)).groupingBy { it.category }.eachCount()
        assertEquals(setOf("Big", "Small", "Art"), counts.keys)
        assertTrue(counts.values.all { it in 3..4 })
    }

    @Test fun respectsCategoryAndLevel() {
        val round = bank.dealRound(emptySet(), "Big", Level.Hard)
        assertEquals(ROUND_SIZE, round.size)
        assertTrue(round.all { it.category == "Big" && it.question.level == "hard" })
        assertTrue(bank.dealRound(emptySet(), "Small", Level.Hard).isEmpty())
    }

    @Test fun shufflesOptionsAndTracksTheRightOne() {
        val round = bank.dealRound(emptySet(), "Big", Level.Any, Random(2))
        assertTrue(round.all { it.options[it.correctIndex] == "right" })
        assertTrue(round.map { it.correctIndex }.toSet().size > 1)
    }

    @Test fun onlyFirstPickCounts() {
        val round = Round(bank.dealRound(emptySet(), "Small", Level.Any))
        assertEquals(round, round.next()) // can't skip ahead
        val right = round.card!!.correctIndex
        val wrong = (right + 1) % 4
        assertEquals(1, round.pick(right).pick(wrong).score)
        assertEquals(0, round.pick(wrong).pick(right).score)
        assertEquals(round, round.pick(9))
        assertTrue((1..5).fold(round) { r, _ -> r.pick(0).next() }.finished)
    }

    @Test fun statsAndVerdict() {
        assertNull(statsLine(Progress()))
        assertEquals("66% right · best round 8/10", statsLine(Progress(right = 2, total = 3, best = 8)))
        assertEquals("Perfect round!", verdict(10, 10))
        assertEquals("Tough round.", verdict(1, 10))
    }

    @Test fun shippedQuestionsAreSound() {
        val all = shipped.categories.values.flatten()
        assertTrue("only ${all.size} questions", all.size > 3000)
        assertEquals(all.size, all.map { it.id }.toSet().size)
        assertEquals(all.size, all.map { it.text.lowercase().filter(Char::isLetterOrDigit) }.toSet().size)
        all.forEach {
            assertEquals(it.text, 4, it.answers.toSet().size)
            assertTrue(it.text, it.level in setOf("easy", "medium", "hard"))
            assertTrue(it.text, it.answers.none(String::isBlank) && it.text.isNotBlank())
        }
    }
}
