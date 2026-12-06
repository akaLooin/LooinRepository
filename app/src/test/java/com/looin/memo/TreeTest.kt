package com.looin.memo

import com.looin.memo.data.Folder
import com.looin.memo.data.Note
import com.looin.memo.data.ancestorIds
import com.looin.memo.data.childFolders
import com.looin.memo.data.descendantIds
import com.looin.memo.data.flattenFolders
import com.looin.memo.data.folderPath
import com.looin.memo.data.topLevel
import org.junit.Assert.assertEquals
import org.junit.Test

class TreeTest {
    private fun f(id: String, parent: String?, name: String = id) = Folder(id, name, parent, 0)
    private fun n(id: String, parent: String?) = Note(id, id, "", null, false, 0, 0, null, parent)

    @Test
    fun descendantsIncludeRootAndSurviveCycles() {
        val links = listOf("a" to null, "b" to "a", "c" to "b", "d" to null, "x" to "y", "y" to "x")
        assertEquals(setOf("a", "b", "c"), descendantIds("a", links))
        assertEquals(setOf("x", "y"), descendantIds("x", links))
    }

    @Test
    fun ancestorsNearestFirstAndStopOnCycleOrMissing() {
        assertEquals(listOf("b", "a"), ancestorIds("c", mapOf("a" to null, "b" to "a", "c" to "b")))
        assertEquals(listOf("y"), ancestorIds("x", mapOf("x" to "y", "y" to "x")))
        assertEquals(emptyList<String>(), ancestorIds("c", mapOf("c" to "gone")))
    }

    @Test
    fun foldersFlattenInTreeOrderAndNothingDisappears() {
        val folders = listOf(f("w", null, "업무"), f("m", "w", "회의록"), f("p", null, "개인"),
            f("o", "missing", "고아"), f("c1", "c2"), f("c2", "c1"))
        val flat = flattenFolders(folders).map { it.first.id to it.second }
        assertEquals(listOf("p" to 0, "o" to 0, "w" to 0, "m" to 1, "c1" to 0, "c2" to 1), flat)
        assertEquals(folders.size, flat.size)
    }

    @Test
    fun childFoldersAndPath() {
        val folders = listOf(f("w", null), f("m", "w"), f("i", "w"), f("orphan", "gone"))
        assertEquals(listOf("orphan", "w"), childFolders(folders, null).map { it.id })
        assertEquals(listOf("i", "m"), childFolders(folders, "w").map { it.id })
        assertEquals(listOf("w", "m"), folderPath(folders, "m").map { it.id })
    }

    @Test
    fun subPagesHideOnlyWhenTheirParentIsListed() {
        val notes = listOf(n("p", null), n("child", "p"), n("lost", "trashed-parent"))
        assertEquals(listOf("p", "lost"), topLevel(notes).map { it.id })
        assertEquals(listOf("child"), topLevel(listOf(n("child", "p"))).map { it.id })
    }
}
