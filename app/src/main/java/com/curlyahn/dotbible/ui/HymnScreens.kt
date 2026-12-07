package com.curlyahn.dotbible.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.curlyahn.dotbible.DotBibleApp
import com.curlyahn.dotbible.data.Hymn
import com.curlyahn.dotbible.ui.theme.Spring
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 찬송가 찾기: 큰 숫자판으로 장 번호, 또는 제목·가사로 찾기 */
@Composable
fun HymnsScreen(app: DotBibleApp, back: () -> Unit, open: (Int) -> Unit) {
    val context = LocalContext.current
    var hymns by remember { mutableStateOf<List<Hymn>?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { hymns = withContext(Dispatchers.IO) { app.hymns.all() } }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) notice = runCatching {
            val n = app.hymns.importFrom(context, uri)
            hymns = app.hymns.all()
            "찬송가 ${n}곡을 불러왔어요."
        }.getOrElse { "불러오지 못했어요. 닷바이블 찬송가 파일(hymns.json)이 맞는지 확인해 주세요." }
    }
    fun pickFile() = importer.launch(arrayOf("application/json", "application/octet-stream", "text/plain", "*/*"))

    var number by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }

    Scaffold(topBar = {
        BigTopBar("찬송가", back) {
            if (!hymns.isNullOrEmpty()) TextButton(onClick = ::pickFile) { Text("파일", fontSize = 18.sp) }
        }
    }) { pad ->
        val list = hymns
        when {
            list == null -> CenterText("찬송가를 여는 중…")
            list.isEmpty() -> Column(
                Modifier.padding(pad).fillMaxSize().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("찬송가 가사가 아직 없어요", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = Spring.CoralText)
                Text(
                    "찬송가 파일(hymns.json)을 이 휴대폰에 받아 두고 아래 버튼을 눌러 골라 주세요. " +
                        "가사는 이 휴대폰 안에만 저장됩니다.",
                    fontSize = 19.sp, lineHeight = 29.sp
                )
                BigButton("찬송가 파일 불러오기", Icons.Default.Download, Modifier.fillMaxWidth(), onClick = ::pickFile)
            }
            else -> LazyColumn(
                Modifier.padding(pad).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // ── 장 번호 ──
                item {
                    val n = number.toIntOrNull()
                    val found = n?.let { no -> list.firstOrNull { it.no == no } }
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = Spring.Peach)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                if (number.isEmpty()) "몇 장인가요?" else "${number}장",
                                fontSize = 40.sp, fontWeight = FontWeight.ExtraBold,
                                color = if (number.isEmpty()) Spring.PeachSub else Spring.PeachInk
                            )
                            Text(
                                when {
                                    number.isEmpty() -> "숫자를 누르세요"
                                    found != null -> found.title
                                    else -> "없는 장이에요 (1~${list.last().no}장)"
                                },
                                fontSize = 20.sp, color = Spring.PeachInk, maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                item {
                    NumberPad(
                        onDigit = { d -> if (number.length < 3) number = (number + d).trimStart('0') },
                        onDelete = { number = number.dropLast(1) },
                        onGo = { number.toIntOrNull()?.let { no -> if (list.any { it.no == no }) open(no) } }
                    )
                }

                // ── 제목·가사로 찾기 ──
                item {
                    OutlinedTextField(
                        value = query, onValueChange = { query = it },
                        label = { Text("제목이나 가사로 찾기", fontSize = 17.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, null) },
                        singleLine = true,
                        textStyle = LocalTextStyle.current.copy(fontSize = 20.sp),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                }
                val results = if (query.isBlank()) emptyList() else app.hymns.search(query).take(60)
                if (query.isNotBlank() && results.isEmpty()) item { Text("찾는 찬송가가 없어요", fontSize = 19.sp) }
                items(results, key = { it.no }) { h -> HymnRow(h) { open(h.no) } }
            }
        }
    }

    notice?.let { msg ->
        AlertDialog(
            onDismissRequest = { notice = null },
            text = { Text(msg, fontSize = 20.sp) },
            confirmButton = { TextButton(onClick = { notice = null }) { Text("확인", fontSize = 20.sp) } }
        )
    }
}

@Composable
private fun HymnRow(h: Hymn, onClick: () -> Unit) {
    OutlinedCard(
        onClick = onClick,
        border = BorderStroke(1.5.dp, Spring.Line),
        colors = CardDefaults.outlinedCardColors(containerColor = Color.White)
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${h.no}", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Spring.CoralText,
                modifier = Modifier.width(60.dp))
            Column(Modifier.weight(1f)) {
                Text(h.title, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (h.category.isNotBlank()) Text(h.category, fontSize = 15.sp, color = Spring.Muted)
            }
        }
    }
}

/** 큰 숫자판 */
@Composable
private fun NumberPad(onDigit: (Char) -> Unit, onDelete: () -> Unit, onGo: () -> Unit) {
    val keys = listOf("123", "456", "789", "<0>")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        keys.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { k ->
                    val mod = Modifier.weight(1f).height(64.dp)
                    when (k) {
                        '<' -> OutlinedButton(onClick = onDelete, modifier = mod, shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.5.dp, Spring.Line)) {
                            Icon(Icons.AutoMirrored.Filled.Backspace, "지우기", tint = Spring.CoralText, modifier = Modifier.size(28.dp))
                        }
                        '>' -> Button(onClick = onGo, modifier = mod, shape = RoundedCornerShape(16.dp)) {
                            Text("보기", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        else -> OutlinedButton(
                            onClick = { onDigit(k) }, modifier = mod, shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.5.dp, Spring.Line),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White, contentColor = Spring.Ink)
                        ) { Text("$k", fontSize = 28.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }
}

/** 찬송가 한 곡: 큰 글씨 가사, 읽어주기 */
@Composable
fun HymnScreen(app: DotBibleApp, startNo: Int, back: () -> Unit) {
    var no by remember { mutableIntStateOf(startNo) }
    var all by remember { mutableStateOf<List<Hymn>>(emptyList()) }
    LaunchedEffect(Unit) { all = withContext(Dispatchers.IO) { app.hymns.all() } }
    val hymn = all.firstOrNull { it.no == no }
    val font by app.store.fontSize.collectAsState()
    val scope = rememberCoroutineScope()
    var job by remember { mutableStateOf<Job?>(null) }
    var speaking by remember { mutableIntStateOf(NONE) }   // 지금 읽는 절 번호(0부터), CHORUS = 후렴
    val list = rememberLazyListState()

    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false; job?.cancel(); app.player.speaker().stop() }
    }

    fun stop() { job?.cancel(); job = null; app.player.speaker().stop(); speaking = NONE }
    fun play(h: Hymn) {
        stop()
        app.player.pause()   // 성경 읽어주기가 켜져 있으면 멈춤
        job = scope.launch {
            val sp = app.player.speaker()
            val v = app.store.voice.value
            speaking = TITLE
            if (!sp.speak("찬송가 ${h.no}장. ${h.title}", v)) { speaking = NONE; return@launch }
            delay(900)
            for ((i, verse) in h.verses.withIndex()) {
                speaking = i
                list.animateScrollToItem(1 + i)
                if (!sp.speak(verse, v)) { speaking = NONE; return@launch }
                delay(v.verseGapMs.toLong())
                h.chorus?.let { ch ->
                    speaking = CHORUS
                    if (!sp.speak(ch, v)) { speaking = NONE; return@launch }
                    delay(v.verseGapMs.toLong() + 400)
                }
            }
            speaking = NONE
            job = null
        }
    }
    fun go(delta: Int) {
        val idx = all.indexOfFirst { it.no == no } + delta
        all.getOrNull(idx)?.let { stop(); no = it.no }
    }
    LaunchedEffect(no) { list.scrollToItem(0) }

    Scaffold(
        topBar = {
            BigTopBar("찬송가 ${no}장", back) {
                TextButton(onClick = { app.store.setFontSize(font - 2) }, modifier = Modifier.height(56.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp)) { Text("가-", fontSize = 22.sp, fontWeight = FontWeight.Bold) }
                TextButton(onClick = { app.store.setFontSize(font + 2) }, modifier = Modifier.height(56.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp)) { Text("가+", fontSize = 26.sp, fontWeight = FontWeight.Bold) }
            }
        },
        bottomBar = {
            ReaderControls(
                playing = job != null,
                onPrev = { go(-1) },
                onNext = { go(1) },
                onPlay = { if (job != null) stop() else hymn?.let { play(it) } }
            )
        }
    ) { pad ->
        if (hymn == null) { Box(Modifier.padding(pad)) { CenterText(if (all.isEmpty()) "여는 중…" else "없는 장이에요") }; return@Scaffold }
        LazyColumn(
            state = list,
            modifier = Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(hymn.title, fontSize = (font + 4).sp, fontWeight = FontWeight.ExtraBold, color = Spring.CoralText,
                        lineHeight = ((font + 4) * 1.3f).sp)
                    val meta = listOf(hymn.category, hymn.key, hymn.meter).filter { it.isNotBlank() }.joinToString(" · ")
                    if (meta.isNotBlank()) Text(meta, fontSize = 17.sp, color = Spring.Muted)
                }
            }
            itemsIndexed(hymn.verses) { i, verse ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LyricBlock("${i + 1}절", verse, font, highlight = speaking == i)
                    // 후렴은 1절 뒤에 한 번 보여 줌 (읽어줄 때는 절마다)
                    if (i == 0) hymn.chorus?.let { LyricBlock("후렴", it, font, highlight = speaking == CHORUS, chorus = true) }
                }
            }
            item { Spacer(Modifier.height(40.dp)) }
        }
    }
}

@Composable
private fun LyricBlock(label: String, text: String, font: Float, highlight: Boolean, chorus: Boolean = false) {
    val bg = when {
        highlight -> Spring.Highlight
        chorus -> Color(0xFFFFF1EA)
        else -> Color.Transparent
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(bg).padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(label, fontSize = (font * 0.7f).sp, fontWeight = FontWeight.ExtraBold, color = Spring.CoralText)
        Text(text, fontSize = font.sp, lineHeight = (font * 1.55f).sp)
    }
}

private const val NONE = -3
private const val TITLE = -2
private const val CHORUS = -1
