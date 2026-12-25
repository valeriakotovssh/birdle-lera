package ru.lera.birdle

// Весь внешний вид игры. Правил здесь нет, только рисование и нажатия
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

// ───────── Цвета и шрифт ─────────
// Цвета
private val Dark = Color(0xFF2B2523)
private val Panel = Color(0xFF3A322F)
private val Line = Color(0xFF5A4E48)
private val Cream = Color(0xFFFFDCBF)
private val Green = Color(0xFF1F7A45)
private val Amber = Color(0xFFDB8E2B)
private val Gone = Color(0xFF1C1816)
private val Red = Color(0xFFC8321F)
private val Ink = Color(0xFF3A2A22)

// Шрифт Nunito разной толщины
@OptIn(ExperimentalTextApi::class)
private fun nunito(w: Int) = Font(R.font.nunito, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

private val Nunito = FontFamily(nunito(600), nunito(700), nunito(800), nunito(900))

// Общая тема приложения
@Composable
fun BirdleTheme(content: @Composable () -> Unit) {
    val base = Typography()
    MaterialTheme(
        colorScheme = darkColorScheme(background = Dark, surface = Panel, onBackground = Cream, onSurface = Cream),
        typography = base.copy(bodyLarge = base.bodyLarge.copy(fontFamily = Nunito)),
        content = content,
    )
}

// Помощник: быстро задать стиль текста
private fun text(size: Int, weight: Int = 800, color: Color = Cream) =
    TextStyle(fontFamily = Nunito, fontSize = size.sp, fontWeight = FontWeight(weight), color = color)

// Цвет клетки по результату проверки
private fun markColor(mark: Mark) = when (mark) {
    Mark.HIT -> Green
    Mark.PRESENT -> Amber
    Mark.MISS -> Gone
}

// ───────── Экран ─────────
// ГЛАВНЫЙ ЭКРАН
@Composable
fun GameScreen(game: GameViewModel) {
    var showStats by remember { mutableStateOf(false) }
    val keys = keyMarks(game.guesses.take(game.revealed), game.answer)

    Box(Modifier.fillMaxSize().background(Dark)) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Header(onStats = { showStats = true }, onRules = game::openRules, onNew = game::newGame)
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Board(game)
                // Всплывающее сообщение
                androidx.compose.animation.AnimatedVisibility(
                    game.message != null,
                    Modifier.align(Alignment.TopCenter),
                    enter = fadeIn() + scaleIn(initialScale = 0.8f),
                    exit = fadeOut() + scaleOut(targetScale = 0.8f),
                ) {
                    Box(Modifier.clip(CircleShape).background(Cream).padding(horizontal = 22.dp, vertical = 10.dp)) {
                        Text(game.message.orEmpty(), style = text(16, color = Ink))
                    }
                }
            }
            // Кнопки под полем и клавиатура
            if (game.over && !game.showResult && !game.revealing) {
                BigButton("Новое слово", Modifier.padding(bottom = 10.dp), game::newGame)
            }
            if (!game.over) HintButton(game.hintsLeft, game::hint)
            Keyboard(keys, game::type, game::erase, game::submit)
            Spacer(Modifier.height(10.dp))
        }

        // Окна поверх экрана: итог, правила, статистика
        AnimatedVisibility(game.showResult, enter = fadeIn(), exit = fadeOut()) { ResultOverlay(game) }
        AnimatedVisibility(game.showRules, enter = fadeIn(), exit = fadeOut()) { RulesOverlay(game::closeRules) }
        AnimatedVisibility(showStats, enter = fadeIn(), exit = fadeOut()) {
            Overlay(onDismiss = { showStats = false }) {
                Text("Статистика", style = text(24, 900, Ink))
                StatsBlock(game.stats)
                Spacer(Modifier.height(18.dp))
                BigButton("Закрыть", onClick = { showStats = false })
            }
        }
    }
}

// Шапка: статистика, правила, название, новая игра
@Composable
private fun Header(onStats: () -> Unit, onRules: () -> Unit, onNew: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        RoundButton(onStats) {
            Canvas(Modifier.size(20.dp)) {
                val w = size.width / 5
                listOf(0.55f, 1f, 0.75f).forEachIndexed { i, h ->
                    drawRoundRect(Cream, Offset(i * w * 2, size.height * (1 - h)), Size(w, size.height * h), androidx.compose.ui.geometry.CornerRadius(w / 2))
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        RoundButton(onRules) { Text("?", style = text(22, 900)) }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Bird(Modifier.size(34.dp), happy = false)
            Spacer(Modifier.width(6.dp))
            Text("Birdle", style = text(27, 900), maxLines = 1, softWrap = false)
        }
        Spacer(Modifier.width(52.dp)) // место под вторую кнопку слева, чтобы название было по центру
        RoundButton(onNew) { Icon(Icons.Filled.Refresh, "Новая игра", tint = Cream) }
    }
}

// Круглая кнопка
@Composable
private fun RoundButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(Modifier.size(44.dp).clip(CircleShape).background(Panel).clickable(onClick = onClick), contentAlignment = Alignment.Center) { content() }
}

// Большая зелёная кнопка
@Composable
private fun BigButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(52.dp).clip(CircleShape).background(Green).clickable(onClick = onClick).padding(horizontal = 36.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = text(17, color = Color.White), maxLines = 1) }
}

// ───────── Поле ─────────
// Игровое поле: 6 рядов по 5 клеток
@Composable
private fun Board(game: GameViewModel) {
    val shake = remember { Animatable(0f) }
    // Тряска ряда при ошибке
    LaunchedEffect(game.shake) {
        if (game.shake == 0) return@LaunchedEffect
        shake.snapTo(1f)
        shake.animateTo(0f, tween(450, easing = LinearEasing))
    }
    BoxWithConstraints(contentAlignment = Alignment.Center) {
        val gap = 7.dp
        // Размер клетки подбирается под экран
        val tile = min((maxWidth - gap * 6) / LENGTH, (maxHeight - gap * (ATTEMPTS + 1)) / ATTEMPTS)
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            repeat(ATTEMPTS) { row ->
                val word = game.guesses.getOrNull(row)
                val current = row == game.guesses.size && !game.over
                val marks = word?.let { evaluate(it, game.answer) }
                val offset = if (current) sin(shake.value * 6 * PI.toFloat()) * shake.value * 14f else 0f
                Row(Modifier.graphicsLayer { translationX = offset * density }, horizontalArrangement = Arrangement.spacedBy(gap)) {
                    repeat(LENGTH) { col ->
                        val letter = word?.get(col) ?: if (current) game.input.getOrNull(col) else null
                        key(game.round, row, col) {
                            val ghost = if (current && col in game.hints) game.answer[col] else null
                            Tile(letter, marks?.get(col), tile, col, instantly = row < game.revealed, ghost = ghost)
                        }
                    }
                }
            }
        }
    }
}

// Одна клетка
@Composable
private fun Tile(letter: Char?, mark: Mark?, size: Dp, column: Int, instantly: Boolean, ghost: Char? = null) {
    // 0 — лицом, 1 — перевёрнута и покрашена
    val flip = remember { Animatable(if (mark != null && instantly) 1f else 0f) }
    // Переворот с задержкой: клетки открываются по очереди
    LaunchedEffect(mark) {
        if (mark != null && flip.value < 1f) {
            delay(column * FLIP_STEP)
            flip.animateTo(1f, tween(FLIP_TIME, easing = LinearEasing))
        }
    }
    val pop = remember { Animatable(1f) }
    // Клетка подпрыгивает, когда вводят букву
    LaunchedEffect(letter) {
        if (letter != null && mark == null) {
            pop.snapTo(1.14f)
            pop.animateTo(1f, tween(130))
        }
    }
    val colored = mark != null && flip.value >= 0.5f
    val shape = RoundedCornerShape(size * 0.22f)
    Box(
        Modifier
            .size(size)
            .graphicsLayer {
                rotationX = if (flip.value < 0.5f) flip.value * 180f else (1f - flip.value) * 180f
                scaleX = pop.value
                scaleY = pop.value
                cameraDistance = 12f * density
            }
            .clip(shape)
            .background(if (colored) markColor(mark!!) else Panel)
            .border(2.dp, if (colored) Color.Transparent else if (letter != null) Cream else if (ghost != null) Green else Line, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (letter == null && ghost != null) {
            // подсказка: бледная буква на своём месте, пока сюда ничего не введено
            Text(ghost.uppercase(), style = text(1, 900, Color(0x995FCB8A)).copy(fontSize = (size.value * 0.48f).sp))
        }
        if (letter != null) {
            Text(
                letter.uppercase(),
                style = text(1, 900, if (colored && mark == Mark.MISS) Color(0xFF8C7F77) else Color.White)
                    .copy(fontSize = (size.value * 0.48f).sp),
            )
        }
    }
}

// Кнопка подсказки с лампочкой
@Composable
private fun HintButton(left: Int, onClick: () -> Unit) {
    Row(
        Modifier.padding(bottom = 10.dp).height(40.dp).clip(CircleShape).background(Panel).clickable(onClick = onClick).padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // лампочка
        Canvas(Modifier.size(18.dp)) {
            val u = size.minDimension / 18f
            val color = if (left > 0) Amber else Line
            drawCircle(color, 6f * u, Offset(9f * u, 7f * u))
            drawRoundRect(color, Offset(6f * u, 11f * u), Size(6f * u, 6f * u), androidx.compose.ui.geometry.CornerRadius(2f * u))
        }
        Spacer(Modifier.width(8.dp))
        Text("Подсказка: $left", style = text(15, color = if (left > 0) Cream else Color(0xFF8C7F77)), maxLines = 1)
    }
}

// ───────── Клавиатура ─────────
// Три ряда русских букв
private val ROWS = listOf("йцукенгшщзхъ", "фывапролджэ", "ячсмитьбю")

// Клавиатура
@Composable
private fun Keyboard(marks: Map<Char, Mark>, onLetter: (Char) -> Unit, onErase: () -> Unit, onEnter: () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        ROWS.forEachIndexed { index, row ->
            Row(Modifier.fillMaxWidth().padding(horizontal = if (index == 1) 12.dp else 0.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (index == 2) {
                    Key(Modifier.weight(1.5f), Green, onEnter) { Icon(Icons.Filled.Check, "Проверить", tint = Color.White) }
                }
                row.forEach { letter ->
                    val mark = marks[letter]
                    Key(Modifier.weight(1f), mark?.let(::markColor) ?: Cream, { onLetter(letter) }) {
                        val color = when (mark) {
                            null -> Ink
                            Mark.MISS -> Color(0xFF6E625C)
                            else -> Color.White
                        }
                        Text(letter.uppercase(), style = text(18, color = color), maxLines = 1)
                    }
                }
                if (index == 2) {
                    Key(Modifier.weight(1.5f), Line, onErase) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Стереть", tint = Color.White) }
                }
            }
        }
    }
}

// Одна клавиша: сжимается и вибрирует при нажатии
@Composable
private fun Key(modifier: Modifier, color: Color, onClick: () -> Unit, content: @Composable () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    Box(
        modifier
            .height(54.dp)
            .graphicsLayer { val s = if (pressed) 0.9f else 1f; scaleX = s; scaleY = s }
            .clip(RoundedCornerShape(9.dp))
            .background(color)
            .clickable(source, null) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) { content() }
}

// ───────── Правила ─────────
// Пример для окна с правилами
private const val EXAMPLE_ANSWER = "птица"
private const val EXAMPLE_GUESS = "точка"

// Правила на трёх страницах
@Composable
private fun RulesOverlay(onClose: () -> Unit) {
    var page by remember { mutableStateOf(0) }
    Overlay(onDismiss = onClose) {
        Text(listOf("Как играть", "Что значат цвета", "Если застрянешь")[page], style = text(24, 900, Ink), maxLines = 1)
        Column(Modifier.fillMaxWidth().height(290.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            when (page) {
                0 -> GoalPage()
                1 -> ColorsPage()
                else -> HintsPage()
            }
        }
        Row(Modifier.padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(3) { i ->
                Box(Modifier.size(if (i == page) 24.dp else 10.dp, 10.dp).clip(CircleShape).background(if (i == page) Green else Color(0xFFD8B79C)).clickable { page = i })
            }
        }
        BigButton(if (page < 2) "Дальше" else "Играть!") { if (page < 2) page++ else onClose() }
    }
}

// Текст объяснения
@Composable
private fun Explain(value: String, color: Color = Ink) {
    Text(value, style = text(16, 700, color).copy(textAlign = TextAlign.Center, lineHeight = 23.sp))
}

// Страница 1: цель игры
@Composable
private fun GoalPage() {
    Box(Modifier.size(112.dp).clip(CircleShape).background(Dark), contentAlignment = Alignment.Center) {
        Bird(Modifier.size(88.dp), happy = true)
    }
    Spacer(Modifier.height(20.dp))
    Explain("Угадай слово из 5 букв\nза 6 попыток.")
    Spacer(Modifier.height(12.dp))
    Explain("Напиши любое существительное\nи нажми зелёную галочку.")
}

// Страница 2: цвета, клетки можно нажимать
@Composable
private fun ColorsPage() {
    val marks = evaluate(EXAMPLE_GUESS, EXAMPLE_ANSWER)
    var picked by remember { mutableStateOf<Int?>(null) }
    Explain("Загадано слово ПТИЦА,\nа ты пишешь:")
    Spacer(Modifier.height(16.dp))
    BoxWithConstraints {
        val tile = min((maxWidth - 24.dp) / LENGTH, 52.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            EXAMPLE_GUESS.forEachIndexed { i, letter ->
                Box(Modifier.clickable(remember { MutableInteractionSource() }, null) { picked = i }) {
                    Tile(letter, marks[i], tile, i, instantly = false)
                }
            }
        }
    }
    Box(Modifier.fillMaxWidth().height(110.dp), contentAlignment = Alignment.Center) {
        val i = picked
        if (i == null) Explain("Нажми на любую клетку 👆", Color(0xFF7A6558))
        else {
            val letter = EXAMPLE_GUESS[i].uppercase()
            when (marks[i]) {
                Mark.HIT -> Explain("Зелёная: буква $letter есть\nи стоит на своём месте.", Green)
                Mark.PRESENT -> Explain("Оранжевая: буква $letter есть,\nно в другом месте.", Color(0xFFA9650F))
                Mark.MISS -> Explain("Тёмная: буквы $letter\nв слове нет.")
            }
        }
    }
}

// Страница 3: подсказки
@Composable
private fun HintsPage() {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        "пти".forEachIndexed { i, c -> Tile(c, if (i < 2) Mark.HIT else null, 52.dp, i, instantly = false) }
    }
    Spacer(Modifier.height(20.dp))
    Explain("Кнопка «Подсказка» открывает\nодну букву на её месте.\nПодсказок три на партию.")
    Spacer(Modifier.height(12.dp))
    Explain("Буквы на клавиатуре тоже\nкрасятся, а «Ё» — это «Е».")
}

// ───────── Итог и статистика ─────────
// Затемнение и карточка по центру
@Composable
private fun Overlay(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color(0xC0100C0B))
            .clickable(remember { MutableInteractionSource() }, null, onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.padding(24.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Cream)
                .clickable(remember { MutableInteractionSource() }, null) {}
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) { content() }
    }
}

// Окно в конце игры
@Composable
private fun ResultOverlay(game: GameViewModel) {
    Box(Modifier.fillMaxSize()) {
        Overlay(onDismiss = { game.showResult = false }) {
            Box(Modifier.size(128.dp).clip(CircleShape).background(Dark), contentAlignment = Alignment.Center) {
                Bird(Modifier.size(100.dp), happy = game.won)
            }
            Spacer(Modifier.height(8.dp))
            val title = if (!game.won) "Не угадано" else
                listOf("Невероятно!", "Блестяще!", "Отлично!", "Здорово!", "Хорошо!", "Еле-еле!")[(game.guesses.size - 1).coerceIn(0, 5)]
            Text(title, style = text(28, 900, if (game.won) Green else Red))
            Spacer(Modifier.height(6.dp))
            Text("Загаданное слово", style = text(14, 600, Ink))
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                game.answer.forEach {
                    Box(Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)).background(Green), contentAlignment = Alignment.Center) {
                        Text(it.uppercase(), style = text(22, 900, Color.White))
                    }
                }
            }
            StatsBlock(game.stats)
            Spacer(Modifier.height(18.dp))
            BigButton("Ещё раз", onClick = game::newGame)
        }
        if (game.won) Confetti()
    }
}

// Цифры статистики и полоски по попыткам
@Composable
private fun StatsBlock(stats: Stats) {
    Row(Modifier.fillMaxWidth().padding(top = 16.dp)) {
        listOf(stats.played to "игр", stats.winRate to "% побед", stats.streak to "подряд", stats.best to "рекорд").forEach { (value, label) ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(value.toString(), style = text(28, 900, Ink))
                Text(label, style = text(12, 700, Color(0xFF7A6558)), maxLines = 1)
            }
        }
    }
    val max = (stats.byAttempt.maxOrNull() ?: 0).coerceAtLeast(1)
    Column(Modifier.fillMaxWidth().padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        stats.byAttempt.forEachIndexed { i, n ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${i + 1}", Modifier.width(18.dp), style = text(13, color = Ink))
                Box(Modifier.weight(1f)) {
                    Box(
                        Modifier.fillMaxWidth(0.1f + 0.9f * n / max).clip(RoundedCornerShape(6.dp))
                            .background(if (n > 0) Green else Color(0xFFB59F8E)).padding(horizontal = 8.dp),
                        contentAlignment = Alignment.CenterEnd,
                    ) { Text(n.toString(), style = text(12, color = Color.White)) }
                }
            }
        }
    }
}

// ───────── Птичка и конфетти ─────────
// Птичка, которая покачивается
@Composable
private fun Bird(modifier: Modifier, happy: Boolean) {
    val t by rememberInfiniteTransition(label = "bird").animateFloat(
        0f, 1f, infiniteRepeatable(tween(if (happy) 500 else 1600), RepeatMode.Reverse), label = "bob",
    )
    Canvas(modifier) { bird(t, happy) }
}

// Рисуем птичку из кругов, овалов и треугольников
private fun DrawScope.bird(t: Float, happy: Boolean) {
    val u = size.minDimension / 100f
    fun at(x: Float, y: Float) = Offset(x * u, (y + (t - 0.5f) * 5f) * u)
    fun triangle(color: Color, a: Offset, b: Offset, c: Offset) =
        drawPath(Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); close() }, color)

    triangle(Amber, at(24f, 56f), at(2f, 40f), at(8f, 72f))
    drawLine(Cream, at(48f, 18f), at(42f, 5f), 5f * u, StrokeCap.Round)
    drawLine(Cream, at(56f, 18f), at(60f, 6f), 5f * u, StrokeCap.Round)
    drawCircle(Cream, 36f * u, at(52f, 52f))
    rotate(if (happy) -35f * t else 0f, at(48f, 62f)) {
        drawOval(Amber, at(20f, 52f), Size(38f * u, 27f * u))
    }
    triangle(Red, at(82f, 48f), at(100f, 56f), at(82f, 64f))
    if (happy) {
        drawArc(Dark, 190f, 160f, false, at(63f, 37f), Size(14f * u, 14f * u), style = androidx.compose.ui.graphics.drawscope.Stroke(4f * u, cap = StrokeCap.Round))
    } else {
        drawCircle(Dark, 6.5f * u, at(70f, 42f))
        drawCircle(Color.White, 2.2f * u, at(72f, 40f))
    }
    drawCircle(Color(0x66C8321F), 6f * u, at(68f, 60f))
}

// Конфетти при победе
@Composable
private fun Confetti() {
    val fall = remember { Animatable(0f) }
    LaunchedEffect(Unit) { fall.animateTo(1f, tween(2600, easing = LinearEasing)) }
    val pieces = remember {
        val colors = listOf(Green, Amber, Red, Cream, Color.White)
        List(90) { Triple(Offset(Random.nextFloat(), Random.nextFloat()), colors[it % colors.size], 0.6f + Random.nextFloat()) }
    }
    Canvas(Modifier.fillMaxSize()) {
        if (fall.value >= 1f) return@Canvas
        pieces.forEach { (start, color, speed) ->
            val x = start.x * size.width + sin(fall.value * 9f + start.y * 9f) * 18.dp.toPx()
            val y = -start.y * size.height * 0.6f + fall.value * speed * size.height * 1.6f
            rotate(fall.value * 720f * speed, Offset(x, y)) {
                drawRect(color, Offset(x, y), Size(8.dp.toPx(), 5.dp.toPx() + abs(speed - 1f) * 6.dp.toPx()))
            }
        }
    }
}
