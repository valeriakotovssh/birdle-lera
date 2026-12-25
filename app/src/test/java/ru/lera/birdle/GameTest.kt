package ru.lera.birdle                        // "адрес" файла внутри приложения

import org.junit.Assert.assertEquals          // команда "проверь, что значения равны"
import org.junit.Assert.assertTrue            // команда "проверь, что это правда"
import org.junit.Test                         // пометка "это тест"
import java.io.File                           // чтобы читать файлы
import ru.lera.birdle.Mark.HIT                // зелёная клетка
import ru.lera.birdle.Mark.MISS               // тёмная клетка
import ru.lera.birdle.Mark.PRESENT            // оранжевая клетка

class GameTest {                              // набор тестов игры

    // помощник: читает файл со словами построчно и пропускает пустые строки
    private fun lines(name: String) = File("src/main/assets/$name").readLines().filter { it.isNotBlank() }

    // ТЕСТ 1: угадали слово, все 5 клеток зелёные
    @Test fun exactWordIsAllGreen() = assertEquals(List(5) { HIT }, evaluate("птица", "птица"))

    // ТЕСТ 2: повторяющиеся буквы красятся честно
    @Test fun repeatedLetterIsMarkedOnlyAsOftenAsItOccurs() {
        // в ответе одна "а": первая оранжевая, вторая тёмная
        assertEquals(listOf(PRESENT, MISS, MISS, MISS, MISS), evaluate("ааббб", "кккак"))
        // вторая "а" стоит на месте (зелёная), поэтому первая тёмная
        assertEquals(listOf(MISS, HIT, MISS, MISS, MISS), evaluate("ааккк", "саддд"))
    }

    // ТЕСТ 3: клавиша запоминает лучший цвет
    @Test fun keyKeepsBestMark() {
        // сначала "а" была оранжевой, потом зелёной: остаётся зелёная
        assertEquals(HIT, keyMarks(listOf("аборт", "трава"), "трава")['а'])
    }

    // ТЕСТ 4: словарь большой и без ошибок
    @Test fun dictionaryIsBigAndValid() {
        val words = lines("words.txt").toHashSet()      // слова, которые можно вводить
        val answers = lines("answers.txt")              // слова, которые игра загадывает
        assertTrue(words.size > 3500)                   // вводимых больше 3500
        assertTrue(answers.size > 1000)                 // загадываемых больше 1000
        assertTrue(words.all { it.matches(Regex("[а-я]{5}")) })   // все из 5 русских букв
        assertTrue(words.containsAll(answers))          // любое загаданное можно ввести
    }

    // ТЕСТ 5: подсказка не открывает то, что уже известно (места считаются с нуля)
    @Test fun hintSkipsFoundAndAlreadyHintedPlaces() {
        // "палка" нашла первую и последнюю буквы слова "птица"
        assertEquals(listOf(1, 2, 3), hintCandidates(listOf("палка"), "птица", emptySet()))
        // место 2 уже подсказывали, остаются 1 и 3
        assertEquals(listOf(1, 3), hintCandidates(listOf("палка"), "птица", setOf(2)))
    }

    // ТЕСТ 6: статистика считается правильно
    @Test fun statsCountStreak() {
        // 4 игры: победа с 3-й попытки, с 1-й, проигрыш, победа с 3-й
        val s = Stats().after(true, 3).after(true, 1).after(false, 6).after(true, 3)
        assertEquals(4, s.played)          // сыграно 4
        assertEquals(3, s.wins)            // побед 3
        assertEquals(1, s.streak)          // серия сейчас 1
        assertEquals(2, s.best)            // лучшая серия 2
        assertEquals(2, s.byAttempt[2])    // с 3-й попытки угадано дважды
    }
}
