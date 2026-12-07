package com.looin.dungeon.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.looin.dungeon.core.Game
import com.looin.dungeon.core.ITEMS
import com.looin.dungeon.core.MONSTERS
import com.looin.dungeon.core.MonsterKind
import com.looin.dungeon.core.Pos
import com.looin.dungeon.core.Tile
import com.looin.dungeon.core.idx
import com.looin.dungeon.core.inBounds
import com.looin.dungeon.core.tileAt
import kotlinx.coroutines.delay
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

private val ASCII_TILE = mapOf(
    Tile.FLOOR to ('.' to Color(0xFF4F4858)),
    Tile.WALL to ('#' to Color(0xFF8D8698)),
    Tile.CORRIDOR to ('#' to Color(0xFF5A5363)),
    Tile.DOOR to ('+' to Color(0xFFC48A4A)),
    Tile.WATER to ('~' to Color(0xFF4AA3E0)),
    Tile.STAIRS to ('>' to Color(0xFFFFFFFF)),
    Tile.TRAP to ('^' to Color(0xFFFF4D4D)),
)
private val ASCII_MON = mapOf(
    MonsterKind.RAT to Color(0xFFC9A07A), MonsterKind.GOBLIN to Color(0xFF6FD04A), MonsterKind.BAT to Color(0xFFA08AC0),
    MonsterKind.GOBLIN_WARRIOR to Color(0xFF4FB03A), MonsterKind.SKELETON to Color(0xFFE6E0CF),
    MonsterKind.GOBLIN_SHAMAN to Color(0xFF4AC0C0), MonsterKind.SKELETON_KNIGHT to Color(0xFFB8A8E8),
)
private val ASCII_ITEM = mapOf(
    '$' to Color(0xFFF2C14E), '!' to Color(0xFFFF6A7A), '%' to Color(0xFFE07A5F), '(' to Color(0xFFFF9A3D),
    '?' to Color(0xFFB48CFF), ')' to Color(0xFFC7CFDB), '[' to Color(0xFFC7CFDB),
)

/** 글자 하나하나를 매번 재지 않도록 모아 둔다 */
private class Glyphs(val measurer: TextMeasurer) {
    private val cache = HashMap<String, TextLayoutResult>()
    fun get(text: String, style: TextStyle): TextLayoutResult =
        cache.getOrPut(text + "|" + style.fontSize + style.color + style.fontWeight) { measurer.measure(text, style) }
}

/** 던전 지도. 플레이어를 가운데 두고, 본 적 있는 칸은 어둡게, 지금 보이는 칸은 밝게 그린다. */
@Composable
fun MapView(app: AppState, g: Game, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer(cacheSize = 64)
    val glyphs = remember(measurer) { Glyphs(measurer) }
    val tilePx = with(LocalDensity.current) { 24.dp.toPx() }.roundToInt().toFloat()
    val density = LocalDensity.current.density
    var frame by remember { mutableLongStateOf(0L) }
    val cam = remember { floatArrayOf(0f, 0f) }

    // 숫자가 떠오르거나 대상 표시가 있을 때는 매 프레임, 아니면 물결만 천천히 움직인다
    LaunchedEffect(Unit) {
        while (!Motion.frozen) {
            if (app.fx.isEmpty() && app.targetId == null) delay(300)
            withFrameMillis { frame = it }
        }
    }

    Canvas(
        modifier.pointerInput(g) {
            detectTapGestures { off ->
                app.onMapTap(Pos(floor((off.x + cam[0]) / tilePx).toInt(), floor((off.y + cam[1]) / tilePx).toInt()))
            }
        },
    ) {
        @Suppress("UNUSED_VARIABLE") val f = frame + app.tick
        val now = System.nanoTime() / 1_000_000
        val T = tilePx
        val lv = g.lv
        val p = g.p
        val w = size.width
        val h = size.height
        val camX = (p.x * T + T / 2 - w / 2).roundToInt().toFloat()
        val camY = (p.y * T + T / 2 - h / 2).roundToInt().toFloat()
        cam[0] = camX; cam[1] = camY
        drawRect(Color(0xFF08070A))
        val x0 = floor(camX / T).toInt()
        val y0 = floor(camY / T).toInt()
        val x1 = ((camX + w) / T).toInt() + 1
        val y1 = ((camY + h) / T).toInt() + 1
        val path = app.path
        val pathSet = path.map { lv.idx(it.x, it.y) }.toHashSet()
        val ascii = app.ascii
        val monoStyle = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = (18 / density * density / fontScale).sp)

        fun glyph(ch: String, color: Color, sx: Float, sy: Float) {
            val l = glyphs.get(ch, monoStyle.copy(color = color, fontSize = (T * 0.75f / density / fontScale).sp))
            drawText(l, topLeft = Offset(sx + (T - l.size.width) / 2, sy + (T - l.size.height) / 2))
        }

        for (y in y0..y1) for (x in x0..x1) {
            if (!lv.inBounds(x, y)) continue
            val i = lv.idx(x, y)
            if (!lv.seen[i]) continue
            val sx = x * T - camX
            val sy = y * T - camY
            val t = lv.tiles[i]
            if (ascii) {
                drawRect(Color(0xFF0B090D), Offset(sx, sy), Size(T, T))
                ASCII_TILE[t]?.let { glyph(it.first.toString(), it.second, sx, sy) }
            } else pixelTile(g, t, sx, sy, x, y, T, now)
            if (i in pathSet) drawRect(Color(0x47E8B23A), Offset(sx + T * 7 / 24, sy + T * 7 / 24), Size(T * 10 / 24, T * 10 / 24))
        }

        // 바닥의 물건(본 적 있는 칸이면 기억으로 그린다)
        for (it in lv.items) {
            if (!lv.seen[lv.idx(it.x, it.y)]) continue
            val sx = it.x * T - camX
            val sy = it.y * T - camY
            if (ascii) {
                val gl = ITEMS.getValue(it.item.kind).glyph
                glyph(gl.toString(), ASCII_ITEM[gl] ?: Color.White, sx, sy)
            } else drawSprite(Sprites.item(it.item.kind), sx, sy, T)
        }

        // 지금 안 보이는 칸은 어둡게 덮는다
        for (y in y0..y1) for (x in x0..x1) {
            if (!lv.inBounds(x, y)) continue
            val i = lv.idx(x, y)
            if (lv.seen[i] && i !in g.visible) drawRect(Color(0xA808070A), Offset(x * T - camX, y * T - camY), Size(T, T))
        }

        // 괴물(지금 보이는 것만)
        val target = app.target()
        for (m in lv.monsters) {
            if (lv.idx(m.x, m.y) !in g.visible) continue
            val sx = m.x * T - camX
            val sy = m.y * T - camY
            if (ascii) glyph(MONSTERS.getValue(m.kind).glyph.toString(), ASCII_MON.getValue(m.kind), sx, sy)
            else drawSprite(Sprites.monster(m.kind), sx, sy, T)
            if (m.hp < m.maxHp) {
                val bw = T * 18 / 24
                drawRect(Color(0xFF3A0F14), Offset(sx + T / 8, sy - T / 6), Size(bw, T / 8))
                drawRect(Color(0xFFE04A4A), Offset(sx + T / 8, sy - T / 6), Size(max(1f, bw * m.hp / m.maxHp), T / 8))
            }
            if (!m.awake) {
                val l = glyphs.get("z", TextStyle(color = Color(0xFFA8C8FF), fontWeight = FontWeight.Bold, fontSize = (T * 0.4f / density / fontScale).sp))
                drawText(l, topLeft = Offset(sx + T * 0.72f, sy - T * 0.2f))
            }
            if (target != null && m.id == target.id) {
                val phase = (now / 50 % 16).toFloat() * T / 24
                drawRect(
                    Color(0xFFFFD23F), Offset(sx - T / 8, sy - T / 8), Size(T * 1.25f, T * 1.25f),
                    style = Stroke(width = T / 12, pathEffect = PathEffect.dashPathEffect(floatArrayOf(T * 5 / 24, T * 3 / 24), -phase)),
                )
            }
        }

        // 나
        val px = p.x * T - camX
        val py = p.y * T - camY
        if (ascii) {
            drawRect(Color(0xFF2E2410), Offset(px, py), Size(T, T))
            glyph("@", Color(0xFFFFD23F), px, py)
        } else drawSprite("hero", px, py, T)
        if (p.shieldUntil > g.state.turn) drawCircle(Color(0xCC8AB8FF), T * 14 / 24, Offset(px + T / 2, py + T / 2), style = Stroke(T / 12))
        path.lastOrNull()?.let { d ->
            drawRect(Color(0xFFFFD23F), Offset(d.x * T - camX + 1, d.y * T - camY + 1), Size(T - 2, T - 2), style = Stroke(T / 12))
        }

        // 빛: 내 주위만 따뜻하게, 멀어질수록 어둡게
        if (!ascii) {
            val c = Offset(px + T / 2, py + T / 2)
            val reach = g.sight() * T + T * 2
            drawRect(
                Brush.radialGradient(
                    0f to Color(0x29FFB45A), 0.35f to Color(0x0DFFB45A), 0.6f to Color(0x0006040A), 1f to Color(0x8006040A),
                    center = c, radius = reach,
                ),
            )
        }

        // 떠오르는 숫자
        app.fx.removeAll { now - it.born >= 900 }
        for (fx in app.fx) {
            val tt = max(0L, now - fx.born) / 900f
            val cx = fx.x * T - camX + T / 2
            val cy = fx.y * T - camY - T / 6 - tt * T * 22 / 24
            val alpha = if (tt < 0.75f) 1f else 1f - (tt - 0.75f) / 0.25f
            val st = TextStyle(fontWeight = FontWeight.Black, fontSize = (T * 0.5f / density / fontScale).sp, fontFamily = FontFamily.Monospace)
            val shadow = glyphs.get(fx.text, st.copy(color = Color(0xFF140F16)))
            val main = glyphs.get(fx.text, st.copy(color = Color(fx.color)))
            val lx = cx - main.size.width / 2
            val ly = cy - main.size.height
            drawText(shadow, topLeft = Offset(lx + 2, ly + 2), alpha = alpha)
            drawText(main, topLeft = Offset(lx, ly), alpha = alpha)
        }
    }
}

/** 시안의 CSS 무늬를 옮긴 칸 그림 */
private fun DrawScope.pixelTile(g: Game, t: Int, sx: Float, sy: Float, x: Int, y: Int, T: Float, now: Long) {
    val k = T / 24
    fun r(rx: Float, ry: Float, w: Float, h: Float, c: Color) = drawRect(c, Offset(sx + rx * k, sy + ry * k), Size(w * k, h * k))
    fun floor() {
        r(0f, 0f, 24f, 24f, Color(0xFF2F2936))
        val ln = Color(0x47000000)
        r(0f, 0f, 24f, 1f, ln); r(0f, 12f, 24f, 1f, ln); r(0f, 0f, 1f, 24f, ln); r(12f, 0f, 1f, 24f, ln)
    }
    when (t) {
        Tile.FLOOR -> floor()
        Tile.TRAP -> {
            floor()
            r(8f, 8f, 8f, 8f, Color(0xFFC0392B)); r(10f, 10f, 4f, 4f, Color(0xFFFF6A5A))
        }
        Tile.WALL -> {
            r(0f, 0f, 24f, 24f, Color(0xFF5D5368))
            val m = Color(0xFF3A3243)
            for (row in 0 until 3) {
                val yy = row * 9f
                r(0f, yy, 24f, 2f, m)
                val off = if ((row + x + y) % 2 != 0) 6f else 0f
                r(off, yy, 2f, 9f, m); r(off + 12f, yy, 2f, 9f, m)
            }
            if (g.lv.tileAt(x, y + 1) != Tile.WALL) r(0f, 18f, 24f, 6f, Color(0xFF110D14))
        }
        Tile.CORRIDOR -> {
            r(0f, 0f, 24f, 24f, Color(0xFF19161D))
            var yy = 2f
            while (yy < 24) {
                var xx = 2f
                while (xx < 24) {
                    r(xx, yy, 3f, 3f, Color(0xFF2C2733)); xx += 8
                }
                yy += 8
            }
        }
        Tile.DOOR -> {
            r(0f, 0f, 24f, 24f, Color(0xFF8A5530))
            var xx = 0f
            while (xx < 24) {
                r(xx, 0f, 2f, 24f, Color(0xFF3B2414)); xx += 6
            }
            r(17f, 12f, 2f, 2f, Color(0xFFE8B23A))
        }
        Tile.WATER -> {
            r(0f, 0f, 24f, 24f, Color(0xFF1F4A73))
            val ph = ((now / 600 + x) % 2).toFloat()
            r(2 + ph * 4, 7f, 8f, 2f, Color(0x5996D2FF)); r(12 - ph * 4, 17f, 8f, 2f, Color(0x5996D2FF))
        }
        Tile.STAIRS -> for (s in 0 until 6) r(0f, s * 4f, 24f, 4f, if (s % 2 != 0) Color(0xFF221D28) else Color(0xFF6A6176))
    }
}
