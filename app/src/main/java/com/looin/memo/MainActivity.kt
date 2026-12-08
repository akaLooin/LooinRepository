package com.looin.memo

import androidx.compose.runtime.CompositionLocalProvider
import com.looin.memo.ui.LocalTextPrefs
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.looin.memo.ui.SCREEN_IN_MS
import com.looin.memo.ui.SCREEN_OUT_MS
import com.looin.memo.ui.BackupScreen
import com.looin.memo.ui.DrawingScreen
import com.looin.memo.ui.EditorScreen
import com.looin.memo.ui.HomeScreen
import com.looin.memo.ui.MemoTheme
import com.looin.memo.ui.TrashScreen

/** 화면의 깊이: 깊은 쪽으로 가면 "들어가기", 얕은 쪽으로 가면 "나오기" 효과. */
private fun depth(s: Screen) = if (s == Screen.Home) 0 else 1

class MainActivity : ComponentActivity() {
    private val vm: MemoViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MemoTheme {
                BackHandler(enabled = vm.screen != Screen.Home || vm.drawing != null) { vm.back() }
                CompositionLocalProvider(LocalTextPrefs provides vm.textPrefs) {
                Box(Modifier.fillMaxSize().background(Color.White)) {
                    // 화면 전환: 들어갈 때는 살짝 커지며 나타나고, 나올 때는 살짝 작아지며 사라진다.
                    // 메모에서 다른 메모로(링크·하위 페이지)는 같은 종류라 그대로 바꾼다.
                    AnimatedContent(
                        targetState = vm.screen,
                        contentKey = { it::class },
                        transitionSpec = {
                            val forward = depth(targetState) > depth(initialState)
                            if (forward) {
                                (fadeIn(tween(SCREEN_IN_MS)) + scaleIn(tween(SCREEN_IN_MS), initialScale = 0.94f)) togetherWith
                                    fadeOut(tween(SCREEN_OUT_MS))
                            } else {
                                fadeIn(tween(SCREEN_IN_MS)) togetherWith
                                    (fadeOut(tween(SCREEN_OUT_MS)) + scaleOut(tween(SCREEN_OUT_MS), targetScale = 0.94f))
                            }.apply { targetContentZIndex = if (forward) 1f else 0f }
                        },
                        label = "screen",
                    ) { screen ->
                        when (screen) {
                            Screen.Home -> HomeScreen(vm)
                            is Screen.Editor -> EditorScreen(vm, screen.noteId)
                            Screen.Trash -> TrashScreen(vm)
                            Screen.Backup -> BackupScreen(vm)
                        }
                    }
                    // 그리기는 아래에서 올라온다. 닫히는 동안에도 그리던 그림이 보이게 마지막 것을 기억해 둔다.
                    val drawing = vm.drawing
                    var shown by remember { mutableStateOf(drawing) }
                    if (drawing != null) shown = drawing
                    AnimatedVisibility(
                        visible = drawing != null,
                        enter = slideInVertically(tween(SCREEN_IN_MS)) { it / 3 } + fadeIn(tween(SCREEN_IN_MS)),
                        exit = slideOutVertically(tween(SCREEN_OUT_MS)) { it / 3 } + fadeOut(tween(SCREEN_OUT_MS)),
                    ) {
                        shown?.let { DrawingScreen(vm, it) }
                    }
                }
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
