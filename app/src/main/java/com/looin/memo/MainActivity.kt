package com.looin.memo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.looin.memo.ui.BackupScreen
import com.looin.memo.ui.DrawingScreen
import com.looin.memo.ui.EditorScreen
import com.looin.memo.ui.HomeScreen
import com.looin.memo.ui.MemoTheme
import com.looin.memo.ui.TrashScreen

class MainActivity : ComponentActivity() {
    private val vm: MemoViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MemoTheme {
                BackHandler(enabled = vm.screen != Screen.Home || vm.drawing != null) { vm.back() }
                val drawing = vm.drawing
                if (drawing != null) DrawingScreen(vm, drawing) else when (val screen = vm.screen) {
                    Screen.Home -> HomeScreen(vm)
                    is Screen.Editor -> EditorScreen(vm, screen.noteId)
                    Screen.Trash -> TrashScreen(vm)
                    Screen.Backup -> BackupScreen(vm)
                }
            }
        }
    }

    /** 앱이 가려지는 순간 편집 중인 내용을 바로 저장하고, 바뀐 것이 있으면 백업한다. */
    override fun onStop() {
        super.onStop()
        vm.onLeaveApp()
    }
}
