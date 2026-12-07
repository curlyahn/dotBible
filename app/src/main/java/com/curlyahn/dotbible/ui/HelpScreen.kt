package com.curlyahn.dotbible.ui

import android.os.Build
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

@Composable
fun HelpScreen(back: () -> Unit) {
    val context = LocalContext.current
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
                Text("어머니께 드리는 큰 글씨 듣는 성경", fontSize = 19.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (version.isNotBlank()) Text("버전 $version", fontSize = 17.sp)
                Text("만든 이: curlyahn@hanmail.net", fontSize = 17.sp)
            }
            Section("성경 본문",
                "성경전서 개역개정판 — 저작권: 대한성서공회\n" +
                "가족이 개인적으로 읽기 위해 만든 앱입니다. 본문은 앱 안에 들어 있어 인터넷 없이 읽을 수 있습니다.")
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
