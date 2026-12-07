package com.curlyahn.dotbible.ui

import android.speech.tts.Voice
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import com.curlyahn.dotbible.ui.theme.Spring
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Upload
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import java.time.LocalDate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.curlyahn.dotbible.DotBibleApp
import com.curlyahn.dotbible.data.Store
import com.curlyahn.dotbible.data.VoiceSettings
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val SAMPLE = "여호와는 나의 목자시니 내게 부족함이 없으리로다 그가 나를 푸른 풀밭에 누이시며 쉴 만한 물 가로 인도하시는도다"

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun SettingsScreen(app: DotBibleApp, back: () -> Unit, help: () -> Unit) {
    val font by app.store.fontSize.collectAsState()
    val voice by app.store.voice.collectAsState()
    val scope = rememberCoroutineScope()
    var engines by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var currentEngine by remember { mutableStateOf<String?>(null) }
    var voices by remember { mutableStateOf<List<Voice>>(emptyList()) }
    var preview by remember { mutableStateOf<Job?>(null) }

    val context = LocalContext.current
    var photo by remember { mutableStateOf(app.photo.load()?.asImageBitmap()) }
    var dedication by remember { mutableStateOf(app.store.dedication) }
    var setupOpen by remember { mutableStateOf(false) }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            runCatching { app.photo.save(context, uri) }
            photo = app.photo.load()?.asImageBitmap()
        }
    }
    if (setupOpen) {
        var draft by remember { mutableStateOf(dedication) }
        AlertDialog(
            onDismissRequest = { setupOpen = false },
            title = { Text("이 휴대폰의 인사말", fontSize = 24.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("여기 넣은 글과 사진은 이 휴대폰에만 저장되고, 설정 맨 위에 보여요. 비워 두면 아무것도 보이지 않아요.",
                        fontSize = 17.sp, lineHeight = 25.sp)
                    OutlinedTextField(
                        value = draft, onValueChange = { draft = it },
                        label = { Text("인사말") }, placeholder = { Text("예: 사랑하는 어머니께") },
                        textStyle = LocalTextStyle.current.copy(fontSize = 19.sp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }) { Text(if (photo == null) "사진 넣기" else "사진 바꾸기", fontSize = 17.sp) }
                        if (photo != null) OutlinedButton(onClick = { app.photo.delete(); photo = null }) {
                            Text("사진 빼기", fontSize = 17.sp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    app.store.setDedication(draft.trim()); dedication = draft.trim(); setupOpen = false
                }) { Text("저장", fontSize = 20.sp) }
            },
            dismissButton = { TextButton(onClick = { setupOpen = false }) { Text("닫기", fontSize = 20.sp) } }
        )
    }
    var notice by remember { mutableStateOf<String?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) notice = runCatching {
            context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(app.store.exportJson().toByteArray()) }
            "기록을 저장했어요. 이 파일을 새 휴대폰으로 옮겨 '불러오기'를 누르세요."
        }.getOrElse { "저장하지 못했어요: ${it.message}" }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) notice = runCatching {
            val text = context.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }
            val added = app.store.importJson(text)
            "기록을 불러왔어요. 새로 더해진 장: ${added}장"
        }.getOrElse { "불러오지 못했어요. 닷바이블에서 내보낸 기록 파일이 맞는지 확인해 주세요." }
    }
    notice?.let { msg ->
        AlertDialog(
            onDismissRequest = { notice = null },
            text = { Text(msg, fontSize = 20.sp) },
            confirmButton = { TextButton(onClick = { notice = null }) { Text("확인", fontSize = 20.sp) } }
        )
    }

    // 엔진이 바뀌면 음성 목록을 다시 읽음
    LaunchedEffect(voice.engine) {
        val spk = app.player.speaker()
        engines = spk.engines()
        currentEngine = spk.enginePackage ?: spk.currentEngine()
        voices = spk.voices()
    }
    DisposableEffect(Unit) { onDispose { preview?.cancel(); app.player.speaker().stop() } }

    fun change(v: VoiceSettings, listen: Boolean = false) {
        app.store.setVoice(v)
        if (listen) {
            app.player.pause()
            preview?.cancel()
            preview = scope.launch { app.player.speaker().speak(SAMPLE, v) }
        }
    }

    Scaffold(topBar = { BigTopBar("설정", back) }) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ── 이 휴대폰에만 있는 인사말·사진 (앱에는 들어 있지 않음) ──
            // 맨 아래 '만든 이'를 길게 누르면 넣거나 바꿀 수 있음
            if (dedication.isNotBlank() || photo != null) item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier.fillMaxWidth()
                        .combinedClickable(onClick = {}, onLongClick = { setupOpen = true })
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        photo?.let { bmp ->
                            Image(
                                bitmap = bmp,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(92.dp).clip(CircleShape)
                                    .border(3.dp, Spring.Coral, CircleShape)
                            )
                            Spacer(Modifier.width(16.dp))
                        }
                        Text(
                            dedication,
                            fontSize = 22.sp, fontWeight = FontWeight.Bold, lineHeight = 32.sp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            textAlign = if (photo == null) TextAlign.Center else TextAlign.Start,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // ── 글자 크기 ──
            item {
                SettingBox("글자 크기") {
                    Text("1 여호와는 나의 목자시니 내게 부족함이 없으리로다", fontSize = font.sp, lineHeight = (font * 1.55f).sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { app.store.setFontSize(font - 2) }, modifier = Modifier.height(60.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp)) {
                            Text("가-", fontSize = 22.sp)
                        }
                        Slider(
                            value = font, onValueChange = { app.store.setFontSize(it) },
                            valueRange = Store.MIN_FONT..Store.MAX_FONT,
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                        )
                        OutlinedButton(onClick = { app.store.setFontSize(font + 2) }, modifier = Modifier.height(60.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp)) {
                            Text("가+", fontSize = 26.sp)
                        }
                    }
                }
            }

            // ── 읽어주는 목소리 ──
            item {
                SettingBox("읽어주는 목소리") {
                    BigButton("지금 설정으로 들어보기", Icons.Default.PlayArrow, Modifier.fillMaxWidth()) { change(voice, listen = true) }
                    LabeledSlider("빠르기", voice.rate, 0.5f..1.3f, "${(voice.rate * 100).roundToInt()}%") { change(voice.copy(rate = it)) }
                    LabeledSlider("높낮이", voice.pitch, 0.7f..1.3f, "${(voice.pitch * 100).roundToInt()}%") { change(voice.copy(pitch = it)) }
                    Text("끊어 읽기", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    ChoiceRow(listOf(0 to "안 끊음", 200 to "짧게", 350 to "보통", 600 to "길게"), voice.pauseMs) { ms ->
                        change(voice.copy(pauseMs = ms), listen = true)
                    }
                    Text("절과 절 사이 쉼", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    ChoiceRow(listOf(300 to "짧게", 600 to "보통", 1200 to "길게", 2000 to "아주 길게"), voice.verseGapMs) { ms ->
                        change(voice.copy(verseGapMs = ms))
                    }
                    if (engines.size > 1) {
                        Text("음성 엔진", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        // 엔진이 바뀌면 음성 이름도 달라지므로 초기화
                        ChoiceRow(engines.map { (pkg, label) -> pkg to label.removeSuffix(" 엔진") }, currentEngine) { pkg ->
                            currentEngine = pkg; change(voice.copy(engine = pkg, voice = null))
                        }
                        Text(
                            "구글 엔진의 '고품질' 음성이 가장 부드러워요. 구글 엔진이 없으면 Play 스토어에서 'Google 음성 인식 및 합성'을 설치하세요.",
                            fontSize = 16.sp, lineHeight = 24.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // ── 한국어 음성 (드롭다운) ──
            item {
                SettingBox("한국어 음성") {
                    val options = listOf(VoiceOption(null, "기본 음성 (구글 koc 고품질)", "인터넷 없이 읽어요")) +
                        voices.mapIndexed { i, v -> VoiceOption(v.name, "음성 ${i + 1}" + qualityLabel(v), v.name) }
                    VoiceDropdown(options, selected = voice.voice) { name -> change(voice.copy(voice = name), listen = true) }
                    Text(
                        if (voices.isEmpty()) "음성을 불러오는 중이거나, 이 엔진에 한국어 음성이 없어요."
                        else "눌러서 고르면 바로 들려 드려요.",
                        fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // ── 기록 옮기기 ──
            item {
                SettingBox("휴대폰 바꿀 때 기록 옮기기") {
                    Text(
                        "읽은 장·몇 독·멈춘 곳을 파일 하나로 저장합니다. 구글 드라이브나 카톡 '나에게 보내기'로 새 휴대폰에 옮긴 뒤 '불러오기'를 누르세요. " +
                            "불러와도 지금 기록은 지워지지 않고 합쳐집니다.",
                        fontSize = 17.sp, lineHeight = 26.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BigButton("내보내기", Icons.Default.Upload, Modifier.weight(1f), filled = false, fontSize = 20) {
                            exportLauncher.launch("닷바이블_기록_${LocalDate.now()}.json")
                        }
                        BigButton("불러오기", Icons.Default.Download, Modifier.weight(1f), filled = false, fontSize = 20) {
                            importLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/plain", "*/*"))
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(10.dp))
                BigButton("도움말 · 앱 정보", Icons.AutoMirrored.Filled.HelpOutline, Modifier.fillMaxWidth(), filled = false, onClick = help)
                Spacer(Modifier.height(18.dp))
                Text(
                    "만든 이  curlyahn@hanmail.net",
                    fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                        .combinedClickable(onClick = {}, onLongClick = { setupOpen = true })
                        .padding(vertical = 8.dp)
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/** 항목 하나를 감싸는 흰 상자 */
@Composable
private fun SettingBox(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.5.dp, Spring.Line),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Spring.CoralText)
            HorizontalDivider(color = Spring.Blush, thickness = 2.dp)
            content()
        }
    }
}

private data class VoiceOption(val name: String?, val title: String, val sub: String)

/** 한국어 음성 고르기: 눌러서 펼치는 목록 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VoiceDropdown(options: List<VoiceOption>, selected: String?, onPick: (String?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val current = options.firstOrNull { it.name == selected } ?: options.first()
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }) {
        OutlinedTextField(
            value = current.title,
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            textStyle = LocalTextStyle.current.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
            supportingText = { if (current.sub.isNotBlank()) Text(current.sub, fontSize = 14.sp) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = open) },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { o ->
                DropdownMenuItem(
                    text = {
                        Column(Modifier.padding(vertical = 6.dp)) {
                            Text(o.title, fontSize = 20.sp, fontWeight = if (o.name == current.name) FontWeight.Bold else FontWeight.Normal)
                            if (o.sub.isNotBlank()) Text(o.sub, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    leadingIcon = { RadioButton(selected = o.name == current.name, onClick = null) },
                    onClick = { open = false; onPick(o.name) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                )
            }
        }
    }
}

private fun qualityLabel(v: Voice): String {
    val q = when {
        v.quality >= Voice.QUALITY_VERY_HIGH -> " · 최고 품질"
        v.quality >= Voice.QUALITY_HIGH -> " · 고품질"
        else -> ""
    }
    return q + if (v.isNetworkConnectionRequired) " · 인터넷 필요" else ""
}

@Composable
private fun LabeledSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, display: String, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(72.dp))
        Slider(value = value, onValueChange = onChange, valueRange = range, modifier = Modifier.weight(1f))
        Text(display, fontSize = 18.sp, modifier = Modifier.width(60.dp))
    }
}
