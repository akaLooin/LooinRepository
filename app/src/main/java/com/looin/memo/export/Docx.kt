package com.looin.memo.export

import com.looin.memo.data.parseStyled
import com.looin.memo.data.SizeSpan
import com.looin.memo.data.normalizeSpans
import com.looin.memo.data.shiftSpans
import com.looin.memo.data.Block
import com.looin.memo.data.BlockType
import com.looin.memo.data.listNumbers
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Word 문서(.docx)를 직접 만든다. A4, 맑은 고딕. 제목 스타일은 Word의 기본 제목(탐색 창에 보임)을 쓴다. */
object Docx {
    private const val CONTENT_W = 9026 // A4 폭 11906 - 좌우 여백 1440*2 (twip)
    private const val EMU_PER_PX = 9525L
    private const val MAX_IMAGE_EMU = CONTENT_W * 635L // twip → EMU

    fun write(out: OutputStream, title: String, blocks: List<Block>, image: (String) -> ExportImage?) {
        val media = mutableListOf<Pair<String, ExportImage>>()
        val body = StringBuilder()
        if (title.isNotBlank()) body.append(para(title.trim(), style = "Title"))
        val numbers = listNumbers(blocks)
        blocks.forEachIndexed { i, b ->
            val ind = """<w:ind w:left="${360 * (b.indent + 1)}"/>"""
            body.append(
                when (b.type) {
                    BlockType.Paragraph -> para(b.text, sizes = b.sizes)
                    BlockType.H1 -> para(b.text, style = "Heading1", sizes = b.sizes)
                    BlockType.H2 -> para(b.text, style = "Heading2", sizes = b.sizes)
                    BlockType.H3 -> para(b.text, style = "Heading3", sizes = b.sizes)
                    BlockType.Quote -> para(b.text, style = "Quote", sizes = b.sizes)
                    BlockType.Callout -> para("💡 " + b.text, extra = SHADE, sizes = shiftSpans(b.sizes, 3))
                    BlockType.Code -> b.text.split('\n').joinToString("") { line ->
                        """<w:p><w:pPr>$SHADE<w:spacing w:after="0"/></w:pPr><w:r><w:rPr><w:rFonts w:ascii="Consolas" w:hAnsi="Consolas" w:cs="Consolas"/><w:sz w:val="19"/></w:rPr><w:t xml:space="preserve">${xml(line)}</w:t></w:r></w:p>"""
                    } + "<w:p/>"
                    BlockType.Bullet -> para("• " + b.text, extra = ind, sizes = shiftSpans(b.sizes, 2))
                    BlockType.Numbered -> "${numbers[i]}. ".let { pre -> para(pre + b.text, extra = ind, sizes = shiftSpans(b.sizes, pre.length)) }
                    BlockType.Todo -> para((if (b.checked) "☑ " else "☐ ") + b.text, extra = ind, strike = b.checked, sizes = shiftSpans(b.sizes, 2))
                    BlockType.Divider ->
                        """<w:p><w:pPr><w:pBdr><w:bottom w:val="single" w:sz="6" w:space="1" w:color="BFBFBF"/></w:pBdr></w:pPr></w:p>"""
                    BlockType.Table -> table(b.rows) + "<w:p/>"
                    BlockType.Image -> {
                        val img = image(b.ref)
                        if (img == null) para("[이미지: ${b.text}]") else {
                            media += "image${media.size + 1}.${img.ext}" to img
                            drawing(media.size, img)
                        }
                    }
                    BlockType.File -> para("[첨부 파일: ${b.text}]")
                },
            )
        }

        ZipOutputStream(out).apply {
            entry("[Content_Types].xml", contentTypes(media.map { it.second.ext }.toSet()))
            entry("_rels/.rels", ROOT_RELS)
            entry("word/_rels/document.xml.rels", documentRels(media.map { it.first }))
            entry("word/styles.xml", STYLES)
            entry(
                "word/document.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
                    """<w:document xmlns:w="$W" xmlns:r="$R" xmlns:wp="$WP"><w:body>""" + body +
                    """<w:sectPr><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="1440" w:right="1440" w:bottom="1440" w:left="1440" w:header="708" w:footer="708" w:gutter="0"/></w:sectPr>""" +
                    "</w:body></w:document>",
            )
            media.forEach { (name, img) ->
                putNextEntry(ZipEntry("word/media/$name"))
                write(img.bytes)
                closeEntry()
            }
            finish()
        }
    }

    private fun run(text: String, bold: Boolean = false, strike: Boolean = false, pt: Int? = null): String {
        if (text.isEmpty()) return ""
        // 앱의 16pt가 문서 본문 11pt가 되게 같은 비율로 줄인다(반 포인트 단위).
        val sz = pt?.let { """<w:sz w:val="${Math.round(it * BODY_PT / APP_BODY_PT * 2)}"/><w:szCs w:val="${Math.round(it * BODY_PT / APP_BODY_PT * 2)}"/>""" } ?: ""
        val rPr = if (bold || strike || sz.isNotEmpty()) "<w:rPr>${if (bold) "<w:b/>" else ""}${if (strike) "<w:strike/>" else ""}$sz</w:rPr>" else ""
        return """<w:r>$rPr<w:t xml:space="preserve">${xml(text)}</w:t></w:r>"""
    }

    private fun para(
        text: String,
        style: String? = null,
        extra: String = "",
        strike: Boolean = false,
        bold: Boolean = false,
        sizes: List<SizeSpan> = emptyList(),
    ): String {
        val pPr = if (style != null || extra.isNotEmpty()) "<w:pPr>${style?.let { """<w:pStyle w:val="$it"/>""" } ?: ""}$extra</w:pPr>" else ""
        return "<w:p>$pPr${runs(text, bold, strike, sizes)}</w:p>"
    }

    /** 단어별 크기가 다르면 크기마다 run을 나눈다. */
    private fun runs(text: String, bold: Boolean, strike: Boolean, sizes: List<SizeSpan>): String {
        val out = StringBuilder()
        var at = 0
        normalizeSpans(sizes, text.length).forEach { s ->
            out.append(run(text.substring(at, s.start), bold, strike))
            out.append(run(text.substring(s.start, s.end), bold, strike, s.size))
            at = s.end
        }
        out.append(run(text.substring(at), bold, strike))
        return out.toString()
    }

    private fun table(rows: List<List<String>>): String {
        if (rows.isEmpty() || rows[0].isEmpty()) return ""
        val cols = rows[0].size
        val w = CONTENT_W / cols
        val border = """w:val="single" w:sz="4" w:space="0" w:color="BFBFBF""""
        val sb = StringBuilder("<w:tbl><w:tblPr>")
        sb.append("""<w:tblW w:w="${w * cols}" w:type="dxa"/>""")
        sb.append("<w:tblBorders>")
        listOf("top", "left", "bottom", "right", "insideH", "insideV").forEach { sb.append("<w:$it $border/>") }
        sb.append("</w:tblBorders>")
        sb.append("""<w:tblLayout w:type="fixed"/><w:tblCellMar><w:left w:w="100" w:type="dxa"/><w:right w:w="100" w:type="dxa"/></w:tblCellMar>""")
        sb.append("</w:tblPr><w:tblGrid>")
        repeat(cols) { sb.append("""<w:gridCol w:w="$w"/>""") }
        sb.append("</w:tblGrid>")
        rows.forEachIndexed { r, cells ->
            sb.append("<w:tr>")
            if (r == 0) sb.append("<w:trPr><w:tblHeader/></w:trPr>")
            cells.forEach { cell ->
                sb.append("""<w:tc><w:tcPr><w:tcW w:w="$w" w:type="dxa"/>""")
                if (r == 0) sb.append("""<w:shd w:val="clear" w:color="auto" w:fill="F2F2F2"/>""")
                sb.append("</w:tcPr>")
                sb.append("""<w:p><w:pPr><w:spacing w:after="0"/></w:pPr>${parseStyled(cell).let { (t, sz) -> runs(t, r == 0, false, sz) }}</w:p>""")
                sb.append("</w:tc>")
            }
            sb.append("</w:tr>")
        }
        return sb.append("</w:tbl>").toString()
    }

    private fun drawing(n: Int, img: ExportImage): String {
        var cx = img.width * EMU_PER_PX
        var cy = img.height * EMU_PER_PX
        if (cx > MAX_IMAGE_EMU) {
            cy = cy * MAX_IMAGE_EMU / cx
            cx = MAX_IMAGE_EMU
        }
        return """<w:p><w:r><w:drawing><wp:inline distT="0" distB="0" distL="0" distR="0">""" +
            """<wp:extent cx="$cx" cy="$cy"/><wp:docPr id="$n" name="그림 $n"/>""" +
            """<a:graphic xmlns:a="$A"><a:graphicData uri="$PIC"><pic:pic xmlns:pic="$PIC">""" +
            """<pic:nvPicPr><pic:cNvPr id="$n" name="image$n.${img.ext}"/><pic:cNvPicPr/></pic:nvPicPr>""" +
            """<pic:blipFill><a:blip r:embed="rIdImg$n"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill>""" +
            """<pic:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="$cx" cy="$cy"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></pic:spPr>""" +
            """</pic:pic></a:graphicData></a:graphic></wp:inline></w:drawing></w:r></w:p>"""
    }

    private fun contentTypes(exts: Set<String>): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""" +
            """<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""" +
            """<Default Extension="xml" ContentType="application/xml"/>""" +
            exts.joinToString("") { """<Default Extension="$it" ContentType="image/$it"/>""" } +
            """<Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>""" +
            """<Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>""" +
            "</Types>"

    private fun documentRels(media: List<String>): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="$PKG_RELS">""" +
            """<Relationship Id="rIdStyles" Type="$R/styles" Target="styles.xml"/>""" +
            media.mapIndexed { i, name -> """<Relationship Id="rIdImg${i + 1}" Type="$R/image" Target="media/$name"/>""" }.joinToString("") +
            "</Relationships>"

    private const val W = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
    private const val R = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    private const val WP = "http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing"
    private const val A = "http://schemas.openxmlformats.org/drawingml/2006/main"
    private const val PIC = "http://schemas.openxmlformats.org/drawingml/2006/picture"
    private const val PKG_RELS = "http://schemas.openxmlformats.org/package/2006/relationships"

    private val ROOT_RELS =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="$PKG_RELS">""" +
            """<Relationship Id="rId1" Type="$R/officeDocument" Target="word/document.xml"/></Relationships>"""

    private val STYLES = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><w:styles xmlns:w="$W">""" +
        """<w:docDefaults><w:rPrDefault><w:rPr><w:rFonts w:ascii="Malgun Gothic" w:hAnsi="Malgun Gothic" w:eastAsia="Malgun Gothic" w:cs="Malgun Gothic"/>""" +
        """<w:sz w:val="22"/><w:szCs w:val="22"/><w:lang w:val="ko-KR" w:eastAsia="ko-KR"/></w:rPr></w:rPrDefault>""" +
        """<w:pPrDefault><w:pPr><w:spacing w:after="120" w:line="300" w:lineRule="auto"/></w:pPr></w:pPrDefault></w:docDefaults>""" +
        """<w:style w:type="paragraph" w:default="1" w:styleId="Normal"><w:name w:val="Normal"/><w:qFormat/></w:style>""" +
        """<w:style w:type="paragraph" w:styleId="Title"><w:name w:val="Title"/><w:basedOn w:val="Normal"/><w:next w:val="Normal"/><w:qFormat/><w:pPr><w:spacing w:after="240"/></w:pPr><w:rPr><w:b/><w:sz w:val="40"/><w:szCs w:val="40"/></w:rPr></w:style>""" +
        heading(1, 32) + heading(2, 28) + heading(3, 24) +
        """<w:style w:type="paragraph" w:styleId="Quote"><w:name w:val="Quote"/><w:basedOn w:val="Normal"/><w:qFormat/><w:pPr><w:pBdr><w:left w:val="single" w:sz="18" w:space="8" w:color="D0D0D0"/></w:pBdr><w:ind w:left="360"/></w:pPr><w:rPr><w:color w:val="555555"/></w:rPr></w:style>""" +
        "</w:styles>"

    private fun heading(level: Int, size: Int) =
        """<w:style w:type="paragraph" w:styleId="Heading$level"><w:name w:val="heading $level"/><w:basedOn w:val="Normal"/><w:next w:val="Normal"/><w:qFormat/>""" +
            """<w:pPr><w:keepNext/><w:spacing w:before="${if (level == 1) 360 else 240}" w:after="120"/><w:outlineLvl w:val="${level - 1}"/></w:pPr>""" +
            """<w:rPr><w:b/><w:sz w:val="$size"/><w:szCs w:val="$size"/></w:rPr></w:style>"""
}

internal fun ZipOutputStream.entry(name: String, text: String) {
    putNextEntry(ZipEntry(name))
    write(text.toByteArray(Charsets.UTF_8))
    closeEntry()
}

/** 앱 기본 글자 크기와 내보낸 문서의 본문 크기. 단어별 크기는 이 비율로 옮긴다. */
internal const val APP_BODY_PT = 16f
internal const val BODY_PT = 11f

/** 콜아웃·코드 칸의 옅은 회색 바탕. */
private const val SHADE = """<w:shd w:val="clear" w:color="auto" w:fill="F2F2F0"/>"""
