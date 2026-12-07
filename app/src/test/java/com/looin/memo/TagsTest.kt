package com.looin.memo

import com.looin.memo.data.Note
import com.looin.memo.data.extractTags
import com.looin.memo.data.hasTag
import com.looin.memo.data.isTagLine
import com.looin.memo.data.normalizeTag
import com.looin.memo.data.renameTagIn
import com.looin.memo.data.tagCounts
import com.looin.memo.data.tagQueryAt
import com.looin.memo.editor.BlockEditor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TagsTest {
    private fun note(id: String, body: String) = Note(id, "", body, null, false, 0, 0, null)

    @Test
    fun findsTagsButNotHeadingsUrlsOrNumbers() {
        val text = "# 제목\n오늘 #회의 했다 #업무/기획 #Idea\n주소 https://a.com/#top 와 a#b, #1, #2024 그리고 #회의 #idea"
        assertEquals(listOf("회의", "업무/기획", "Idea"), extractTags(text))
    }

    @Test
    fun tagsInsideListsAndTodosAreFound() {
        assertEquals(listOf("장보기", "급함"), extractTags("- [ ] 우유 #장보기\n  - 빵 #급함."))
    }

    @Test
    fun parentTagIncludesChildren() {
        val n = note("a", "#업무/회의")
        assertTrue(n.hasTag("업무"))
        assertTrue(n.hasTag("업무/회의"))
        assertFalse(n.hasTag("업"))
    }

    @Test
    fun countsAreCaseInsensitiveAndSorted() {
        val counts = tagCounts(listOf(note("a", "#Idea #b"), note("b", "#idea"), note("c", "#a")))
        assertEquals(listOf("Idea" to 2, "a" to 1, "b" to 1), counts)
    }

    @Test
    fun normalizesInput() {
        assertEquals("회의_메모", normalizeTag(" #회의 메모 "))
        assertEquals("업무/기획", normalizeTag("업무/기획/"))
        assertNull(normalizeTag("123"))
        assertNull(normalizeTag("a!b"))
        assertNull(normalizeTag("  "))
    }

    @Test
    fun renamesTagAndChildrenOnly() {
        val out = renameTagIn("#업무 #업무/회의 #업무계획 a#업무 #UP", "업무", "일")
        assertEquals("#일 #일/회의 #업무계획 a#업무 #UP", out)
    }

    @Test
    fun detectsTagBeingTyped() {
        assertEquals(2 to "회", tagQueryAt("a #회", 4))
        assertEquals(1 to "", tagQueryAt("​#", 2)) // 줄 맨 앞(보이지 않는 글자 뒤)
        assertNull(tagQueryAt("a#b", 3))
        assertNull(tagQueryAt("#a b", 4))
    }

    @Test
    fun tagLine() {
        assertTrue(isTagLine("#a #b/c"))
        assertFalse(isTagLine("#a 그리고"))
        assertFalse(isTagLine(""))
    }

    @Test
    fun editorAddsTagToTagLineOrNewLine() {
        val ed = BlockEditor {}
        ed.load("본문")
        ed.addTag("회의")
        assertEquals("본문\n#회의", ed.body())
        ed.addTag("업무")
        assertEquals("본문\n#회의 #업무", ed.body())
        ed.addTag("회의") // 이미 있음
        assertEquals("본문\n#회의 #업무", ed.body())
    }

    @Test
    fun editorCompletesTypedTag() {
        val ed = BlockEditor {}
        ed.load("오늘 #회")
        val b = ed.blocks.first()
        ed.onFieldChange(b.id, b.field.copy(selection = androidx.compose.ui.text.TextRange(b.field.text.length)))
        ed.completeTag(b.id, "회의록")
        assertEquals("오늘 #회의록 ", ed.body())
    }
}
