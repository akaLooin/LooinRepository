package com.looin.memo

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.looin.memo.data.BlockType
import com.looin.memo.data.Note
import com.looin.memo.data.parseBlocks
import com.looin.memo.data.serializeBlocks
import com.looin.memo.data.tags
import com.looin.memo.editor.BlockEditor
import com.looin.memo.editor.SlashCommand
import com.looin.memo.editor.ZWSP
import com.looin.memo.editor.chosung
import com.looin.memo.editor.filterSlash
import com.looin.memo.editor.slashQueryAt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SlashTest {
    @Test
    fun searchByKoreanEnglishAndInitials() {
        assertEquals(SlashCommand.Table, filterSlash("표").first())
        assertEquals(SlashCommand.H1, filterSlash("h1").first())
        assertEquals(SlashCommand.Todo, filterSlash("todo").first())
        assertEquals(SlashCommand.Callout, filterSlash("콜").first())
        assertTrue(SlashCommand.Table in filterSlash("ㅍ"))
        assertTrue(SlashCommand.Date in filterSlash("ㄴㅉ"))
        assertEquals(SlashCommand.entries, filterSlash(""))
        assertEquals(emptyList<SlashCommand>(), filterSlash("zzzz"))
        assertEquals("ㅍ ㅁㄷㄱ", chosung("표 만들기"))
    }

    @Test
    fun slashOpensOnlyAtLineStartOrAfterSpace() {
        assertEquals(1 to "표", slashQueryAt("$ZWSP/표", 3))
        assertEquals(4 to "날", slashQueryAt("${ZWSP}회의 /날", 6))
        assertNull(slashQueryAt("${ZWSP}a/b", 4))
        assertNull(slashQueryAt("${ZWSP}http://x", 8))
        assertNull(slashQueryAt("$ZWSP/표 다음", 6)) // 띄어쓰기를 치면 닫힘
    }

    private fun BlockEditor.type(text: String, cursor: Int = text.length, index: Int = 0) {
        val id = blocks[index].id
        focusedId = id
        onFieldChange(id, TextFieldValue(ZWSP + text, TextRange(cursor + 1)))
    }

    @Test
    fun enterPicksTopCommandAndRemovesTheSlashText() {
        val ed = BlockEditor {}
        ed.load("")
        ed.type("/표")
        assertEquals(SlashCommand.Table, ed.slashMenu(ed.blocks[0].id)?.second?.first())
        ed.type("/표\n", cursor = 3)
        assertEquals(SlashCommand.Table, ed.command)
        assertEquals(1, ed.blocks.size)
        assertEquals("", ed.blocks[0].block.text)
    }

    @Test
    fun slashWorksMidSentenceAndCanBeClosed() {
        val ed = BlockEditor {}
        ed.load("")
        ed.type("회의 /날")
        val id = ed.blocks[0].id
        ed.runSlash(id, SlashCommand.Date)
        assertEquals("회의 ", ed.blocks[0].block.text)
        assertEquals(SlashCommand.Date, ed.command)
        ed.insertText("12월 8일")
        assertEquals("회의 12월 8일", ed.body())

        ed.type("회의 12월 8일 /")
        assertTrue(ed.slashMenu(id) != null)
        ed.closeSlash(id)
        ed.type("회의 12월 8일 /x")
        assertNull(ed.slashMenu(id)) // 같은 '/'는 다시 열지 않는다
    }

    @Test
    fun codeBlockKeepsLinesAndExitsOnEmptyLastLine() {
        val ed = BlockEditor {}
        ed.load("")
        ed.type("```")
        assertEquals(BlockType.Code, ed.blocks[0].block.type)
        ed.type("val a = 1\n#include")
        assertEquals(BlockType.Code, ed.blocks[0].block.type)
        assertEquals("```\nval a = 1\n#include\n```", ed.body())
        ed.type("val a = 1\n#include\n")
        ed.type("val a = 1\n#include\n\n") // 빈 마지막 줄에서 엔터 → 나옴
        assertEquals("val a = 1\n#include", ed.blocks[0].block.text)
        assertEquals(BlockType.Paragraph, ed.blocks[1].block.type)
        assertEquals(ed.blocks[1].id, ed.pendingFocus)
        // 코드 안의 #include는 태그가 아니다
        val note = Note("x", "", ed.body() + "\n#진짜", null, false, 0, 0, null)
        assertEquals(listOf("진짜"), note.tags)
    }

    @Test
    fun codeAndCalloutRoundTrip() {
        val body = "> [!TIP] 이렇게 하면 빨라요\n````kotlin\nval s = \"```\"\n````\n끝"
        val blocks = parseBlocks(body)
        assertEquals(listOf(BlockType.Callout, BlockType.Code, BlockType.Paragraph), blocks.map { it.type })
        assertEquals("이렇게 하면 빨라요", blocks[0].text)
        assertEquals("val s = \"```\"", blocks[1].text)
        assertEquals(body, serializeBlocks(blocks))
    }

    @Test
    fun typeChangesAndDuplicate() {
        val ed = BlockEditor {}
        ed.load("중요한 말")
        ed.type("중요한 말")
        ed.setType(BlockType.Callout)
        assertEquals("> [!NOTE] 중요한 말", ed.body())
        ed.duplicate(ed.blocks[0].id)
        assertEquals("> [!NOTE] 중요한 말\n> [!NOTE] 중요한 말", ed.body())

        ed.load("```\na\nb\n```")
        ed.focusedId = ed.blocks[0].id
        ed.setType(BlockType.Bullet) // 코드 → 줄마다 목록
        assertEquals("- a\n- b", ed.body())
    }
}
