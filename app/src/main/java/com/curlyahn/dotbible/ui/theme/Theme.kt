package com.curlyahn.dotbible.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** 시안 A '봄 아침' — 크림 바탕, 코랄 버튼, 노랑·연두 포인트 */
object Spring {
    val Cream = Color(0xFFFFF8F1)
    val Ink = Color(0xFF3A2A22)
    val Coral = Color(0xFFDD5E42)        // 버튼 바탕 (흰 글씨)
    val CoralText = Color(0xFFC2462B)    // 크림 위 코랄 글씨
    val Peach = Color(0xFFFFDCCB)        // 이어 듣기 카드
    val PeachInk = Color(0xFF5A2416)
    val PeachSub = Color(0xFF8A4A36)
    val Blush = Color(0xFFFCE7DE)        // 진도 막대 바탕, 안 읽은 장
    val Line = Color(0xFFF2C2AE)
    val Butter = Color(0xFFFFE7A3)       // 성경 목록
    val ButterInk = Color(0xFF5C4300)
    val Mint = Color(0xFFD7F0DE)         // 진도표
    val MintInk = Color(0xFF1F5A33)
    val Rose = Color(0xFFFFE3EE)         // 찬송가
    val RoseInk = Color(0xFF8A1F4D)
    val Sky = Color(0xFFDDEBFF)          // 말씀 암송
    val SkyInk = Color(0xFF1F4A7A)
    val Highlight = Color(0xFFFFF0C2)    // 지금 읽는 절
    val HighlightInk = Color(0xFF7A5A00)
    val Gold = Color(0xFFE0A82E)         // 멈춘 곳 테두리
    val Muted = Color(0xFF7A645A)
}

// 휴대폰이 다크 모드여도 어머니가 보시기 편하게 항상 밝은 화면
private val Light = lightColorScheme(
    primary = Spring.Coral, onPrimary = Color.White,
    primaryContainer = Spring.Peach, onPrimaryContainer = Spring.PeachInk,
    secondary = Spring.Gold, onSecondary = Color(0xFF3A2A00),
    secondaryContainer = Spring.Highlight, onSecondaryContainer = Spring.HighlightInk,
    tertiary = Spring.MintInk, tertiaryContainer = Spring.Mint, onTertiaryContainer = Spring.MintInk,
    background = Spring.Cream, onBackground = Spring.Ink,
    surface = Spring.Cream, onSurface = Spring.Ink,
    surfaceVariant = Spring.Blush, onSurfaceVariant = Spring.Muted,
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color.White, surfaceContainerHigh = Color.White, surfaceContainerHighest = Color.White,
    outline = Spring.Line, outlineVariant = Color(0xFFFBE3D6),
    errorContainer = Color(0xFFFFDAD4), onErrorContainer = Color(0xFF5C1408)
)

private val Big = Typography().let { t ->
    t.copy(
        headlineMedium = t.headlineMedium.copy(fontSize = 30.sp, fontWeight = FontWeight.ExtraBold),
        titleLarge = t.titleLarge.copy(fontSize = 26.sp, fontWeight = FontWeight.Bold),
        titleMedium = t.titleMedium.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold),
        bodyLarge = t.bodyLarge.copy(fontSize = 21.sp, lineHeight = 31.sp),
        bodyMedium = t.bodyMedium.copy(fontSize = 19.sp, lineHeight = 28.sp),
        labelLarge = t.labelLarge.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
        labelMedium = t.labelMedium.copy(fontSize = 17.sp)
    )
}

@Composable
fun DotBibleTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Light, typography = Big, content = content)
}
