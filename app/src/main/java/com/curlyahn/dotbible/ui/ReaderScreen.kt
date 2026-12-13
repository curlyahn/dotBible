package com.curlyahn.dotbible.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.curlyahn.dotbible.DotBibleApp
import com.curlyahn.dotbible.data.ChapterRef
import com.curlyahn.dotbible.ui.theme.Spring
import android.widget.Toast
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineBreak

/**
 * 큰 글씨로 한 장을 보여 줍니다.
 * - 읽어주는 동안에는 지금 읽는 절을 노랗게 칠하고 그 자리로 화면을 따라 내립니다.
 * - 멈춰 있을 때는 지난번 멈춘 절에 '여기서 멈추셨어요' 표시가 붙습니다.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(app: DotBibleApp, initial: ChapterRef, back: () -> Unit, home: () -> Unit, bookMode: Boolean = false, startVerse: Int = 0) {
    // bookMode = '성경책'에서 연 화면: 찾고 읽기용. 듣기와 상관없이, 절을 눌러 고르고 복사
    val state by app.player.state.collectAsState()
    val pos by app.store.position.collectAsState()
    val done by app.store.done.collectAsState()
    val font by app.store.fontSize.collectAsState()

    var ref by remember { mutableStateOf(initial) }
    // 읽어주는 중에는 읽는 장을 따라감
    LaunchedEffect(state.playing, state.ref) {
        val playing = state.ref
        if (!bookMode && state.playing && playing != null) ref = playing
    }
    val verses = remember(ref) { app.bible.verses(ref.book, ref.chapter) }
    // 성경책 보기: KRV(개역개정) / BOTH(개역개정+NIV)
    val bookView by app.store.bookView.collectAsState()
    val mode = if (bookMode && bookView == "BOTH") "BOTH" else "KRV"
    val niv = remember(ref, mode) { if (mode == "KRV") emptyList() else app.bible.verses(ref.book, ref.chapter, "NIV") }
    val nivBy = remember(niv) { niv.associateBy { it.number } }
    val shown = if (mode == "NIV") niv else verses
    val list = rememberLazyListState()
    var askVerse by remember { mutableStateOf<Int?>(null) }
    // 검색에서 연 절은 처음부터 골라 둠(회색) → 어느 절인지 바로 보이고 바로 복사 가능
    var selected by remember(ref) { mutableStateOf(if (ref == initial && startVerse > 0) setOf(startVerse) else setOf()) }
    var anchor by remember(ref) { mutableStateOf<Int?>(if (ref == initial && startVerse > 0) startVerse else null) }   // 마지막으로 누른 절 (길게 누르면 여기부터 선택)
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    fun copySelected() {
        val chosen = shown.filter { it.number in selected }
        if (chosen.isEmpty()) return
        val nums = chosen.map { it.number }
        val range = if (nums.size == 1) "${nums[0]}절"
            else if (nums.last() - nums.first() == nums.size - 1) "${nums.first()}-${nums.last()}절"
            else nums.joinToString(",") + "절"
        val body = chosen.joinToString("\n") { v ->
            when (mode) {
                "BOTH" -> "${v.number} ${v.text}" + (nivBy[v.number]?.let { "\n   ${it.text}" } ?: "")
                else -> "${v.number} ${v.text}"
            }
        }
        val label = when (mode) { "BOTH" -> "개역개정 · NIV"; "NIV" -> "NIV"; else -> "개역개정" }
        val text = "${app.bible.title(ref)} $range\n$body\n($label)"
        clipboard.setText(AnnotatedString(text))
        Toast.makeText(context, "${nums.size}절을 복사했어요", Toast.LENGTH_SHORT).show()
        selected = emptySet()
        anchor = null
    }

    // 읽는 동안 화면이 꺼지지 않게
    val view = LocalView.current
    DisposableEffect(Unit) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }

    // 장을 열면 멈춘 절(또는 읽는 절)로 이동
    LaunchedEffect(ref) {
        val target = when {
            bookMode -> if (ref == initial) startVerse else 0
            state.playing && state.ref == ref -> state.verse
            pos.ref == ref -> pos.verse
            else -> 0
        }
        val idx = verses.indexOfFirst { it.number == target }
        list.scrollToItem((idx - 1).coerceAtLeast(0)) // 바로 앞 절이 조금 보이게
    }
    // 읽어주는 절을 따라 화면 이동 (바로 앞 절이 조금 보이게)
    LaunchedEffect(state.verse, state.playing) {
        if (!bookMode && state.playing && state.ref == ref && state.verse > 0) {
            val idx = verses.indexOfFirst { it.number == state.verse }
            if (idx >= 0) list.animateScrollToItem((idx - 1).coerceAtLeast(0))
        }
    }

    Scaffold(
        topBar = {
            BigTopBar(app.bible.title(ref), back) {
                TextButton(onClick = { app.store.setFontSize(font - 2) }, modifier = Modifier.height(56.dp), contentPadding = PaddingValues(horizontal = 6.dp)) {
                    Text("가-", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = { app.store.setFontSize(font + 2) }, modifier = Modifier.height(56.dp), contentPadding = PaddingValues(horizontal = 6.dp)) {
                    Text("가+", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                }
            }
        },
        bottomBar = {
            if (bookMode) BookControls(
                view = mode,
                onPick = { app.store.setBookView(it); selected = emptySet(); anchor = null },
                onPrev = { app.bible.previous(ref)?.let { ref = it } },
                onNext = { app.bible.next(ref)?.let { ref = it } }
            ) else ReaderControls(
                playing = state.playing,
                onPrev = {
                    if (state.playing) app.player.previousChapter()
                    else app.bible.previous(ref)?.let { ref = it }
                },
                onNext = {
                    if (state.playing) app.player.nextChapter()
                    else app.bible.next(ref)?.let { ref = it }
                },
                onPlay = {
                    when {
                        state.playing -> app.player.pause()
                        pos.ref == ref -> app.player.play(ref, pos.verse)
                        else -> app.player.play(ref, 1)
                    }
                }
            )
        },
        floatingActionButton = {
            // 절을 고르면 오른쪽 아래에 떠 있는 복사 버튼
            if (bookMode && selected.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = ::copySelected,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    icon = { Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(28.dp)) },
                    text = { Text("복사 ${selected.size}", fontSize = 20.sp, fontWeight = FontWeight.Bold) }
                )
            }
        }
    ) { pad ->
        LazyColumn(
            state = list,
            modifier = Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
        ) {
            itemsIndexed(shown, key = { _, v -> v.number }) { _, v ->
                val now = !bookMode && state.playing && state.ref == ref && state.verse == v.number
                val stoppedHere = !bookMode && !state.playing && app.store.hasPosition && pos.ref == ref && pos.verse == v.number
                val picked = bookMode && v.number in selected
                Column {
                    if (stoppedHere) {
                        Text(
                            "🔖 여기서 멈추셨어요",
                            fontSize = 18.sp, fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(top = 8.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                when {
                                    now -> MaterialTheme.colorScheme.secondaryContainer
                                    picked -> PickedGray
                                    else -> MaterialTheme.colorScheme.background
                                }
                            )
                            .combinedClickable(
                                onClick = {
                                    if (bookMode) {
                                        selected = if (v.number in selected) selected - v.number else selected + v.number
                                        anchor = v.number
                                    } else askVerse = v.number
                                },
                                // 길게 누르면: 마지막으로 누른 절(없으면 1절)부터 이 절까지 모두 선택
                                onLongClick = if (bookMode) ({
                                    val from = anchor ?: 1
                                    selected = selected + (minOf(from, v.number)..maxOf(from, v.number))
                                    anchor = v.number
                                }) else null
                            )
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Column(Modifier.weight(1f)) {
                            // 절 번호 바로 뒤에 본문을 이어 써서, 둘째 줄부터는 번호 밑 공간까지 채움
                            Text(
                                buildAnnotatedString {
                                    withStyle(SpanStyle(color = Spring.CoralText, fontWeight = FontWeight.Bold, fontSize = (font * 0.7f).sp)) {
                                        append("${v.number} ")
                                    }
                                    append(fillLine(v.text))
                                },
                                fontSize = font.sp, lineHeight = (font * 1.55f).sp,
                                // 줄 끝까지 꽉 채우고 넘치는 글자만 다음 줄로
                                style = TextStyle(lineBreak = LineBreak.Simple)
                            )
                            // 개역개정+NIV: 한글 절 바로 밑에 영어 절
                            if (mode == "BOTH") nivBy[v.number]?.let { e ->
                                Text(e.text, fontSize = (font * 0.85f).sp, lineHeight = (font * 0.85f * 1.5f).sp,
                                    color = Spring.Muted, modifier = Modifier.padding(top = 4.dp))
                            }
                        }
                    }
                }
            }
            if (bookMode) item(key = "end") { Spacer(Modifier.height(40.dp)) }
            else item(key = "end") {
                ChapterEnd(
                    isDone = ref.key in done,
                    hasNext = app.bible.next(ref) != null,
                    onDone = {
                        app.store.markDone(ref)
                        // 이어서 읽을 곳을 다음 장으로 (지금 이 장에서 멈춰 있었을 때만)
                        val next = app.bible.next(ref)
                        if (!bookMode && next != null && pos.ref == ref && !state.playing) app.store.savePosition(next.book, next.chapter, 1)
                        if (next != null && (bookMode || !state.playing)) ref = next
                    },
                    onUndo = { app.store.unmarkDone(ref) },
                    onNext = { if (!bookMode && state.playing) app.player.nextChapter() else app.bible.next(ref)?.let { ref = it } },
                    onHome = home
                )
            }
        }
    }

    askVerse?.let { n ->
        AlertDialog(
            onDismissRequest = { askVerse = null },
            title = { Text("${app.bible.title(ref)} ${n}절", fontSize = 24.sp) },
            text = { Text("여기서부터 들으시겠어요?", fontSize = 21.sp) },
            confirmButton = {
                Button(onClick = { askVerse = null; app.player.play(ref, n) }, modifier = Modifier.height(56.dp)) {
                    Icon(Icons.Default.PlayArrow, null); Spacer(Modifier.width(6.dp)); Text("듣기", fontSize = 21.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { askVerse = null }, modifier = Modifier.height(56.dp)) { Text("아니요", fontSize = 21.sp) }
            }
        )
    }
}

@Composable
fun ReaderControls(
    playing: Boolean, onPrev: () -> Unit, onNext: () -> Unit, onPlay: () -> Unit,
    center: (@Composable () -> Unit)? = null
) {
    Surface(tonalElevation = 6.dp, shadowElevation = 6.dp) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            OutlinedButton(onClick = onPrev, modifier = Modifier.weight(1f).height(64.dp), contentPadding = PaddingValues(horizontal = 6.dp)) {
                Icon(Icons.Default.SkipPrevious, null, Modifier.size(26.dp)); FitText("이전 장", 19.sp)
            }
            Spacer(Modifier.width(10.dp))
            if (center != null) center() else FilledIconButton(onClick = onPlay, modifier = Modifier.size(84.dp), shape = CircleShape) {
                Icon(
                    if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                    if (playing) "잠시 멈춤" else "듣기",
                    modifier = Modifier.size(52.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            OutlinedButton(onClick = onNext, modifier = Modifier.weight(1f).height(64.dp), contentPadding = PaddingValues(horizontal = 6.dp)) {
                FitText("다음 장", 19.sp); Icon(Icons.Default.SkipNext, null, Modifier.size(26.dp))
            }
        }
    }
}

@Composable
private fun ChapterEnd(
    isDone: Boolean, hasNext: Boolean,
    onDone: () -> Unit, onUndo: () -> Unit, onNext: () -> Unit, onHome: () -> Unit
) {
    var confirmUndo by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        HorizontalDivider()
        if (isDone) {
            Row(
                Modifier.fillMaxWidth().clickable { confirmUndo = true }.padding(8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
                Spacer(Modifier.width(8.dp))
                Text("다 읽은 장이에요", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
            if (hasNext) BigButton("다음 장으로", Icons.Default.SkipNext, Modifier.fillMaxWidth(), onClick = onNext)
        } else {
            BigButton("이 장을 다 읽었어요", Icons.Default.Check, Modifier.fillMaxWidth(), onClick = onDone)
        }
        BigButton("처음 화면으로", Icons.Default.Home, Modifier.fillMaxWidth(), filled = false, onClick = onHome)
        Spacer(Modifier.height(40.dp))
    }
    if (confirmUndo) {
        AlertDialog(
            onDismissRequest = { confirmUndo = false },
            text = { Text("이 장의 '다 읽음' 표시를 지울까요?", fontSize = 21.sp) },
            confirmButton = { TextButton(onClick = { confirmUndo = false; onUndo() }) { Text("지우기", fontSize = 20.sp) } },
            dismissButton = { TextButton(onClick = { confirmUndo = false }) { Text("그대로 두기", fontSize = 20.sp) } }
        )
    }
}

/** 고른 절의 회색 음영 */
private val PickedGray = Color(0xFFE6E1DC)

/** 성경책 아래 줄: < 개역개정 | 개역개정+NIV > */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BookControls(view: String, onPick: (String) -> Unit, onPrev: () -> Unit, onNext: () -> Unit) {
    Surface(tonalElevation = 6.dp, shadowElevation = 6.dp) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 6.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ArrowButton(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "이전 장", onPrev)
            ChoiceRow(
                listOf("KRV" to "개역개정", "BOTH" to "개역개정+NIV"), view,
                modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
            ) { onPick(it) }
            ArrowButton(Icons.AutoMirrored.Filled.KeyboardArrowRight, "다음 장", onNext)
        }
    }
}

/** 글자 없는 < > 버튼. 길게 누르면(마우스를 올리면) '이전 장'·'다음 장' 안내 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArrowButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = { PlainTooltip { Text(label, fontSize = 18.sp) } },
        state = rememberTooltipState()
    ) {
        OutlinedIconButton(
            onClick = onClick, modifier = Modifier.size(56.dp),
            border = androidx.compose.foundation.BorderStroke(1.5.dp, Spring.Line)
        ) {
            Icon(icon, label, tint = Spring.CoralText, modifier = Modifier.size(36.dp))
        }
    }
}

/**
 * 안드로이드 15부터 한글은 띄어쓰기(어절) 단위로만 줄을 바꿔서 줄 끝에 빈 공간이 크게 남음.
 * 한글 글자 사이마다 보이지 않는 줄바꿈 지점(ZWSP)을 넣어 글자 단위로 줄이 채워지게 함.
 * 화면 표시용으로만 쓰고, 복사·듣기는 원문 그대로 씀.
 */
private fun fillLine(text: String): String {
    val sb = StringBuilder(text.length * 2)
    for (i in text.indices) {
        val c = text[i]
        sb.append(c)
        val next = text.getOrNull(i + 1) ?: continue
        if (c in '\uAC00'..'\uD7A3' && next in '\uAC00'..'\uD7A3') sb.append('\u200B')
    }
    return sb.toString()
}
