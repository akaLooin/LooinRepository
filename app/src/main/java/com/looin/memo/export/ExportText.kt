package com.looin.memo.export

import com.looin.memo.data.cellText
import com.looin.memo.data.Block
import com.looin.memo.data.BlockType
import com.looin.memo.data.listNumbers
import com.looin.memo.data.plainLines

/** 문서에 넣을 이미지. 회전을 바로잡고 Word·PDF가 읽는 형식(jpeg/png)으로 바꾼 것. */
class ExportImage(val bytes: ByteArray, val ext: String, val width: Int, val height: Int)

/** XML 특수문자를 바꾸고, XML에 넣을 수 없는 제어 문자는 뺀다. */
internal fun xml(s: String): String {
    val sb = StringBuilder(s.length)
    for (ch in s) {
        when (ch) {
            '&' -> sb.append("&amp;")
            '<' -> sb.append("&lt;")
            '>' -> sb.append("&gt;")
            '"' -> sb.append("&quot;")
            '\'' -> sb.append("&apos;")
            else -> if (ch == '\t' || ch == '\n' || ch == '\r' || (ch >= ' ' && ch != '￾' && ch != '￿')) sb.append(ch)
        }
    }
    return sb.toString()
}

/** 파일 이름으로 쓸 수 있게 다듬는다. */
fun safeFileName(title: String, body: String): String {
    val base = title.trim().ifEmpty { plainLines(body).map { it.trim() }.firstOrNull { it.isNotEmpty() } ?: "" }
    return base.replace(Regex("""[\\/:*?"<>|\n\r\t]"""), " ").replace(Regex("""\s+"""), " ").trim()
        .take(60).trimEnd('.', ' ').ifEmpty { "메모" }
}

fun hasAttachments(blocks: List<Block>) = blocks.any { it.type == BlockType.Image || it.type == BlockType.File }

/** 마크다운: 제목을 # 줄로 넣고, 첨부는 함께 묶는 attachments 폴더를 가리키게 한다. */
fun toMarkdown(title: String, body: String): String {
    val head = if (title.isBlank()) "" else "# ${title.trim()}\n\n"
    return head + body.replace("](attachment://", "](attachments/")
}

/** 기호 없이 읽기 좋은 텍스트. */
fun toPlainText(title: String, blocks: List<Block>): String {
    val numbers = listNumbers(blocks)
    val lines = mutableListOf<String>()
    if (title.isNotBlank()) {
        lines += title.trim()
        lines += ""
    }
    blocks.forEachIndexed { i, b ->
        val pad = "  ".repeat(b.indent)
        lines += when (b.type) {
            BlockType.Bullet -> "$pad• ${b.text}"
            BlockType.Numbered -> "$pad${numbers[i]}. ${b.text}"
            BlockType.Todo -> "$pad${if (b.checked) "[x]" else "[ ]"} ${b.text}"
            BlockType.Quote -> "  ${b.text}"
            BlockType.Callout -> "💡 ${b.text}"
            BlockType.Code -> b.text.split('\n').joinToString("\n") { "    $it" }
            BlockType.Divider -> "----------"
            BlockType.Image -> "[이미지: ${b.text}]"
            BlockType.File -> "[파일: ${b.text}]"
            BlockType.Table -> b.rows.joinToString("\n") { r -> r.joinToString("\t") { cellText(it) } }
            else -> b.text
        }
    }
    return lines.joinToString("\n")
}
