package ru.lera.birdle                              // "адрес" файла внутри приложения

// import: подключаем готовые инструменты
import android.app.Application                      // само приложение
import android.content.Context                      // доступ к возможностям телефона
import androidx.compose.runtime.getValue            // эти четыре нужны, чтобы экран
import androidx.compose.runtime.mutableIntStateOf   // сам обновлялся,
import androidx.compose.runtime.mutableStateOf      // когда меняется значение
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel          // хранитель состояния игры
import androidx.lifecycle.viewModelScope            // место для задач "с задержкой"
import kotlinx.coroutines.Job                       // одна такая задача
import kotlinx.coroutines.delay                     // пауза
import kotlinx.coroutines.launch                    // запустить задачу

const val FLIP_STEP = 230L                          // пауза между клетками, миллисекунды
const val FLIP_TIME = 420                           // сколько переворачивается одна клетка

class GameViewModel(app: Application) : AndroidViewModel(app) {
    // маленькое хранилище на телефоне: сюда сохраняется игра
    private val prefs = app.getSharedPreferences("birdle", Context.MODE_PRIVATE)
    // читает файл со словами
    private fun asset(name: String) = getApplication<Application>().assets.open(name).bufferedReader().readLines().filter { it.isNotBlank() }

    private val words = asset("words.txt").toHashSet()   // слова, которые можно вводить
    private val answers = asset("answers.txt")           // слова, которые загадываются

    // ── ЧТО СЕЙЧАС НА ЭКРАНЕ ("private set": менять можно только здесь) ──
    var answer by mutableStateOf("")                // загаданное слово
        private set
    var guesses by mutableStateOf(listOf<String>()) // уже введённые попытки
        private set
    var input by mutableStateOf("")                 // что набираешь сейчас
        private set
    var stats by mutableStateOf(loadStats())        // статистика
        private set
    var message by mutableStateOf<String?>(null)    // всплывающее сообщение
        private set
    var shake by mutableIntStateOf(0)               // растёт при ошибке, ряд трясётся
        private set
    var round by mutableIntStateOf(0)               // номер партии
        private set
    var revealed by mutableIntStateOf(0)            // сколько рядов уже перевернулось
        private set
    var showResult by mutableStateOf(false)         // показывать ли окно итога
    var showRules by mutableStateOf(!prefs.getBoolean("rules_seen", false))  // правила при первом запуске
        private set
    var hints by mutableStateOf(setOf<Int>())       // какие буквы открыты подсказкой
        private set
    val hintsLeft get() = HINTS - hints.size        // сколько подсказок осталось

    val won get() = guesses.lastOrNull() == answer               // выиграл: последняя попытка равна ответу
    val over get() = won || guesses.size >= ATTEMPTS             // конец: победа или кончились попытки
    val revealing get() = revealed < guesses.size                // клетки ещё переворачиваются

    private var messageJob: Job? = null             // таймер, который прячет сообщение

    // ── ПРИ ЗАПУСКЕ: продолжаем старую игру или начинаем новую ──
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
        val used = prefs.getStringSet("used", emptySet()).orEmpty()  // слова, что уже были
        val pool = answers.filter { it !in used }.ifEmpty { answers } // берём только новые
        answer = pool.random()                                        // загадываем случайное
        guesses = emptyList()                                         // всё очищаем
        input = ""
        revealed = 0
        hints = emptySet()
        showResult = false
        message = null
        round++
        val newUsed = if (pool.size == answers.size) setOf(answer) else used + answer
        // сохраняем новую партию
        prefs.edit().putString("answer", answer).putString("guesses", "").putString("hints", "").putStringSet("used", newUsed).apply()
    }

    // нажали букву
    fun type(letter: Char) {
        if (over || revealing || input.length >= LENGTH) return  // нельзя: конец, анимация или уже 5 букв
        input += letter
    }

    // нажали "стереть"
    fun erase() {
        if (over || revealing) return
        input = input.dropLast(1)                   // убираем последнюю букву
    }

    fun openRules() { showRules = true }            // нажали "?"

    fun closeRules() {
        showRules = false
        prefs.edit().putBoolean("rules_seen", true).apply()  // больше сами не открываются
    }

    // нажали "Подсказка"
    fun hint() {
        if (over || revealing) return
        if (hintsLeft <= 0) return say("Подсказки закончились")
        val place = hintCandidates(guesses, answer, hints).randomOrNull() ?: return say("Все буквы уже на местах")
        hints = hints + place                       // запоминаем открытое место
        prefs.edit().putString("hints", hints.joinToString(",")).apply()
        say("${place + 1}-я буква: ${answer[place].uppercase()}")  // +1, потому что счёт с нуля
    }

    // нажали галочку
    fun submit() {
        if (revealing) return
        if (over) { showResult = true; return }     // игра кончена: показываем итог
        // три проверки
        if (input.length < LENGTH) return reject("Нужно 5 букв")
        if (input !in words) return reject("Такого слова нет")
        if (input in guesses) return reject("Это слово уже было")

        guesses = guesses + input                   // попытка принята
        input = ""
        prefs.edit().putString("guesses", guesses.joinToString(",")).apply()
        val finished = over
        if (finished) {                             // конец игры: обновляем статистику
            stats = stats.after(won, guesses.size)
            saveStats()
        }
        viewModelScope.launch {
            val playedRound = round
            delay(FLIP_STEP * (LENGTH - 1) + FLIP_TIME)   // ждём, пока клетки перевернутся
            if (playedRound != round) return@launch       // уже начали новую игру
            revealed = guesses.size                       // теперь красим клавиатуру
            if (finished) {
                delay(700)
                if (playedRound == round) showResult = true  // окно с итогом
            }
        }
    }

    // ошибка: трясём ряд и пишем почему
    private fun reject(text: String) {
        shake++
        say(text)
    }

    // показать сообщение на 1,6 секунды
    private fun say(text: String) {
        message = text
        messageJob?.cancel()                        // отменяем старый таймер
        messageJob = viewModelScope.launch {
            delay(1600)
            message = null
        }
    }

    // достать статистику из памяти телефона
    private fun loadStats() = Stats(
        played = prefs.getInt("played", 0),
        wins = prefs.getInt("wins", 0),
        streak = prefs.getInt("streak", 0),
        best = prefs.getInt("best", 0),
        byAttempt = List(ATTEMPTS) { prefs.getInt("attempt$it", 0) },
    )

    // записать статистику в память
    private fun saveStats() {
        val e = prefs.edit()
            .putInt("played", stats.played).putInt("wins", stats.wins)
            .putInt("streak", stats.streak).putInt("best", stats.best)
        stats.byAttempt.forEachIndexed { i, n -> e.putInt("attempt$i", n) }
        e.apply()
    }
}
