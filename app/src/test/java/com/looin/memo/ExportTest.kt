package com.looin.memo

import com.looin.memo.data.parseBlocks
import com.looin.memo.export.Docx
import com.looin.memo.export.ExportImage
import com.looin.memo.export.Xlsx
import com.looin.memo.export.safeFileName
import com.looin.memo.export.toMarkdown
import com.looin.memo.export.toPlainText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Document
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

class ExportTest {
    private val body = """
        ## 할 일 & 일정 <중요>
        - [x] 디자인 시안 고르기
        - [ ] 내보내기 "형식" 확정
        1. 첫째
          - 안쪽 글머리
        > 인용문
        ---
        | 항목 | 수량 | 전화 |
        | --- | --- | --- |
        | 사과 | 1,200 | 01012345678 |
        | 배 | 3.5 | 007 |
        ![사진.jpg](attachment://a.jpg)
        [자료.pdf](attachment://b.pdf)
    """.trimIndent()
    private val blocks = parseBlocks(body)

    private fun unzip(bytes: ByteArray): Map<String, ByteArray> {
        val out = linkedMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                out[e.name] = z.readBytes()
            }
        }
        return out
    }

    private fun parse(bytes: ByteArray): Document =
        DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }.newDocumentBuilder()
            .parse(ByteArrayInputStream(bytes))

    @Test
    fun docxIsAWellFormedWordPackageWithAllContent() {
        val out = ByteArrayOutputStream()
        val png = byteArrayOf(1, 2, 3)
        Docx.write(out, "회의 & 메모", blocks) { ref -> if (ref == "a.jpg") ExportImage(png, "png", 2000, 1000) else null }
        val files = unzip(out.toByteArray())
        listOf("[Content_Types].xml", "_rels/.rels", "word/document.xml", "word/styles.xml", "word/_rels/document.xml.rels")
            .forEach { assertTrue("missing $it", it in files) }
        files.filterKeys { it.endsWith(".xml") || it.endsWith(".rels") }.values.forEach { parse(it) } // 모두 올바른 XML
        assertTrue(files["word/media/image1.png"]!!.contentEquals(png))

        val doc = parse(files["word/document.xml"]!!)
        val text = doc.documentElement.textContent
        listOf("회의 & 메모", "할 일 & 일정 <중요>", "☑ 디자인 시안 고르기", "☐ 내보내기 \"형식\" 확정", "1. 첫째", "• 안쪽 글머리",
            "인용문", "사과", "1,200", "[첨부 파일: 자료.pdf]").forEach { assertTrue("missing $it", it in text) }
        val w = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
        assertEquals(1, doc.getElementsByTagNameNS(w, "tbl").length)
        assertEquals(3, doc.getElementsByTagNameNS(w, "tr").length)
        assertTrue("rIdImg1" in String(files["word/_rels/document.xml.rels"]!!))
        // 큰 이미지는 본문 폭에 맞게 줄인다(가로세로 비율 유지).
        val extent = doc.getElementsByTagNameNS("http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing", "extent").item(0)
        val cx = extent.attributes.getNamedItem("cx").nodeValue.toLong()
        val cy = extent.attributes.getNamedItem("cy").nodeValue.toLong()
        assertEquals(9026L * 635, cx)
        assertEquals(cx / 2, cy)
    }

    @Test
    fun xlsxPutsEachTableOnASheetAndKeepsNumbersUsable() {
        val out = ByteArrayOutputStream()
        Xlsx.write(out, "장보기", blocks)
        val files = unzip(out.toByteArray())
        files.filterKeys { it.endsWith(".xml") || it.endsWith(".rels") }.values.forEach { parse(it) }
        val workbook = String(files["xl/workbook.xml"]!!)
        assertTrue("표 1" in workbook && "본문" in workbook)

        val sheet1 = String(files["xl/worksheets/sheet1.xml"]!!)
        assertTrue("""<v>1200</v>""" in sheet1) // 숫자 칸은 숫자로
        assertTrue("""<v>3.5</v>""" in sheet1)
        assertTrue(">01012345678<" in sheet1) // 0으로 시작하는 번호는 글자 그대로
        assertTrue(">007<" in sheet1)
        assertFalse("<v>01012345678</v>" in sheet1)

        val sheet2 = String(files["xl/worksheets/sheet2.xml"]!!)
        assertTrue("디자인 시안 고르기" in sheet2 && "완료" in sheet2 && "체크리스트" in sheet2)
    }

    /** 실제 오피스 프로그램으로 열어 볼 수 있게 build/export-samples에 예시 파일을 남긴다. */
    @Test
    fun writeSamplesForManualCheck() {
        val dir = java.io.File("build/export-samples").apply { mkdirs() }
        val png = java.util.Base64.getDecoder().decode("iVBORw0KGgoAAAANSUhEUgAAACAAAAAQCAIAAAD4YuoOAAAAHElEQVR4nGNg+F9PWzRqwagFoxaMWjBqwVCwAABvtfwfvfTGCAAAAABJRU5ErkJggg==") // 32x16 초록 PNG
        java.io.File(dir, "sample.docx").outputStream().use { o ->
            Docx.write(o, "회의 & 메모", blocks) { ref -> if (ref == "a.jpg") ExportImage(png, "png", 320, 160) else null }
        }
        java.io.File(dir, "sample.xlsx").outputStream().use { Xlsx.write(it, "장보기", blocks) }
    }

    @Test
    fun xlsxWithoutTablesStillHasOneSheet() {
        val sheets = Xlsx.sheets("", parseBlocks(""))
        assertEquals(listOf("본문"), sheets.map { it.first })
    }

    @Test
    fun sheetNamesFollowExcelRules() {
        assertEquals(listOf("a b", "a b (2)", "시트"), Xlsx.uniqueSheetNames(listOf("a/b", "a:b", "[]")))
        assertEquals(31, Xlsx.uniqueSheetNames(listOf("가".repeat(40))).single().length)
        assertEquals(listOf("A", "Z", "AA", "AZ", "BA"), listOf(0, 25, 26, 51, 52).map(Xlsx::column))
    }

    @Test
    fun markdownAndTextExports() {
        val md = toMarkdown("제목", "본문\n![p](attachment://a.jpg)")
        assertEquals("# 제목\n\n본문\n![p](attachments/a.jpg)", md)
        val txt = toPlainText("", parseBlocks("- [x] 끝\n1. 하나\n| a | b |\n| --- | --- |"))
        assertEquals("[x] 끝\n1. 하나\na\tb", txt)
    }

    @Test
    fun fileNamesAreSafe() {
        assertEquals("회의 자료 1-2", safeFileName(" 회의/자료: 1-2 ", ""))
        assertEquals("본문 첫 줄", safeFileName("", "\n- 본문 첫 줄"))
        assertEquals("메모", safeFileName("", ""))
        assertEquals("메모", safeFileName("...", ""))
    }
}
