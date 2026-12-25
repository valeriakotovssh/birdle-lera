package ru.lera.birdle

/** Чистая логика игры, без Android: её можно проверить тестами. */

const val LENGTH = 5
const val ATTEMPTS = 6
const val HINTS = 3

/** Порядок важен: чем больше номер, тем «сильнее» подсветка клавиши. */
enum class Mark { MISS, PRESENT, HIT }

/** ё и е считаются одной буквой. */
fun normalize(word: String): String = word.trim().lowercase().replace('ё', 'е')

/** Сравнивает попытку с загаданным словом; повторяющиеся буквы учитываются честно. */
fun evaluate(guess: String, answer: String): List<Mark> {
    val result = MutableList(guess.length) { Mark.MISS }
    val left = HashMap<Char, Int>()
    for (i in guess.indices) {
        if (guess[i] == answer[i]) result[i] = Mark.HIT
        else left[answer[i]] = (left[answer[i]] ?: 0) + 1
    }
    for (i in guess.indices) {
        if (result[i] == Mark.HIT) continue
        val count = left[guess[i]] ?: 0
        if (count > 0) {
            result[i] = Mark.PRESENT
            left[guess[i]] = count - 1
        }
    }
    return result
}

fun keyMarks(guesses: List<String>, answer: String): Map<Char, Mark> {
    val keys = HashMap<Char, Mark>()
    for (guess in guesses) {
        evaluate(guess, answer).forEachIndexed { i, mark ->
            val old = keys[guess[i]]
            if (old == null || mark > old) keys[guess[i]] = mark
        }
    }
    return keys
}

/** Места, букву на которых игрок ещё не нашёл и не получал подсказкой. */
fun hintCandidates(guesses: List<String>, answer: String, hinted: Set<Int>): List<Int> =
    answer.indices.filter { i -> i !in hinted && guesses.none { it[i] == answer[i] } }

data class Stats(
    val played: Int = 0,
    val wins: Int = 0,
    val streak: Int = 0,
    val best: Int = 0,
    /** Сколько раз угадано с 1-й, 2-й, … попытки. */
    val byAttempt: List<Int> = List(ATTEMPTS) { 0 },
) {
    val winRate: Int get() = if (played == 0) 0 else wins * 100 / played

    fun after(won: Boolean, attempts: Int): Stats {
        val newStreak = if (won) streak + 1 else 0
        return Stats(
            played = played + 1,
            wins = wins + if (won) 1 else 0,
            streak = newStreak,
            best = maxOf(best, newStreak),
            byAttempt = byAttempt.mapIndexed { i, n -> if (won && i == attempts - 1) n + 1 else n },
        )
    }
}
