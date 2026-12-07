package com.looin.memo.draw

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class InkTool { Pen, Highlighter, Eraser }

/** 고를 수 있는 색(ARGB). 형광펜은 같은 색을 반투명으로 쓴다. */
val INK_COLORS = listOf(0xFF111111.toInt(), 0xFF00A85A.toInt(), 0xFF1E63E9.toInt(), 0xFFE53935.toInt(), 0xFFFFC400.toInt())

/** 굵기 세 단계(dp). */
private val PEN_DP = floatArrayOf(2f, 4f, 8f)
private val HIGHLIGHT_DP = floatArrayOf(12f, 20f, 30f)
private val ERASER_DP = floatArrayOf(10f, 18f, 30f)

/**
 * 그리는 중인 그림 하나. [blockId]가 있으면 메모 속 그 그림을 고치는 중이다.
 * 처음 저장하면 메모에 새 이미지 블록이 생기고 그 id가 [blockId]가 된다.
 */
class DrawingSession(val noteId: String, var blockId: Long?, private val source: Ink?) {
    var strokes by mutableStateOf<List<InkStroke>>(emptyList())
        private set
    var tool by mutableStateOf(InkTool.Pen)
    var color by mutableStateOf(INK_COLORS[0])
    var level by mutableStateOf(1)
    var canUndo by mutableStateOf(false)
        private set
    var canRedo by mutableStateOf(false)
        private set
    /**
     * 펜(S펜 등)을 쓰기 시작하면 손바닥이 닿아 선이 그어지지 않게 손가락 그리기를 끈다.
     * 화면의 '손가락' 버튼으로 다시 켤 수 있다.
     */
    var stylusSeen by mutableStateOf(false)
        private set
    var fingerDraws by mutableStateOf(true)

    fun noteStylus() {
        if (stylusSeen) return
        stylusSeen = true
        fingerDraws = false
    }

    /** 저장에 실패했을 때 보여줄 안내. */
    var message by mutableStateOf<String?>(null)

    /** 마지막 저장 뒤에 바뀌었는지. */
    var dirty = false

    var canvasWidth = 0
        private set
    var canvasHeight = 0
        private set
    private var prepared = false

    private val undoStack = ArrayDeque<List<InkStroke>>()
    private val redoStack = ArrayDeque<List<InkStroke>>()
    private var eraseStart: List<InkStroke>? = null

    /** 캔버스 크기를 알게 되면 부른다. 고치는 그림은 이때 화면에 맞춰 불러온다. */
    fun prepare(width: Int, height: Int) {
        canvasWidth = width
        canvasHeight = height
        if (!prepared && source != null) strokes = fitInk(source, width)
        prepared = true
    }

    fun widthPx(density: Float): Float = density * when (tool) {
        InkTool.Pen -> PEN_DP[level]
        InkTool.Highlighter -> HIGHLIGHT_DP[level]
        InkTool.Eraser -> ERASER_DP[level]
    }

    /** 지우개 반경(펜 버튼으로 잠깐 지울 때도 같은 굵기 단계를 쓴다). */
    fun eraserPx(density: Float): Float = density * ERASER_DP[level]

    /** 지금 도구로 그을 획의 색. 형광펜은 반투명. */
    fun strokeColor(): Int = if (tool == InkTool.Highlighter) (color and 0x00FFFFFF) or 0x59000000 else color

    fun add(stroke: InkStroke) {
        if (stroke.size == 0) return
        record(strokes)
        strokes = strokes + stroke
    }

    fun beginErase() {
        eraseStart = strokes
    }

    fun eraseAt(x: Float, y: Float, radius: Float) {
        val left = strokes.filterNot { strokeHit(it, x, y, radius) }
        if (left.size != strokes.size) strokes = left
    }

    fun endErase() {
        val before = eraseStart ?: return
        eraseStart = null
        if (before.size != strokes.size) record(before)
    }

    fun clear() {
        if (strokes.isEmpty()) return
        record(strokes)
        strokes = emptyList()
    }

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(strokes)
        strokes = prev
        changed()
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(strokes)
        strokes = next
        changed()
    }

    private fun record(before: List<InkStroke>) {
        undoStack.addLast(before)
        if (undoStack.size > 200) undoStack.removeFirst()
        redoStack.clear()
        changed()
    }

    private fun changed() {
        dirty = true
        canUndo = undoStack.isNotEmpty()
        canRedo = redoStack.isNotEmpty()
    }
}
