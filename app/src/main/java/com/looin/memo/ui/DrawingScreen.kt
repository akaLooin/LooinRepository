package com.looin.memo.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.looin.memo.MemoViewModel
import com.looin.memo.draw.DrawingSession
import com.looin.memo.draw.INK_COLORS
import com.looin.memo.draw.InkStroke
import com.looin.memo.draw.InkTool
import com.looin.memo.draw.shouldAddPoint
import android.graphics.Bitmap
import android.view.MotionEvent
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.text.style.TextAlign
import com.looin.memo.draw.PressureModel
import com.looin.memo.draw.drawStroke

/** 그리는 중인 획의 점들. 매번 새 배열을 만들지 않게 늘려 가며 쓴다. */
private class PointBuffer {
    var data = FloatArray(256)
    var count = 0
    fun add(x: Float, y: Float) {
        if (count + 2 > data.size) data = data.copyOf(data.size * 2)
        data[count++] = x
        data[count++] = y
    }
    fun lastX() = data[count - 2]
    fun lastY() = data[count - 1]
    fun points() = data.copyOf(count)
}

/** 긋고 있는 획. 점과 함께 점마다 굵기 배율(필압)을 모은다. 형광펜은 필압 없음. */
private class LiveStroke(val color: Int, val width: Float, val highlighter: Boolean, val model: PressureModel?) {
    val pts = PointBuffer()
    private var factors = FloatArray(128)
    private var n = 0

    fun add(x: Float, y: Float, time: Long, pressure: Float) {
        if (pts.count > 0 && !shouldAddPoint(pts.lastX(), pts.lastY(), x, y)) return
        pts.add(x, y)
        val m = model ?: return
        if (n == factors.size) factors = factors.copyOf(n * 2)
        factors[n++] = m.next(x, y, time, pressure)
    }

    fun toStroke(final: Boolean): InkStroke {
        val pr = model?.let { m -> factors.copyOf(n).let { if (final) m.finish(it) else it } }
        return InkStroke(color, width, highlighter, pts.points(), pr)
    }
}

/**
 * 다 그은 획들을 그려 둔 이미지. 획이 하나 늘면 그 획만 더 그리고,
 * 지우거나 되돌리면 처음부터 다시 그린다. 화면에는 이 이미지 + 긋고 있는 획만 그린다.
 */
private class StrokeLayer {
    var bitmap: Bitmap? = null
    private var drawn: List<InkStroke> = emptyList()
    private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)

    fun sync(width: Int, height: Int, strokes: List<InkStroke>): Bitmap? {
        if (width <= 0 || height <= 0) return null
        var b = bitmap
        if (b == null || b.width != width || b.height != height) {
            b?.recycle()
            b = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bitmap = b
            drawn = emptyList()
        }
        if (strokes === drawn) return b
        val canvas = android.graphics.Canvas(b)
        val extends = strokes.size >= drawn.size && drawn.indices.all { strokes[it] === drawn[it] }
        if (!extends) {
            b.eraseColor(android.graphics.Color.TRANSPARENT)
            strokes.forEach { drawStroke(canvas, it, paint) }
        } else {
            for (i in drawn.size until strokes.size) drawStroke(canvas, strokes[i], paint)
        }
        drawn = strokes
        return b
    }

    fun release() {
        bitmap?.recycle()
        bitmap = null
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun DrawingScreen(vm: MemoViewModel, s: DrawingSession) {
    val density = LocalDensity.current.density
    val layer = remember { StrokeLayer() }
    DisposableEffect(layer) { onDispose { layer.release() } }
    val livePaint = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG) }
    var live by remember { mutableStateOf<LiveStroke?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    var confirmClear by remember { mutableStateOf(false) }

    // 지금 따라가는 손가락·펜 하나. 다른 손가락은 무시한다.
    val touch = remember {
        object {
            var pointerId = -1
            var erasing = false
            var eraseRadius = 0f
        }
    }

    fun feed(x: Float, y: Float, time: Long, pressure: Float) {
        if (touch.erasing) s.eraseAt(x, y, touch.eraseRadius) else live?.add(x, y, time, pressure)
    }

    fun endTouch() {
        if (touch.erasing) s.endErase() else live?.let { s.add(it.toStroke(final = true)) }
        live = null
        touch.erasing = false
        touch.pointerId = -1
        tick++
    }

    fun onTouch(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val type = e.getToolType(0)
                val stylus = type == MotionEvent.TOOL_TYPE_STYLUS || type == MotionEvent.TOOL_TYPE_ERASER
                if (stylus) s.noteStylus()
                if (!stylus && s.stylusSeen && !s.fingerDraws) return true // 펜을 쓰는 중: 손바닥·손가락은 무시
                touch.pointerId = e.getPointerId(0)
                // 펜 뒤쪽 지우개, 또는 S펜 버튼을 누른 채 그으면 지우개
                val penButton = stylus && (e.buttonState and MotionEvent.BUTTON_STYLUS_PRIMARY) != 0
                touch.erasing = s.tool == InkTool.Eraser || type == MotionEvent.TOOL_TYPE_ERASER || penButton
                if (touch.erasing) {
                    touch.eraseRadius = s.eraserPx(density)
                    s.beginErase()
                } else {
                    val highlighter = s.tool == InkTool.Highlighter
                    live = LiveStroke(s.strokeColor(), s.widthPx(density), highlighter,
                        if (highlighter) null else PressureModel(stylus, density))
                }
                feed(e.x, e.y, e.eventTime, e.pressure)
                tick++
            }
            MotionEvent.ACTION_MOVE -> {
                val i = e.findPointerIndex(touch.pointerId)
                if (i < 0) return true
                for (h in 0 until e.historySize) {
                    feed(e.getHistoricalX(i, h), e.getHistoricalY(i, h), e.getHistoricalEventTime(h), e.getHistoricalPressure(i, h))
                }
                feed(e.getX(i), e.getY(i), e.eventTime, e.getPressure(i))
                tick++
            }
            MotionEvent.ACTION_POINTER_UP -> if (e.getPointerId(e.actionIndex) == touch.pointerId) endTouch()
            MotionEvent.ACTION_UP -> if (touch.pointerId != -1) {
                feed(e.x, e.y, e.eventTime, e.pressure)
                endTouch()
            }
            MotionEvent.ACTION_CANCEL -> if (touch.pointerId != -1) endTouch() // 그린 데까지는 남긴다
        }
        return true
    }

    Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = vm::finishDrawing) { Text("‹ 완료", color = Ink, fontWeight = FontWeight.SemiBold) }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = s::undo, enabled = s.canUndo) { Text("되돌리기", color = if (s.canUndo) Ink else Line) }
            TextButton(onClick = s::redo, enabled = s.canRedo) { Text("다시", color = if (s.canRedo) Ink else Line) }
            TextButton(onClick = { confirmClear = true }, enabled = s.strokes.isNotEmpty()) {
                Text("모두 지우기", color = if (s.strokes.isNotEmpty()) Muted else Line)
            }
        }
        s.message?.let {
            Text(it, color = Color(0xFFC62828), fontSize = 13.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        }
        HorizontalDivider(color = Line)

        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds()
                .semantics { contentDescription = "그림 그리는 곳" }
                .onSizeChanged { s.prepare(it.width, it.height) }
                .pointerInteropFilter { onTouch(it) }
                .drawBehind {
                    tick // 그리는 중에 다시 그리게
                    val done = layer.sync(size.width.toInt(), size.height.toInt(), s.strokes)
                    drawIntoCanvas { c ->
                        val nc = c.nativeCanvas
                        if (done != null) nc.drawBitmap(done, 0f, 0f, null)
                        live?.takeIf { it.pts.count >= 2 }?.let { drawStroke(nc, it.toStroke(final = false), livePaint) }
                    }
                },
        ) {
            if (s.strokes.isEmpty() && live == null) {
                Text(
                    "손가락이나 펜으로 그려 보세요\n세게 누르거나 천천히 그으면 굵어져요",
                    color = Line, fontSize = 15.sp, textAlign = TextAlign.Center, modifier = Modifier.align(Alignment.Center),
                )
            }
        }

        if (s.stylusSeen) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (s.fingerDraws) "펜과 손가락 모두 그려요" else "펜으로만 그려요 · 손바닥이 닿아도 괜찮아요",
                    color = Muted, fontSize = 12.sp, modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { s.fingerDraws = !s.fingerDraws }) {
                    Text(if (s.fingerDraws) "펜으로만" else "손가락도 쓰기", color = AccentText, fontSize = 13.sp)
                }
            }
        }

        HorizontalDivider(color = Line)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToolPill("펜", s.tool == InkTool.Pen) { s.tool = InkTool.Pen }
            ToolPill("형광펜", s.tool == InkTool.Highlighter) { s.tool = InkTool.Highlighter }
            ToolPill("지우개", s.tool == InkTool.Eraser) { s.tool = InkTool.Eraser }
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (s.tool != InkTool.Eraser) {
                INK_COLORS.forEach { c ->
                    val selected = s.color == c
                    Box(
                        Modifier
                            .size(40.dp)
                            .clickable { s.color = c }
                            .semantics { contentDescription = "색" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .size(if (selected) 28.dp else 24.dp)
                                .background(Color(c), CircleShape)
                                .then(if (selected) Modifier.border(3.dp, AccentSoft, CircleShape) else Modifier),
                        )
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            (0..2).forEach { lv ->
                val selected = s.level == lv
                Box(
                    Modifier.size(40.dp).clickable { s.level = lv }.semantics { contentDescription = "굵기 ${lv + 1}" },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .size((6 + lv * 6).dp)
                            .background(if (selected) Ink else Line, CircleShape),
                    )
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("모두 지울까요?") },
            text = { Text("'되돌리기'로 다시 살릴 수 있어요.") },
            confirmButton = { TextButton(onClick = { confirmClear = false; s.clear() }) { Text("모두 지우기") } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("취소") } },
        )
    }
}

@Composable
private fun ToolPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(99.dp),
        color = if (selected) Accent else Color.White,
        border = if (selected) null else BorderStroke(1.dp, Line),
    ) {
        Box(Modifier.heightIn(min = 36.dp).width(76.dp), contentAlignment = Alignment.Center) {
            Text(label, color = Ink, fontSize = 14.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
        }
    }
}
