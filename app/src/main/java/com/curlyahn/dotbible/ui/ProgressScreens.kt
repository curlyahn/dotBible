package com.curlyahn.dotbible.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.curlyahn.dotbible.DotBibleApp
import com.curlyahn.dotbible.data.Book
import com.curlyahn.dotbible.data.ChapterRef
import java.time.LocalDate

private fun doneIn(book: Book, done: Map<Int, Long>) = (1..book.chapters).count { ChapterRef(book.id, it).key in done }

/** 성경 목록: 66권, 권마다 읽은 장 수 */
@Composable
fun BooksScreen(app: DotBibleApp, back: () -> Unit, open: (Int) -> Unit) {
    val done by app.store.done.collectAsState()
    val pos by app.store.position.collectAsState()
    Scaffold(topBar = { BigTopBar("성경 목록", back) }) { pad ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            listOf(true to "구약", false to "신약").forEach { (old, label) ->
                item(span = { GridItemSpan(2) }) {
                    Text(label, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))
                }
                items(app.bible.books.filter { it.oldTestament == old }, key = { it.id }) { b ->
                    BookCard(b, doneIn(b, done), here = pos.book == b.id) { open(b.id) }
                }
            }
        }
    }
}

@Composable
private fun BookCard(book: Book, doneCount: Int, here: Boolean, onClick: () -> Unit) {
    val complete = doneCount == book.chapters
    OutlinedCard(
        onClick = onClick,
        border = if (here) BorderStroke(3.dp, MaterialTheme.colorScheme.secondary) else CardDefaults.outlinedCardBorder(),
        colors = CardDefaults.outlinedCardColors(
            containerColor = if (complete) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
        )
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(book.name, fontSize = 23.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1)
                if (complete) Icon(Icons.Default.CheckCircle, "다 읽음", tint = MaterialTheme.colorScheme.primary)
            }
            Text("$doneCount / ${book.chapters}" + if (book.id == 19) "편" else "장", fontSize = 18.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            ProgressBar(doneCount.toFloat() / book.chapters, height = 8.dp)
            if (here) Text("🔖 읽는 중", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
        }
    }
}

/** 한 권의 장 번호 표. 다 읽은 장은 색칠, 멈춘 장은 금색 테두리 */
@Composable
fun ChaptersScreen(app: DotBibleApp, bookId: Int, back: () -> Unit, open: (ChapterRef) -> Unit) {
    val done by app.store.done.collectAsState()
    val pos by app.store.position.collectAsState()
    val book = app.bible.book(bookId)
    val unit = if (bookId == 19) "편" else "장"
    Scaffold(topBar = { BigTopBar(book.name, back) }) { pad ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(76.dp),
            modifier = Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                val n = doneIn(book, done)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                    Text("${book.chapters}$unit 중 ${n}$unit 읽음", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    ProgressBar(n.toFloat() / book.chapters)
                    Text("색칠된 $unit 은 다 읽은 $unit, 금색 테두리는 지난번 멈춘 곳이에요.", fontSize = 17.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items((1..book.chapters).toList(), key = { it }) { c ->
                val ref = ChapterRef(bookId, c)
                val isDone = ref.key in done
                val here = pos.ref == ref
                val colors = if (isDone) CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary
                ) else CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                Card(
                    onClick = { open(ref) },
                    colors = colors,
                    border = if (here) BorderStroke(4.dp, MaterialTheme.colorScheme.secondary) else null,
                    modifier = Modifier.height(76.dp)
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("$c", fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

/** 진도표: 전체, 구약/신약, 기간별, 권별 */
@Composable
fun ProgressScreen(app: DotBibleApp, back: () -> Unit, openBook: (Int) -> Unit) {
    val done by app.store.done.collectAsState()
    val rounds by app.store.rounds.collectAsState()
    var askReset by remember { mutableStateOf(false) }
    val total = app.bible.totalChapters
    val oldTotal = app.bible.oldChapters
    val oldDone = done.keys.count { it / 1000 <= 39 }
    val newDone = done.size - oldDone
    val today = LocalDate.now().toEpochDay()
    val monthStart = LocalDate.now().withDayOfMonth(1).toEpochDay()

    Scaffold(topBar = { BigTopBar("진도표", back) }) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                // 몇 독: '처음부터 다시 읽기'로 넘긴 횟수 + 지금 다 읽은 상태면 1
                val complete = done.size == total
                val finished = rounds + if (complete) 1 else 0
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("성경 통독", fontSize = 21.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            Text(
                                if (complete) "성경을 ${finished}번째 다 읽으셨어요 🎉" else "지금 ${finished + 1}독째 읽는 중",
                                fontSize = 20.sp, color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Text("${finished}독", fontSize = 48.sp, fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                }
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("이번 통독 진도", fontSize = 21.sp)
                        Text(percent(done.size, total), fontSize = 44.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        ProgressBar(done.size.toFloat() / total, height = 20.dp)
                        Text("${total}장 중 ${done.size}장 · 남은 ${total - done.size}장", fontSize = 20.sp)
                    }
                }
            }
            item {
                Card {
                    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        PartRow("구약", oldDone, oldTotal)
                        PartRow("신약", newDone, total - oldTotal)
                        HorizontalDivider()
                        Row {
                            Stat("오늘", done.values.count { it == today }, Modifier.weight(1f))
                            Stat("최근 7일", done.values.count { it > today - 7 }, Modifier.weight(1f))
                            Stat("이번 달", done.values.count { it >= monthStart }, Modifier.weight(1f))
                        }
                    }
                }
            }
            item { Text("권별 진도", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 6.dp)) }
            items(app.bible.books, key = { it.id }) { b ->
                val n = doneIn(b, done)
                Column(
                    Modifier.fillMaxWidth().clickable { openBook(b.id) }.padding(vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(b.name, fontSize = 21.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        if (n == b.chapters) Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(6.dp))
                        Text("$n / ${b.chapters}", fontSize = 19.sp)
                    }
                    ProgressBar(n.toFloat() / b.chapters, height = 10.dp)
                }
            }
            item {
                Spacer(Modifier.height(16.dp))
                BigButton("처음부터 다시 읽기", Icons.Default.Refresh, Modifier.fillMaxWidth(), filled = false) { askReset = true }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (askReset) {
        val complete = done.size == total
        AlertDialog(
            onDismissRequest = { askReset = false },
            title = { Text("처음부터 다시 읽기", fontSize = 24.sp) },
            text = {
                Text(
                    (if (complete) "성경을 모두 읽으셨어요! ${rounds + 1}독으로 기록하고 " else "아직 다 읽지 않은 장이 있어요. ") +
                        "진도표를 비우고 창세기 1장부터 다시 시작할까요?",
                    fontSize = 20.sp
                )
            },
            confirmButton = {
                TextButton(onClick = { askReset = false; app.player.pause(); app.store.startNewRound(complete) }) {
                    Text("다시 시작", fontSize = 20.sp)
                }
            },
            dismissButton = { TextButton(onClick = { askReset = false }) { Text("취소", fontSize = 20.sp) } }
        )
    }
}

@Composable
private fun PartRow(label: String, n: Int, total: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row {
            Text(label, fontSize = 21.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("$n / ${total}장 (${percent(n, total)})", fontSize = 19.sp)
        }
        ProgressBar(n.toFloat() / total)
    }
}

@Composable
private fun Stat(label: String, n: Int, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("${n}장", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text(label, fontSize = 17.sp)
    }
}
