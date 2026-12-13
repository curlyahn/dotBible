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
import androidx.compose.material.icons.filled.Search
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
import com.curlyahn.dotbible.data.Liturgy
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.foundation.shape.RoundedCornerShape
import com.curlyahn.dotbible.ui.theme.Spring
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.TabRow
import androidx.compose.material3.Tab
import androidx.compose.runtime.saveable.rememberSaveable
import java.time.LocalDate

private fun doneIn(book: Book, done: Map<Int, Long>) = (1..book.chapters).count { ChapterRef(book.id, it).key in done }

/** 성경책: 구약·신약 탭에서 권을 골라 찾고 읽기 (진도 표시 없음) */
@Composable
fun BooksScreen(app: DotBibleApp, back: () -> Unit, open: (Int) -> Unit, search: () -> Unit = {}) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Scaffold(topBar = {
        BigTopBar("성경책", back) {
            IconButton(onClick = search, modifier = Modifier.size(56.dp)) {
                Icon(Icons.Default.Search, "성경 검색", tint = Spring.CoralText, modifier = Modifier.size(32.dp))
            }
        }
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            TabRow(selectedTabIndex = tab, containerColor = MaterialTheme.colorScheme.background, contentColor = Spring.CoralText) {
                listOf("구약", "신약", "예배문").forEachIndexed { i, label ->
                    Tab(selected = tab == i, onClick = { tab = i }, modifier = Modifier.height(60.dp)) {
                        Text(label, fontSize = 22.sp, fontWeight = if (tab == i) FontWeight.ExtraBold else FontWeight.Medium,
                            color = if (tab == i) Spring.CoralText else Spring.Muted)
                    }
                }
            }
            if (tab == 2) {
                LiturgyTab(app)
                return@Column
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(app.bible.books.filter { it.oldTestament == (tab == 0) }, key = { it.id }) { b ->
                    OutlinedCard(
                        onClick = { open(b.id) },
                        border = BorderStroke(1.5.dp, Spring.Line),
                        colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                        modifier = Modifier.height(68.dp)
                    ) {
                        Box(Modifier.fillMaxSize().padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                            FitText(b.name, 23.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

/** 예배문 탭: 주기도문·사도신경 (개역개정) 큰 글씨 */
@Composable
private fun LiturgyTab(app: DotBibleApp) {
    val font by app.store.fontSize.collectAsState()
    val texts = remember { Liturgy.all(app.bible) }
    val prayer = texts[0]
    // 글자 사이에 보이지 않는 줄바꿈 자리(\u200B)를 넣어, 낱말 중간에서도 줄이 바뀌게 → 오른쪽 빈칸 없이 자연스럽게
    val prayerText = remember { prayer.lines.joinToString(" ").toList().joinToString("\u200B") }
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // 주기도문이 (출처 줄 빼고) 한 화면에 다 들어오도록 글씨를 필요한 만큼 줄임
        val widthPx = with(density) { (maxWidth - 32.dp - 28.dp - 4.dp).roundToPx() }
        val budgetPx = with(density) { (maxHeight - 32.dp - 28.dp - 64.dp).roundToPx() }
        val prayerFont = remember(font, widthPx, budgetPx) {
            var f = font
            while (f > 14f) {
                val h = measurer.measure(
                    prayerText,
                    style = TextStyle(fontSize = f.sp, lineHeight = (f * 1.5f).sp),
                    constraints = Constraints(maxWidth = widthPx.coerceAtLeast(1))
                ).size.height
                if (h <= budgetPx) break
                f -= 1f
            }
            f
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            LiturgyCard(prayer.title, prayer.source) {
                Text(prayerText, fontSize = prayerFont.sp, lineHeight = (prayerFont * 1.5f).sp)
            }
            val creed = texts[1]
            LiturgyCard(creed.title, creed.source) {
                // 주기도문과 같은 방식(한 문단, 글자 단위 줄바꿈), 같은 글씨 크기
                val creedText = remember { creed.lines.joinToString(" ").toList().joinToString("\u200B") }
                Text(creedText, fontSize = prayerFont.sp, lineHeight = (prayerFont * 1.5f).sp)
            }
            Text("개역개정", fontSize = 15.sp, color = Spring.Muted, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.End)
        }
    }
}

@Composable
private fun LiturgyCard(title: String, source: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.5.dp, Spring.Line)
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = Spring.CoralText,
                modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            HorizontalDivider(color = Spring.Blush, thickness = 2.dp)
            content()
            if (source.isNotBlank()) Text(source, fontSize = 15.sp, color = Spring.Muted,
                modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.End)
        }
    }
}

/** 한 권의 장 번호 표. 다 읽은 장은 색칠, 멈춘 장은 금색 테두리 */
@Composable
fun ChaptersScreen(app: DotBibleApp, bookId: Int, back: () -> Unit, open: (ChapterRef) -> Unit, bookMode: Boolean = false) {
    // bookMode(성경책에서 연 경우): 진도 표시 없이 장 번호만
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
            if (!bookMode) item(span = { GridItemSpan(maxLineSpan) }) {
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
                val isDone = !bookMode && ref.key in done
                val here = !bookMode && pos.ref == ref
                val colors = if (isDone) CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary
                ) else if (bookMode) CardDefaults.cardColors(containerColor = Color.White, contentColor = Spring.Ink)
                else CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                Card(
                    onClick = { open(ref) },
                    colors = colors,
                    border = if (here) BorderStroke(4.dp, MaterialTheme.colorScheme.secondary)
                        else if (bookMode) BorderStroke(1.5.dp, Spring.Line) else null,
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
