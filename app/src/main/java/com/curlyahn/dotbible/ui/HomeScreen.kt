package com.curlyahn.dotbible.ui

import androidx.compose.foundation.clickable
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
                title = { Text("닷바이블", style = MaterialTheme.typography.headlineMedium) },
                actions = {
                    IconButton(onClick = { go(Screen.Settings) }, modifier = Modifier.size(56.dp)) {
                        Icon(Icons.Default.Settings, "설정", modifier = Modifier.size(30.dp))
                    }
                }
            )
        }
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // ── 이어서 듣기 ─────────────────────────
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val playingRef = state.ref
                    val (label, place) = if (state.playing && playingRef != null) {
                        "지금 읽어드리는 곳" to app.bible.title(playingRef) + if (state.verse > 0) " ${state.verse}절" else ""
                    } else if (app.store.hasPosition) {
                        "지난번 들으신 곳" to app.bible.title(pos.ref) + " ${pos.verse}절"
                    } else {
                        "처음 시작하기" to app.bible.title(pos.ref)
                    }
                    Text(label, fontSize = 20.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(place, fontSize = 34.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    if (!state.playing && app.store.hasPosition) {
                        Text(whenText(pos.savedAt), fontSize = 18.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }

                    if (state.playing) {
                        BigButton("잠시 멈춤", Icons.Default.Pause, Modifier.fillMaxWidth(), height = 92.dp, fontSize = 28) {
                            app.player.pause()
                        }
                    } else {
                        BigButton("이어서 듣기", Icons.Default.PlayArrow, Modifier.fillMaxWidth(), height = 92.dp, fontSize = 28) {
                            app.player.resume()
                        }
                    }
                    BigButton("이어서 읽기", Icons.AutoMirrored.Filled.MenuBook, Modifier.fillMaxWidth(), filled = false) {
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
            Card(Modifier.fillMaxWidth().clickable { go(Screen.Progress) }) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("통독 진도", fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(percent(done.size, total), fontSize = 30.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                    ProgressBar(done.size.toFloat() / total, height = 18.dp)
                    Text("전체 ${total}장 중 ${done.size}장", fontSize = 19.sp)
                    val today = LocalDate.now().toEpochDay()
                    val todayCount = done.values.count { it == today }
                    val weekCount = done.values.count { it > today - 7 }
                    Text("오늘 ${todayCount}장 · 최근 7일 ${weekCount}장", fontSize = 19.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BigButton("성경 목록", Icons.Default.List, Modifier.weight(1f), filled = false, fontSize = 20) { go(Screen.Books) }
                BigButton("진도표", Icons.Default.CheckCircle, Modifier.weight(1f), filled = false, fontSize = 20) { go(Screen.Progress) }
            }
            BigButton("글자 크기 · 목소리", Icons.Default.Settings, Modifier.fillMaxWidth(), filled = false, fontSize = 20) {
                go(Screen.Settings)
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

/** 자동 꺼짐: 잠드시기 전에 들으실 때 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SleepTimerRow(app: DotBibleApp, sleepAt: Long?) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(sleepAt) {
        while (sleepAt != null) { now = System.currentTimeMillis(); delay(15_000) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val left = sleepAt?.let { ((it - now) / 60_000L).coerceAtLeast(0) + 1 }
        Text(if (left != null) "자동 꺼짐: 약 ${left}분 뒤" else "자동 꺼짐", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(null to "안 함", 15 to "15분", 30 to "30분", 60 to "1시간").forEach { (m, label) ->
                FilterChip(
                    selected = if (m == null) sleepAt == null else false,
                    onClick = { app.player.setSleepTimer(m) },
                    label = { Text(label, fontSize = 18.sp, modifier = Modifier.padding(vertical = 8.dp)) }
                )
            }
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
