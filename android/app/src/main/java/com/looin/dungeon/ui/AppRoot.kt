package com.looin.dungeon.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AppRoot(app: AppState) {
    BackHandler(enabled = app.screen != Screen.LOBBY || app.skills || app.bag || app.log || app.menu || app.help) { app.onBack() }
    Box(Modifier.fillMaxSize().background(C.Bg).windowInsetsPadding(WindowInsets.safeDrawing)) {
        when (app.screen) {
            Screen.LOBBY -> LobbyScreen(app)
            Screen.GAME -> GameScreen(app)
            Screen.DEATH -> DeathScreen(app)
            Screen.RECORDS -> RecordsScreen(app)
        }
        if (app.toast.isNotEmpty()) {
            Box(
                Modifier.align(Alignment.TopCenter).padding(top = if (app.screen == Screen.GAME) 150.dp else 64.dp).widthIn(max = 340.dp)
                    .panel(Color(0xFF2A1F40), Color(0xFFB48CFF), RoundedCornerShape(20.dp), 2.dp)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) { Txt(app.toast, size = 13.sp, color = Color.White, weight = FontWeight.Black, align = TextAlign.Center) }
        }
    }
}
