package com.curlyahn.dotbible.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val Brown = Color(0xFF5B3A29)
private val Gold = Color(0xFFF2C14E)

// 어르신이 보기 편하도록 대비를 높이고 글씨를 크게
private val Light = lightColorScheme(
    primary = Brown, onPrimary = Color.White,
    primaryContainer = Color(0xFFF3E3D3), onPrimaryContainer = Color(0xFF2B160B),
    secondary = Color(0xFF8A6D1F), secondaryContainer = Color(0xFFFFE9A8), onSecondaryContainer = Color(0xFF2A2000),
    background = Color(0xFFFFFCF5), surface = Color(0xFFFFFCF5),
    onBackground = Color(0xFF1A1A1A), onSurface = Color(0xFF1A1A1A),
    surfaceVariant = Color(0xFFEFE7DC), onSurfaceVariant = Color(0xFF4A4038)
)
private val Dark = darkColorScheme(
    primary = Color(0xFFF0C8A8), onPrimary = Color(0xFF2B160B),
    primaryContainer = Color(0xFF4A2E1F), onPrimaryContainer = Color(0xFFF3E3D3),
    secondary = Gold, secondaryContainer = Color(0xFF5A4710), onSecondaryContainer = Color(0xFFFFE9A8)
)

private val Big = Typography().let { t ->
    t.copy(
        headlineMedium = t.headlineMedium.copy(fontSize = 30.sp, fontWeight = FontWeight.Bold),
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
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, typography = Big, content = content)
}

