package ru.lera.birdle                          // "адрес" файла внутри приложения

// import: подключаем готовые инструменты
import android.os.Bundle                        // данные, которые Android передаёт при запуске
import androidx.activity.ComponentActivity      // основа для экрана приложения
import androidx.activity.compose.setContent     // "нарисуй на экране вот это"
import androidx.activity.viewModels             // получить хранитель состояния игры

// главный экран, с него начинается приложение
class MainActivity : ComponentActivity() {

    // подключаем GameViewModel: он не теряется, если экран пересоздаётся
    private val game: GameViewModel by viewModels()

    // эта функция запускается при открытии приложения
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)      // стандартная подготовка Android

        // рисуем игру в нашей теме (цвета и шрифт)
        setContent { BirdleTheme { GameScreen(game) } }
    }
}
