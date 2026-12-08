package com.curlyahn.dotbible.ui

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.curlyahn.dotbible.DotBibleApp
import com.curlyahn.dotbible.data.DeckSummary
import com.curlyahn.dotbible.data.Memory
import com.curlyahn.dotbible.data.VerseCard
import com.curlyahn.dotbible.play.VoiceRecorder
import com.curlyahn.dotbible.play.playRecording
import com.curlyahn.dotbible.ui.theme.Spring
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.random.Random

/*
 * 말씀 암송 화면들 (닷버스 기능을 닷바이블에 합침, 개역개정만)
 * 암송 홈 → 세트 → 반복 연습 / 구절 추가
 */

@Composable
fun VerseHomeScreen(app: DotBibleApp, back: () -> Unit, openDeck: (String) -> Unit, addCard: () -> Unit) {
    val data by app.memory.data.collectAsState()
    val now = remember { System.currentTimeMillis() }
    val due = remember(data) { app.memory.dueCards(now, data).size }
    val summaries = remember(data) { app.memory.summaries(data) }

    Scaffold(topBar = { BigTopBar("말씀 암송", back) }) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                BigButton("구절 추가", Icons.Default.Add, Modifier.fillMaxWidth(), height = 64.dp, fontSize = 22, onClick = addCard)
            }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().clickable(enabled = due > 0) { openDeck(Memory.DUE) },
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = Spring.Peach, contentColor = Spring.PeachInk)
                ) {
                    Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.DateRange, null, Modifier.size(30.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(if (due > 0) "오늘 복습할 구절 ${due}개" else "오늘 복습할 구절이 없어요",
                            fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            items(summaries, key = { it.deck.id }) { DeckItem(it) { openDeck(it.deck.id) } }
        }
    }
}

@Composable
private fun DeckItem(s: DeckSummary, onClick: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.5.dp, Spring.Line)
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(s.deck.name, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Spring.CoralText)
            if (s.deck.description.isNotBlank())
                Text(s.deck.description, fontSize = 17.sp, lineHeight = 25.sp, color = Spring.Muted)
            ProgressBar(if (s.cardCount == 0) 0f else s.masteredCount.toFloat() / s.cardCount, height = 12.dp)
            Text("${s.cardCount}구절 · 다 외움 ${s.masteredCount}", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun VerseDeckScreen(app: DotBibleApp, deckId: String, back: () -> Unit, practice: (Long) -> Unit, addCard: () -> Unit) {
    val data by app.memory.data.collectAsState()
    val isDue = deckId == Memory.DUE
    val now = remember { System.currentTimeMillis() }
    val deck = data.decks.firstOrNull { it.id == deckId }
    val cards = remember(data) { if (isDue) app.memory.dueCards(now, data) else app.memory.cards(deckId, data) }
    var toDelete by remember { mutableStateOf<VerseCard?>(null) }

    Scaffold(topBar = { BigTopBar(if (isDue) "오늘 복습" else deck?.name ?: "", back) }) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!isDue && deck?.builtin == false) item {
                BigButton("이 세트에 구절 추가", Icons.Default.Add, Modifier.fillMaxWidth(), filled = false, height = 60.dp, fontSize = 20, onClick = addCard)
            }
            if (cards.isEmpty()) item { CenterText(if (isDue) "복습할 구절이 없어요" else "아직 구절이 없어요") }
            items(cards, key = { it.id }) { c ->
                CardItem(app, c, data.progress[c.id], onClick = { practice(c.id) },
                    onDelete = if (c.builtin) null else ({ toDelete = c }))
            }
        }
    }

    toDelete?.let { c ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("구절 지우기", fontSize = 24.sp) },
            text = { Text("${app.memory.label(c)} 카드를 지울까요? 암송 기록과 녹음도 함께 지워져요.", fontSize = 20.sp) },
            confirmButton = { TextButton(onClick = { app.memory.deleteCard(c.id); toDelete = null }) { Text("지우기", fontSize = 20.sp) } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("그대로 두기", fontSize = 20.sp) } }
        )
    }
}

@Composable
private fun CardItem(app: DotBibleApp, c: VerseCard, p: com.curlyahn.dotbible.data.VerseProgress?, onClick: () -> Unit, onDelete: (() -> Unit)?) {
    val label = remember(c) { app.memory.label(c) }
    val text = remember(c) { app.memory.text(c) }
    Card(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.5.dp, if (p?.mastered == true) Spring.MintInk else Spring.Line)
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(label, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Spring.CoralText)
                    if (p?.mastered == true) {
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Default.CheckCircle, "다 외움", tint = Spring.MintInk, modifier = Modifier.size(24.dp))
                    }
                }
                val sub = listOf(c.label, c.topic).filter { it.isNotBlank() }.joinToString(" · ")
                if (sub.isNotBlank()) Text(sub, fontSize = 16.sp, color = Spring.Muted)
                Text(text, fontSize = 19.sp, lineHeight = 28.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (p != null && p.totalReps > 0)
                    Text("모두 ${p.totalReps}번 · 복습 ${p.reviewStep}단계", fontSize = 16.sp, color = Spring.Muted)
            }
            if (onDelete != null) IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Delete, "지우기", tint = Spring.Muted)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VerseAddScreen(app: DotBibleApp, initialDeckId: String, back: () -> Unit, added: (Long) -> Unit) {
    val data by app.memory.data.collectAsState()
    val decks = data.decks.filter { !it.builtin }.sortedBy { it.sortOrder }
    var input by remember { mutableStateOf("") }
    var topic by remember { mutableStateOf("") }
    var deckId by remember { mutableStateOf(initialDeckId.takeIf { id -> decks.any { it.id == id } } ?: Memory.MY_DECK) }
    var error by remember { mutableStateOf<String?>(null) }
    var newDeck by remember { mutableStateOf(false) }
    val preview = remember(input) { app.memory.parse(input)?.let { app.memory.preview(it) }?.takeIf { it.second.isNotBlank() } }

    Scaffold(topBar = { BigTopBar("구절 추가", back) }) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            OutlinedTextField(
                value = input, onValueChange = { input = it; error = null },
                label = { Text("구절", fontSize = 18.sp) },
                placeholder = { Text("예: 요 3:16, 롬 8:28-30, 시편 23편", fontSize = 18.sp) },
                singleLine = true,
                textStyle = LocalTextStyle.current.copy(fontSize = 24.sp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth()
            )
            when {
                preview != null -> Card(
                    Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.5.dp, Spring.Line)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(preview.first, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Spring.CoralText)
                        Spacer(Modifier.height(6.dp))
                        Text(preview.second, fontSize = 21.sp, lineHeight = 32.sp)
                    }
                }
                input.isNotBlank() -> Text("구절을 알아보지 못했어요. 예: 요 3:16", fontSize = 18.sp, color = Spring.Muted)
            }
            OutlinedTextField(
                value = topic, onValueChange = { topic = it },
                label = { Text("주제 (안 써도 돼요)", fontSize = 18.sp) }, singleLine = true,
                textStyle = LocalTextStyle.current.copy(fontSize = 20.sp), modifier = Modifier.fillMaxWidth()
            )
            Text("넣을 세트", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                decks.forEach { d ->
                    FilterChip(selected = d.id == deckId, onClick = { deckId = d.id },
                        label = { Text(d.name, fontSize = 18.sp) }, modifier = Modifier.height(48.dp))
                }
                AssistChip(onClick = { newDeck = true }, label = { Text("+ 새 세트", fontSize = 18.sp) }, modifier = Modifier.height(48.dp))
            }
            error?.let { Text(it, fontSize = 18.sp, color = MaterialTheme.colorScheme.error) }
            BigButton("추가하고 바로 외우기", Icons.Default.Check, Modifier.fillMaxWidth(), height = 68.dp) {
                if (preview == null) { error = "구절을 먼저 정확히 써 주세요."; return@BigButton }
                when (val r = app.memory.addCard(input, deckId, topic.trim())) {
                    is Memory.AddResult.Added -> added(r.cardId)
                    Memory.AddResult.NotUnderstood -> error = "구절을 알아보지 못했어요. 예: 요 3:16"
                    Memory.AddResult.NoSuchVerse -> error = "성경에 없는 장·절이에요."
                    Memory.AddResult.Duplicate -> error = "이 세트에 이미 있는 구절이에요."
                }
            }
        }
    }

    if (newDeck) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { newDeck = false },
            title = { Text("새 세트", fontSize = 24.sp) },
            text = {
                OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true,
                    placeholder = { Text("예: 다락방 암송") }, textStyle = LocalTextStyle.current.copy(fontSize = 20.sp))
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = { deckId = app.memory.createDeck(name.trim()); newDeck = false }) {
                    Text("만들기", fontSize = 20.sp)
                }
            },
            dismissButton = { TextButton(onClick = { newDeck = false }) { Text("닫기", fontSize = 20.sp) } }
        )
    }
}

enum class PracticeMode(val label: String) { READ("읽기"), LISTEN("듣기"), HIDE("가리기") }

/** 가리기 정도: 자동은 반복할수록 늘어나고(첫 회부터 일부 가림), 나머지는 고정 */
enum class HideLevel(val label: String) {
    AUTO("자동"), THIRD("1/3"), TWO_THIRDS("2/3"), ALL("전부");

    fun ratio(count: Int, target: Int): Float = when (this) {
        AUTO -> if (target <= 1) 1f else (0.2f + 0.8f * count / (target - 1)).coerceIn(0.2f, 1f)
        THIRD -> 1f / 3
        TWO_THIRDS -> 2f / 3
        ALL -> 1f
    }
}

@Composable
fun VersePracticeScreen(app: DotBibleApp, cardId: Long, back: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val card = remember(cardId) { app.memory.card(cardId) }
    if (card == null) { LaunchedEffect(Unit) { back() }; return }
    val label = remember(card) { app.memory.label(card) }
    val text = remember(card) { app.memory.text(card) }
    val font by app.store.fontSize.collectAsState()
    val voiceSaved by app.store.voice.collectAsState()

    var mode by remember { mutableStateOf(PracticeMode.READ) }
    var target by remember { mutableIntStateOf(10) }
    var count by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var peek by remember { mutableStateOf(false) }
    var hideLevel by remember { mutableStateOf(HideLevel.AUTO) }
    var rate by remember { mutableFloatStateOf(voiceSaved.rate) }
    var mine by remember { mutableStateOf(false) }
    var recVersion by remember { mutableIntStateOf(0) }
    var showRecorder by remember { mutableStateOf(false) }
    val recFile = remember(cardId) { Memory.recordingFile(context, cardId) }
    val hasRecording = remember(recVersion) { recFile.exists() && recFile.length() > 0 }
    LaunchedEffect(hasRecording) { if (!hasRecording) mine = false }

    fun save() { if (!finished && count > 0) app.memory.finish(cardId, target, count) }
    fun increment() {
        if (finished) return
        count += 1
        if (count >= target) { finished = true; playing = false; app.memory.finish(cardId, target, count) }
    }

    // 연습 중에는 화면이 꺼지지 않게, 나가면 한 만큼은 기록
    val activity = context as? Activity
    DisposableEffect(Unit) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            app.player.speaker().stop()
        }
    }
    val leave = { save(); back() }
    androidx.activity.compose.BackHandler { leave() }

    // 듣기: 정한 횟수까지 계속 읽어 줌
    LaunchedEffect(playing) {
        if (!playing) return@LaunchedEffect
        app.player.pause()   // 성경 듣기 중이었다면 멈춤
        val speaker = app.player.speaker()
        while (playing && !finished) {
            val ok = if (mine && hasRecording) playRecording(recFile, rate.coerceIn(0.5f, 2f))
                     else speaker.speak(text, voiceSaved.copy(rate = rate))
            if (!ok) { playing = false; break }
            increment()
            if (!finished) delay(1500)
        }
    }

    fun restart() { app.player.speaker().stop(); save(); playing = false; count = 0; finished = false; peek = false }

    Scaffold(topBar = {
        BigTopBar(label, leave) {
            TextButton(onClick = { app.store.setFontSize(font - 2f) }) { Text("가-", fontSize = 22.sp, fontWeight = FontWeight.Bold) }
            TextButton(onClick = { app.store.setFontSize(font + 2f) }) { Text("가+", fontSize = 26.sp, fontWeight = FontWeight.Bold) }
        }
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val sub = listOf(card.label, card.topic).filter { it.isNotBlank() }.joinToString(" · ")
            if (sub.isNotBlank()) Text(sub, fontSize = 17.sp, color = Spring.Muted)

            if (count == 0 && !playing) {
                ChoiceRow(PracticeMode.entries.map { it to it.label }, mode) { mode = it }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("반복", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    IconButton(onClick = { target = (target - 1).coerceAtLeast(1) }, modifier = Modifier.size(48.dp)) { Icon(Icons.Default.Remove, "줄이기") }
                    Text("$target", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                    IconButton(onClick = { target = (target + 1).coerceAtMost(999) }, modifier = Modifier.size(48.dp)) { Icon(Icons.Default.Add, "늘리기") }
                    listOf(5, 10, 30).forEach { n -> TextButton(onClick = { target = n }) { Text("$n", fontSize = 20.sp) } }
                }
            }
            if (mode == PracticeMode.HIDE && !finished)
                ChoiceRow(HideLevel.entries.map { it to it.label }, hideLevel) { hideLevel = it }
            if (mode == PracticeMode.LISTEN && !playing && !finished) {
                ChoiceRow(listOf(false to "기계 음성", true to if (hasRecording) "내 녹음" else "내 녹음(없음)"), mine) {
                    if (!it || hasRecording) mine = it else showRecorder = true
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("속도", fontSize = 18.sp)
                    Slider(value = rate, onValueChange = { rate = it }, valueRange = 0.5f..1.5f, modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
                    Text("${(rate * 10).roundToInt() / 10f}배", fontSize = 18.sp)
                    TextButton(onClick = { showRecorder = true }) {
                        Icon(Icons.Default.Mic, null); Text(if (hasRecording) "다시 녹음" else "녹음", fontSize = 18.sp)
                    }
                }
            }

            ProgressBar(count / target.toFloat(), height = 12.dp)
            Text("$count / $target", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.align(Alignment.CenterHorizontally))

            val hiding = mode == PracticeMode.HIDE && !peek && !finished
            val shown = if (hiding) hideWords(text, hideLevel.ratio(count, target), cardId, Spring.CoralText) else AnnotatedString(text)
            Box(
                Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp)
                    .verticalScroll(rememberScrollState())
                    .pointerInput(mode) {
                        if (mode == PracticeMode.HIDE) detectTapGestures(onPress = { peek = true; tryAwaitRelease(); peek = false })
                    }
            ) {
                Text(shown, fontSize = font.sp, lineHeight = (font * 1.55f).sp, style = TextStyle(lineBreak = LineBreak.Simple))
            }
            if (mode == PracticeMode.HIDE && !finished)
                Text(if (peek) "손을 떼면 다시 가려져요" else "본문을 누르고 있으면 다 보여요", fontSize = 16.sp,
                    color = Spring.Muted, modifier = Modifier.align(Alignment.CenterHorizontally))

            Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { restart() }, modifier = Modifier.height(68.dp), shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(2.dp, Spring.Line)) { Icon(Icons.Default.Replay, "처음부터", Modifier.size(30.dp)) }
                when {
                    finished -> BigButton("다 했어요! 목록으로", Icons.Default.Check, Modifier.weight(1f), height = 68.dp,
                        container = Spring.Mint, contentColor = Spring.MintInk, onClick = back)
                    mode == PracticeMode.LISTEN -> BigButton(if (playing) "멈춤" else "듣기 시작",
                        if (playing) Icons.Default.Stop else Icons.Default.PlayArrow, Modifier.weight(1f), height = 68.dp) {
                        if (playing) { playing = false; app.player.speaker().stop() } else playing = true
                    }
                    else -> BigButton(if (mode == PracticeMode.HIDE) "외웠어요 +1" else "읽었어요 +1", null, Modifier.weight(1f), height = 68.dp) {
                        peek = false; increment()
                    }
                }
            }
        }
    }

    if (showRecorder) RecordDialog(label, text, recFile, hasRecording,
        onChanged = { recVersion++ },
        onDismiss = { showRecorder = false; recVersion++; if (recFile.exists() && recFile.length() > 0) mine = true })
}

/** 단어를 가림: 첫 글자만 남기고 나머지는 ○ ("하나님이" → "하○○○"). 같은 카드는 늘 같은 순서로 가려짐 */
fun hideWords(text: String, ratio: Float, seed: Long, hiddenColor: Color): AnnotatedString {
    val words = text.split(' ')
    val hideN = (words.size * ratio.coerceIn(0f, 1f)).roundToInt().coerceAtMost(words.size)
    val hidden = words.indices.shuffled(Random(seed)).take(hideN).toSet()
    return buildAnnotatedString {
        words.forEachIndexed { i, w ->
            if (i > 0) append(' ')
            if (i in hidden && w.isNotEmpty()) {
                append(w.first())
                withStyle(SpanStyle(color = hiddenColor, fontWeight = FontWeight.Bold)) { append("○".repeat((w.length - 1).coerceAtLeast(1))) }
            } else append(w)
        }
    }
}

@Composable
private fun RecordDialog(ref: String, text: String, file: java.io.File, hasRecording: Boolean, onChanged: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val recorder = remember { VoiceRecorder(context) }
    var recording by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(hasRecording) }
    var seconds by remember { mutableIntStateOf(0) }
    var playJob by remember { mutableStateOf<Job?>(null) }
    var playingBack by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun startRecording() {
        playJob?.cancel()
        runCatching { recorder.start(file) }
            .onSuccess { recording = true; seconds = 0; message = null }
            .onFailure { message = "녹음을 시작하지 못했어요." }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startRecording() else message = "마이크를 쓸 수 있게 허용해야 녹음할 수 있어요."
    }
    fun stopRecording() {
        val ok = recorder.stop(save = true)
        recording = false
        if (ok) { saved = true; onChanged() } else message = "녹음이 너무 짧아요. 다시 해 주세요."
    }
    LaunchedEffect(recording) { while (recording) { delay(1000); seconds++ } }
    DisposableEffect(Unit) { onDispose { recorder.stop(save = false); playJob?.cancel() } }

    AlertDialog(
        onDismissRequest = { if (!recording) onDismiss() },
        title = { Text("내 목소리로 녹음", fontSize = 24.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("녹음을 누르고 아래 구절을 읽어 주세요. 듣기에서 이 녹음을 정한 횟수만큼 들려드려요.", fontSize = 17.sp, lineHeight = 25.sp)
                Column(Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState())) {
                    Text(ref, fontWeight = FontWeight.Bold, color = Spring.CoralText, fontSize = 18.sp)
                    Text(text, fontSize = 20.sp, lineHeight = 30.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (recording) {
                        Button(onClick = { stopRecording() }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) {
                            Icon(Icons.Default.Stop, null); Spacer(Modifier.width(6.dp)); Text("멈춤", fontSize = 18.sp)
                        }
                        Text("녹음 중 %d:%02d".format(seconds / 60, seconds % 60), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                    } else {
                        Button(onClick = {
                            val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                            if (ok) startRecording() else permission.launch(Manifest.permission.RECORD_AUDIO)
                        }) { Icon(Icons.Default.FiberManualRecord, null); Spacer(Modifier.width(6.dp)); Text(if (saved) "다시 녹음" else "녹음 시작", fontSize = 18.sp) }
                        if (saved) {
                            IconButton(onClick = {
                                if (playingBack) { playJob?.cancel(); playingBack = false }
                                else { playingBack = true; playJob = scope.launch { playRecording(file, 1f); playingBack = false } }
                            }) { Icon(if (playingBack) Icons.Default.Stop else Icons.Default.PlayArrow, "들어보기") }
                            IconButton(onClick = { playJob?.cancel(); file.delete(); saved = false; onChanged() }) { Icon(Icons.Default.Delete, "녹음 지우기") }
                        }
                    }
                }
                message?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 17.sp) }
            }
        },
        confirmButton = { TextButton(enabled = !recording, onClick = onDismiss) { Text("완료", fontSize = 20.sp) } }
    )
}
