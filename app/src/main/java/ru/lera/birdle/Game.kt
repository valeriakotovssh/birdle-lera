package ru.lera.birdle                 // "адрес" файла внутри приложения

/** Чистая логика игры, без Android: её можно проверить тестами. */

const val LENGTH = 5                   // в слове 5 букв
const val ATTEMPTS = 6                 // даётся 6 попыток
const val HINTS = 3                    // 3 подсказки на партию

// три цвета клетки: тёмный, оранжевый, зелёный
// порядок важен: чем правее, тем "сильнее" цвет
enum class Mark { MISS, PRESENT, HIT }

// делает буквы маленькими, убирает пробелы и меняет ё на е
fun normalize(word: String): String = word.trim().lowercase().replace('ё', 'е')

// ГЛАВНАЯ ФУНКЦИЯ: сравнивает попытку с ответом и возвращает цвета
fun evaluate(guess: String, answer: String): List<Mark> {
    val result = MutableList(guess.length) { Mark.MISS }  // сначала все клетки тёмные
    val left = HashMap<Char, Int>()                       // какие буквы ответа ещё не заняты

    // проход 1: ищем буквы на своих местах
    for (i in guess.indices) {
        if (guess[i] == answer[i]) result[i] = Mark.HIT   // совпала: зелёная
        else left[answer[i]] = (left[answer[i]] ?: 0) + 1 // не совпала: запоминаем букву ответа
    }

    // проход 2: ищем буквы, которые есть, но не там
    for (i in guess.indices) {
        if (result[i] == Mark.HIT) continue               // зелёные пропускаем
        val count = left[guess[i]] ?: 0                   // сколько таких букв свободно
        if (count > 0) {
            result[i] = Mark.PRESENT                      // есть: оранжевая
            left[guess[i]] = count - 1                    // эту букву уже заняли
        }
    }
    return result                                         // отдаём 5 цветов
}

// цвета клавиш на клавиатуре
fun keyMarks(guesses: List<String>, answer: String): Map<Char, Mark> {
    val keys = HashMap<Char, Mark>()                      // буква -> цвет
    for (guess in guesses) {                              // смотрим все попытки
        evaluate(guess, answer).forEachIndexed { i, mark ->
            val old = keys[guess[i]]                      // какой цвет был раньше
            if (old == null || mark > old) keys[guess[i]] = mark  // меняем только на более сильный
        }
    }
    return keys
}

// какие места можно открыть подсказкой:
// не подсказанные раньше и не угаданные игроком
fun hintCandidates(guesses: List<String>, answer: String, hinted: Set<Int>): List<Int> =
    answer.indices.filter { i -> i !in hinted && guesses.none { it[i] == answer[i] } }

// статистика игрока
data class Stats(
    val played: Int = 0,                                  // сыграно игр
    val wins: Int = 0,                                    // побед
    val streak: Int = 0,                                  // побед подряд сейчас
    val best: Int = 0,                                    // лучшая серия
    val byAttempt: List<Int> = List(ATTEMPTS) { 0 },      // сколько раз угадано с 1-й, 2-й... попытки
) {
    // процент побед (если игр не было, то 0, чтобы не делить на ноль)
    val winRate: Int get() = if (played == 0) 0 else wins * 100 / played

    // новая статистика после законченной игры
    fun after(won: Boolean, attempts: Int): Stats {
        val newStreak = if (won) streak + 1 else 0        // победа продлевает серию, проигрыш обнуляет
        return Stats(
            played = played + 1,                          // игр стало на одну больше
            wins = wins + if (won) 1 else 0,              // победу добавляем, только если выиграл
            streak = newStreak,
            best = maxOf(best, newStreak),                // рекорд: что больше
            byAttempt = byAttempt.mapIndexed { i, n -> if (won && i == attempts - 1) n + 1 else n },
        )
    }
}
