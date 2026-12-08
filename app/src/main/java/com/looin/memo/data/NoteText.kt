package com.looin.memo.data

private val LINK = Regex("""\[\[([^\[\]\n]+)]]""")

/** 본문 안의 [[메모 제목]] 링크가 가리키는 제목들(중복 제거, 등장 순서). */
fun extractLinks(body: String): List<String> =
    LINK.findAll(searchableText(body)).map { it.groupValues[1].trim() }.filter { it.isNotEmpty() }.distinct().toList()

/**
 * 남길 내용이 하나도 없는 메모인지. 제목이 비었고, 본문에 글자·첨부·그림·채운 표 칸이 없으면 비었다고 본다.
 * 빈 체크칸("- [ ]"), 빈 목록 기호, 구분선만 있는 것도 빈 메모다.
 */
fun isBlankNote(title: String, body: String): Boolean =
    title.isBlank() && parseBlocks(body).all { b ->
        when (b.type) {
            BlockType.Image, BlockType.File -> false
            BlockType.Table -> b.rows.all { row -> row.all { cellText(it).isBlank() } }
            else -> b.text.isBlank()
        }
    }

/** 목록과 링크에서 쓰는 제목. 제목이 비면 본문 첫 줄을 쓴다. */
val Note.displayTitle: String
    get() = title.trim().ifEmpty {
        plainLines(body).map { it.trim() }.firstOrNull { it.isNotEmpty() }?.take(60) ?: "제목 없음"
    }

/** 목록에서 제목 아래 보여줄 내용. 제목이 비어 본문 첫 줄을 제목으로 썼다면 그 줄은 빼고 보여준다. */
fun Note.preview(): String {
    val lines = plainLines(body).map { it.trim() }.filter { it.isNotEmpty() }
    return (if (title.isBlank()) lines.drop(1) else lines).joinToString(" ").take(80)
}

fun Note.matches(query: String): Boolean =
    query.isBlank() || title.contains(query, ignoreCase = true) ||
        plainLines(body).any { it.contains(query, ignoreCase = true) }

/** [note]를 [[제목]]으로 가리키는 다른 메모들. */
fun backlinksTo(note: Note, all: List<Note>): List<Note> {
    val title = note.displayTitle
    return all.filter { other ->
        other.id != note.id && extractLinks(other.body).any { it.equals(title, ignoreCase = true) }
    }
}
