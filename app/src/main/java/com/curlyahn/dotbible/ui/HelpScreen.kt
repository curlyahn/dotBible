package com.curlyahn.dotbible.ui

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.graphics.asImageBitmap
import com.curlyahn.dotbible.DotBibleApp
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HelpScreen(app: DotBibleApp, back: () -> Unit) {
    val context = LocalContext.current
    // ── 이스터에그: '만든 이'를 길게 누르면 이 휴대폰에만 보이는 인사말·사진을 넣음 ──
    var photo by remember { mutableStateOf(app.photo.load()?.asImageBitmap()) }
    var dedication by remember { mutableStateOf(app.store.dedication) }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            runCatching { app.photo.save(context, uri) }
            photo = app.photo.load()?.asImageBitmap()
        }
    }
    var setupOpen by remember { mutableStateOf(false) }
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
    val version = remember {
        runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            val code = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
            "${info.versionName} (빌드 $code)"
        }.getOrDefault("")
    }
    Scaffold(topBar = { BigTopBar("도움말 · 앱 정보", back) }) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            Section("듣기",
                "처음 화면의 '이어서 듣기'를 누르면 지난번 멈춘 절부터 읽어 드립니다. " +
                "한 장이 끝나면 다음 장으로 계속 이어집니다.\n\n" +
                "화면을 꺼도, 다른 앱을 써도 계속 읽어 드려요. 멈추려면 앱의 '잠시 멈춤' 또는 알림의 '잠시 멈춤'을 누르세요. " +
                "전화가 오거나 이어폰을 빼면 저절로 멈춥니다.\n\n" +
                "주무시기 전에는 '자동 꺼짐'에서 15분·30분·1시간을 고르세요.")
            Section("읽기",
                "'이어서 읽기'를 누르면 멈춘 장이 열리고, 멈춘 절에 '🔖 여기서 멈추셨어요' 표시가 있습니다.\n" +
                "본문을 누르면 그 절부터 들을 수 있어요. 오른쪽 위 '가-', '가+'로 글자 크기를 바꿉니다.\n" +
                "눈으로 다 읽은 장은 맨 아래 '이 장을 다 읽었어요'를 눌러 주세요.")
            Section("진도표",
                "끝까지 듣거나 '다 읽었어요'를 누른 장은 진도표에 표시됩니다. " +
                "성경 목록에서 권을 누르면 장 번호가 나오는데, 색칠된 장이 다 읽은 장입니다.\n" +
                "모두 읽으신 뒤 '처음부터 다시 읽기'를 누르면 1독으로 기록하고 새로 시작합니다.")
            Section("말씀 암송",
                "처음 화면의 '암송'을 누르세요. '제자훈련 64구절'과 '네비게이토 주제별 60구절'이 들어 있고, '구절 추가'로 외우고 싶은 구절을 넣을 수 있어요 (예: 요 3:16, 롬 8:28-30, 시편 23편).\n\n" +
                "구절을 누르면 반복 연습이 시작됩니다. 반복 횟수를 정하고\n" +
                "• 읽기 — 한 번 읽을 때마다 '읽었어요 +1'\n" +
                "• 듣기 — 정한 횟수만큼 읽어 드려요. '녹음'으로 내 목소리를 녹음해 두면 그 녹음을 들려드려요.\n" +
                "• 가리기 — 낱말을 가리고 외워요. 본문을 누르고 있으면 다 보여요.\n\n" +
                "정한 횟수를 다 채우면 1일 → 3일 → 7일 → 14일 → 30일 뒤에 '오늘 복습'에 다시 나와요. 30일 복습까지 마치면 다 외운 구절로 표시됩니다.")
            Section("휴대폰을 바꿀 때",
                "설정 → '휴대폰 바꿀 때 기록 옮기기'에서 '내보내기'로 기록 파일을 저장하고, 새 휴대폰에 닷바이블을 설치한 뒤 '불러오기'로 그 파일을 고르세요. " +
                "스마트스위치로 옮길 때도 기록이 함께 넘어가도록 해 두었지만, 혹시 모르니 내보내기 파일도 한 번 만들어 두시면 안전합니다.")
            Section("소리가 안 나거나 목소리가 딱딱하면",
                "설정 → 읽어주는 목소리에서 음성 엔진을 Google로 고르고, '고품질' 음성을 눌러 들어보세요. " +
                "Google 엔진이 없으면 Play 스토어에서 'Google 음성 인식 및 합성'을 설치합니다. " +
                "소리 크기는 휴대폰 옆 볼륨 버튼으로 조절합니다.")

            HorizontalDivider()
            Column {
                Text("닷바이블 (dotBible)", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Text("큰 글씨로 읽고 듣는 성경", fontSize = 19.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (version.isNotBlank()) Text("버전 $version", fontSize = 17.sp)
                Text("만든 이: curlyahn@hanmail.net", fontSize = 17.sp,
                    modifier = Modifier.combinedClickable(onClick = {}, onLongClick = { setupOpen = true }))
            }
            Section("저작권",
                "성경전서 개역개정판 — 저작권: 대한성서공회\n" +
                "새찬송가 — 저작권: 한국찬송가공회\n\n" +
                "이 앱은 판매용이 아니며, 가족과 가까운 지인들만 개인적으로 쓰기 위해 만든 비상업용 앱입니다. " +
                "본문과 찬송가 가사는 앱 안에 들어 있어 인터넷 없이 볼 수 있습니다.")
            Section("개인정보",
                "읽은 기록과 설정은 이 휴대폰에만 저장되며 어디로도 보내지 않습니다.")
        }
    }
}

@Composable
private fun Section(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text(body, fontSize = 19.sp, lineHeight = 30.sp)
    }
}
