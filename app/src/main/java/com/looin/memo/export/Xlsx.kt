package com.looin.memo.export

import com.looin.memo.data.cellText
import com.looin.memo.data.Block
import com.looin.memo.data.BlockType
import java.io.OutputStream
import java.util.zip.ZipOutputStream

/**
 * 엑셀(.xlsx)을 직접 만든다. 메모의 표마다 시트 하나("표 1", "표 2"…), 나머지 내용은 "본문" 시트.
 * 숫자처럼 보이는 칸은 숫자로 넣어 바로 계산할 수 있게 한다(0으로 시작하는 번호는 글자 그대로).
 */
object Xlsx {
    private val NUMBER = Regex("""-?(0|[1-9]\d{0,14}|[1-9]\d{0,2}(,\d{3}){1,4})(\.\d+)?""")

    fun sheets(title: String, blocks: List<Block>): List<Pair<String, List<List<String>>>> {
        val out = mutableListOf<Pair<String, List<List<String>>>>()
        blocks.filter { it.type == BlockType.Table && it.rows.isNotEmpty() }.forEachIndexed { i, t ->
            out += "표 ${i + 1}" to t.rows.map { r -> r.map(::cellText) }
        }
        val text = blocks.filter { it.type != BlockType.Table && it.type != BlockType.Divider }
            .filter { it.text.isNotBlank() }
            .map { b -> listOf("  ".repeat(b.indent) + b.text, kind(b.type), if (b.type == BlockType.Todo) (if (b.checked) "완료" else "") else "") }
        if (text.isNotEmpty() || out.isEmpty()) {
            val head = if (title.isBlank()) emptyList() else listOf(listOf(title.trim(), "메모 제목", ""))
            out += "본문" to listOf(listOf("내용", "종류", "체크")) + head + text
        }
        return out
    }

    private fun kind(t: BlockType) = when (t) {
        BlockType.H1 -> "제목 1"
        BlockType.H2 -> "제목 2"
        BlockType.H3 -> "제목 3"
        BlockType.Bullet -> "글머리 목록"
        BlockType.Numbered -> "번호 목록"
        BlockType.Todo -> "체크리스트"
        BlockType.Quote -> "인용"
        BlockType.Callout -> "콜아웃"
        BlockType.Code -> "코드"
        BlockType.Image -> "이미지"
        BlockType.File -> "파일"
        else -> "본문"
    }

    fun write(out: OutputStream, title: String, blocks: List<Block>) {
        val sheets = sheets(title, blocks)
        val names = uniqueSheetNames(sheets.map { it.first })
        ZipOutputStream(out).apply {
            entry("[Content_Types].xml", contentTypes(sheets.size))
            entry("_rels/.rels", """$DECL<Relationships xmlns="$PKG_RELS"><Relationship Id="rId1" Type="$R/officeDocument" Target="xl/workbook.xml"/></Relationships>""")
            entry(
                "xl/workbook.xml",
                """$DECL<workbook xmlns="$MAIN" xmlns:r="$R"><sheets>""" +
                    names.mapIndexed { i, n -> """<sheet name="${xml(n)}" sheetId="${i + 1}" r:id="rId${i + 1}"/>""" }.joinToString("") +
                    "</sheets></workbook>",
            )
            entry(
                "xl/_rels/workbook.xml.rels",
                """$DECL<Relationships xmlns="$PKG_RELS">""" +
                    sheets.indices.joinToString("") { """<Relationship Id="rId${it + 1}" Type="$R/worksheet" Target="worksheets/sheet${it + 1}.xml"/>""" } +
                    """<Relationship Id="rIdStyles" Type="$R/styles" Target="styles.xml"/></Relationships>""",
            )
            entry("xl/styles.xml", STYLES)
            sheets.forEachIndexed { i, (_, rows) -> entry("xl/worksheets/sheet${i + 1}.xml", sheet(rows)) }
            finish()
        }
    }

    private fun sheet(rows: List<List<String>>): String {
        val cols = rows.maxOfOrNull { it.size } ?: 0
        val sb = StringBuilder("""$DECL<worksheet xmlns="$MAIN">""")
        sb.append("""<sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>""")
        if (cols > 0) {
            sb.append("<cols>")
            for (c in 0 until cols) {
                val w = rows.maxOf { r -> r.getOrNull(c)?.let(::displayWidth) ?: 0 }.coerceIn(8, 60) + 2
                sb.append("""<col min="${c + 1}" max="${c + 1}" width="$w" customWidth="1"/>""")
            }
            sb.append("</cols>")
        }
        sb.append("<sheetData>")
        rows.forEachIndexed { r, cells ->
            sb.append("""<row r="${r + 1}">""")
            cells.forEachIndexed { c, v ->
                val ref = column(c) + (r + 1)
                val style = if (r == 0) """ s="1"""" else ""
                when {
                    v.isEmpty() -> {}
                    r > 0 && NUMBER.matches(v) -> sb.append("""<c r="$ref"$style><v>${v.replace(",", "")}</v></c>""")
                    else -> sb.append("""<c r="$ref"$style t="inlineStr"><is><t xml:space="preserve">${xml(v)}</t></is></c>""")
                }
            }
            sb.append("</row>")
        }
        return sb.append("</sheetData></worksheet>").toString()
    }

    /** 한글처럼 넓은 글자는 2칸으로 센다. */
    private fun displayWidth(s: String): Int = s.fold(0) { n, ch -> n + if (ch.code >= 0x1100) 2 else 1 }

    fun column(index: Int): String {
        var n = index + 1
        val sb = StringBuilder()
        while (n > 0) {
            val r = (n - 1) % 26
            sb.append('A' + r)
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    /** 엑셀 시트 이름 규칙: 31자 이하, []:*?/\ 금지, 겹치지 않게. */
    fun uniqueSheetNames(names: List<String>): List<String> {
        val used = hashSetOf<String>()
        return names.map { raw ->
            val base = raw.replace(Regex("""[\[\]:*?/\\]"""), " ").trim().trim('\'').ifEmpty { "시트" }.take(31)
            var name = base
            var k = 2
            while (!used.add(name.lowercase())) name = base.take(31 - " ($k)".length) + " (${k++})"
            name
        }
    }

    private fun contentTypes(n: Int) =
        """$DECL<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""" +
            """<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""" +
            """<Default Extension="xml" ContentType="application/xml"/>""" +
            """<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""" +
            """<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""" +
            (1..n).joinToString("") { """<Override PartName="/xl/worksheets/sheet$it.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""" } +
            "</Types>"

    private const val DECL = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>"""
    private const val MAIN = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
    private const val R = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    private const val PKG_RELS = "http://schemas.openxmlformats.org/package/2006/relationships"
    private const val STYLES = """$DECL<styleSheet xmlns="$MAIN">""" +
        """<fonts count="2"><font><sz val="11"/><name val="Malgun Gothic"/></font><font><b/><sz val="11"/><name val="Malgun Gothic"/></font></fonts>""" +
        """<fills count="3"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill>""" +
        """<fill><patternFill patternType="solid"><fgColor rgb="FFF2F2F2"/><bgColor indexed="64"/></patternFill></fill></fills>""" +
        """<borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>""" +
        """<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>""" +
        """<cellXfs count="2"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>""" +
        """<xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/></cellXfs>""" +
        """<cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles></styleSheet>"""
}
