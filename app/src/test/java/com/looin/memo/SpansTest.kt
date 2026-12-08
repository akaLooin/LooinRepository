package com.looin.memo

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.looin.memo.data.BlockType
import com.looin.memo.data.MIXED
import com.looin.memo.data.Note
import com.looin.memo.data.SizeSpan
import com.looin.memo.data.extractLinks
import com.looin.memo.data.parseBlocks
import com.looin.memo.data.parseStyled
import com.looin.memo.data.plainLines
import com.looin.memo.data.remapSpans
import com.looin.memo.data.renameTagIn
import com.looin.memo.data.serializeBlocks
import com.looin.memo.data.styledText
import com.looin.memo.data.tags
import com.looin.memo.editor.BlockEditor
import com.looin.memo.editor.ZWSP
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpansTest {
    private fun big(t: String, pt: Int = 24) = "<span style=\"font-size:${pt}pt\">$t</span>"

    @Test
    fun parseAndWriteBack() {
        val line = "오늘은 ${big("중요한")} 날"
        val (text, spans) = parseStyled(line)
        assertEquals("오늘은 중요한 날", text)
        assertEquals(listOf(SizeSpan(4, 7, 24)), spans)
        assertEquals(line, styledText(text, spans))
    }

    @Test
    fun specialCharactersInsideSpanSurvive() {
        val text = "a<b & c"
        val line = styledText(text, listOf(SizeSpan(0, text.length, 20)))
        assertEquals(text to listOf(SizeSpan(0, 7, 20)), parseStyled(line))
    }

    @Test
    fun blocksKeepSizesThroughMarkdown() {
        val body = "# 제목 ${big("크게")}\n- [ ] ${big("할 일", 30)}\n보통 줄"
        val blocks = parseBlocks(body)
        assertEquals(BlockType.H1, blocks[0].type)
        assertEquals("제목 크게", blocks[0].text)
        assertEquals(listOf(SizeSpan(3, 5, 24)), blocks[0].sizes)
        assertEquals("할 일", blocks[1].text)
        assertEquals(body, serializeBlocks(blocks))
        assertEquals(listOf("제목 크게", "할 일", "보통 줄"), plainLines(body))
    }

    @Test
    fun remapExtendsAtSpanEndAndShiftsBeforeIt() {
        val s = listOf(SizeSpan(1, 3, 24))
        assertEquals(listOf(SizeSpan(1, 4, 24)), remapSpans(s, "abcd", "abcXd")) // 끝에 이어 씀
        assertEquals(listOf(SizeSpan(2, 4, 24)), remapSpans(s, "abcd", "aXbcd")) // 구간 바로 앞에 넣으면 밀림
        assertEquals(listOf(SizeSpan(1, 2, 24)), remapSpans(s, "abcd", "abd")) // 안에서 지움
        assertEquals(emptyList<SizeSpan>(), remapSpans(s, "abcd", "ad")) // 통째로 지움
    }

    private fun BlockEditor.type(text: String, cursor: Int = text.length) {
        val id = blocks.first { it.block.type.isText }.id
        focusedId = id
        onFieldChange(id, TextFieldValue(ZWSP + text, TextRange(cursor + 1)))
    }

    @Test
    fun chosenSizeAppliesToNextTypedHangulWhileComposing() {
        val ed = BlockEditor {}
        ed.load("가")
        ed.type("가") // 커서를 끝에
        ed.setSize(30)
        assertEquals(30, ed.sizeAtCursor())
        ed.type("가ㄴ")
        ed.type("가나") // 조합 중 글자가 바뀌어도 크기 유지
        ed.type("가나다")
        assertEquals("가${big("나다", 30)}", ed.body())
        ed.setSize(null) // 다시 기본 크기로
        ed.type("가나다라")
        assertEquals("가${big("나다", 30)}라", ed.body())
    }

    @Test
    fun selectionGetsSize() {
        val ed = BlockEditor {}
        ed.load("hello world")
        val id = ed.blocks[0].id
        ed.focusedId = id
        ed.onFieldChange(id, TextFieldValue(ZWSP + "hello world", TextRange(7, 12)))
        ed.setSize(20)
        assertEquals("hello ${big("world", 20)}", ed.body())
        assertEquals(20, ed.sizeAtCursor())
        ed.onFieldChange(id, TextFieldValue(ZWSP + "hello world", TextRange(1, 12)))
        assertEquals(MIXED, ed.sizeAtCursor())
        ed.setSize(null)
        assertEquals("hello world", ed.body())
    }

    @Test
    fun enterSplitsAndBackspaceJoinsSizes() {
        val ed = BlockEditor {}
        ed.load("ab${big("cdef")}")
        ed.type("ab" + "cd\nef", 5)
        assertEquals("ab${big("cd")}\n${big("ef")}", ed.body())
        // 둘째 줄 맨 앞에서 지우기 → 다시 합쳐진다
        val second = ed.blocks[1].id
        ed.focusedId = second
        ed.onFieldChange(second, TextFieldValue("ef", TextRange(0)))
        assertEquals("ab${big("cdef")}", ed.body())
    }

    @Test
    fun markdownShortcutKeepsSizes() {
        val ed = BlockEditor {}
        ed.load(big("할 일"))
        ed.type("- 할 일", 2)
        assertEquals(BlockType.Bullet, ed.blocks[0].block.type)
        assertEquals("- ${big("할 일")}", ed.body())
    }

    @Test
    fun tagsAndLinksInsideSizedTextStillWork() {
        val body = "회의 ${big("#중요")} 와 ${big("[[다른 메모]]")}"
        val note = Note(id = "x", title = "", body = body, folderId = null, pinned = false, createdAt = 0, updatedAt = 0, deletedAt = null)
        assertEquals(listOf("중요"), note.tags)
        assertEquals(listOf("다른 메모"), extractLinks(body))
        val renamed = renameTagIn(body, "중요", "급함")
        assertTrue(renamed, renamed.contains(big("#급함")))
    }

    @Test
    fun docxExportKeepsWordSizes() {
        val out = java.io.ByteArrayOutputStream()
        com.looin.memo.export.Docx.write(out, "", parseBlocks("보통 ${big("크게")}")) { null }
        val zip = java.util.zip.ZipInputStream(out.toByteArray().inputStream())
        var xml = ""
        while (true) {
            val e = zip.nextEntry ?: break
            if (e.name == "word/document.xml") xml = zip.readBytes().toString(Charsets.UTF_8)
        }
        // 앱 24pt → 문서 16.5pt(반 포인트 33)
        assertTrue(xml, xml.contains("""<w:sz w:val="33"/>""") && xml.contains(">크게<"))
    }

    @Test
    fun anyTextWithAnySizesRoundTrips() {
        val pieces = listOf("a", "가", " ", "\\", "<", "&", "&lt;", "<span", "</span>", "<span style=\"font-size:20pt\">", "pt\">", "#태그")
        val rnd = java.util.Random(7)
        repeat(3000) {
            val text = buildString { repeat(rnd.nextInt(8)) { append(pieces[rnd.nextInt(pieces.size)]) } }
            val spans = buildList {
                var at = 0
                while (at < text.length && rnd.nextBoolean()) {
                    val s = at + rnd.nextInt(text.length - at)
                    val e = s + 1 + rnd.nextInt(text.length - s)
                    add(SizeSpan(s, e, 10 + rnd.nextInt(40)))
                    at = e
                }
            }
            val line = styledText(text, spans)
            assertEquals("line=$line", text to com.looin.memo.data.normalizeSpans(spans, text.length), parseStyled(line))
        }
    }

    @Test
    fun typedSpanMarkupStaysPlainText() {
        val typed = "<span style=\"font-size:20pt\">x</span>"
        val ed = BlockEditor {}
        ed.load("")
        ed.type(typed)
        assertEquals(typed, ed.blocks[0].block.text)
        assertEquals(emptyList<SizeSpan>(), ed.blocks[0].block.sizes)
        val body = ed.body()
        assertEquals("\\$typed", body) // 마크다운 글자 그대로 표시
        ed.load(body)
        assertEquals(typed, ed.blocks[0].block.text)
        assertEquals(emptyList<SizeSpan>(), ed.blocks[0].block.sizes)
        assertEquals(listOf(typed), plainLines(body))
        // 여러 줄 붙여넣기도 마찬가지
        ed.load("")
        ed.type("첫\n$typed\n- $typed")
        ed.load(ed.body())
        assertEquals(listOf("첫", typed, typed), ed.blocks.map { it.block.text }.filter { it.isNotEmpty() })
        assertTrue(ed.blocks.all { it.block.sizes.isEmpty() })
    }

    @Test
    fun tableCellsTakeWordSizes() {
        val ed = BlockEditor {}
        ed.load("| 항목 | 담당 |\n| --- | --- |\n| 디자인 | 지우 |")
        val id = ed.blocks[0].id
        // 둘째 줄 첫 칸의 "자인"을 골라 크게
        ed.focusCell(id, 1, 0, TextRange(0))
        ed.editCell(id, 1, 0, TextFieldValue("디자인", TextRange(1, 3)))
        ed.setSize(24)
        assertEquals(24, ed.sizeAtCursor())
        assertTrue(ed.body(), ed.body().contains("| 디${big("자인")} | 지우 |"))
        // 칸 끝에 커서를 두고 크기를 골라 이어 쓰기
        ed.focusCell(id, 1, 1, TextRange(2))
        ed.editCell(id, 1, 1, TextFieldValue("지우", TextRange(2)))
        ed.setSize(30)
        ed.editCell(id, 1, 1, TextFieldValue("지우님", TextRange(3)))
        assertTrue(ed.body(), ed.body().contains("| 지우${big("님", 30)} |"))
        // 글자만 보면 크기 표시가 없다
        assertEquals(listOf("항목 담당 디자인 지우님"), plainLines(ed.body()))
        assertTrue(!com.looin.memo.data.isBlankNote("", ed.body()))
        assertTrue(com.looin.memo.data.isBlankNote("", "| ${big("")} | |\n| --- | --- |"))
    }
}
