package ru.lera.birdle

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import ru.lera.birdle.Mark.HIT
import ru.lera.birdle.Mark.MISS
import ru.lera.birdle.Mark.PRESENT

class GameTest {
    private fun lines(name: String) = File("src/main/assets/$name").readLines().filter { it.isNotBlank() }

    @Test fun exactWordIsAllGreen() = assertEquals(List(5) { HIT }, evaluate("птица", "птица"))

    @Test fun repeatedLetterIsMarkedOnlyAsOftenAsItOccurs() {
        // в ответе одна «а»: вторая «а» из попытки должна остаться серой
        assertEquals(listOf(PRESENT, MISS, MISS, MISS, MISS), evaluate("ааббб", "кккак"))
        assertEquals(listOf(MISS, HIT, MISS, MISS, MISS), evaluate("ааккк", "саддд"))
    }

    @Test fun keyKeepsBestMark() {
        assertEquals(HIT, keyMarks(listOf("аборт", "трава"), "трава")['а'])
    }

    @Test fun dictionaryIsBigAndValid() {
        val words = lines("words.txt").toHashSet()
        val answers = lines("answers.txt")
        assertTrue(words.size > 3500)
        assertTrue(answers.size > 1000)
        assertTrue(words.all { it.matches(Regex("[а-я]{5}")) })
        assertTrue(words.containsAll(answers))
    }

    @Test fun hintSkipsFoundAndAlreadyHintedPlaces() {
        // «палка» нашла первую и последнюю буквы слова «птица»
        assertEquals(listOf(1, 2, 3), hintCandidates(listOf("палка"), "птица", emptySet()))
        assertEquals(listOf(1, 3), hintCandidates(listOf("палка"), "птица", setOf(2)))
    }

    @Test fun statsCountStreak() {
        val s = Stats().after(true, 3).after(true, 1).after(false, 6).after(true, 3)
        assertEquals(4, s.played)
        assertEquals(3, s.wins)
        assertEquals(1, s.streak)
        assertEquals(2, s.best)
        assertEquals(2, s.byAttempt[2])
    }
}
