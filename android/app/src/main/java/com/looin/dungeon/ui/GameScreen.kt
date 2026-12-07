package com.looin.dungeon.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.looin.dungeon.core.Game
import com.looin.dungeon.core.ITEMS
import com.looin.dungeon.core.ItemUse
import com.looin.dungeon.core.MAX_INV
import com.looin.dungeon.core.MONSTERS
import com.looin.dungeon.core.SKILLS
import com.looin.dungeon.core.SKILL_ORDER
import com.looin.dungeon.core.Tile
import com.looin.dungeon.core.tileAt
import com.looin.dungeon.core.xpForLevel

@Composable
fun GameScreen(app: AppState) {
    val g = app.game ?: return
    @Suppress("UNUSED_VARIABLE") val t = app.tick // 게임 상태가 바뀌면 다시 그린다
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val land = maxWidth > maxHeight && maxHeight < 600.dp
        if (land) {
            Row(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.width(184.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HudTop(app, g, compact = true)
                    Chips(g, compact = true)
                    Spacer(Modifier.weight(1f))
                    Dpad(app)
                }
                MapBox(app, g, Modifier.weight(1f).fillMaxHeight())
                Column(Modifier.width(184.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LogLine(app, g)
                    QuickRow(app, g, compact = true)
                    Spacer(Modifier.weight(1f))
                    ActCluster(app, g)
                }
            }
        } else {
            Column(
                Modifier.fillMaxHeight().widthIn(max = 520.dp).fillMaxWidth().align(Alignment.TopCenter).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HudTop(app, g, compact = false)
                Chips(g, compact = false)
                MapBox(app, g, Modifier.weight(1f).fillMaxWidth().heightIn(min = 160.dp))
                LogLine(app, g)
                QuickRow(app, g, compact = false)
                Row(Modifier.fillMaxWidth().height(156.dp)) {
                    Dpad(app)
                    Spacer(Modifier.weight(1f))
                    ActCluster(app, g)
                }
            }
        }
        Sheets(app, g, land)
    }
}

// ───────── 위쪽: 초상화·체력 ─────────

@Composable
private fun HudTop(app: AppState, g: Game, compact: Boolean) {
    val p = g.p
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp)) {
        Avatar(p.level, if (compact) 38.dp else 46.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Txt(p.name, size = if (compact) 13.sp else 15.sp, weight = FontWeight.Black, maxLines = 1)
                if (!compact) Txt(" 전사", size = 11.sp, color = C.Soft)
                Spacer(Modifier.weight(1f))
                Txt("${p.hp} / ${p.maxHp}", size = 11.sp)
            }
            Bar(p.hp.toFloat() / p.maxHp, Color(0xFFE04A4A), Color(0xFF2A1215), 8.dp)
            Bar(p.mp.toFloat() / p.maxMp, Color(0xFF4A8AE0), Color(0xFF121A2E), 4.dp)
            Bar(p.xp.toFloat() / xpForLevel(p.level), C.Gold, Color(0xFF2A2210), 3.dp)
        }
        if (!compact) {
            Column(horizontalAlignment = Alignment.End) {
                Txt("지하 ${g.lv.depth}층", size = 13.sp, weight = FontWeight.Black)
                Txt("솔로 · 턴 ${fmt(g.state.turn)}", size = 11.sp, color = C.Solo)
            }
        }
        Press(Modifier.size(if (compact) 36.dp else 44.dp).panel(C.Panel, C.Line, 10.dp), onClick = { app.menu = true }) {
            LineIcon(Ico.MENU, 20.dp, C.Text, view = 20f, stroke = 2f)
        }
    }
}

@Composable
private fun Chips(g: Game, compact: Boolean) {
    val p = g.p
    val turn = g.state.turn
    @Composable
    fun RowScope.Meter(label: String, v: Int, color: Color, bg: Color) {
        val c = if (v < 150) Color(0xFFFF6A6A) else color
        Row(
            Modifier.weight(1f).panel(C.Panel, C.Line, 7.dp).padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Txt(label, size = 11.sp, color = c, weight = FontWeight.Bold)
            Bar(v / 1000f, c, bg, 5.dp, Modifier.weight(1f))
        }
    }
    @Composable
    fun Status(text: String, color: Color, bg: Color = C.Panel, line: Color = C.Line) {
        Box(Modifier.panel(bg, line, 7.dp).padding(horizontal = 8.dp, vertical = 4.dp)) {
            Txt(text, size = 11.sp, color = color, weight = FontWeight.Bold, maxLines = 1)
        }
    }
    @Composable
    fun Statuses() {
        if (p.poison > 0) Status("독 ${p.poison}", C.Red, Color(0xFF3A1418), Color(0xFF5A2A30))
        if (p.torchUntil > turn) Status("횃불 ${p.torchUntil - turn}", Color(0xFFFF9A3D))
        if (p.shieldUntil > turn) Status("방패 ${p.shieldUntil - turn}", C.Solo)
    }
    if (compact) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Meter("허기", p.hunger, Color(0xFFF0A05A), Color(0xFF2A1D10))
                Meter("갈증", p.thirst, Color(0xFF4AC0D8), Color(0xFF10222A))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { Statuses() }
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Meter("허기", p.hunger, Color(0xFFF0A05A), Color(0xFF2A1D10))
            Meter("갈증", p.thirst, Color(0xFF4AC0D8), Color(0xFF10222A))
            Statuses()
        }
    }
}

// ───────── 지도와 그 위의 표시 ─────────

@Composable
private fun MapBox(app: AppState, g: Game, modifier: Modifier) {
    Box(modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xFF08070A))) {
        MapView(app, g, Modifier.fillMaxSize())
        // 턴 표시
        Row(
            Modifier.align(Alignment.TopStart).padding(8.dp).panel(Color(0xEB10182C), Color(0xFF2C4A80), 8.dp).padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFF5A9AFF)))
            Txt("지하 ${g.lv.depth}층 · 턴 ${fmt(g.state.turn)} · 내 차례", size = 11.sp, color = Color(0xFFB8D0FF), weight = FontWeight.Bold, maxLines = 1)
        }
        // 픽셀 / ASCII
        Row(
            Modifier.align(Alignment.TopEnd).padding(8.dp).panel(Color(0xE00D0B10), C.Line, 10.dp).padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            for ((label, on) in listOf("픽셀" to false, "ASCII" to true)) {
                val sel = app.ascii == on
                Press(
                    Modifier.height(36.dp).widthIn(min = 54.dp).clip(RoundedCornerShape(7.dp)).background(if (sel) C.Gold else Color.Transparent).padding(horizontal = 10.dp),
                    onClick = { app.ascii = on },
                ) { Txt(label, size = 12.sp, color = if (sel) C.Ink else C.Soft, weight = FontWeight.Bold) }
            }
        }
        // 눌러서 이동 중
        if (app.path.isNotEmpty()) {
            val d = app.path.last()
            val m = g.monsterAt(d.x, d.y)
            val it = g.lv.items.firstOrNull { o -> o.x == d.x && o.y == d.y }
            val name = when {
                m != null -> MONSTERS.getValue(m.kind).name
                it != null -> g.itemName(it.item.kind)
                g.lv.tileAt(d.x, d.y) == Tile.STAIRS -> "계단"
                else -> "고른 곳"
            }
            Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(8.dp).panel(Color(0xEB0D0B10), Color(0xFF5A4416), 10.dp)
                    .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Txt("${name}까지 ${app.path.size}칸 · 한 칸에 1턴씩", Modifier.weight(1f), size = 12.sp, color = C.Gold2, maxLines = 1)
                Press(Modifier.height(36.dp).panel(C.Cell, C.Line2, 8.dp).padding(horizontal = 12.dp), onClick = { app.stopAuto() }) {
                    Txt("멈추기", size = 12.sp, weight = FontWeight.Bold)
                }
            }
        }
        if (g.state.dead != null) {
            Box(Modifier.fillMaxSize().background(Color(0x8C28060A)), contentAlignment = Alignment.Center) {
                Txt("쓰러졌다", size = 34.sp, color = Color(0xFFFF5A5A), weight = FontWeight.Black)
            }
        }
    }
}

@Composable
private fun LogLine(app: AppState, g: Game) {
    val lines = g.state.log.takeLast(2)
    Press(Modifier.fillMaxWidth().height(50.dp).panel(C.Panel2, C.Line, 10.dp).padding(horizontal = 12.dp, vertical = 5.dp), onClick = { app.log = true }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f)) {
                for (l in lines) Txt(l.t, size = 12.sp, color = logColor(l.k), maxLines = 1)
            }
            LineIcon(Ico.CHEVRON, 16.dp, C.Muted, view = 16f, stroke = 2f)
        }
    }
}

@Composable
private fun QuickRow(app: AppState, g: Game, compact: Boolean) {
    val kinds = if (compact) QUICK.take(3) else QUICK
    Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)) {
        for (k in kinds) {
            val it = g.p.inv.firstOrNull { i -> i.kind == k }
            Press(
                Modifier.size(if (compact) 40.dp else 52.dp, if (compact) 44.dp else 52.dp).panel(C.Cell, C.Line2, 10.dp),
                onClick = { app.quick(k) },
            ) {
                Sprite(Sprites.item(k), if (compact) 26.dp else 30.dp, alpha = if (it != null) 1f else 0.4f)
                Txt("${it?.qty ?: 0}", Modifier.align(Alignment.BottomEnd).padding(end = 4.dp, bottom = 1.dp), size = 11.sp, weight = FontWeight.Bold,
                    color = if (it != null) C.Text else C.Muted)
            }
        }
        Press(
            Modifier.weight(1f).height(if (compact) 44.dp else 52.dp).panel(Color(0xFF2A2210), Color(0xFF5A4416), 10.dp),
            onClick = { app.openBag() },
        ) {
            if (compact) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    LineIcon(Ico.BAG, 16.dp, C.Gold2, view = 20f, stroke = 2f)
                    Txt("가방 ${g.p.inv.size}", size = 10.sp, color = C.Gold2, weight = FontWeight.Bold)
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LineIcon(Ico.BAG, 18.dp, C.Gold2, view = 20f, stroke = 2f)
                    Txt("가방", size = 13.sp, color = C.Gold2, weight = FontWeight.Bold)
                    Txt("${g.p.inv.size}/$MAX_INV", size = 13.sp, color = Color(0xFFA58A5A))
                }
            }
        }
    }
}

// ───────── 방향 패드 ─────────

@Composable
private fun Dpad(app: AppState) {
    Column(
        Modifier.size(156.dp).panel(C.Panel, C.Line, 26.dp).padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (dy in -1..1) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (dx in -1..1) {
                    val cell = Modifier.weight(1f).fillMaxHeight()
                    if (dx == 0 && dy == 0) {
                        Press(cell.panel(Color(0xFF1A1620), C.Line2, 10.dp), onClick = { app.waitTurn() }) {
                            Txt("쉬기", size = 11.sp, color = C.Soft, weight = FontWeight.Bold)
                        }
                    } else {
                        val big = dx == 0 || dy == 0
                        Press(cell.clip(RoundedCornerShape(10.dp)).background(Color(0xFF26212D)), onClick = { app.move(dx, dy) }) {
                            val d = if (big) when {
                                dy == -1 -> "M9 3l7 10H2z"
                                dy == 1 -> "M9 15L2 5h14z"
                                dx == -1 -> "M3 9l10-7v14z"
                                else -> "M15 9L5 16V2z"
                            } else when {
                                dx == -1 && dy == -1 -> "M1 1h9L1 10z"
                                dx == 1 && dy == -1 -> "M11 1H2l9 9z"
                                dx == -1 -> "M1 11h9L1 2z"
                                else -> "M11 11H2l9-9z"
                            }
                            if (big) LineIcon(d, 18.dp, Color(0xFFC9C0D6), view = 18f, fill = true)
                            else LineIcon(d, 12.dp, Color(0xFF6F667C), view = 12f, fill = true)
                        }
                    }
                }
            }
        }
    }
}

// ───────── 공격 버튼을 가운데 둔 원형 묶음 ─────────

@Composable
private fun ActCluster(app: AppState, g: Game) {
    val t = app.target()
    val here = g.itemsHere().isNotEmpty()
    val tile = g.hereTile()
    val (ctxLabel, ctxIcon, ctxOn) = when {
        here -> Triple("줍기", Ico.PICK, true)
        tile == Tile.STAIRS -> Triple("내려가기", Ico.STAIRS, true)
        tile == Tile.WATER -> Triple("마시기", Ico.DROP, true)
        else -> Triple("줍기", Ico.PICK, false)
    }
    Box(Modifier.size(184.dp, 156.dp)) {
        // 바탕 고리: 공격 버튼(중심 138,108)을 반지름 76으로 감싼다
        Canvas(Modifier.matchParentSize()) {
            val k = size.width / 184f
            val c = Offset(138 * k, 108 * k)
            val r = 76 * k
            val tl = Offset(c.x - r, c.y - r)
            val sz = Size(r * 2, r * 2)
            drawArc(Color(0xFF2E2836), 172f, 106f, false, tl, sz, style = Stroke(58 * k, cap = StrokeCap.Round))
            drawArc(Color(0xFF16131A), 172f, 106f, false, tl, sz, style = Stroke(56 * k, cap = StrokeCap.Round))
            drawCircle(Color(0xFF16131A), 51 * k, c)
            drawCircle(Color(0xFF2E2836), 51 * k, c, style = Stroke(1 * k))
        }
        RingButton(39.dp, 85.dp, 46.dp, ctxLabel, if (ctxOn) "hot" else "", onClick = { app.contextAction() }) {
            LineIcon(ctxIcon, 16.dp, if (ctxOn) C.Gold2 else C.Text, view = 20f, stroke = 2f)
        }
        RingButton(59.dp, 29.dp, 50.dp, "능력", if (app.skills) "abilOn" else "abil", onClick = { app.toggleSkills() }) {
            SkillIcon("spin", 18.dp, if (app.skills) Color.White else Color(0xFFD4C0FF))
        }
        RingButton(115.dp, 9.dp, 46.dp, "살펴보기", "", onClick = { app.look() }) {
            LineIcon(Ico.LOOK, 16.dp, C.Text, view = 20f, stroke = 2f)
        }
        // 공격
        Press(
            Modifier.offset(94.dp, 64.dp).size(88.dp)
                .drawBehind { drawCircle(Color(0xFF7A5A14), size.width / 2, Offset(size.width / 2, size.height / 2 + 4.dp.toPx())) }
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color(0xFFFFD46A), Color(0xFFD1952A)), center = Offset.Unspecified))
                .border(2.dp, Color(0xFFFFE08A), CircleShape),
            onClick = { app.attack() },
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Sprite("longsword", 26.dp, filter = if (t == null) desaturate() else null)
                Txt("공격", size = 14.sp, color = C.Ink, weight = FontWeight.Black)
                Txt(
                    t?.let { MONSTERS.getValue(it.kind).name } ?: "대상 없음", Modifier.widthIn(max = 76.dp),
                    size = 9.sp, color = Color(0xFF5A3A08), weight = FontWeight.Bold, maxLines = 1, align = TextAlign.Center,
                )
            }
            if (t == null) Box(Modifier.matchParentSize().background(Color(0x40000000), CircleShape))
        }
    }
}

private fun desaturate(): ColorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.4f) })

@Composable
private fun RingButton(x: Dp, y: Dp, size: Dp, label: String, style: String, onClick: () -> Unit, icon: @Composable () -> Unit) {
    val (bg, line, fg) = when (style) {
        "hot" -> Triple(Color(0xFF2A2210), C.Gold, C.Gold2)
        "abil" -> Triple(Color(0xFF2A1F40), Color(0xFF7A5AD0), Color(0xFFD4C0FF))
        "abilOn" -> Triple(C.Violet, C.Lilac, Color.White)
        else -> Triple(Color(0xFF221E29), Color(0xFF4A4256), C.Text)
    }
    Press(
        Modifier.offset(x, y).size(size)
            .drawBehind { drawCircle(Color(0xFF0A080C), this.size.width / 2, Offset(this.size.width / 2, this.size.height / 2 + 3.dp.toPx())) }
            .then(if (style.startsWith("abil")) Modifier.drawBehind { drawCircle(Color(0x407A4AD6), this.size.width / 2 + 3.dp.toPx()) } else Modifier)
            .clip(CircleShape).background(bg).border(1.dp, line, CircleShape),
        onClick = onClick,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            icon()
            Txt(label, size = 10.sp, color = fg, weight = FontWeight.Bold, maxLines = 1)
        }
    }
}

// ───────── 겹쳐 뜨는 창: 능력·가방·기록·메뉴 ─────────

@Composable
private fun Sheets(app: AppState, g: Game, land: Boolean) {
    if (app.skills) {
        Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null) { app.skills = false })
        Box(Modifier.fillMaxSize().padding(start = if (land) 204.dp else 10.dp, end = if (land) 204.dp else 10.dp, bottom = if (land) 12.dp else 176.dp), contentAlignment = Alignment.BottomCenter) {
            SkillPanel(app, g)
        }
    }
    if (app.bag) Sheet(app, land) { BagSheet(app, g) }
    if (app.log) Sheet(app, land) { LogSheet(app, g) }
    if (app.menu) Sheet(app, land) {
        SheetHead("메뉴", null) { app.menu = false }
        MenuItem("조작법 보기", null, false) { app.menu = false; app.help = true }
        MenuItem("원정을 멈추고 도서관으로 돌아가기", "쓰러진 것과 똑같이 정산돼요", true) { app.giveUp() }
    }
    if (app.help) Sheet(app, land) {
        SheetHead("조작법", null) { app.help = false }
        for ((h, b) in listOf(
            "이동" to "방향 패드로 한 칸씩, 또는 지도를 눌러 그곳까지 자동으로 걸어가요. 새 적이 보이면 멈춰요.",
            "공격" to "적에게 부딪히거나 공격 버튼. 지도에서 적을 누르면 대상이 돼요.",
            "턴제" to "내가 행동할 때만 1턴이 흘러요. 쉬기도 1턴이에요.",
            "생존" to "허기는 빵·고기로, 갈증은 물웅덩이에서 마시기로 채워요.",
            "뒤로" to "휴대폰의 뒤로 가기 버튼은 창을 닫거나 메뉴를 열어요.",
        )) {
            Txt(
                androidx.compose.ui.text.buildAnnotatedString {
                    pushStyle(androidx.compose.ui.text.SpanStyle(color = C.Gold2, fontWeight = FontWeight.Bold)); append("$h  "); pop()
                    append(b)
                },
                size = 13.sp, color = Color(0xFFC9C0D6), lineHeight = 21.sp,
            )
        }
    }
}

@Composable
private fun SkillPanel(app: AppState, g: Game) {
    Column(
        Modifier.widthIn(max = 500.dp).fillMaxWidth().shadow(16.dp, RoundedCornerShape(16.dp)).panel(Color(0xFF15111D), Color(0xFF5A3A8A), 16.dp)
            .clickable(remember { MutableInteractionSource() }, null) {}.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Txt("능력 고르기", size = 15.sp, weight = FontWeight.Black)
            Txt("마나 ${g.p.mp} / ${g.p.maxMp}", size = 11.sp, color = Color(0xFFA594C8))
            Spacer(Modifier.weight(1f))
            CloseButton { app.skills = false }
        }
        for (row in SKILL_ORDER.chunked(3)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (id in row) {
                    val s = SKILLS.getValue(id)
                    val st = g.skillState(id)
                    val locked = g.p.level < s.learn
                    Press(
                        Modifier.weight(1f).height(76.dp).panel(Color(0xFF1C1628), Color(0xFF4A3A6A), 12.dp),
                        enabled = st.ok, onClick = { app.useSkill(id) },
                    ) {
                        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            val a = if (st.ok) 1f else 0.42f
                            Box(Modifier.size(22.dp)) { SkillIcon(if (locked) "lock" else s.icon, 22.dp, C.Lilac.copy(alpha = a)) }
                            Txt(s.name, size = 13.sp, color = C.Text.copy(alpha = a), weight = FontWeight.Bold, maxLines = 1)
                            Txt(if (locked) st.why else "마나 ${s.mp}", size = 10.sp, color = Color(0xFFA594C8).copy(alpha = a))
                        }
                        if (!st.ok && !locked) Txt(st.why, Modifier.align(Alignment.TopEnd).padding(end = 6.dp, top = 4.dp), size = 10.sp, color = C.Red, weight = FontWeight.Bold)
                    }
                }
            }
        }
        val tg = app.target()
        Txt("솔로 모드: 고르는 동안 시간이 멈춰요 · 대상: ${tg?.let { MONSTERS.getValue(it.kind).name } ?: "없음"}", size = 11.sp, color = C.Solo)
    }
}

@Composable
private fun Sheet(app: AppState, land: Boolean, content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color(0x99050408)).clickable(remember { MutableInteractionSource() }, null) { app.closeSheets() },
        contentAlignment = Alignment.BottomCenter,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            val maxH = maxHeight * if (land) 0.96f else 0.86f
            Column(
                Modifier.widthIn(max = 520.dp).fillMaxWidth().heightIn(max = maxH)
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)).background(Color(0xFF15121A))
                    .border(1.dp, C.Line2, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .clickable(remember { MutableInteractionSource() }, null) {}
                    .verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) { content() }
        }
    }
}

@Composable
private fun SheetHead(title: String, sub: String?, onClose: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Txt(title, size = 15.sp, weight = FontWeight.Black)
        if (sub != null) Txt(sub, size = 13.sp, color = C.Muted)
        Spacer(Modifier.weight(1f))
        CloseButton(onClose)
    }
}

@Composable
private fun MenuItem(label: String, sub: String?, danger: Boolean, onClick: () -> Unit) {
    Press(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).panel(C.Cell, if (danger) Color(0xFF5A2A30) else C.Line2, 12.dp).padding(horizontal = 14.dp, vertical = 8.dp),
        onClick = onClick, align = Alignment.CenterStart,
    ) {
        Column {
            Txt(label, size = 14.sp, color = if (danger) C.Red else C.Text, weight = FontWeight.Bold)
            if (sub != null) Txt(sub, size = 11.sp, color = C.Muted)
        }
    }
}

@Composable
private fun BagSheet(app: AppState, g: Game) {
    val p = g.p
    val inv = p.inv
    SheetHead("가방", "${inv.size} / ${MAX_INV}칸 · 금화 ${fmt(p.gold)}") { app.bag = false }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (weapon in listOf(true, false)) {
            val kind = if (weapon) p.weapon else p.armor
            Row(
                Modifier.weight(1f).panel(C.Panel2, C.Line, 10.dp).padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Sprite(kind?.let { Sprites.item(it) } ?: if (weapon) "dagger" else "leather", 22.dp, alpha = if (kind != null) 1f else 0.3f)
                Txt(kind?.let { ITEMS.getValue(it).name } ?: if (weapon) "맨손" else "갑옷 없음", Modifier.weight(1f), size = 12.sp, maxLines = 1)
                Txt(if (weapon) "공격 ${g.atk()}" else "방어 ${g.def()}", size = 11.sp, color = C.Gold2, weight = FontWeight.Bold)
            }
        }
    }
    for (r in 0 until 4) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (c in 0 until 4) {
                val i = r * 4 + c
                val it = inv.getOrNull(i)
                val cell = Modifier.weight(1f).aspectRatio(1f)
                if (it == null) {
                    Box(cell.clip(RoundedCornerShape(10.dp)).border(1.dp, C.Line2.copy(alpha = 0.5f), RoundedCornerShape(10.dp)))
                } else {
                    val on = i == app.bagSel
                    Press(
                        cell.panel(if (on) Color(0xFF2A2210) else C.Cell, if (on) C.Gold else C.Line2, 10.dp, if (on) 2.dp else 1.dp),
                        onClick = { app.bagSel = i },
                    ) {
                        Sprite(Sprites.item(it.kind), 32.dp)
                        if (it.qty > 1) Txt("${it.qty}", Modifier.align(Alignment.BottomEnd).padding(end = 4.dp, bottom = 2.dp), size = 11.sp, weight = FontWeight.Bold)
                    }
                }
            }
        }
    }
    val sel = inv.getOrNull(app.bagSel)
    Column(Modifier.fillMaxWidth().panel(C.Panel2, C.Line, 12.dp).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (sel == null) Txt("가방이 비어 있어요.", color = C.Muted)
        else {
            val d = ITEMS.getValue(sel.kind)
            val verb = when (d.use) {
                ItemUse.DRINK -> "마시기"; ItemUse.EAT -> "먹기"; ItemUse.LIGHT -> "불 밝히기"; ItemUse.READ -> "읽기"
                ItemUse.WIELD -> "손에 쥐기"; ItemUse.WEAR -> "입기"; ItemUse.NONE -> ""
            }
            val stat = when {
                d.atk > 0 -> "공격 ${g.atk()} → ${p.baseAtk + d.atk}"
                d.def > 0 -> "방어 ${g.def()} → ${p.baseDef + d.def}"
                else -> ""
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Sprite(Sprites.item(sel.kind), 44.dp)
                Column {
                    Txt(g.describeItem(sel), size = 15.sp, weight = FontWeight.Bold)
                    if (stat.isNotEmpty()) Box(Modifier.padding(top = 4.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFF16301C)).padding(horizontal = 8.dp, vertical = 2.dp)) {
                        Txt(stat, size = 11.sp, color = C.Green, weight = FontWeight.Bold)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val i = app.bagSel
                if (verb.isNotEmpty()) GoldButton(verb, Modifier.weight(1f)) { app.useBagItem(i) }
                Press(Modifier.weight(1f).height(44.dp).panel(C.Cell, C.Line2, 10.dp), onClick = { app.dropBagItem(i) }) {
                    Txt("내려놓기", size = 13.sp, weight = FontWeight.Bold)
                }
            }
        }
    }
    Txt("솔로 모드: 가방을 여는 동안 시간이 멈춰요", size = 11.sp, color = C.Solo)
}

@Composable
fun GoldButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Press(
        modifier.height(44.dp).clip(RoundedCornerShape(10.dp)).background(Brush.verticalGradient(listOf(Color(0xFFF2C14E), Color(0xFFD1952A)))),
        onClick = onClick,
    ) { Txt(label, size = 13.sp, color = C.Ink, weight = FontWeight.Bold) }
}

@Composable
private fun LogSheet(app: AppState, g: Game) {
    SheetHead("모험 기록", "턴 ${fmt(g.state.turn)}") { app.log = false }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (l in g.state.log.takeLast(80).asReversed()) {
            Row {
                Txt("${l.turn}", Modifier.width(40.dp), size = 10.sp, color = Color(0xFF5A5363), mono = true)
                Txt(l.t, size = 13.sp, color = logColor(l.k), lineHeight = 19.sp)
            }
        }
    }
}
