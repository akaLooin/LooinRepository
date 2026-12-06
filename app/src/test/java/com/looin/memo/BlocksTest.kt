package com.looin.memo

import com.looin.memo.data.Block
import com.looin.memo.data.BlockType
import com.looin.memo.data.listNumbers
import com.looin.memo.data.parseBlocks
import com.looin.memo.data.plainLines
import com.looin.memo.data.serializeBlocks
import org.junit.Assert.assertEquals
import org.junit.Test

class BlocksTest {
    private fun roundTrip(s: String) = assertEquals(s, serializeBlocks(parseBlocks(s)))

    @Test
    fun plainTextNotesStayExactlyTheSame() {
        roundTrip("")
        roundTrip("그냥 메모\n\n둘째 줄\n  들여쓴 줄\n-하이픈 붙은 줄\n#해시태그")
    }

    @Test
    fun everyBlockTypeRoundTrips() {
        roundTrip(
            """
            # 제목
            ## 소제목
            ### 작은 제목
            본문
            - 글머리
              - 안쪽 글머리
            1. 하나
            2. 둘
              1. 안쪽 하나
            3. 셋
            - [ ] 할 일
            - [x] 한 일
            > 인용
            ---
            | 항목 | 마감 |
            | --- | --- |
            | 편집기 | 12월 |
            |  | 비어 있는 칸 |
            ![사진.jpg](attachment://a1b2.jpg)
            [회의 자료.pdf](attachment://c3d4.pdf)
            """.trimIndent(),
        )
    }

    @Test
    fun parsesTypesAndIndent() {
        val types = parseBlocks("# a\n  - b\n- [x] c\n---").map { Triple(it.type, it.indent, it.checked) }
        assertEquals(
            listOf(
                Triple(BlockType.H1, 0, false),
                Triple(BlockType.Bullet, 1, false),
                Triple(BlockType.Todo, 0, true),
                Triple(BlockType.Divider, 0, false),
            ),
            types,
        )
    }

    @Test
    fun tableCellsKeepPipesAndPadShortRows() {
        val t = parseBlocks("| a \\| b | c |\n|---|:-:|\n| d |").single()
        assertEquals(listOf(listOf("a | b", "c"), listOf("d", "")), t.rows)
        assertEquals("| a \\| b | c |\n| --- | --- |\n| d |  |", serializeBlocks(listOf(t)))
    }

    @Test
    fun tableNeedsSeparatorLine() {
        assertEquals(BlockType.Paragraph, parseBlocks("| 그냥 | 텍스트 |").single().type)
    }

    @Test
    fun numberingRestartsAfterOtherBlocks() {
        val blocks = listOf(
            Block(BlockType.Numbered, "a"), Block(BlockType.Numbered, "b"),
            Block(BlockType.Paragraph, "x"),
            Block(BlockType.Numbered, "c"), Block(BlockType.Numbered, "d", indent = 1), Block(BlockType.Numbered, "e"),
        )
        assertEquals(listOf(1, 2, 0, 1, 1, 2), listNumbers(blocks).toList())
    }

    @Test
    fun attachmentNamesCannotBreakTheLink() {
        val s = serializeBlocks(listOf(Block(BlockType.File, "이상한 [이름]\n.pdf", ref = "x.pdf")))
        assertEquals(BlockType.File, parseBlocks(s).single().type)
    }

    @Test
    fun plainLinesDropMarkup() {
        assertEquals(
            listOf("할 일", "[이미지] 사진.jpg", "항목 마감"),
            plainLines("- [ ] 할 일\n---\n![사진.jpg](attachment://a.jpg)\n| 항목 | 마감 |\n| --- | --- |"),
        )
    }
}
