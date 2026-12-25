package ru.lera.birdle

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Пауза между переворотами соседних клеток и длительность одного переворота, мс. */
const val FLIP_STEP = 230L
const val FLIP_TIME = 420

class GameViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("birdle", Context.MODE_PRIVATE)
    private fun asset(name: String) = getApplication<Application>().assets.open(name).bufferedReader().readLines().filter { it.isNotBlank() }

    private val words = asset("words.txt").toHashSet()
    private val answers = asset("answers.txt")

    var answer by mutableStateOf("")
        private set
    var guesses by mutableStateOf(listOf<String>())
        private set
    var input by mutableStateOf("")
        private set
    var stats by mutableStateOf(loadStats())
        private set
    var message by mutableStateOf<String?>(null)
        private set
    /** Растёт при ошибке — текущий ряд трясётся. */
    var shake by mutableIntStateOf(0)
        private set
    /** Номер партии: сбрасывает анимации клеток. */
    var round by mutableIntStateOf(0)
        private set
    /** Сколько рядов уже раскрыто (пока клетки переворачиваются, клавиши не красим). */
    var revealed by mutableIntStateOf(0)
        private set
    var showResult by mutableStateOf(false)
    /** При самом первом запуске правила открываются сами. */
    var showRules by mutableStateOf(!prefs.getBoolean("rules_seen", false))
        private set
    /** Места букв, открытых подсказками в этой партии. */
    var hints by mutableStateOf(setOf<Int>())
        private set
    val hintsLeft get() = HINTS - hints.size

    val won get() = guesses.lastOrNull() == answer
    val over get() = won || guesses.size >= ATTEMPTS
    val revealing get() = revealed < guesses.size

    private var messageJob: Job? = null

    init {
        val saved = prefs.getString("answer", null)
        if (saved != null) {
            answer = saved
            guesses = prefs.getString("guesses", "").orEmpty().split(",").filter { it.length == LENGTH }
            revealed = guesses.size
            hints = prefs.getString("hints", "").orEmpty().split(",").mapNotNull { it.toIntOrNull() }.toSet()
        } else newGame()
    }

    fun newGame() {
        val used = prefs.getStringSet("used", emptySet()).orEmpty()
        val pool = answers.filter { it !in used }.ifEmpty { answers }
        answer = pool.random()
        guesses = emptyList()
        input = ""
        revealed = 0
        hints = emptySet()
        showResult = false
        message = null
        round++
        val newUsed = if (pool.size == answers.size) setOf(answer) else used + answer
        prefs.edit().putString("answer", answer).putString("guesses", "").putString("hints", "").putStringSet("used", newUsed).apply()
    }

    fun type(letter: Char) {
        if (over || revealing || input.length >= LENGTH) return
        input += letter
    }

    fun erase() {
        if (over || revealing) return
        input = input.dropLast(1)
    }

    fun openRules() { showRules = true }

    fun closeRules() {
        showRules = false
        prefs.edit().putBoolean("rules_seen", true).apply()
    }

    fun hint() {
        if (over || revealing) return
        if (hintsLeft <= 0) return say("Подсказки закончились")
        val place = hintCandidates(guesses, answer, hints).randomOrNull() ?: return say("Все буквы уже на местах")
        hints = hints + place
        prefs.edit().putString("hints", hints.joinToString(",")).apply()
        say("${place + 1}-я буква: ${answer[place].uppercase()}")
    }

    fun submit() {
        if (revealing) return
        if (over) { showResult = true; return }
        if (input.length < LENGTH) return reject("Нужно 5 букв")
        if (input !in words) return reject("Такого слова нет")
        if (input in guesses) return reject("Это слово уже было")

        guesses = guesses + input
        input = ""
        prefs.edit().putString("guesses", guesses.joinToString(",")).apply()
        val finished = over
        if (finished) {
            stats = stats.after(won, guesses.size)
            saveStats()
        }
        viewModelScope.launch {
            val playedRound = round
            delay(FLIP_STEP * (LENGTH - 1) + FLIP_TIME)
            if (playedRound != round) return@launch
            revealed = guesses.size
            if (finished) {
                delay(700)
                if (playedRound == round) showResult = true
            }
        }
    }

    private fun reject(text: String) {
        shake++
        say(text)
    }

    private fun say(text: String) {
        message = text
        messageJob?.cancel()
        messageJob = viewModelScope.launch {
            delay(1600)
            message = null
        }
    }

    private fun loadStats() = Stats(
        played = prefs.getInt("played", 0),
        wins = prefs.getInt("wins", 0),
        streak = prefs.getInt("streak", 0),
        best = prefs.getInt("best", 0),
        byAttempt = List(ATTEMPTS) { prefs.getInt("attempt$it", 0) },
    )

    private fun saveStats() {
        val e = prefs.edit()
            .putInt("played", stats.played).putInt("wins", stats.wins)
            .putInt("streak", stats.streak).putInt("best", stats.best)
        stats.byAttempt.forEachIndexed { i, n -> e.putInt("attempt$i", n) }
        e.apply()
    }
}
