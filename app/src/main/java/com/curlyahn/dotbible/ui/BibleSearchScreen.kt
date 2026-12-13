package com.curlyahn.dotbible.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.curlyahn.dotbible.DotBibleApp
import com.curlyahn.dotbible.data.ChapterRef
import com.curlyahn.dotbible.data.Hit
import com.curlyahn.dotbible.ui.theme.Spring
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * 성경 검색 (개역개정)
 * - 낱말로 찾기: 띄어쓰기는 상관없이, 찾은 말은 노랗게 표시
 * - 장절로 바로 가기: "요 3:16", "요한복음 3장 16절", "시 23", "룻기"
 */
@Composable
fun BibleSearchScreen(
    app: DotBibleApp,
    back: () -> Unit,
    openVerse: (ChapterRef, Int) -> Unit,
    openBook: (Int) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var testament by rememberSaveable { mutableIntStateOf(0) }   // 0 전체, 1 구약, 2 신약
    var result by remember { mutableStateOf<Pair<Int, List<Hit>>?>(null) }
    var searching by remember { mutableStateOf(false) }
    val ref = remember(query) { app.bible.findRef(query) }
    val font by app.store.fontSize.collectAsState()
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) { focus.requestFocus() }
    // 글자를 멈추고 잠깐 있으면 저절로 찾음
    LaunchedEffect(query, testament) {
        val q = query.trim()
        if (q.replace(" ", "").length < 2) { result = null; return@LaunchedEffect }
        delay(350)
        searching = true
        result = withContext(Dispatchers.IO) { app.bible.search(q, testament) }
        searching = false
    }

    Scaffold(topBar = { BigTopBar("성경 검색", back) }) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("낱말 또는 '요 3:16'", fontSize = 19.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, null, modifier = Modifier.size(28.dp)) },
                    trailingIcon = {
                        if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, "지우기") }
                    },
                    singleLine = true,
                    textStyle = LocalTextStyle.current.copy(fontSize = 22.sp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus)
                )
            }
            item {
                ChoiceRow(listOf(0 to "전체", 1 to "구약", 2 to "신약"), testament) { testament = it }
            }

            // 장절로 바로 가기
            ref?.let { (bookId, ch, v) ->
                item {
                    val b = app.bible.book(bookId)
                    val label = when {
                        ch == null -> "${b.name} 보기"
                        v == null -> app.bible.title(ChapterRef(bookId, ch)) + " 읽기"
                        else -> app.bible.title(ChapterRef(bookId, ch)) + " ${v}절로 가기"
                    }
                    Button(
                        onClick = {
                            keyboard?.hide()
                            if (ch == null) openBook(bookId) else openVerse(ChapterRef(bookId, ch), v ?: 0)
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Text(label, fontSize = 21.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, null, modifier = Modifier.size(28.dp))
                    }
                }
            }

            val r = result
            when {
                query.replace(" ", "").length < 2 -> item {
                    Text(
                        "두 글자 이상 넣으면 찾아 드려요.\n예: 목자, 사랑은 오래 참고, 요 3:16, 시편 23",
                        fontSize = 18.sp, lineHeight = 28.sp, color = Spring.Muted, modifier = Modifier.padding(top = 8.dp)
                    )
                }
                r == null || searching && r.second.isEmpty() -> item { Text("찾는 중…", fontSize = 18.sp, color = Spring.Muted) }
                r.first == 0 -> item { if (ref == null) Text("찾는 말씀이 없어요", fontSize = 19.sp, color = Spring.Muted) }
                else -> {
                    item {
                        Text(
                            "%,d절에서 찾았어요".format(r.first) + if (r.first > r.second.size) " (앞의 ${r.second.size}절만 보여요)" else "",
                            fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Spring.CoralText
                        )
                    }
                    items(r.second, key = { "${it.ref.key}:${it.verse}" }) { h ->
                        HitCard(app, h, query, minOf(font, 24f)) { keyboard?.hide(); openVerse(h.ref, h.verse) }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun HitCard(app: DotBibleApp, h: Hit, query: String, font: Float, onClick: () -> Unit) {
    OutlinedCard(
        onClick = onClick,
        border = BorderStroke(1.5.dp, Spring.Line),
        colors = CardDefaults.outlinedCardColors(containerColor = Color.White)
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "${app.bible.book(h.ref.book).name} ${h.ref.chapter}:${h.verse}",
                fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = Spring.CoralText
            )
            Text(highlight(h.text, query), fontSize = font.sp, lineHeight = (font * 1.5f).sp)
        }
    }
}

/** 찾은 말을 노랗게. 띄어쓰기가 달라도 찾음 */
private fun highlight(text: String, query: String): AnnotatedString {
    val key = query.replace(" ", "")
    if (key.isEmpty()) return AnnotatedString(text)
    val pattern = Regex(key.map { Regex.escape(it.toString()) }.joinToString("\\s*"))
    return buildAnnotatedString {
        var last = 0
        pattern.findAll(text).forEach { m ->
            append(text.substring(last, m.range.first))
            withStyle(SpanStyle(background = Spring.Highlight, fontWeight = FontWeight.Bold, color = Spring.HighlightInk)) { append(m.value) }
            last = m.range.last + 1
        }
        append(text.substring(last))
    }
}
