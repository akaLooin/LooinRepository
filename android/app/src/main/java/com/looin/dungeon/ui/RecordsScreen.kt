package com.looin.dungeon.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.looin.dungeon.core.RunRecord

private fun ago(t: Long): String {
    val s = (System.currentTimeMillis() - t) / 1000
    return when {
        s < 60 -> "방금"
        s < 3600 -> "${s / 60}분 전"
        s < 86400 -> "${s / 3600}시간 전"
        else -> "${s / 86400}일 전"
    }
}

@Composable
fun RecordsScreen(app: AppState) {
    val m = app.meta
    val runs = m.runs
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.align(Alignment.TopCenter).widthIn(max = 520.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 76.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Press(Modifier.size(44.dp).panel(C.Panel, C.Line, 10.dp), onClick = { app.show(Screen.LOBBY) }) {
                    LineIcon(Ico.BACK, 18.dp, C.Text, view = 16f, stroke = 2f)
                }
                Column {
                    Txt("기록", size = 17.sp, weight = FontWeight.Black)
                    Txt("${m.hero.name} · 원정 ${runs.size}번", size = 11.sp, color = C.Muted)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Stat("${m.best.depth}층", "최고 깊이", C.Gold2)
                Stat(fmt(m.best.turns), "최장 턴")
                Stat(fmt(m.totalKills), "쓰러뜨린 적")
                Stat(fmt(m.bank), "맡긴 금화", C.Coin)
            }
            Row(Modifier.fillMaxWidth().height(44.dp).panel(C.Panel, C.Line, 12.dp).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("원정", "통계").forEachIndexed { i, n ->
                    val on = i == app.recTab
                    Press(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(9.dp)).background(if (on) C.Gold else Color.Transparent), onClick = { app.recTab = i }) {
                        Txt(n, size = 13.sp, color = if (on) C.Ink else C.Soft, weight = FontWeight.Bold)
                    }
                }
            }
            if (app.recTab == 0) {
                if (runs.isEmpty()) Txt("아직 서가가 비어 있어요.\n첫 원정을 떠나 보세요.", Modifier.fillMaxWidth().padding(vertical = 40.dp), color = C.Muted, align = TextAlign.Center, lineHeight = 22.sp)
                for (r in runs) RunRow(app, r)
            } else {
                val top = runs.groupingBy { it.cause }.eachCount().entries.sortedByDescending { it.value }.take(5)
                Card("자주 쓰러진 이유") {
                    if (top.isEmpty()) Txt("아직 기록이 없어요", size = 11.sp, color = C.Muted)
                    top.forEachIndexed { i, (c, n) ->
                        Li {
                            Txt("${i + 1}", Modifier.width(16.dp), size = 10.sp, color = C.Muted, mono = true)
                            Txt(c, Modifier.weight(1f), maxLines = 1)
                            Txt("${n}번", weight = FontWeight.Bold)
                        }
                    }
                }
                Card("모드별") {
                    Li {
                        Tag("턴제", false); Txt("솔로 원정", Modifier.weight(1f)); Txt("${runs.size}번 · 최고 ${m.best.depth}층", weight = FontWeight.Bold)
                    }
                    Li {
                        Tag("실시간", true); Txt("파티 원정 · 오늘의 도전", Modifier.weight(1f), color = C.Muted); Txt("준비 중", color = C.Muted, weight = FontWeight.Bold)
                    }
                }
            }
        }
        NavBar(app, "records", Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun RunRow(app: AppState, r: RunRecord) {
    val open = app.recOpen == r.no
    Column(Modifier.fillMaxWidth().panel(if (open) Color(0xFF16120E) else C.Panel2, if (open) Color(0xFF5A4416) else C.Line, 12.dp)) {
        Press(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(start = 8.dp, end = 12.dp), onClick = { app.recOpen = if (open) null else r.no }, align = Alignment.CenterStart) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF2A1215)), contentAlignment = Alignment.Center) { Sprite("skeleton", 24.dp) }
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Txt("지하 ${r.depth}층", size = 14.sp, weight = FontWeight.Black)
                        Tag("솔로 · 턴제", false)
                        Txt("#${r.no} · ${ago(r.time)}", size = 10.sp, color = C.Muted, maxLines = 1)
                    }
                    Txt(r.cause, size = 11.sp, color = C.Red, maxLines = 1)
                }
                Txt("${fmt(r.turns)}턴", size = 11.sp, color = C.Muted)
            }
        }
        if (open) {
            Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // 도달한 깊이
                val n = maxOf(10, r.depth)
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    for (i in 1..n) {
                        val c = when {
                            i < r.depth -> C.Gold
                            i == r.depth -> Color(0xFFE04A4A)
                            else -> Color(0xFF26212D)
                        }
                        Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(2.dp)).background(c))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for ((v, l) in listOf("${r.kills}" to "처치", "+${fmt(r.goldKept)}" to "남긴 금화", "+${r.xpGained}" to "경험치")) {
                        Column(Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(8.dp)).background(C.Cell), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            Txt(v, size = 14.sp, weight = FontWeight.Bold)
                            Txt(l, size = 10.sp, color = C.Muted)
                        }
                    }
                }
                LastLog(r.lastLog)
            }
        }
    }
}

@Composable
private fun Card(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().panel(C.Panel2, C.Line, 12.dp).padding(12.dp)) {
        Txt(title, Modifier.padding(bottom = 4.dp), size = 12.sp, color = Color(0xFFC9C0D6), weight = FontWeight.Black)
        content()
    }
}

@Composable
private fun Li(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Box(Modifier.fillMaxWidth().height(1.dp).background(C.Cell))
    Row(Modifier.fillMaxWidth().heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

@Suppress("unused")
private val unusedSpacer: @Composable () -> Unit = { Spacer(Modifier) }
