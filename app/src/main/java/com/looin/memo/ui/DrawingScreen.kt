package com.looin.memo.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.ui.input.pointer.pointerInput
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
import com.looin.memo.draw.strokePaint
import com.looin.memo.draw.strokePath
import java.util.IdentityHashMap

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

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun DrawingScreen(vm: MemoViewModel, s: DrawingSession) {
    val density = LocalDensity.current.density
    // 다 그린 획은 곡선을 한 번만 계산해 둔다
    val cache = remember { IdentityHashMap<InkStroke, Pair<android.graphics.Path, android.graphics.Paint>>() }
    var current by remember { mutableStateOf<PointBuffer?>(null) }
    var currentStyle by remember { mutableStateOf<Triple<Int, Float, Boolean>?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    var confirmClear by remember { mutableStateOf(false) }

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
                .pointerInput(s) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val tool = s.tool
                        val width = s.widthPx(density)
                        val p = down.position
                        if (tool == InkTool.Eraser) {
                            s.beginErase()
                            s.eraseAt(p.x, p.y, width)
                        } else {
                            currentStyle = Triple(s.strokeColor(), width, tool == InkTool.Highlighter)
                            current = PointBuffer().apply { add(p.x, p.y) }
                        }
                        down.consume()
                        while (true) {
                            val event = awaitPointerEvent()
                            val ch = event.changes.firstOrNull { it.id == down.id } ?: break
                            val moves = ch.historical.map { it.position } + ch.position
                            moves.forEach { m ->
                                if (tool == InkTool.Eraser) s.eraseAt(m.x, m.y, width)
                                else current?.let { b -> if (shouldAddPoint(b.lastX(), b.lastY(), m.x, m.y)) b.add(m.x, m.y) }
                            }
                            ch.consume()
                            tick++
                            if (!ch.pressed) break
                        }
                        if (tool == InkTool.Eraser) {
                            s.endErase()
                        } else {
                            val b = current
                            val st = currentStyle
                            if (b != null && st != null) s.add(InkStroke(st.first, st.second, st.third, b.points()))
                            current = null
                        }
                    }
                }
                .drawBehind {
                    tick // 그리는 중에 다시 그리게
                    drawIntoCanvas { c ->
                        val nc = c.nativeCanvas
                        s.strokes.forEach { st ->
                            val (path, paint) = cache.getOrPut(st) { strokePath(st) to strokePaint(st) }
                            nc.drawPath(path, paint)
                        }
                        val b = current
                        val style = currentStyle
                        if (b != null && style != null && b.count >= 2) {
                            val live = InkStroke(style.first, style.second, style.third, b.points())
                            nc.drawPath(strokePath(live), strokePaint(live))
                        }
                    }
                },
        ) {
            if (s.strokes.isEmpty() && current == null) {
                Text("손가락이나 펜으로 그려 보세요", color = Line, fontSize = 15.sp, modifier = Modifier.align(Alignment.Center))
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
