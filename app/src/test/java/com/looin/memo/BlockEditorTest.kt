package com.looin.memo

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.looin.memo.data.Block
import com.looin.memo.data.BlockType
import com.looin.memo.editor.BlockEditor
import com.looin.memo.editor.ZWSP
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockEditorTest {
    private var changes = 0
    private val ed = BlockEditor { changes++ }

    /** 사용자가 [index] 블록의 내용을 [text]로, 커서를 [cursor]에 둔 상태로 만든 것처럼. */
    private fun type(index: Int, text: String, cursor: Int = text.length) {
        val id = ed.blocks[index].id
        ed.focusedId = id
        ed.onFieldChange(id, TextFieldValue(ZWSP + text, TextRange(cursor + 1)))
    }

    /** 줄 맨 앞에서 지우기: 보이지 않는 첫 글자가 사라진다. */
    private fun backspaceAtStart(index: Int) {
        val eb = ed.blocks[index]
        ed.focusedId = eb.id
        ed.onFieldChange(eb.id, TextFieldValue(eb.block.text, TextRange(0)))
    }

    private fun types() = ed.blocks.map { it.block.type }
    private fun texts() = ed.blocks.map { it.block.text }

    @Test
    fun markdownShortcutsConvertParagraphs() {
        ed.load("")
        type(0, "# ")
        assertEquals(BlockType.H1, ed.blocks[0].block.type)
        assertEquals("", ed.blocks[0].block.text)

        ed.load("")
        type(0, "[] ")
        assertEquals(BlockType.Paragraph, ed.blocks[0].block.type) // "[] "는 마크다운이 아니다

        ed.load("")
        type(0, "- [ ] 우유")
        assertEquals(BlockType.Todo, ed.blocks[0].block.type)
        assertEquals("우유", ed.blocks[0].block.text)
    }

    @Test
    fun dividerShortcutLeavesALineToKeepWriting() {
        ed.load("")
        type(0, "---")
        assertEquals(listOf(BlockType.Divider, BlockType.Paragraph), types())
        assertEquals(ed.blocks[1].id, ed.pendingFocus)
    }

    @Test
    fun enterSplitsAtCursor() {
        ed.load("abcd")
        type(0, "ab\ncd", cursor = 3)
        assertEquals(listOf("ab", "cd"), texts())
        assertEquals(ed.blocks[1].id, ed.pendingFocus)
        assertEquals("ab\ncd", ed.body())
    }

    @Test
    fun enterContinuesListAndEmptyItemLeavesIt() {
        ed.load("- [x] 우유")
        type(0, "우유\n")
        assertEquals(listOf(BlockType.Todo, BlockType.Todo), types())
        assertEquals(false, ed.blocks[1].block.checked)

        type(1, "\n", cursor = 1)
        assertEquals(listOf(BlockType.Todo, BlockType.Paragraph), types())
        assertEquals("- [x] 우유", ed.body())
    }

    @Test
    fun backspaceAtStartTurnsBlockIntoTextThenMerges() {
        ed.load("첫 줄\n- 둘째")
        backspaceAtStart(1)
        assertEquals(listOf(BlockType.Paragraph, BlockType.Paragraph), types())
        backspaceAtStart(1)
        assertEquals(listOf("첫 줄둘째"), texts())
        assertEquals(ed.blocks[0].id, ed.pendingFocus)
    }

    @Test
    fun backspaceNeverDeletesAPictureAbove() {
        ed.load("![a](attachment://a.jpg)\n뒤 글")
        backspaceAtStart(1)
        assertEquals(listOf(BlockType.Image, BlockType.Paragraph), types())
        assertEquals("![a](attachment://a.jpg)\n뒤 글", ed.body())
    }

    @Test
    fun pastedMarkdownBecomesBlocks() {
        ed.load("")
        type(0, "메모\n- [ ] 하나\n| a | b |\n| --- | --- |\n| 1 | 2 |")
        assertEquals(listOf(BlockType.Paragraph, BlockType.Todo, BlockType.Table, BlockType.Paragraph), types())
    }

    @Test
    fun insertingTableReplacesEmptyLineAndKeepsALineAfter() {
        ed.load("위 글\n")
        ed.focusedId = ed.blocks[1].id
        ed.setType(BlockType.Table)
        assertEquals(listOf(BlockType.Paragraph, BlockType.Table, BlockType.Paragraph), types())
        ed.setCell(ed.blocks[1].id, 0, 0, "항목")
        assertTrue(ed.body().startsWith("위 글\n| 항목 |  |  |\n| --- | --- | --- |"))
    }

    @Test
    fun deleteCanBeUndone() {
        ed.load("가\n---\n나")
        val before = ed.body()
        ed.delete(ed.blocks[1].id)
        assertEquals("가\n나", ed.body())
        ed.undo()
        assertEquals(before, ed.body())
    }

    @Test
    fun linkButtonWrapsSelection() {
        ed.load("회의 기획 초안 참고")
        val id = ed.blocks[0].id
        ed.focusedId = id
        ed.onFieldChange(id, TextFieldValue(ZWSP + "회의 기획 초안 참고", TextRange(4, 9)))
        ed.insertLink()
        assertEquals("회의 [[기획 초안]] 참고", ed.blocks[0].block.text)
    }

    @Test
    fun typingWithoutChangesDoesNotSave() {
        ed.load("그대로")
        changes = 0
        val id = ed.blocks[0].id
        ed.onFieldChange(id, TextFieldValue(ZWSP + "그대로", TextRange(2))) // 커서만 이동
        assertEquals(0, changes)
    }

    @Test
    fun indentOnlyAppliesToLists() {
        ed.load("- 항목\n본문")
        ed.focusedId = ed.blocks[0].id
        ed.indent(1)
        ed.focusedId = ed.blocks[1].id
        ed.indent(1)
        assertEquals("  - 항목\n본문", ed.body())
        assertEquals(listOf(Block(BlockType.Bullet, "항목", indent = 1), Block(BlockType.Paragraph, "본문")), ed.blocks.map { it.block })
    }

    @Test
    fun tapBelowEndAddsRowsAndTrailingBlanksAreNotSaved() {
        val ed = BlockEditor {}
        ed.load("첫 줄")
        val before = ed.blocks.size
        ed.focusRowBelowEnd(2)
        assertEquals(before + 3, ed.blocks.size)
        assertEquals(ed.blocks.last().id, ed.pendingFocus)
        assertEquals("첫 줄", ed.body()) // 아직 아무것도 안 썼으니 그대로
        val last = ed.blocks.last()
        ed.onFieldChange(last.id, last.field.copy(text = last.field.text + "아래", selection = androidx.compose.ui.text.TextRange(last.field.text.length + 2)))
        assertEquals("첫 줄\n\n\n아래", ed.body()) // 첫 줄 아래 셋째 줄
    }
}
