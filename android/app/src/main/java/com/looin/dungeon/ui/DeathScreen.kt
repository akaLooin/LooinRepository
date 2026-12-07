package com.looin.dungeon.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.looin.dungeon.core.Game
import com.looin.dungeon.core.LogLine
import com.looin.dungeon.core.eul

fun causeText(cause: String): String = when {
    cause == "굶주림" || cause == "갈증" || cause == "독" -> "${eul(cause)} 이기지 못했다"
    cause.contains("함정") -> "${cause}에 당했다"
    else -> "${cause}에게 쓰러졌다"
}

@Composable
fun LastLog(lines: List<LogLine>) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Color(0xFF0B090D)).padding(horizontal = 10.dp, vertical = 8.dp)) {
        for (l in lines) Txt(l.t, size = 11.sp, color = logColor(l.k), lineHeight = 17.sp)
    }
}

@Composable
fun DeathScreen(app: AppState) {
    val r = app.lastRecord ?: return LobbyScreen(app)
    val gave = r.cause == Game.GIVE_UP
    val soul = if (Motion.frozen) 0.4f else rememberInfiniteTransition(label = "soul")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "soul").value
    Box(
        Modifier.fillMaxSize().background(
            Brush.radialGradient(0f to Color(0xFF2A1018), 0.45f to Color(0xFF120A10), 0.8f to Color(0xFF08070A), center = Offset(540f, 300f), radius = 1400f),
        ),
    ) {
        Column(
            Modifier.align(Alignment.TopCenter).widthIn(max = 520.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Txt("솔로 원정 · 지하 ${r.depth}층", size = 12.sp, color = Color(0xFF8A6A7A), weight = FontWeight.Bold)
                Txt(if (gave) "귀환" else "쓰러졌다", size = 40.sp, color = if (gave) C.Lilac else Color(0xFFFF5A5A), weight = FontWeight.Black)
                Txt(if (gave) "스스로 원정을 멈추고 돌아왔다" else causeText(r.cause), size = 14.sp, color = Color(0xFFE8C8C8), align = TextAlign.Center)
            }
            Box(Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.BottomCenter) {
                Sprite("hero", 60.dp, Modifier.rotate(-90f), filter = grayDim())
                // 위로 떠오르는 넋
                Canvas(
                    Modifier.align(Alignment.TopCenter).padding(top = 10.dp).size(20.dp, 26.dp)
                        .graphicsLayer { translationY = (10 - 50 * soul).dp.toPx(); alpha = if (soul < 0.3f) soul / 0.3f else 1f - (soul - 0.3f) / 0.7f },
                ) {
                    drawOval(
                        Brush.radialGradient(0f to Color.White, 0.55f to Color(0xFFB48CFF), 0.75f to Color(0x007A4AD6), center = Offset(size.width / 2, size.height * 0.35f), radius = size.height * 0.6f),
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().panel(Color(0x8C2A1A40), Color(0xFF4A3A6A), 12.dp).padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Canvas(Modifier.size(40.dp, 32.dp)) { drawBook(0f, 0f, size.width / 10f, C.Violet) }
                Txt(
                    androidx.compose.ui.text.buildAnnotatedString {
                        append("이번 원정은 한 권의 책으로 묶여\n")
                        pushStyle(androidx.compose.ui.text.SpanStyle(color = Color.White, fontWeight = FontWeight.Bold)); append("차원의 도서관"); pop()
                        append(" 서가에 꽂혔어요. ")
                        pushStyle(androidx.compose.ui.text.SpanStyle(color = C.Muted)); append("(기록 #${r.no})"); pop()
                    },
                    size = 12.sp, color = Color(0xFFD8C8F0), lineHeight = 19.sp,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Stat("${r.depth}층", "도달", C.Gold2)
                Stat("${r.kills}", "처치")
                Stat(fmt(r.turns), "턴")
                Stat("Lv.${r.level}", "+${r.xpGained} 경험")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KeepLose(
                    "가지고 돌아온 것", listOf("금화 절반 +${fmt(r.goldKept)}", "경험치와 레벨", "기록 한 권"),
                    Color(0xFF101C14), Color(0xFF2A5A34), C.Green, Color(0xFFC8ECC8),
                )
                KeepLose(
                    "던전에 두고 온 것", listOf("가방 속 물건", "금화 절반 ${fmt(r.goldFound - r.goldKept)}", "장비와 생존 상태"),
                    Color(0xFF1C1012), Color(0xFF5A2A30), C.Red, Color(0xFFC8A8AC),
                )
            }
            LastLog(r.lastLog)
            StartButton("차원의 도서관으로 돌아가기", null, Modifier.fillMaxWidth(), violet = true) { app.show(Screen.LOBBY) }
            Press(Modifier.fillMaxWidth().height(44.dp).panel(C.Panel, C.Line2, 10.dp), onClick = { app.show(Screen.RECORDS) }) {
                Txt("기록 자세히 보기", size = 13.sp, weight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun RowScope.Stat(value: String, label: String, color: Color = C.Text) {
    Column(
        Modifier.weight(1f).height(58.dp).panel(C.Panel, C.Line, 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Txt(value, size = 15.sp, color = color, weight = FontWeight.Black, maxLines = 1)
        Txt(label, size = 10.sp, color = C.Muted, maxLines = 1)
    }
}

@Composable
private fun RowScope.KeepLose(title: String, lines: List<String>, bg: Color, line: Color, head: Color, text: Color) {
    Column(Modifier.weight(1f).panel(bg, line, 12.dp).padding(horizontal = 12.dp, vertical = 10.dp)) {
        Txt(title, size = 11.sp, color = head, weight = FontWeight.Black)
        for (l in lines) Txt(l, size = 12.sp, color = text, lineHeight = 21.sp)
    }
}
