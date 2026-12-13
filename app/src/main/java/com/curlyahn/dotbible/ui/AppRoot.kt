package com.curlyahn.dotbible.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import com.curlyahn.dotbible.ui.theme.Spring
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.curlyahn.dotbible.DotBibleApp
import com.curlyahn.dotbible.data.ChapterRef

sealed interface Screen {
    data object Home : Screen
    data object Books : Screen
    data class Chapters(val book: Int, val bookMode: Boolean = false) : Screen
    data class Reader(val ref: ChapterRef, val bookMode: Boolean = false, val verse: Int = 0) : Screen
    data object BibleSearch : Screen
    data object Progress : Screen
    data object Settings : Screen
    data object Help : Screen
    data object Hymns : Screen
    data class Hymn(val no: Int) : Screen
    data object Verses : Screen
    data class VerseDeck(val deckId: String) : Screen
    data class VerseAdd(val deckId: String = "") : Screen
    data class VersePractice(val cardId: Long) : Screen
}

@Composable
fun AppRoot(app: DotBibleApp) {
    val stack = remember { mutableStateListOf<Screen>(Screen.Home) }
    fun go(s: Screen) { stack.add(s) }
    fun back() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    fun home() { while (stack.size > 1) stack.removeAt(stack.lastIndex) }
    BackHandler(enabled = stack.size > 1) { back() }

    when (val s = stack.last()) {
        Screen.Home -> HomeScreen(app, ::go)
        Screen.Books -> BooksScreen(app, back = ::back, open = { go(Screen.Chapters(it, bookMode = true)) }, search = { go(Screen.BibleSearch) })
        Screen.BibleSearch -> BibleSearchScreen(app, back = ::back,
            openVerse = { ref, v -> go(Screen.Reader(ref, bookMode = true, verse = v)) },
            openBook = { go(Screen.Chapters(it, bookMode = true)) })
        is Screen.Chapters -> ChaptersScreen(app, s.book, back = ::back, open = { go(Screen.Reader(it, s.bookMode)) }, bookMode = s.bookMode)
        is Screen.Reader -> ReaderScreen(app, s.ref, back = ::back, home = ::home, bookMode = s.bookMode, startVerse = s.verse)
        Screen.Progress -> ProgressScreen(app, back = ::back, openBook = { go(Screen.Chapters(it)) })
        Screen.Settings -> SettingsScreen(app, back = ::back, help = { go(Screen.Help) })
        Screen.Help -> HelpScreen(app, back = ::back)
        Screen.Hymns -> HymnsScreen(app, back = ::back, open = { go(Screen.Hymn(it)) })
        is Screen.Hymn -> HymnScreen(app, s.no, back = ::back)
        Screen.Verses -> VerseHomeScreen(app, back = ::back, openDeck = { go(Screen.VerseDeck(it)) }, addCard = { go(Screen.VerseAdd()) })
        is Screen.VerseDeck -> VerseDeckScreen(app, s.deckId, back = ::back,
            practice = { go(Screen.VersePractice(it)) }, addCard = { go(Screen.VerseAdd(s.deckId)) })
        is Screen.VerseAdd -> VerseAddScreen(app, s.deckId, back = ::back, added = { back(); go(Screen.VersePractice(it)) })
        is Screen.VersePractice -> VersePracticeScreen(app, s.cardId, back = ::back)
    }
}

/** 뒤로 버튼이 큰 상단 바 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BigTopBar(title: String, back: (() -> Unit)?, actions: @Composable RowScope.() -> Unit = {}) {
    TopAppBar(
        title = { FitText(title, 26.sp, fontWeight = FontWeight.Bold) },
        navigationIcon = {
            if (back != null) IconButton(onClick = back, modifier = Modifier.size(56.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "뒤로", modifier = Modifier.size(32.dp))
            }
        },
        actions = actions
    )
}

/** 어르신이 누르기 쉬운 큰 버튼 */
@Composable
fun BigButton(
    text: String,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    filled: Boolean = true,
    height: Dp = 72.dp,
    fontSize: Int = 22,
    container: Color? = null,     // 채운 버튼 바탕색 (없으면 코랄)
    contentColor: Color? = null,
    onClick: () -> Unit
) {
    val content: @Composable RowScope.() -> Unit = {
        if (icon != null) {
            Icon(icon, null, modifier = Modifier.size((fontSize + 6).dp))
            Spacer(Modifier.width(8.dp))
        }
        FitText(text, fontSize.sp, fontWeight = FontWeight.Bold)
    }
    if (filled) {
        Button(onClick = onClick, modifier = modifier.heightIn(min = height), shape = RoundedCornerShape(20.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = container ?: MaterialTheme.colorScheme.primary,
                contentColor = contentColor ?: MaterialTheme.colorScheme.onPrimary
            ),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = if (container == null) 3.dp else 0.dp),
            contentPadding = ButtonPad, content = content)
    } else {
        OutlinedButton(onClick = onClick, modifier = modifier.heightIn(min = height), shape = RoundedCornerShape(20.dp),
            border = BorderStroke(2.dp, contentColor ?: Spring.Line),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = contentColor ?: Spring.CoralText),
            contentPadding = ButtonPad, content = content)
    }
}

@Composable
fun ProgressBar(fraction: Float, modifier: Modifier = Modifier, height: Dp = 14.dp) {
    LinearProgressIndicator(
        progress = { fraction.coerceIn(0f, 1f) },
        modifier = modifier.fillMaxWidth().height(height),
        color = MaterialTheme.colorScheme.primary,
        trackColor = Spring.Blush,
        drawStopIndicator = {},
        gapSize = 0.dp
    )
}

@Composable
fun CenterText(text: String) {
    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

fun percent(n: Int, total: Int): String {
    if (total == 0) return "0%"
    val p = n * 100.0 / total
    return if (p > 0 && p < 1) String.format("%.1f%%", p) else "${p.toInt()}%"
}

private val ButtonPad = PaddingValues(horizontal = 12.dp, vertical = 8.dp)

/**
 * 한 줄 글자. 칸보다 길면 글자 크기를 조금씩 줄여서 끝까지 다 보이게 합니다.
 * (휴대폰마다 화면 폭과 시스템 글자 크기가 달라도 '성경 목…'처럼 잘리지 않도록)
 */
@Composable
fun FitText(
    text: String,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight? = null,
    color: Color = Color.Unspecified,
    minFontSize: TextUnit = 12.sp
) {
    var size by remember(text, fontSize) { mutableStateOf(fontSize) }
    var ready by remember(text, fontSize) { mutableStateOf(false) }
    Text(
        text,
        fontSize = size,
        fontWeight = fontWeight,
        color = color,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        modifier = modifier.drawWithContent { if (ready) drawContent() },
        onTextLayout = { r ->
            if (r.didOverflowWidth && size.value > minFontSize.value) size = (size.value * 0.9f).sp
            else ready = true
        }
    )
}

/** 고르는 네모 버튼들을 한 줄에 같은 폭으로. 글자가 길면 FitText 가 줄여 줌 */
@Composable
fun <T> ChoiceRow(options: List<Pair<T, String>>, selected: T?, modifier: Modifier = Modifier, onPick: (T) -> Unit) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { (value, label) ->
            val on = value == selected
            OutlinedButton(
                onClick = { onPick(value) },
                modifier = Modifier.weight(1f).height(56.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(if (on) 2.dp else 1.5.dp, if (on) Spring.Gold else Spring.Line),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (on) Spring.Highlight else Color.White,
                    contentColor = if (on) Spring.HighlightInk else Spring.Ink
                ),
                contentPadding = PaddingValues(horizontal = 4.dp)
            ) {
                FitText(label, 18.sp, fontWeight = if (on) FontWeight.ExtraBold else FontWeight.Medium)
            }
        }
    }
}
