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

/**
 * 큰 글씨로 한 장을 보여 줍니다.
 * - 읽어주는 동안에는 지금 읽는 절을 노랗게 칠하고 그 자리로 화면을 따라 내립니다.
 * - 멈춰 있을 때는 지난번 멈춘 절에 '여기서 멈추셨어요' 표시가 붙습니다.
 */
@Composable
fun ReaderScreen(app: DotBibleApp, initial: ChapterRef, back: () -> Unit, home: () -> Unit) {
    val state by app.player.state.collectAsState()
    val pos by app.store.position.collectAsState()
    val done by app.store.done.collectAsState()
    val font by app.store.fontSize.collectAsState()

    var ref by remember { mutableStateOf(initial) }
    // 읽어주는 중에는 읽는 장을 따라감
    LaunchedEffect(state.playing, state.ref) {
        val playing = state.ref
        if (state.playing && playing != null) ref = playing
    }
    val verses = remember(ref) { app.bible.verses(ref.book, ref.chapter) }
    val list = rememberLazyListState()
    var askVerse by remember { mutableStateOf<Int?>(null) }

    // 읽는 동안 화면이 꺼지지 않게
    val view = LocalView.current
    DisposableEffect(Unit) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }

    // 장을 열면 멈춘 절(또는 읽는 절)로 이동. 목록의 0번은 장 제목
    LaunchedEffect(ref) {
        val target = when {
            state.playing && state.ref == ref -> state.verse
            pos.ref == ref -> pos.verse
            else -> 0
        }
        val idx = verses.indexOfFirst { it.number == target }
        list.scrollToItem(idx.coerceAtLeast(0)) // idx+1 이 해당 절, idx 는 바로 앞
    }
    // 읽어주는 절을 따라 화면 이동 (바로 앞 절이 조금 보이게)
    LaunchedEffect(state.verse, state.playing) {
        if (state.playing && state.ref == ref && state.verse > 0) {
            val idx = verses.indexOfFirst { it.number == state.verse }
            if (idx >= 0) list.animateScrollToItem(idx) // idx+1 이 해당 절, idx 는 바로 앞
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
            ReaderControls(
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
        }
    ) { pad ->
        LazyColumn(
            state = list,
            modifier = Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
        ) {
            item(key = "title") {
                Text(
                    app.bible.title(ref),
                    fontSize = (font + 6).sp, fontWeight = FontWeight.Bold,
                    color = Spring.CoralText,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            }
            itemsIndexed(verses, key = { _, v -> v.number }) { _, v ->
                val now = state.playing && state.ref == ref && state.verse == v.number
                val stoppedHere = !state.playing && app.store.hasPosition && pos.ref == ref && pos.verse == v.number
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
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (now) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.background)
                            .clickable { askVerse = v.number }
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Text(
                            "${v.number}",
                            fontSize = (font * 0.65f).sp, fontWeight = FontWeight.Bold,
                            color = Spring.CoralText,
                            modifier = Modifier.width((font * 1.6f).dp).padding(top = 4.dp)
                        )
                        Text(v.text, fontSize = font.sp, lineHeight = (font * 1.55f).sp, modifier = Modifier.weight(1f))
                    }
                }
            }
            item(key = "end") {
                ChapterEnd(
                    isDone = ref.key in done,
                    hasNext = app.bible.next(ref) != null,
                    onDone = {
                        app.store.markDone(ref)
                        // 이어서 읽을 곳을 다음 장으로 (지금 이 장에서 멈춰 있었을 때만)
                        val next = app.bible.next(ref)
                        if (next != null && pos.ref == ref && !state.playing) app.store.savePosition(next.book, next.chapter, 1)
                        if (next != null && !state.playing) ref = next
                    },
                    onUndo = { app.store.unmarkDone(ref) },
                    onNext = { if (state.playing) app.player.nextChapter() else app.bible.next(ref)?.let { ref = it } },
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
private fun ReaderControls(playing: Boolean, onPrev: () -> Unit, onNext: () -> Unit, onPlay: () -> Unit) {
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
            FilledIconButton(onClick = onPlay, modifier = Modifier.size(84.dp), shape = CircleShape) {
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
