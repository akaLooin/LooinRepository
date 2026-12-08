package com.looin.memo.editor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.looin.memo.data.Block
import com.looin.memo.data.BlockType
import com.looin.memo.data.MAX_INDENT
import com.looin.memo.data.extractTags
import com.looin.memo.data.isTagLine
import com.looin.memo.data.tagQueryAt
import com.looin.memo.data.parseBlocks
import com.looin.memo.data.parseLine
import com.looin.memo.data.serializeBlocks
import com.looin.memo.data.SizeSpan
import com.looin.memo.data.applySize
import com.looin.memo.data.parseStyled
import com.looin.memo.data.styledText
import com.looin.memo.data.remapSpans
import com.looin.memo.data.shiftSpans
import com.looin.memo.data.sizeAt
import com.looin.memo.data.sizeOfRange
import com.looin.memo.data.sliceSpans

/**
 * 글자 블록의 입력칸 맨 앞에 둔 보이지 않는 글자.
 * 이게 지워지면 "줄 맨 앞에서 지우기를 눌렀다"는 뜻이다(화면 키보드는 빈 칸에서 지우기를 알려주지 않는다).
 */
/** 빈 곳을 눌러 한 번에 만들 수 있는 빈 줄 수의 한도. */
private const val MAX_TAP_ROWS = 60

const val ZWSP = '​'
private const val Z = ZWSP.toString()

data class EditBlock(val id: Long, val block: Block, val field: TextFieldValue)

/** 편집 중인 메모의 블록 목록과 편집 동작. 내용이 바뀔 때마다 [onChange]를 부른다. */
class BlockEditor(private val onChange: () -> Unit) {
    val blocks = mutableStateListOf<EditBlock>()

    /** 마지막으로 입력하던 블록. 도구 모음 동작의 대상이다. */
    var focusedId by mutableStateOf<Long?>(null)

    /** 화면이 다음에 입력 포커스를 옮길 블록. */
    var pendingFocus by mutableStateOf<Long?>(null)

    /**
     * 다음에 칠 글자의 크기(삼성 노트처럼 커서만 두고 크기를 고른 경우). 0은 기본 크기.
     * [typingAt] 자리(블록, 글자 위치)에서 글자를 넣으면 적용되고, 커서가 다른 데로 가면 잊는다.
     */
    var typingSize by mutableStateOf<Int?>(null)
        private set
    private var typingAt: Triple<Long, Int, Int>? = null // (블록, 표 칸 번호 또는 -1, 글자 위치)

    /** 입력 중인 표 칸(행, 열). 글자 블록에 있으면 null. */
    var focusedCell by mutableStateOf<Pair<Int, Int>?>(null)

    /** 입력 중인 표 칸의 고른 범위(칸 글자 기준). */
    var cellSelection by mutableStateOf(TextRange.Zero)
        private set

    /** '/' 메뉴에서 고른 명령. 화면이 실행하고 비운다(그리기·사진 고르기처럼 화면이 해야 하는 일이 있어서). */
    var command by mutableStateOf<SlashCommand?>(null)

    /** 닫은 '/' 메뉴: (블록, '/' 위치). 같은 '/'에서는 다시 열지 않는다. */
    private var slashClosed by mutableStateOf<Pair<Long, Int>?>(null)

    private var nextId = 1L
    private var undoSnapshot: List<EditBlock>? = null

    /** 메모를 열 때 있던 블록의 마지막 id. 이보다 큰 id는 편집 중에 새로 생긴 블록(나타나는 효과용). */
    var loadedMaxId = 0L
        private set

    fun load(body: String) {
        blocks.clear()
        focusedId = null
        pendingFocus = null
        undoSnapshot = null
        clearTyping()
        parseBlocks(body).forEach { blocks += make(it) }
        ensureTrailingText()
        loadedMaxId = nextId - 1
    }

    /** 저장할 본문. 맨 끝의 빈 줄들은 빼고 저장한다(빈 곳을 눌러 내려갔다가 아무것도 안 쓴 경우). */
    fun body(): String = serializeBlocks(
        blocks.map { it.block }.dropLastWhile { it.type == BlockType.Paragraph && it.text.isEmpty() },
    )

    /**
     * 메모 아래 빈 곳을 눌렀을 때(삼성 노트처럼): 누른 높이의 줄까지 빈 줄을 채우고 거기에 커서를 둔다.
     * [row]는 마지막 블록 바로 아래 줄이 0. 빈 줄은 글을 쓰기 전까지 저장되지 않는다.
     */
    fun focusRowBelowEnd(row: Int) {
        val add = row.coerceIn(0, MAX_TAP_ROWS) + 1
        repeat(add) { blocks.add(make(Block(BlockType.Paragraph))) }
        focus(blocks.last().id)
    }

    // ── 글자 입력 ──────────────────────────────────────────

    fun onFieldChange(id: Long, value: TextFieldValue) {
        val i = indexOf(id)
        if (i < 0) return
        val cur = blocks[i]
        if (!cur.block.type.isText) return

        var v = value
        if (!v.text.startsWith(ZWSP)) {
            if (v.text == cur.field.text.drop(1)) {
                backspaceAtStart(i)
                return
            }
            v = TextFieldValue(Z + v.text, shift(v.selection, 1), v.composition?.let { shift(it, 1) })
        }
        if (v.selection.min < 1) {
            v = v.copy(selection = TextRange(maxOf(1, v.selection.start), maxOf(1, v.selection.end)))
        }
        val text = v.text.substring(1)

        // '/' 메뉴가 열린 채로 엔터: 맨 위 명령을 고른다(줄을 나누지 않음).
        val enterAt = cur.field.selection.min
        if (cur.field.selection.collapsed && v.text.length == cur.field.text.length + 1 &&
            v.text == cur.field.text.substring(0, enterAt) + "\n" + cur.field.text.substring(enterAt)
        ) {
            val first = slashMenu(id)?.second?.firstOrNull()
            if (first != null) { runSlash(id, first); return }
        }

        if (cur.block.type == BlockType.Code) { codeChange(i, text, v); return }

        if (text == cur.block.text) {
            blocks[i] = cur.copy(field = v) // 커서나 조합 중인 글자만 바뀜
            if (typingAt != null && typingAt != Triple(id, -1, v.selection.min - 1)) clearTyping()
            return
        }
        // 크기 구간을 바뀐 글에 맞춰 옮긴다. 크기를 골라 둔 자리에서 쓴 글자는 그 크기로.
        val oldCursor = cur.field.selection.min - 1
        val typing = typingSize?.takeIf { typingAt == Triple(id, -1, oldCursor) }
        val sizes = remapSpans(cur.block.sizes, cur.block.text, text, typing)
        if (typing != null) clearTyping()

        if ('\n' in text) {
            splitAtNewlines(i, text, sizes)
            return
        }
        if (cur.block.type == BlockType.Paragraph && text == "```") {
            // ``` 를 치면 코드 블록
            blocks[i] = cur.copy(block = Block(BlockType.Code), field = field("", 0))
            pendingFocus = cur.id
            onChange()
            return
        }
        if (cur.block.type == BlockType.Paragraph) {
            val parsed = parseLine(text, styled = false)
            if (parsed.type != BlockType.Paragraph) {
                convertParagraph(i, text, parsed, v.selection.end - 1, sizes)
                return
            }
        }
        blocks[i] = cur.copy(block = cur.block.copy(text = text, sizes = sizes), field = v)
        onChange()
    }

    /** 코드 블록: 줄바꿈이 블록 안에 들어간다. 맨 끝 빈 줄에서 한 번 더 엔터를 치면 코드에서 나온다. */
    private fun codeChange(i: Int, text: String, v: TextFieldValue) {
        val cur = blocks[i]
        val old = cur.block.text
        if (text == old) { blocks[i] = cur.copy(field = v); return }
        val atEnd = v.selection.collapsed && v.selection.end == v.text.length
        if (atEnd && text == old + "\n" && old.endsWith("\n")) {
            val kept = old.dropLast(1)
            blocks[i] = cur.copy(block = cur.block.copy(text = kept), field = field(kept, kept.length))
            val eb = make(Block(BlockType.Paragraph))
            blocks.add(i + 1, eb)
            focus(eb.id)
            onChange()
            return
        }
        blocks[i] = cur.copy(block = cur.block.copy(text = text, sizes = emptyList()), field = v)
        onChange()
    }

    /** 코드 블록을 다른 종류로 바꿀 때: 줄마다 블록 하나씩. */
    private fun codeToBlocks(i: Int, type: BlockType) {
        val cur = blocks[i]
        val lines = cur.block.text.split('\n')
        blocks[i] = cur.copy(block = Block(type, lines[0]), field = field(lines[0], 0))
        blocks.addAll(i + 1, lines.drop(1).map { make(Block(type, it)) })
        focus(cur.id)
        onChange()
    }

    /** "# ", "- ", "[ ] "처럼 마크다운으로 시작하면 그 블록으로 바꾼다. */
    private fun convertParagraph(i: Int, text: String, parsed: Block, cursor: Int, sizes: List<SizeSpan>) {
        val cur = blocks[i]
        if (parsed.type.isText) {
            val prefix = text.length - parsed.text.length
            val c = (cursor - prefix).coerceIn(0, parsed.text.length)
            val nb = parsed.copy(sizes = sliceSpans(sizes, prefix, text.length))
            blocks[i] = cur.copy(block = nb, field = field(parsed.text, c))
            pendingFocus = cur.id
        } else {
            blocks[i] = cur.copy(block = parsed)
            focusTextAfter(i)
        }
        onChange()
    }

    private fun splitAtNewlines(i: Int, text: String, sizes: List<SizeSpan>) {
        val cur = blocks[i]
        val b = cur.block
        val segs = text.split('\n')
        // 각 줄이 원래 글에서 시작하는 위치(크기 구간을 나눠 주려고)
        val offsets = IntArray(segs.size).also { o -> for (k in 1 until segs.size) o[k] = o[k - 1] + segs[k - 1].length + 1 }
        fun sizesOf(k: Int, prefix: Int = 0) = sliceSpans(sizes, offsets[k] + prefix, offsets[k] + segs[k].length)
        fun withSizes(k: Int, nb: Block): Block =
            if (nb.type.isText) nb.copy(sizes = sizesOf(k, (segs[k].length - nb.text.length).coerceAtLeast(0))) else nb

        // 빈 목록 항목에서 줄바꿈: 항목을 더 만들지 않고 목록에서 빠져나온다.
        if (segs.size == 2 && segs[0].isEmpty() && segs[1].isEmpty() && b.type != BlockType.Paragraph) {
            val nb = if (b.type.isList && b.indent > 0) {
                b.copy(text = "", indent = b.indent - 1)
            } else {
                b.copy(type = BlockType.Paragraph, text = "", indent = 0, checked = false)
            }
            blocks[i] = cur.copy(block = nb, field = field("", 0))
            pendingFocus = cur.id
            onChange()
            return
        }

        blocks[i] = cur.copy(block = b.copy(text = segs[0], sizes = sizesOf(0)), field = field(segs[0], segs[0].length))
        val enter = segs.size == 2
        val added = if (enter) {
            listOf(withSizes(1, if (b.type.isList) b.copy(text = segs[1], checked = false) else parseLine(segs[1], styled = false)))
        } else {
            val pasted = parseBlocks(segs.drop(1).joinToString("\n"), styled = false) // 여러 줄 붙여넣기
            if (pasted.size == segs.size - 1) pasted.mapIndexed { k, nb -> withSizes(k + 1, nb) } else pasted
        }
        val edits = added.map { make(it, cursor = if (enter) 0 else it.text.length) }
        blocks.addAll(i + 1, edits)
        val last = i + edits.size
        if (blocks[last].block.type.isText) {
            focus(blocks[last].id)
        } else {
            focusTextAfter(last)
        }
        onChange()
    }

    private fun backspaceAtStart(i: Int) {
        val cur = blocks[i]
        val b = cur.block
        when {
            b.type == BlockType.Code -> { codeToBlocks(i, BlockType.Paragraph); return }
            b.type.isList && b.indent > 0 ->
                blocks[i] = cur.copy(block = b.copy(indent = b.indent - 1), field = field(b.text, 0))
            b.type != BlockType.Paragraph ->
                blocks[i] = cur.copy(
                    block = b.copy(type = BlockType.Paragraph, indent = 0, checked = false),
                    field = field(b.text, 0),
                )
            else -> {
                val prev = blocks.getOrNull(i - 1)
                if (prev == null || !prev.block.type.isText) {
                    // 위가 사진·표 같은 블록이면 실수로 지워지지 않게 아무것도 하지 않는다.
                    blocks[i] = cur.copy(field = field(b.text, 0))
                    return
                }
                val joined = prev.block.text + b.text
                val sizes = prev.block.sizes + shiftSpans(b.sizes, prev.block.text.length)
                blocks[i - 1] = prev.copy(
                    block = prev.block.copy(text = joined, sizes = sizes),
                    field = field(joined, prev.block.text.length),
                )
                blocks.removeAt(i)
                focus(prev.id)
            }
        }
        onChange()
    }

    // ── 도구 모음 동작 ────────────────────────────────────────

    /** 입력 중인 블록의 종류를 바꾼다. 같은 종류를 다시 고르면 본문으로 돌아간다. */
    fun setType(type: BlockType) {
        when (type) {
            BlockType.Divider -> { insertBlocks(listOf(Block(BlockType.Divider))); return }
            BlockType.Table -> { insertBlocks(listOf(newTable())); return }
            BlockType.Image, BlockType.File -> return // 파일 고르기가 끝나면 insertBlocks로 넣는다
            else -> {}
        }
        val i = focusedIndex() ?: blocks.lastIndex
        val cur = blocks.getOrNull(i) ?: return
        if (!cur.block.type.isText) { insertBlocks(listOf(Block(type))); return }
        val b = cur.block
        val t = if (b.type == type && type != BlockType.Paragraph) BlockType.Paragraph else type
        if (b.type == BlockType.Code && t != BlockType.Code) { codeToBlocks(i, t); return }
        val nb = b.copy(
            type = t,
            checked = false,
            indent = if (t.isList) b.indent else 0,
            sizes = if (t == BlockType.Code) emptyList() else b.sizes,
            ref = if (t == BlockType.Callout) "NOTE" else "",
        )
        blocks[i] = cur.copy(block = nb)
        focus(cur.id)
        onChange()
    }

    /** 입력 중인 블록 아래에 넣는다. 입력 중인 블록이 빈 줄이면 그 자리를 대신한다. 넣은 블록들의 id. */
    fun insertBlocks(new: List<Block>): List<Long> {
        if (new.isEmpty()) return emptyList()
        val i = focusedIndex() ?: blocks.lastIndex
        val cur = blocks.getOrNull(i)
        val at = if (cur != null && cur.block.type == BlockType.Paragraph && cur.block.text.isEmpty()) {
            blocks.removeAt(i)
            i
        } else {
            i + 1
        }
        val edits = new.map { make(it) }
        blocks.addAll(at, edits)
        val last = at + edits.size - 1
        if (blocks[last].block.type.isText) focus(blocks[last].id) else focusTextAfter(last)
        ensureTrailingText()
        onChange()
        return edits.map { it.id }
    }

    /** 이미지·파일 블록이 가리키는 첨부를 바꾼다(그림을 고쳐 그렸을 때). 블록이 없으면 false. */
    fun replaceRef(id: Long, ref: String): Boolean {
        val i = indexOf(id)
        if (i < 0) return false
        blocks[i] = blocks[i].copy(block = blocks[i].block.copy(ref = ref))
        onChange()
        return true
    }

    fun blockById(id: Long): Block? = blocks.firstOrNull { it.id == id }?.block

    // ── '/' 명령 ─────────────────────────────────────────────

    /** [id] 블록에서 열려 있어야 할 '/' 메뉴: ('/' 위치(글 기준), 맞는 명령들). 없으면 null. */
    fun slashMenu(id: Long): Pair<Int, List<SlashCommand>>? {
        val cur = blocks.firstOrNull { it.id == id } ?: return null
        if (!cur.block.type.isText || cur.block.type == BlockType.Code || !cur.field.selection.collapsed) return null
        val (at, query) = slashQueryAt(cur.field.text, cur.field.selection.end) ?: return null
        if (slashClosed == (id to at)) return null
        val found = filterSlash(query)
        return if (found.isEmpty()) null else (at - 1) to found
    }

    /** '/' 메뉴를 닫는다(바깥을 눌렀을 때). */
    fun closeSlash(id: Long) {
        val cur = blocks.firstOrNull { it.id == id } ?: return
        val (at, _) = slashQueryAt(cur.field.text, cur.field.selection.end) ?: return
        slashClosed = id to at
    }

    /** 입력해 둔 '/찾는말'을 지우고 [cmd]를 화면에 넘긴다. */
    fun runSlash(id: Long, cmd: SlashCommand) {
        val i = indexOf(id)
        if (i < 0) return
        val cur = blocks[i]
        val (at, _) = slashQueryAt(cur.field.text, cur.field.selection.end) ?: (cur.field.selection.end to "")
        val end = cur.field.selection.end
        val text = cur.field.text.substring(0, at) + cur.field.text.substring(end)
        focusedId = id
        onFieldChange(id, TextFieldValue(text, TextRange(at)))
        slashClosed = null
        command = cmd
        pendingFocus = id
    }

    /** 커서 자리에 글을 넣는다(날짜·시각 등). */
    fun insertText(s: String) {
        val i = focusedIndex()?.takeIf { blocks[it].block.type.isText } ?: return
        val cur = blocks[i]
        val f = cur.field
        val text = f.text.substring(0, f.selection.min) + s + f.text.substring(f.selection.max)
        onFieldChange(cur.id, TextFieldValue(text, TextRange(f.selection.min + s.length)))
        pendingFocus = cur.id
    }

    /** 블록을 바로 아래에 하나 더 만든다. */
    fun duplicate(id: Long) {
        val i = indexOf(id)
        if (i < 0) return
        val copy = make(blocks[i].block)
        blocks.add(i + 1, copy)
        if (copy.block.type.isText) focus(copy.id)
        onChange()
    }

    // ── 글자 크기 ─────────────────────────────────────────────

    /**
     * 글자 크기를 바꾼다([size]가 null이면 기본 크기). 글자를 골라 두었으면 그 글자들을,
     * 커서만 있으면 거기서부터 칠 글자를 그 크기로 한다.
     */
    fun setSize(size: Int?) {
        val i = focusedIndex() ?: return
        if (blocks[i].block.type == BlockType.Table) { setCellSize(blocks[i], size); return }
        if (!blocks[i].block.type.isText || blocks[i].block.type == BlockType.Code) return
        val cur = blocks[i]
        val b = cur.block
        val s = (cur.field.selection.min - 1).coerceIn(0, b.text.length)
        val e = (cur.field.selection.max - 1).coerceIn(0, b.text.length)
        if (s < e) {
            blocks[i] = cur.copy(block = b.copy(sizes = applySize(b.sizes, s, e, size, b.text.length)))
            clearTyping()
            onChange()
        } else {
            typingSize = size ?: 0
            typingAt = Triple(cur.id, -1, s)
        }
        pendingFocus = cur.id
    }

    private fun setCellSize(cur: EditBlock, size: Int?) {
        val (r, c) = focusedCell ?: return
        val raw = cur.block.rows.getOrNull(r)?.getOrNull(c) ?: return
        val (text, spans) = parseStyled(raw)
        val s = cellSelection.min.coerceIn(0, text.length)
        val e = cellSelection.max.coerceIn(0, text.length)
        if (s < e) {
            setCell(cur.id, r, c, styledText(text, applySize(spans, s, e, size, text.length)))
            clearTyping()
        } else {
            typingSize = size ?: 0
            typingAt = Triple(cur.id, cellKey(r, c), s)
        }
    }

    // ── 표 칸 입력 ────────────────────────────────────────────

    /** 표 칸에 들어갔을 때(포커스). */
    fun focusCell(id: Long, row: Int, col: Int, selection: TextRange) {
        if (focusedId != id || focusedCell != (row to col)) clearTyping()
        focusedId = id
        focusedCell = row to col
        cellSelection = selection
    }

    /** 표 칸의 글이나 커서가 바뀌었을 때. 크기 구간은 글자 블록과 똑같이 따라간다. */
    fun editCell(id: Long, row: Int, col: Int, value: TextFieldValue) {
        val b = blockById(id)?.takeIf { it.type == BlockType.Table } ?: return
        val raw = b.rows.getOrNull(row)?.getOrNull(col) ?: return
        val (old, spans) = parseStyled(raw)
        val text = value.text.replace('\n', ' ')
        val here = focusedId == id && focusedCell == (row to col)
        val oldCursor = if (here) cellSelection.min else -1
        focusedId = id
        focusedCell = row to col
        cellSelection = value.selection
        val key = Triple(id, cellKey(row, col), oldCursor)
        if (text == old) {
            if (typingAt != null && typingAt != Triple(id, cellKey(row, col), value.selection.min)) clearTyping()
            return
        }
        val typing = typingSize?.takeIf { typingAt == key }
        val moved = remapSpans(spans, old, text, typing)
        if (typing != null) clearTyping()
        setCell(id, row, col, styledText(text, moved))
    }

    /** 표 칸 커서 자리에 칠 글자의 크기(커서 높이용). */
    fun cellCursorSize(id: Long, row: Int, col: Int): Int? {
        val raw = blockById(id)?.rows?.getOrNull(row)?.getOrNull(col) ?: return null
        val at = cellSelection.end
        typingSize?.let { if (typingAt == Triple(id, cellKey(row, col), at)) return it.takeIf { t -> t > 0 } }
        return sizeAt(parseStyled(raw).second, at)
    }

    private fun cellKey(row: Int, col: Int) = row * 10_000 + col

    /** 커서(또는 고른 글자) 자리의 크기. 기본 크기면 null, 여러 크기가 섞였으면 [com.looin.memo.data.MIXED]. */
    fun sizeAtCursor(): Int? {
        val focused = focusedIndex()?.let { blocks[it] } ?: return null
        if (focused.block.type == BlockType.Table) {
            val (r, c) = focusedCell ?: return null
            val raw = focused.block.rows.getOrNull(r)?.getOrNull(c) ?: return null
            val (text, spans) = parseStyled(raw)
            val s = cellSelection.min.coerceIn(0, text.length)
            val e = cellSelection.max.coerceIn(0, text.length)
            typingSize?.let { if (typingAt == Triple(focused.id, cellKey(r, c), s) && s == e) return it.takeIf { t -> t > 0 } }
            return sizeOfRange(spans, s, e)
        }
        val cur = focused.takeIf { it.block.type.isText } ?: return null
        val s = (cur.field.selection.min - 1).coerceIn(0, cur.block.text.length)
        val e = (cur.field.selection.max - 1).coerceIn(0, cur.block.text.length)
        typingSize?.let { if (typingAt == Triple(cur.id, -1, s) && s == e) return it.takeIf { t -> t > 0 } }
        return sizeOfRange(cur.block.sizes, s, e)
    }

    /** [id] 블록에서 커서 자리에 칠 글자의 크기(커서 높이용). 기본 크기면 null. */
    fun cursorSize(id: Long): Int? {
        val cur = blocks.firstOrNull { it.id == id } ?: return null
        val at = (cur.field.selection.end - 1).coerceIn(0, cur.block.text.length)
        typingSize?.let { if (typingAt == Triple(id, -1, at)) return it.takeIf { t -> t > 0 } }
        return sizeAt(cur.block.sizes, at)
    }

    private fun clearTyping() {
        typingSize = null
        typingAt = null
    }

    // ── 태그 ──────────────────────────────────────────────

    /**
     * 태그를 붙인다. 이미 있으면 그대로. 맨 아래 내용이 태그만 있는 줄이면 거기에 덧붙이고,
     * 아니면 내용 맨 끝에 태그 줄을 새로 만든다.
     */
    fun addTag(tag: String) {
        val all = extractTags(blocks.joinToString("\n") { it.block.text })
        if (all.any { it.equals(tag, ignoreCase = true) }) return
        val lastContent = blocks.indexOfLast { !(it.block.type == BlockType.Paragraph && it.block.text.isEmpty()) }
        val cur = blocks.getOrNull(lastContent)
        if (cur != null && cur.block.type == BlockType.Paragraph && isTagLine(cur.block.text)) {
            val text = cur.block.text.trimEnd() + " #" + tag
            blocks[lastContent] = cur.copy(block = cur.block.copy(text = text), field = field(text, text.length))
        } else {
            blocks.add(lastContent + 1, make(Block(BlockType.Paragraph, "#$tag")))
        }
        ensureTrailingText()
        onChange()
    }

    /** 입력 중인 "#글자"를 고른 태그로 바꾸고 뒤에 띄어쓰기를 붙인다. */
    fun completeTag(id: Long, tag: String) {
        val i = indexOf(id)
        if (i < 0) return
        val f = blocks[i].field
        val cursor = f.selection.end
        val (start, _) = tagQueryAt(f.text, cursor) ?: return
        val after = f.text.substring(cursor)
        val insert = "#$tag" + if (after.startsWith(" ")) "" else " "
        val text = f.text.substring(0, start) + insert + after
        onFieldChange(id, TextFieldValue(text, TextRange(start + insert.length + if (after.startsWith(" ")) 1 else 0)))
        pendingFocus = id
    }

    /** 선택한 글자를 [[ ]]로 감싸거나, 커서 자리에 [[ ]]를 넣는다. */
    fun insertLink() {
        val i = focusedIndex()?.takeIf { blocks[it].block.type.isText } ?: return
        val cur = blocks[i]
        val f = cur.field
        val s = f.selection.min.coerceAtLeast(1)
        val e = f.selection.max.coerceAtLeast(1)
        val selected = f.text.substring(s, e)
        val text = f.text.substring(0, s) + "[[" + selected + "]]" + f.text.substring(e)
        val cursor = if (selected.isEmpty()) s + 2 else s + 4 + selected.length
        onFieldChange(cur.id, TextFieldValue(text, TextRange(cursor)))
        pendingFocus = cur.id
    }

    fun indent(delta: Int) {
        val i = focusedIndex() ?: return
        val b = blocks[i].block
        if (!b.type.isList) return
        val n = (b.indent + delta).coerceIn(0, MAX_INDENT)
        if (n == b.indent) return
        blocks[i] = blocks[i].copy(block = b.copy(indent = n))
        pendingFocus = blocks[i].id
        onChange()
    }

    fun toggleChecked(id: Long) {
        val i = indexOf(id)
        if (i < 0) return
        blocks[i] = blocks[i].copy(block = blocks[i].block.copy(checked = !blocks[i].block.checked))
        onChange()
    }

    /** '/'로 연 메뉴에서 고른 뒤, 입력해 둔 '/…'를 지운다. */
    fun clearSlash(id: Long) {
        val i = indexOf(id)
        if (i < 0) return
        blocks[i] = blocks[i].copy(block = blocks[i].block.copy(text = "", sizes = emptyList()), field = field("", 0))
        focusedId = id
        onChange()
    }

    fun move(id: Long, delta: Int) {
        val i = indexOf(id)
        val j = i + delta
        if (i < 0 || j !in blocks.indices) return
        val tmp = blocks[i]
        blocks[i] = blocks[j]
        blocks[j] = tmp
        ensureTrailingText()
        onChange()
    }

    fun delete(id: Long) {
        val i = indexOf(id)
        if (i < 0) return
        undoSnapshot = blocks.toList()
        blocks.removeAt(i)
        ensureTrailingText()
        onChange()
    }

    fun addTextBelow(id: Long) {
        val i = indexOf(id)
        if (i < 0) return
        val eb = make(Block(BlockType.Paragraph))
        blocks.add(i + 1, eb)
        focus(eb.id)
        onChange()
    }

    /** 마지막 삭제(블록, 표의 행·열)를 되돌린다. */
    fun undo() {
        val snap = undoSnapshot ?: return
        undoSnapshot = null
        blocks.clear()
        blocks.addAll(snap)
        onChange()
    }

    fun focusEnd() {
        ensureTrailingText()
        val last = blocks.last()
        blocks[blocks.lastIndex] = last.copy(field = field(last.block.text, last.block.text.length))
        focus(last.id)
    }

    fun focusFirst() {
        val i = blocks.indexOfFirst { it.block.type.isText }
        if (i < 0) return
        blocks[i] = blocks[i].copy(field = field(blocks[i].block.text, 0))
        focus(blocks[i].id)
    }

    // ── 표 ──────────────────────────────────────────────

    fun setCell(id: Long, row: Int, col: Int, text: String) = updateTable(id, saveUndo = false) { rows ->
        rows.mapIndexed { r, cells -> if (r != row) cells else cells.mapIndexed { c, v -> if (c == col) text else v } }
    }

    fun addRow(id: Long) = updateTable(id) { it + listOf(List(it.first().size) { "" }) }
    fun addColumn(id: Long) = updateTable(id) { rows -> rows.map { it + "" } }
    fun removeRow(id: Long) = updateTable(id, saveUndo = true) { if (it.size > 1) it.dropLast(1) else it }
    fun removeColumn(id: Long) = updateTable(id, saveUndo = true) { rows ->
        if (rows.first().size > 1) rows.map { it.dropLast(1) } else rows
    }

    private fun updateTable(id: Long, saveUndo: Boolean = false, f: (List<List<String>>) -> List<List<String>>) {
        val i = indexOf(id)
        if (i < 0) return
        val b = blocks[i].block
        if (b.type != BlockType.Table) return
        val rows = f(b.rows)
        if (rows == b.rows) return
        if (saveUndo) undoSnapshot = blocks.toList()
        blocks[i] = blocks[i].copy(block = b.copy(rows = rows))
        onChange()
    }

    // ── 내부 ──────────────────────────────────────────────

    private fun newTable() = Block(BlockType.Table, rows = List(3) { List(3) { "" } })

    private fun make(b: Block, cursor: Int = b.text.length) = EditBlock(nextId++, b, field(b.text, cursor))

    private fun field(text: String, cursor: Int) = TextFieldValue(Z + text, TextRange(cursor + 1))

    private fun shift(r: TextRange, n: Int) = TextRange(r.start + n, r.end + n)

    private fun indexOf(id: Long) = blocks.indexOfFirst { it.id == id }

    private fun focusedIndex(): Int? = focusedId?.let { indexOf(it) }?.takeIf { it >= 0 }

    private fun focus(id: Long) {
        focusedId = id
        focusedCell = null
        pendingFocus = id
    }

    /** [i] 바로 다음의 글자 블록으로 커서를 옮긴다. 없으면 빈 줄을 만든다. */
    private fun focusTextAfter(i: Int) {
        val next = i + 1
        if (next > blocks.lastIndex || !blocks[next].block.type.isText) {
            blocks.add(next, make(Block(BlockType.Paragraph)))
        } else {
            blocks[next] = blocks[next].copy(field = field(blocks[next].block.text, 0))
        }
        focus(blocks[next].id)
    }

    /** 맨 끝은 항상 글자를 쓸 수 있는 줄이어야 사진·표 다음에 이어 쓸 수 있다. */
    private fun ensureTrailingText() {
        if (blocks.isEmpty() || !blocks.last().block.type.isText) blocks.add(make(Block(BlockType.Paragraph)))
    }
}
