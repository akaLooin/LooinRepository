package com.looin.dungeon.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.looin.dungeon.core.xpForLevel

@Composable
fun LobbyScreen(app: AppState) {
    val m = app.meta
    val h = m.hero
    val saved = app.savedRun
    val need = xpForLevel(h.level)
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.align(Alignment.TopCenter).widthIn(max = 520.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 76.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Avatar(h.level)
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Txt(h.name, size = 15.sp, weight = FontWeight.Black)
                        Txt(" 전사", size = 11.sp, color = C.Soft)
                    }
                    Txt("최고 기록 지하 ${if (m.best.depth > 0) m.best.depth else "-"}층", size = 11.sp, color = C.Muted)
                }
                Row(
                    Modifier.height(32.dp).panel(C.Panel, C.Line, 16.dp).padding(start = 6.dp, end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Sprite("gold", 20.dp)
                    Txt(fmt(m.bank), size = 12.sp, color = C.Coin, weight = FontWeight.Bold)
                }
            }
            LibraryScene(h.name, Modifier.fillMaxWidth().aspectRatio(384f / 260f).clip(RoundedCornerShape(8.dp)))
            Row(
                Modifier.fillMaxWidth().heightIn(min = 44.dp).panel(C.Panel2, C.Line, 10.dp).padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.clip(RoundedCornerShape(4.dp)).background(Color(0xFF2A1F40)).padding(horizontal = 6.dp, vertical = 1.dp)) {
                    Txt("사서", size = 10.sp, color = C.Lilac, weight = FontWeight.Bold)
                }
                Txt("쓰러져도 괜찮아요. 당신의 이야기는 책이 되어 이 도서관으로 돌아와요.", size = 12.sp, color = Color(0xFFC9C0D6))
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp), verticalAlignment = Alignment.Bottom) {
                Txt("원정 고르기", size = 14.sp, weight = FontWeight.Black)
                Spacer(Modifier.weight(1f))
                Txt("시작 층: 지하 1층", size = 11.sp, color = C.Muted)
            }
            ModeCard("hero", "솔로 원정", "턴제", false, "혼자 · 내가 움직일 때만 시간이 흘러요", selected = true) {}
            ModeCard("ally", "파티 원정", "실시간", true, "서버 연결 후 열려요", selected = false) { app.toast("파티 원정은 서버를 붙이는 다음 단계에서 열려요") }
            ModeCard("skeleton", "오늘의 도전", "실시간", true, "서버 연결 후 열려요", selected = false) { app.toast("오늘의 도전도 서버를 붙인 뒤에 열려요") }
            Row(
                Modifier.fillMaxWidth().panel(C.Panel2, C.Line, 12.dp).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Row {
                        Txt("Lv.${h.level}", size = 11.sp, weight = FontWeight.Bold)
                        Txt("  다음 레벨까지 ${need - h.xp}", size = 11.sp, color = C.Muted)
                    }
                    Bar(h.xp.toFloat() / need, C.Gold, Color(0xFF2A2210), 5.dp, Modifier.padding(top = 6.dp))
                }
                Column(horizontalAlignment = Alignment.End) {
                    Txt("원정 ${m.runs.size}번", size = 11.sp, color = C.Muted)
                    Txt("쓰러뜨린 적 ${fmt(m.totalKills)}", size = 11.sp, color = C.Muted)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (saved != null) {
                    Press(Modifier.height(60.dp).panel(C.Panel, C.Line2, 10.dp).padding(horizontal = 14.dp), onClick = { app.startRun(true) }) {
                        Txt("새로 시작", size = 13.sp, weight = FontWeight.Bold)
                    }
                }
                StartButton(
                    if (saved != null) "이어하기 · 지하 ${saved.level.depth}층" else "차원의 문으로 들어가기",
                    if (saved != null) "솔로 · 턴 ${fmt(saved.turn)}에서 멈춤" else "솔로 · 턴제 · 지하 1층부터",
                    Modifier.weight(1f),
                ) { app.startRun(false) }
            }
        }
        NavBar(app, "lobby", Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
fun StartButton(title: String, sub: String?, modifier: Modifier = Modifier, violet: Boolean = false, onClick: () -> Unit) {
    val top = if (violet) Color(0xFFB48CFF) else Color(0xFFF2C14E)
    val bottom = if (violet) C.Violet else Color(0xFFD1952A)
    val shade = if (violet) Color(0xFF3A2070) else Color(0xFF7A5A14)
    Press(
        modifier.heightIn(min = 60.dp)
            .drawBehind { drawRoundRect(shade, Offset(0f, 4.dp.toPx()), size, CornerRadius(14.dp.toPx())) }
            .clip(RoundedCornerShape(14.dp)).background(Brush.verticalGradient(listOf(top, bottom))),
        onClick = onClick,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Txt(title, size = 16.sp, color = if (violet) Color.White else C.Ink, weight = FontWeight.Black)
            if (sub != null) Txt(sub, size = 11.sp, color = Color(0xFF5A3A08), weight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ModeCard(sprite: String, title: String, tag: String, realtime: Boolean, sub: String, selected: Boolean, onClick: () -> Unit) {
    Press(
        Modifier.fillMaxWidth().heightIn(min = 60.dp)
            .panel(if (selected) Color(0xFF221C12) else C.Panel, if (selected) C.Gold else C.Line, 12.dp, if (selected) 2.dp else 1.dp)
            .padding(start = 8.dp, end = 14.dp),
        onClick = onClick, align = Alignment.CenterStart,
    ) {
        val a = if (realtime) 0.55f else 1f
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(C.Bg), contentAlignment = Alignment.Center) { Sprite(sprite, 30.dp, alpha = a) }
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Txt(title, size = 14.sp, weight = FontWeight.Black, color = C.Text.copy(alpha = a))
                    Tag(tag, realtime)
                }
                Txt(sub, size = 11.sp, color = C.Muted)
            }
            if (selected) Box(Modifier.size(18.dp).clip(CircleShape).background(C.Gold).padding(5.dp).clip(CircleShape).background(Color(0xFF221C12)))
            else Txt("준비 중", size = 10.sp, color = C.Muted, weight = FontWeight.Bold)
        }
    }
}

@Composable
fun NavBar(app: AppState, on: String, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().height(64.dp).background(C.Panel2).drawBehind {
            drawRect(C.Line, size = Size(size.width, 1.dp.toPx()))
        },
    ) {
        for ((id, label, icon) in listOf(
            Triple("lobby", "로비", Ico.HOME), Triple("stash", "창고", Ico.STASH), Triple("shop", "상점", Ico.SHOP),
            Triple("friends", "친구", Ico.FRIENDS), Triple("records", "기록", Ico.RECORDS),
        )) {
            val color = if (on == id) C.Gold2 else Color(0xFF6F667C)
            Press(Modifier.weight(1f).height(64.dp), onClick = {
                when (id) {
                    "lobby" -> app.show(Screen.LOBBY)
                    "records" -> app.show(Screen.RECORDS)
                    else -> app.toast("${label}은(는) 다음 단계에서 열려요")
                }
            }) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    LineIcon(icon, 22.dp, color, view = 20f, stroke = 2f)
                    Txt(label, size = 10.sp, color = color, weight = FontWeight.Bold)
                }
            }
        }
    }
}

/** 디자인 시안의 「차원의 도서관」 장면(384×260)을 캔버스로 그린다 */
@Composable
fun LibraryScene(heroName: String, modifier: Modifier = Modifier) {
    var spin = 30f
    var float = 0.5f
    var bob = 0f
    var walk = 0.3f
    if (!Motion.frozen) {
        val tr = rememberInfiniteTransition(label = "scene")
        spin = tr.animateFloat(0f, 360f, infiniteRepeatable(tween(6000, easing = LinearEasing)), label = "spin").value
        float = tr.animateFloat(0f, 1f, infiniteRepeatable(tween(1200), RepeatMode.Reverse), label = "float").value
        bob = tr.animateFloat(0f, 1f, infiniteRepeatable(tween(1000, easing = LinearEasing)), label = "bob").value
        walk = tr.animateFloat(0f, 1f, infiniteRepeatable(tween(8000, easing = LinearEasing)), label = "walk").value
    }
    val measurer = rememberTextMeasurer(cacheSize = 32)
    Canvas(modifier) {
        val k = size.width / 384f
        fun r(x: Float, y: Float, w: Float, h: Float, c: Color) = drawRect(c, Offset(x * k, y * k), Size(w * k, h * k))
        fun label(text: String, x: Float, y: Float, color: Color, sizeSp: Float = 10f, bg: Boolean = true, bold: Boolean = true) {
            val l = measurer.measure(text, TextStyle(color = color, fontSize = (sizeSp * k / density / fontScale).sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal))
            if (bg) drawRoundRect(Color(0xCC08070A), Offset(x * k, y * k), Size(l.size.width + 8 * k, l.size.height.toFloat()), CornerRadius(3 * k))
            drawText(l, topLeft = Offset(x * k + (if (bg) 4 * k else 0f), y * k))
        }
        val bobY = if (bob < 0.5f) 0f else -2f
        val floatY = -5f * float

        // 바닥과 격자
        r(0f, 0f, 384f, 260f, Color(0xFF1D1828))
        var gx = 0f
        while (gx < 384f) { r(gx, 0f, 1f, 260f, Color(0x40000000)); gx += 24f }
        var gy = 0f
        while (gy < 260f) { r(0f, gy, 384f, 1f, Color(0x40000000)); gy += 24f }
        r(0f, 0f, 384f, 104f, Color(0xFF3A2416))
        // 책장 두 개
        for (sx in listOf(6f, 232f)) shelf(sx * k, 6 * k, 146 * k, 92 * k, k)
        r(0f, 100f, 384f, 6f, Color(0xFF241610))
        // 붉은 융단
        r(172f, 104f, 40f, 156f, Color(0xFF5A1A24)); r(175f, 104f, 34f, 156f, Color(0xFF7A2430))
        // 차원의 문
        val arch = Path().apply {
            addRoundRect(androidx.compose.ui.geometry.RoundRect(152 * k, 2 * k, 232 * k, 106 * k, topLeftCornerRadius = CornerRadius(40 * k), topRightCornerRadius = CornerRadius(40 * k)))
        }
        val outer = Path().apply {
            addRoundRect(androidx.compose.ui.geometry.RoundRect(146 * k, -4 * k, 238 * k, 106 * k, topLeftCornerRadius = CornerRadius(46 * k), topRightCornerRadius = CornerRadius(46 * k)))
        }
        val mid = Path().apply {
            addRoundRect(androidx.compose.ui.geometry.RoundRect(148 * k, -2 * k, 236 * k, 106 * k, topLeftCornerRadius = CornerRadius(44 * k), topRightCornerRadius = CornerRadius(44 * k)))
        }
        drawPath(outer, Color(0xFF3A2416)); drawPath(mid, Color(0xFF8A6A2A)); drawPath(arch, Color(0xFF0A0812))
        val pc = Offset(192 * k, 46 * k)
        rotate(spin, pc) {
            drawCircle(
                Brush.sweepGradient(listOf(C.Violet, Color(0xFF4FD1E6), Color(0xFF1A1030), Color(0xFFB48CFF), Color(0xFF4FD1E6), C.Violet), pc),
                32 * k, pc, alpha = 0.85f,
            )
        }
        drawCircle(Brush.radialGradient(0f to Color(0xFFE8F8FF), 0.18f to Color(0x99C8B4FF), 0.62f to Color(0x000A0812), center = pc, radius = 32 * k), 32 * k, pc)
        val gateL = measurer.measure("차원의 문", TextStyle(color = C.Lilac, fontSize = (9 * k / density / fontScale).sp, fontWeight = FontWeight.Bold))
        drawText(gateL, topLeft = Offset(192 * k - gateL.size.width / 2f, 84 * k))
        // 은은한 빛과 가장자리 어둠
        drawRect(
            Brush.radialGradient(
                0f to Color(0x2E8C78FF), (90f / 260f) to Color(0x0D8C78FF), (150f / 260f) to Color(0x0006040A), 1f to Color(0x8006040A),
                center = Offset(192 * k, 160 * k), radius = 260 * k,
            ),
        )
        drawCircle(Brush.radialGradient(listOf(Color(0x6696C8FF), Color(0x0096C8FF)), center = Offset(192 * k, 156 * k), radius = 50 * k), 50 * k, Offset(192 * k, 156 * k))
        // 받침대와 떠 있는 구슬
        val ped = Path().apply {
            moveTo(180.8f * k, 160 * k); lineTo(203.2f * k, 160 * k); lineTo(197.6f * k, 180 * k); lineTo(186.4f * k, 180 * k); close()
        }
        drawPath(ped, Color(0xFF4A3020)); r(180.8f, 160f, 22.4f, 3f, Color(0xFF8A6A2A))
        val orb = Offset(192 * k, (150 + floatY) * k)
        drawCircle(Color(0x558AD8FF), 14 * k, orb)
        drawCircle(Brush.radialGradient(0f to Color.White, 0.35f to Color(0xFF8AD8FF), 0.8f to C.Violet, center = Offset(orb.x - 3 * k, orb.y - 3 * k), radius = 12 * k), 10 * k, orb)
        // 떠다니는 책
        drawBook(128 * k, (114 + floatY) * k, 2 * k, Color(0xFF7A2430))
        drawBook(262 * k, (236 - 5 * (1 - float)) * k, 2 * k, Color(0xFF2A4A8A))
        drawBook(40 * k, (150 + floatY * 0.6f) * k, 2 * k, Color(0xFF2A6A3A))
        drawBook(338 * k, (108 - 5 * (1 - float)) * k, 2 * k, Color(0xFF6A3A8A))
        // 의뢰 게시판
        r(16f, 112f, 40f, 30f, Color(0xFF3A2410)); r(18f, 114f, 36f, 26f, Color(0xFF5A3A20))
        r(22f, 118f, 28f, 3f, Color(0xFFE8DCC0)); r(22f, 124f, 18f, 3f, Color(0xFFE8DCC0)); r(22f, 130f, 28f, 3f, Color(0xFFE8DCC0))
        label("의뢰 게시판", 10f, 144f, Color(0xFFC9C0D6), 9f, bold = false)
        // 떠돌이 상인의 좌판
        var cx = 306f
        var ci = 0
        while (cx < 372f) { r(cx, 176f, minOf(11f, 372f - cx), 14f, if (ci % 2 == 0) Color(0xFF3A2A5A) else Color(0xFFE8DCC0)); cx += 11f; ci++ }
        r(310f, 190f, 58f, 26f, Color(0xFF5A3A20)); r(310f, 213f, 58f, 3f, Color(0xFF3A2410))
        drawSprite("mage", 324 * k, (152 + bobY) * k, 30 * k, hueRotate(40f))
        label("떠돌이 상인", 308f, 220f, C.Coin, 9f, bold = false)
        // 사서
        val bubble = measurer.measure("어서 와요, 원정대!", TextStyle(color = Color(0xFF1A1208), fontSize = (10 * k / density / fontScale).sp, fontWeight = FontWeight.Bold))
        drawRoundRect(Color(0xFFF4ECD8), Offset(62 * k, 76 * k), Size(bubble.size.width + 16 * k, bubble.size.height + 8 * k), CornerRadius(8 * k))
        drawText(bubble, topLeft = Offset(70 * k, 80 * k))
        drawSprite("hero", 84 * k, (104 + bobY) * k, 36 * k, hueRotate(200f))
        label("사서 하늘곰", 82f, 140f, C.Text)
        // 걸어 다니는 밤까마귀
        val wx = -36f * (if (walk < 0.5f) walk * 2 else (1 - walk) * 2)
        val wxs = (wx / 2.25f).toInt() * 2.25f
        drawSprite("mage", (280 + wxs) * k, 92 * k, 36 * k, hueRotate(260f))
        label("밤까마귀", 272f + wxs, 128f, C.Text)
        // 손님들
        drawSprite("ally", 30 * k, 192 * k, 36 * k, hueRotate(90f)); label("루나", 34f, 228f, C.Text)
        drawSprite("ally", 236 * k, 154 * k, 36 * k); label("세린", 238f, 190f, Color(0xFF4FD1E6))
        drawSprite("mage", 196 * k, (190 + bobY) * k, 36 * k); label("도윤", 198f, 226f, C.Green)
        drawSprite("hero", 126 * k, 160 * k, 36 * k); label(heroName, 126f, 196f, Color(0xFFFFD23F))
        // 장소 이름표
        val place = measurer.measure("차원의 도서관", TextStyle(color = C.Lilac, fontSize = (11 * k / density / fontScale).sp, fontWeight = FontWeight.Bold))
        val pw = place.size.width + 20 * k
        val ph = place.size.height + 10 * k
        val py = 252 * k - ph
        drawRoundRect(Color(0xE60D0B10), Offset(8 * k, py), Size(pw, ph), CornerRadius(14 * k))
        drawRoundRect(Color(0xFF5A3A8A), Offset(8 * k, py), Size(pw, ph), CornerRadius(14 * k), style = androidx.compose.ui.graphics.drawscope.Stroke(1 * k))
        drawText(place, topLeft = Offset(18 * k, py + 5 * k))
    }
}

/** 책이 꽂힌 책장 한 칸 */
private fun DrawScope.shelf(x: Float, y: Float, w: Float, h: Float, k: Float) {
    val pattern = listOf(
        5f to Color(0xFF6A2A3A), 4f to Color(0xFF2A4A6A), 3f to Color(0xFF8A6A2A), 5f to Color(0xFF3A2A5A), 1f to Color(0xFF0D0B10),
        4f to Color(0xFF2A5A3A), 3f to Color(0xFF7A3A2A), 5f to Color(0xFF2A3A5A), 2f to Color(0xFF0D0B10),
    )
    var bx = 0f
    var i = 0
    while (bx < w) {
        val (bw, c) = pattern[i % pattern.size]
        val ww = minOf(bw * k, w - bx)
        drawRect(c, Offset(x + bx, y), Size(ww, h))
        bx += bw * k; i++
    }
    var sy = 0f
    while (sy < h) {
        drawRect(Color(0xFF4A3020), Offset(x, y + sy), Size(w, minOf(4 * k, h - sy)))
        sy += 23 * k
    }
}
