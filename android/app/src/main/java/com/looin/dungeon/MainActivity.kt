package com.looin.dungeon

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.looin.dungeon.ui.AppRoot
import com.looin.dungeon.ui.AppState

class MainActivity : ComponentActivity() {
    private lateinit var app: AppState

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // 화면 회전은 매니페스트의 configChanges로 처리하므로 액티비티가 다시 만들어지지 않는다
        app = AppState(Store(applicationContext))
        setContent { AppRoot(app) }
    }

    override fun onPause() {
        super.onPause()
        app.saveNow()
    }
}
