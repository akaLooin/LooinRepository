package com.looin.memo.data

/**
 * 메모 본문은 마크다운 텍스트로 저장하고, 편집할 때만 블록으로 나눈다.
 * 덕분에 예전 메모(그냥 텍스트)도 그대로 열리고, 내보내기도 쉽다.
 *
 *   본문            그냥 한 줄
 *   제목 1~3        # / ## / ###
 *   글머리 목록     - 항목          (들여쓰기는 앞에 공백 2칸씩)
 *   번호 목록       1. 항목
 *   체크리스트      - [ ] 할 일 / - [x] 한 일
 *   인용            > 문장
 *   콜아웃          > [!NOTE] 강조할 내용     (GitHub 알림 문법)
 *   코드            ```  여러 줄  ```       (줄바꿈이 블록 안에 들어간다)
 *   구분선          ---
 *   표              | 칸 | 칸 |  다음 줄에 | --- | --- |
 *   이미지          ![이름](attachment://파일)
 *   파일            [이름](attachment://파일)
 *   글자 크기       <span style="font-size:24pt">단어</span>   (Spans.kt)
 */
enum class BlockType {
    Paragraph, H1, H2, H3, Bullet, Numbered, Todo, Quote, Callout, Code, Divider, Table, Image, File;

    /** 글자를 직접 입력하는 블록. */
    val isText: Boolean get() = ordinal <= Code.ordinal
    val isList: Boolean get() = this == Bullet || this == Numbered || this == Todo
}

const val MAX_INDENT = 4

data class Block(
    val type: BlockType,
    /** 글자 블록의 내용, 이미지·파일은 표시 이름. */
    val text: String = "",
    val indent: Int = 0,
    val checked: Boolean = false,
    /** 표의 칸들. 첫 줄은 머리글. */
    val rows: List<List<String>> = emptyList(),
    /** 첨부 파일 이름(앱 저장소 안). */
    val ref: String = "",
    /** 글자 블록에서 크기를 바꾼 구간들([text] 안의 위치). */
    val sizes: List<SizeSpan> = emptyList(),
)

private const val REF = """[A-Za-z0-9._-]+"""
private val IMAGE = Regex("""!\[([^\]\n]*)]\(attachment://($REF)\)""")
private val FILE = Regex("""\[([^\]\n]*)]\(attachment://($REF)\)""")
private val TODO = Regex("""- \[([ xX])](?: (.*))?""")
private val BULLET = Regex("""[-*+] (.*)""")
private val NUMBERED = Regex("""\d{1,9}[.)] (.*)""")
private val SEPARATOR_CELL = Regex(""":?-+:?""")
private val CALLOUT = Regex("""> \[!([A-Za-z]+)](?: (.*))?""")
private val FENCE = Regex("""(`{3,})([^`]*)""")

/** 한 줄을 블록 하나로. 표는 여러 줄이라 [parseBlocks]가 따로 처리한다. 글자 크기 표시는 [Block.sizes]로 뺀다. */
fun parseLine(line: String, styled: Boolean = true): Block {
    val b = parseMarks(line)
    if (!styled || !b.type.isText || !b.text.contains("<span")) return b
    val (text, sizes) = parseStyled(b.text)
    return b.copy(text = text, sizes = sizes)
}

private fun parseMarks(line: String): Block {
    IMAGE.matchEntire(line)?.let { return Block(BlockType.Image, it.groupValues[1], ref = it.groupValues[2]) }
    FILE.matchEntire(line)?.let { return Block(BlockType.File, it.groupValues[1], ref = it.groupValues[2]) }
    if (line == "---") return Block(BlockType.Divider)
    if (line.startsWith("### ")) return Block(BlockType.H3, line.substring(4))
    if (line.startsWith("## ")) return Block(BlockType.H2, line.substring(3))
    if (line.startsWith("# ")) return Block(BlockType.H1, line.substring(2))
    CALLOUT.matchEntire(line)?.let { return Block(BlockType.Callout, it.groupValues[2], ref = it.groupValues[1].uppercase()) }
    if (line.startsWith("> ")) return Block(BlockType.Quote, line.substring(2))
    val spaces = line.length - line.trimStart(' ').length
    if (spaces % 2 == 0 && spaces / 2 <= MAX_INDENT) {
        val rest = line.substring(spaces)
        val indent = spaces / 2
        TODO.matchEntire(rest)?.let {
            return Block(BlockType.Todo, it.groupValues[2], indent, checked = it.groupValues[1] != " ")
        }
        BULLET.matchEntire(rest)?.let { return Block(BlockType.Bullet, it.groupValues[1], indent) }
        NUMBERED.matchEntire(rest)?.let { return Block(BlockType.Numbered, it.groupValues[1], indent) }
    }
    return Block(BlockType.Paragraph, line)
}

/**
 * [styled]가 false면 입력·붙여넣기한 글로 보고 크기 표시를 해석하지 않는다(쓴 글자 그대로).
 * 표 칸은 저장 형식(크기 표시 포함)으로 두므로 이때는 칸 글을 그대로 적은 형식으로 바꾼다.
 */
fun parseBlocks(body: String, styled: Boolean = true): List<Block> {
    val lines = body.replace("\r\n", "\n").split('\n')
    val out = ArrayList<Block>(lines.size)
    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        // 코드 블록: 같은 길이 이상의 ``` 줄이 나올 때까지(없으면 끝까지)
        val fenceMatch = FENCE.matchEntire(line)
        if (fenceMatch != null) {
            val fence = fenceMatch.groupValues[1]
            val code = mutableListOf<String>()
            i++
            while (i < lines.size && !isFenceEnd(lines[i], fence)) {
                code += lines[i]
                i++
            }
            if (i < lines.size) i++ // 닫는 줄
            out += Block(BlockType.Code, code.joinToString("\n"), ref = fenceMatch.groupValues[2].trim())
            continue
        }
        if (isTableRow(line) && i + 1 < lines.size && isSeparator(lines[i + 1])) {
            val rows = mutableListOf(splitRow(line))
            i += 2
            while (i < lines.size && isTableRow(lines[i])) {
                rows += splitRow(lines[i])
                i++
            }
            val cols = rows.maxOf { it.size }
            val full = rows.map { it + List(cols - it.size) { "" } }
            out += Block(BlockType.Table, rows = if (styled) full else full.map { r -> r.map { styledText(it, emptyList()) } })
            continue
        }
        out += parseLine(line, styled)
        i++
    }
    return out
}

fun serializeBlocks(blocks: List<Block>): String {
    val numbers = listNumbers(blocks)
    return blocks.mapIndexed { i, b ->
        val pad = "  ".repeat(b.indent)
        val t = if (b.type.isText && b.type != BlockType.Code) styledText(b.text, b.sizes) else b.text
        when (b.type) {
            BlockType.Paragraph -> t
            BlockType.H1 -> "# $t"
            BlockType.H2 -> "## $t"
            BlockType.H3 -> "### $t"
            BlockType.Quote -> "> $t"
            BlockType.Callout -> "> [!${b.ref.ifEmpty { "NOTE" }}] $t".trimEnd()
            BlockType.Code -> codeFence(b.text).let { f -> "$f${b.ref}\n${b.text}\n$f" }
            BlockType.Bullet -> "$pad- $t"
            BlockType.Numbered -> "$pad${numbers[i]}. $t"
            BlockType.Todo -> "$pad- [${if (b.checked) "x" else " "}] $t"
            BlockType.Divider -> "---"
            BlockType.Image -> "![${cleanName(b.text)}](attachment://${b.ref})"
            BlockType.File -> "[${cleanName(b.text)}](attachment://${b.ref})"
            BlockType.Table -> tableText(b.rows)
        }
    }.joinToString("\n")
}

/** 번호 목록의 번호. 같은 들여쓰기에서 이어지는 번호 항목끼리 1부터 센다. */
fun listNumbers(blocks: List<Block>): IntArray {
    val out = IntArray(blocks.size)
    val counters = IntArray(MAX_INDENT + 1)
    blocks.forEachIndexed { i, b ->
        if (b.type.isList) {
            for (k in b.indent + 1..MAX_INDENT) counters[k] = 0
            if (b.type == BlockType.Numbered) {
                counters[b.indent]++
                out[i] = counters[b.indent]
            } else {
                counters[b.indent] = 0
            }
        } else {
            counters.fill(0)
        }
    }
    return out
}

/** 첨부 이름에서 링크 문법을 깨는 글자를 뺀다. */
fun cleanName(name: String): String = name.replace(Regex("""[\[\]\n\r]"""), " ").trim()

private fun isTableRow(line: String): Boolean {
    val t = line.trim()
    return t.length >= 2 && t.startsWith('|') && t.endsWith('|')
}

private fun isSeparator(line: String): Boolean =
    isTableRow(line) && splitRow(line).all { SEPARATOR_CELL.matches(it) }

private fun splitRow(line: String): List<String> {
    val t = line.trim()
    val inner = t.substring(1, t.length - 1)
    val cells = mutableListOf<String>()
    val sb = StringBuilder()
    var i = 0
    while (i < inner.length) {
        val ch = inner[i]
        if (ch == '\\' && i + 1 < inner.length && inner[i + 1] == '|') {
            sb.append('|')
            i += 2
            continue
        }
        if (ch == '|') {
            cells += sb.toString().trim()
            sb.clear()
        } else {
            sb.append(ch)
        }
        i++
    }
    cells += sb.toString().trim()
    return cells
}

private fun tableText(rows: List<List<String>>): String {
    if (rows.isEmpty() || rows[0].isEmpty()) return ""
    fun row(cells: List<String>) =
        cells.joinToString(" | ", "| ", " |") { it.replace("|", "\\|").replace('\n', ' ') }
    val lines = mutableListOf(row(rows[0]), row(List(rows[0].size) { "---" }))
    rows.drop(1).forEach { lines += row(it) }
    return lines.joinToString("\n")
}

/** 검색과 미리보기에 쓰는, 마크다운 기호를 뺀 줄들. */
fun plainLines(body: String): List<String> = parseBlocks(body).mapNotNull { b ->
    when (b.type) {
        BlockType.Divider -> null
        BlockType.Image -> "[이미지] ${b.text}".trim()
        BlockType.File -> "[파일] ${b.text}".trim()
        BlockType.Table -> b.rows.flatten().map { cellText(it) }.filter { it.isNotBlank() }.joinToString(" ")
        else -> b.text
    }
}

/** 표 칸(저장 형식)의 글자만. */
fun cellText(raw: String): String = parseStyled(raw).first

/** 코드 안에 ``` 줄이 있어도 끝나지 않게, 안에 있는 것보다 긴 울타리를 쓴다. */
private fun codeFence(code: String): String {
    val longest = Regex("`+").findAll(code).maxOfOrNull { it.value.length } ?: 0
    return "`".repeat(maxOf(3, longest + 1))
}

/** 태그·링크를 찾을 본문: 크기 표시를 걷어내고 코드 블록은 뺀다(코드의 #include 같은 건 태그가 아님). */
fun searchableText(body: String): String = stripSpans(
    parseBlocks(body).filter { it.type != BlockType.Code }.let { serializeBlocks(it) },
)

private fun isFenceEnd(line: String, fence: String): Boolean {
    val t = line.trimEnd()
    return t.length >= fence.length && t.all { it == '`' }
}
