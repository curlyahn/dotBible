package com.curlyahn.dotbible.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
    data class Chapters(val book: Int) : Screen
    data class Reader(val ref: ChapterRef) : Screen
    data object Progress : Screen
    data object Settings : Screen
    data object Help : Screen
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
        Screen.Books -> BooksScreen(app, back = ::back, open = { go(Screen.Chapters(it)) })
        is Screen.Chapters -> ChaptersScreen(app, s.book, back = ::back, open = { go(Screen.Reader(it)) })
        is Screen.Reader -> ReaderScreen(app, s.ref, back = ::back, home = ::home)
        Screen.Progress -> ProgressScreen(app, back = ::back, openBook = { go(Screen.Chapters(it)) })
        Screen.Settings -> SettingsScreen(app, back = ::back, help = { go(Screen.Help) })
        Screen.Help -> HelpScreen(back = ::back)
    }
}

/** 뒤로 버튼이 큰 상단 바 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BigTopBar(title: String, back: (() -> Unit)?, actions: @Composable RowScope.() -> Unit = {}) {
    TopAppBar(
        title = { Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
    onClick: () -> Unit
) {
    val content: @Composable RowScope.() -> Unit = {
        if (icon != null) {
            Icon(icon, null, modifier = Modifier.size((fontSize + 8).dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(text, fontSize = fontSize.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    if (filled) {
        Button(onClick = onClick, modifier = modifier.heightIn(min = height), shape = MaterialTheme.shapes.large, content = content)
    } else {
        OutlinedButton(onClick = onClick, modifier = modifier.heightIn(min = height), shape = MaterialTheme.shapes.large, content = content)
    }
}

@Composable
fun ProgressBar(fraction: Float, modifier: Modifier = Modifier, height: Dp = 14.dp) {
    LinearProgressIndicator(
        progress = { fraction.coerceIn(0f, 1f) },
        modifier = modifier.fillMaxWidth().height(height),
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
