package com.looin.memo.data

/*
 * 태그는 본문에 쓰는 #단어 (옵시디언 방식). 따로 저장하지 않고 글에서 읽어 내므로
 * 메모를 옮기거나 백업·내보내기를 해도 태그가 그대로 따라간다.
 *  - 앞이 줄 처음이거나 띄어쓰기여야 한다("a#b"나 주소의 #은 태그가 아님).
 *  - 글자·숫자·_·-·/ 로 이어진다. "# 제목"처럼 #뒤에 띄어쓰기가 오면 제목이다.
 *  - 숫자만 있으면(#1, #2024) 태그가 아니다.
 *  - "/"로 나누면 하위 태그: #업무/회의 는 #업무 로 거를 때도 나온다.
 *  - 대소문자는 구분하지 않는다.
 */
private val TAG = Regex("""(?<![^\s])#([\p{L}\p{N}_\-/]+)""")

/** 저장된 본문용: 글자 크기 표시(<span …pt">) 바로 뒤의 태그도 찾는다. */
private val TAG_RAW = Regex("""(?:(?<![^\s])|(?<=pt">)|(?<=pt;">))#([\p{L}\p{N}_\-/]+)""")

private fun clean(raw: String): String? =
    raw.trim('/').replace(Regex("/+"), "/").takeIf { t -> t.isNotEmpty() && t.any { it.isLetter() || it == '_' } }

/** 글 속의 태그들(# 없이). 처음 나온 표기로, 대소문자만 다른 것은 하나로. */
fun extractTags(text: String): List<String> {
    val seen = hashSetOf<String>()
    return TAG.findAll(text).mapNotNull { clean(it.groupValues[1]) }.filter { seen.add(it.lowercase()) }.toList()
}

val Note.tags: List<String> get() = extractTags(title + "\n" + searchableText(body))

/** [tag]가 붙었거나 그 하위 태그(#tag/…)가 붙은 메모인지. */
fun Note.hasTag(tag: String): Boolean {
    val t = tag.lowercase()
    return tags.any { val x = it.lowercase(); x == t || x.startsWith("$t/") }
}

/** 메모들에 쓰인 태그와 개수. 많이 쓴 순, 같으면 이름순. */
fun tagCounts(notes: List<Note>): List<Pair<String, Int>> {
    val names = linkedMapOf<String, String>()
    val counts = hashMapOf<String, Int>()
    notes.forEach { n ->
        n.tags.forEach { t ->
            val k = t.lowercase()
            names.putIfAbsent(k, t)
            counts[k] = (counts[k] ?: 0) + 1
        }
    }
    return names.map { (k, name) -> name to counts.getValue(k) }
        .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first.lowercase() })
}

/** 사용자가 입력한 태그 이름을 다듬는다(# 떼기, 띄어쓰기는 _). 쓸 수 없으면 null. */
fun normalizeTag(input: String): String? {
    val raw = input.trim().trimStart('#').trim().replace(Regex("\\s+"), "_")
    if (raw.any { !(it.isLetterOrDigit() || it == '_' || it == '-' || it == '/') }) return null
    return clean(raw)
}

/** 글 속의 #[from] (과 #[from]/…) 을 #[to] 로 바꾼다. */
fun renameTagIn(text: String, from: String, to: String): String {
    val f = from.lowercase()
    return TAG_RAW.replace(text) { m ->
        val t = m.groupValues[1]
        val lower = t.lowercase()
        when {
            lower == f || lower == "$f/" -> "#$to"
            lower.startsWith("$f/") -> "#$to" + t.substring(f.length)
            else -> m.value
        }
    }
}

/** 커서 바로 앞이 "#글자…"(입력 중인 태그)이면 그 # 위치와 지금까지 친 글자. */
fun tagQueryAt(text: String, cursor: Int): Pair<Int, String>? {
    if (cursor <= 0 || cursor > text.length) return null
    var i = cursor - 1
    while (i >= 0 && !text[i].isWhitespace() && text[i] != '#') i--
    if (i < 0 || text[i] != '#') return null
    if (i > 0 && !text[i - 1].isWhitespace() && text[i - 1] != '\u200B') return null
    val typed = text.substring(i + 1, cursor)
    if (typed.any { !(it.isLetterOrDigit() || it == '_' || it == '-' || it == '/') }) return null
    return i to typed
}

/** 줄 전체가 태그로만 이루어졌는지("#a #b"). 새 태그를 이 줄에 덧붙인다. */
fun isTagLine(text: String): Boolean = text.isNotBlank() && text.trim().split(Regex("\\s+")).all { w ->
    w.startsWith("#") && extractTags(w).size == 1
}
