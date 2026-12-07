package com.curlyahn.dotbible

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.curlyahn.dotbible.ui.AppRoot
import com.curlyahn.dotbible.ui.theme.DotBibleTheme

class MainActivity : ComponentActivity() {
    private val askNotification = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 항상 밝은 화면이므로, 휴대폰이 다크 모드여도 상단·하단 아이콘은 어둡게
        val bar = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(bar, bar),
            navigationBarStyle = SystemBarStyle.light(bar, bar)
        )
        // 화면을 꺼도 읽어주는 동안 알림에 '잠시 멈춤' 버튼이 보이도록
        if (Build.VERSION.SDK_INT >= 33) askNotification.launch(Manifest.permission.POST_NOTIFICATIONS)
        val app = application as DotBibleApp
        setContent {
            DotBibleTheme { AppRoot(app) }
        }
    }
}
