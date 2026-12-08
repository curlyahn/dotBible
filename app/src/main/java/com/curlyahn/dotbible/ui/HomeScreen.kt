package com.curlyahn.dotbible.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.curlyahn.dotbible.ui.theme.Spring
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.curlyahn.dotbible.DotBibleApp
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(app: DotBibleApp, go: (Screen) -> Unit) {
    val state by app.player.state.collectAsState()
    val pos by app.store.position.collectAsState()
    val done by app.store.done.collectAsState()

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("닷바이블", style = MaterialTheme.typography.headlineMedium, color = Spring.CoralText) },
                actions = {
                    IconButton(onClick = { go(Screen.Settings) }, modifier = Modifier.size(56.dp)) {
                        Icon(Icons.Default.Settings, "설정", tint = Spring.CoralText, modifier = Modifier.size(30.dp))
                    }
                }
            )
        }
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ── 이어서 듣기 ─────────────────────────
            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = Spring.Peach),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val playingRef = state.ref
                    val (label, place) = if (state.playing && playingRef != null) {
                        "지금 읽어드리는 곳" to app.bible.title(playingRef) + if (state.verse > 0) " ${state.verse}절" else ""
                    } else if (app.store.hasPosition) {
                        "지난번 들으신 곳" to app.bible.title(pos.ref) + " ${pos.verse}절"
                    } else {
                        "처음 시작하기" to app.bible.title(pos.ref)
                    }
                    Text(label, fontSize = 18.sp, fontWeight = FontWeight.Medium, color = Spring.PeachSub)
                    Text(place, fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.ExtraBold, color = Spring.PeachInk)
                    if (!state.playing && app.store.hasPosition) {
                        Text(whenText(pos.savedAt), fontSize = 16.sp, color = Spring.PeachSub)
                    }

                    if (state.playing) {
                        BigButton("잠시 멈춤", Icons.Default.Pause, Modifier.fillMaxWidth(), height = 76.dp, fontSize = 28) {
                            app.player.pause()
                        }
                    } else {
                        BigButton("이어서 듣기", Icons.Default.PlayArrow, Modifier.fillMaxWidth(), height = 76.dp, fontSize = 28) {
                            app.player.resume()
                        }
                    }
                    BigButton("이어서 읽기", Icons.AutoMirrored.Filled.MenuBook, Modifier.fillMaxWidth(), filled = false, height = 58.dp, contentColor = Spring.CoralText) {
                        go(Screen.Reader(state.ref?.takeIf { state.playing } ?: pos.ref))
                    }
                    if (state.playing) SleepTimerRow(app, state.sleepAt)
                }
            }

            state.message?.let { msg ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    modifier = Modifier.fillMaxWidth().clickable { app.player.clearMessage() }
                ) { Text(msg, Modifier.padding(16.dp), fontSize = 19.sp) }
            }

            // ── 진도 요약 ─────────────────────────
            val total = app.bible.totalChapters
            val rounds by app.store.rounds.collectAsState()
            Card(
                Modifier.fillMaxWidth().clickable { go(Screen.Progress) },
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("통독 진도", fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        val complete = done.size == total
                        Text(
                            if (complete) "${rounds + 1}독 완료" else "${rounds + 1}독째",
                            fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Spring.HighlightInk,
                            modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Spring.Highlight)
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(percent(done.size, total), fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = Spring.CoralText)
                    }
                    ProgressBar(done.size.toFloat() / total, height = 14.dp)
                    Text("전체 ${total}장 중 ${done.size}장", fontSize = 17.sp)
                    val today = LocalDate.now().toEpochDay()
                    val todayCount = done.values.count { it == today }
                    val weekCount = done.values.count { it > today - 7 }
                    Text("오늘 ${todayCount}장 · 최근 7일 ${weekCount}장", fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = { go(Screen.Books) },
                    modifier = Modifier.weight(1f).heightIn(min = 60.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Spring.Butter, contentColor = Spring.ButterInk),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.MenuBook, null, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("성경책", fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 22.sp)
                        Text("개역개정", fontSize = 12.sp, lineHeight = 14.sp)
                    }
                }
                BigButton("진도표", Icons.Default.CheckCircle, Modifier.weight(1f), height = 60.dp, fontSize = 20, container = Spring.Mint, contentColor = Spring.MintInk) { go(Screen.Progress) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BigButton("찬송가", Icons.Default.MusicNote, Modifier.weight(1f), height = 60.dp, fontSize = 20,
                    container = Spring.Rose, contentColor = Spring.RoseInk) { go(Screen.Hymns) }
                BigButton("암송", Icons.Default.RecordVoiceOver, Modifier.weight(1f), height = 60.dp, fontSize = 20,
                    container = Spring.Sky, contentColor = Spring.SkyInk) { go(Screen.Verses) }
            }
        }
    }
}

/** 자동 꺼짐: 잠드시기 전에 들으실 때 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SleepTimerRow(app: DotBibleApp, sleepAt: Long?) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var picked by remember { mutableIntStateOf(0) }
    LaunchedEffect(sleepAt) {
        while (sleepAt != null) { now = System.currentTimeMillis(); delay(15_000) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val left = sleepAt?.let { ((it - now) / 60_000L).coerceAtLeast(0) + 1 }
        Text(if (left != null) "자동 꺼짐: 약 ${left}분 뒤" else "자동 꺼짐", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        ChoiceRow(listOf(0 to "안 함", 15 to "15분", 30 to "30분", 60 to "1시간"), if (sleepAt == null) 0 else picked) { m ->
            picked = m
            app.player.setSleepTimer(m.takeIf { it > 0 })
        }
    }
}

private fun whenText(millis: Long): String {
    if (millis <= 0) return ""
    val t = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
    val days = LocalDate.now().toEpochDay() - t.toLocalDate().toEpochDay()
    val time = t.format(DateTimeFormatter.ofPattern("a h:mm", Locale.KOREAN))
    return when (days) {
        0L -> "오늘 $time"
        1L -> "어제 $time"
        else -> t.format(DateTimeFormatter.ofPattern("M월 d일 ", Locale.KOREAN)) + time
    }
}
