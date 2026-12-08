package com.looin.memo.data

/*
 * 글자 크기 구간. 단어만 골라 크기를 바꾼 것을 마크다운 안에 HTML로 남긴다:
 *
 *     오늘은 <span style="font-size:24pt">중요한</span> 날
 *
 * 마크다운 문서가 HTML 조각을 허용하므로 다른 앱에서 열어도 크기가 보인다.
 * 편집할 때는 글자(태그 없는 글)와 크기 구간 목록으로 나눠 다뤄서
 * 태그·링크·목록 같은 기존 기능은 태그가 없는 글만 보면 된다.
 * 구간 안의 '<'와 '&'는 &lt; &amp;로 적는다(구간 밖 글은 그대로).
 */

/** [start, end) 글자의 크기(pt). 같은 줄 안의 위치다. */
data class SizeSpan(val start: Int, val end: Int, val size: Int)

const val MIN_PT = 6
const val MAX_PT = 96

private val SPAN = Regex("""<span style="font-size:\s*(\d{1,3})pt;?">([^<\n]*)</span>""")
private const val OPEN = "<span"

private fun unescape(s: String) = s.replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")
private fun escape(s: String) = s.replace("&", "&amp;").replace("<", "&lt;")

/*
 * 크기 구간 밖에서 사용자가 직접 친 "<span"은 앞에 \를 붙여 "\<span"으로 적는다(마크다운의 글자 그대로 표시).
 * 그 앞에 원래 \가 k개 있었으면 2k+1개로 적는다. 읽을 때는 "<span" 앞의 \ 개수가
 * 홀수면 글자 그대로, 짝수면 크기 표시로 본다. 다른 곳의 \는 건드리지 않는다.
 */
private fun escapePlain(s: String, beforeSpan: Boolean = false): String {
    val sb = StringBuilder()
    var i = 0
    while (i < s.length) {
        if (s.startsWith(OPEN, i)) {
            var k = 0
            while (sb.isNotEmpty() && sb[sb.length - 1] == '\\') { sb.setLength(sb.length - 1); k++ }
            repeat(2 * k + 1) { sb.append('\\') }
            sb.append(OPEN)
            i += OPEN.length
        } else {
            sb.append(s[i]); i++
        }
    }
    if (beforeSpan) {
        // 바로 뒤에 크기 표시가 오면, 끝의 \들이 그 표시를 글자로 바꾸지 않게 두 배로 적는다.
        var k = 0
        while (k < sb.length && sb[sb.length - 1 - k] == '\\') k++
        repeat(k) { sb.append('\\') }
    }
    return sb.toString()
}

/** 한 줄을 (태그 없는 글, 크기 구간들)로. */
fun parseStyled(line: String): Pair<String, List<SizeSpan>> {
    if (!line.contains(OPEN)) return line to emptyList()
    val sb = StringBuilder()
    val spans = mutableListOf<SizeSpan>()
    val m = SPAN.toPattern().matcher(line)
    var i = 0
    var plainFrom = 0 // 마지막 크기 구간이 끝난 자리. 구간 안의 \는 세지 않는다.
    while (i < line.length) {
        if (line.startsWith(OPEN, i)) {
            // 바로 앞에 붙은 \ 개수
            var k = 0
            while (sb.length > plainFrom && sb[sb.length - 1] == '\\') { sb.setLength(sb.length - 1); k++ }
            repeat(k / 2) { sb.append('\\') }
            if (k % 2 == 0) {
                m.region(i, line.length)
                if (m.lookingAt()) {
                    val text = unescape(m.group(2))
                    val start = sb.length
                    sb.append(text)
                    if (text.isNotEmpty()) spans += SizeSpan(start, sb.length, m.group(1).toInt().coerceIn(MIN_PT, MAX_PT))
                    i = m.end()
                    plainFrom = sb.length
                    continue
                }
            }
            sb.append(OPEN)
            i += OPEN.length
            continue
        }
        sb.append(line[i]); i++
    }
    return sb.toString() to normalizeSpans(spans, sb.length)
}

/** 글과 크기 구간을 저장할 한 줄로. */
fun styledText(text: String, spans: List<SizeSpan>): String {
    val list = normalizeSpans(spans, text.length)
    if (list.isEmpty()) return escapePlain(text)
    val sb = StringBuilder()
    var at = 0
    list.forEach { s ->
        sb.append(escapePlain(text.substring(at, s.start), beforeSpan = true))
        sb.append("<span style=\"font-size:${s.size}pt\">").append(escape(text.substring(s.start, s.end))).append("</span>")
        at = s.end
    }
    sb.append(escapePlain(text.substring(at)))
    return sb.toString()
}

/** 본문에서 크기 표시만 걷어낸 글(태그·링크 찾기용). */
fun stripSpans(text: String): String =
    if (!text.contains(OPEN)) text else text.split('\n').joinToString("\n") { parseStyled(it).first }

/** 범위 안으로 자르고, 빈 구간을 빼고, 겹치지 않게 정리하고, 붙어 있는 같은 크기는 합친다. */
fun normalizeSpans(spans: List<SizeSpan>, length: Int): List<SizeSpan> {
    val out = mutableListOf<SizeSpan>()
    spans.map { SizeSpan(it.start.coerceIn(0, length), it.end.coerceIn(0, length), it.size.coerceIn(MIN_PT, MAX_PT)) }
        .filter { it.start < it.end }
        .sortedBy { it.start }
        .forEach { s ->
            val prev = out.lastOrNull()
            val start = if (prev != null && s.start < prev.end) prev.end else s.start
            if (start >= s.end) return@forEach
            if (prev != null && prev.end == start && prev.size == s.size) {
                out[out.lastIndex] = prev.copy(end = s.end)
            } else {
                out += SizeSpan(start, s.end, s.size)
            }
        }
    return out
}

/** [start, end) 글자의 크기를 [size]로. null이면 기본 크기로 되돌린다. */
fun applySize(spans: List<SizeSpan>, start: Int, end: Int, size: Int?, length: Int): List<SizeSpan> {
    if (start >= end) return normalizeSpans(spans, length)
    val kept = spans.flatMap { s ->
        when {
            s.end <= start || s.start >= end -> listOf(s)
            else -> listOfNotNull(
                if (s.start < start) s.copy(end = start) else null,
                if (s.end > end) s.copy(start = end) else null,
            )
        }
    }
    return normalizeSpans(if (size == null) kept else kept + SizeSpan(start, end, size), length)
}

/** [at] 바로 앞 글자의 크기(커서 자리의 크기). 기본 크기면 null. */
fun sizeAt(spans: List<SizeSpan>, at: Int): Int? =
    spans.firstOrNull { it.start < at && at <= it.end }?.size
        ?: if (at == 0) spans.firstOrNull { it.start == 0 }?.size else null

/** [start, end) 전체가 한 크기면 그 크기. 기본 크기면 null, 섞였으면 [MIXED]. */
fun sizeOfRange(spans: List<SizeSpan>, start: Int, end: Int): Int? {
    if (start >= end) return sizeAt(spans, start)
    val covering = spans.filter { it.end > start && it.start < end }
    if (covering.isEmpty()) return null
    val first = covering.first()
    val whole = covering.size == 1 && first.start <= start && first.end >= end
    return if (whole) first.size else MIXED
}

const val MIXED = -1

/**
 * 글이 [old]에서 [new]로 바뀌었을 때 크기 구간을 옮긴다. 바뀐 곳은 앞뒤로 같은 부분을 빼고 찾는다.
 *  - 구간 끝에 이어 쓴 글자는 그 구간 크기를 따른다(앞 글자 모양을 이어받음).
 *  - 구간 글자를 덮어쓰면(한글 조합처럼) 그 크기를 유지한다.
 *  - [typing]이 있으면 새로 들어간 글자를 그 크기로(0이면 기본 크기로) 만든다.
 */
fun remapSpans(spans: List<SizeSpan>, old: String, new: String, typing: Int? = null): List<SizeSpan> {
    if (old == new) return spans
    var p = 0
    val maxP = minOf(old.length, new.length)
    while (p < maxP && old[p] == new[p]) p++
    var q = 0
    while (q < old.length - p && q < new.length - p && old[old.length - 1 - q] == new[new.length - 1 - q]) q++
    val oldEnd = old.length - q
    val ins = new.length - q - p
    val delta = new.length - old.length

    val moved = spans.map { s ->
        val start = when {
            s.start < p -> s.start
            s.start >= oldEnd && !(s.start == p && oldEnd == p) -> s.start + delta
            s.start == p && oldEnd > p -> p // 덮어쓴 글자는 크기를 이어받는다
            else -> p + ins
        }
        val end = when {
            s.end < p -> s.end
            s.end == p -> if (s.start < p) p + ins else p
            s.end <= oldEnd -> p + ins
            else -> s.end + delta
        }
        SizeSpan(start, end, s.size)
    }
    val fixed = normalizeSpans(moved, new.length)
    return if (typing != null && ins > 0) applySize(fixed, p, p + ins, typing.takeIf { it > 0 }, new.length) else fixed
}

/** [spans] 중 [from, to) 부분을 잘라 [from]이 0이 되게 옮긴다. */
fun sliceSpans(spans: List<SizeSpan>, from: Int, to: Int): List<SizeSpan> =
    normalizeSpans(
        spans.filter { it.end > from && it.start < to }.map { SizeSpan(maxOf(it.start, from) - from, minOf(it.end, to) - from, it.size) },
        to - from,
    )

fun shiftSpans(spans: List<SizeSpan>, by: Int): List<SizeSpan> = spans.map { SizeSpan(it.start + by, it.end + by, it.size) }
