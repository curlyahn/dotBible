package com.curlyahn.dotbible

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.curlyahn.dotbible.ui.AppRoot
import com.curlyahn.dotbible.ui.theme.DotBibleTheme

class MainActivity : ComponentActivity() {
    private val askNotification = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // 화면을 꺼도 읽어주는 동안 알림에 '잠시 멈춤' 버튼이 보이도록
        if (Build.VERSION.SDK_INT >= 33) askNotification.launch(Manifest.permission.POST_NOTIFICATIONS)
        val app = application as DotBibleApp
        setContent {
            DotBibleTheme { AppRoot(app) }
        }
    }
}
