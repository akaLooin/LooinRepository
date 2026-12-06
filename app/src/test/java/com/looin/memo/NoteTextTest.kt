package com.looin.memo

import com.looin.memo.data.Note
import com.looin.memo.data.backlinksTo
import com.looin.memo.data.displayTitle
import com.looin.memo.data.extractLinks
import com.looin.memo.data.matches
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteTextTest {
    private fun note(id: String, title: String, body: String) = Note(id, title, body, null, false, 0, 0, null)

    @Test
    fun extractsLinksInOrderWithoutDuplicates() {
        val body = "배경은 [[기획 초안]] 참고, 그리고 [[ 편집기 요구사항 ]]. 다시 [[기획 초안]]."
        assertEquals(listOf("기획 초안", "편집기 요구사항"), extractLinks(body))
    }

    @Test
    fun ignoresEmptyAndBrokenLinks() {
        assertEquals(emptyList<String>(), extractLinks("[[]] [[ ]] [[줄\n바꿈]] [한겹] [[안 닫힘"))
    }

    @Test
    fun displayTitleFallsBackToFirstBodyLine() {
        assertEquals("제목", note("1", " 제목 ", "본문").displayTitle)
        assertEquals("첫 줄", note("1", "", "\n  첫 줄\n둘째 줄").displayTitle)
        assertEquals("제목 없음", note("1", "", "  \n").displayTitle)
    }

    @Test
    fun findsBacklinksByTitleIgnoringCaseAndSelf() {
        val target = note("1", "Roadmap", "나 자신 [[Roadmap]]")
        val linking = note("2", "오늘", "[[roadmap]] 참고")
        val other = note("3", "장보기", "우유")
        assertEquals(listOf(linking), backlinksTo(target, listOf(target, linking, other)))
    }

    @Test
    fun searchMatchesTitleOrBody() {
        val n = note("1", "회의록", "다음 분기 계획")
        assertTrue(n.matches(""))
        assertTrue(n.matches("회의"))
        assertTrue(n.matches("분기"))
        assertFalse(n.matches("여행"))
    }
}
