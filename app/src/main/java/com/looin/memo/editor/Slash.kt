package com.looin.memo.editor

import com.looin.memo.data.BlockType

/*
 * '/' 명령(노션처럼). 줄 처음이나 띄어쓰기 뒤에서 '/'를 치면 메뉴가 열리고, 이어 치는 글자로 거른다.
 * 한글·영어 별칭과 초성(ㅍ → 표)으로도 찾는다. 엔터를 치면 맨 위 항목을 고른다.
 */

enum class SlashSection(val label: String) {
    Basic("기본 블록"),
    Media("미디어"),
    Page("페이지·링크"),
    Insert("넣기"),
    Text("글자"),
    Action("블록 동작"),
    App("메모"),
}

enum class SlashCommand(
    val title: String,
    val description: String,
    val section: SlashSection,
    /** 찾을 때 쓰는 다른 이름들(영어·줄임말). */
    val keywords: List<String>,
    /** 블록 종류를 바꾸거나 넣는 명령이면 그 종류. */
    val type: BlockType? = null,
) {
    Text("본문", "그냥 글", SlashSection.Basic, listOf("text", "텍스트", "p", "글", "paragraph"), BlockType.Paragraph),
    H1("제목 1", "큰 제목", SlashSection.Basic, listOf("h1", "heading", "헤딩", "#"), BlockType.H1),
    H2("제목 2", "중간 제목", SlashSection.Basic, listOf("h2", "heading2", "헤딩"), BlockType.H2),
    H3("제목 3", "작은 제목", SlashSection.Basic, listOf("h3", "heading3", "헤딩"), BlockType.H3),
    Todo("할 일 목록", "체크해서 끝낸 일 표시", SlashSection.Basic, listOf("todo", "체크", "check", "checkbox", "체크리스트", "할일"), BlockType.Todo),
    Bullet("글머리 기호 목록", "• 로 시작하는 목록", SlashSection.Basic, listOf("bullet", "list", "목록", "리스트", "ul", "-"), BlockType.Bullet),
    Numbered("번호 매기기 목록", "1. 2. 3. 순서 목록", SlashSection.Basic, listOf("number", "numbered", "ol", "번호", "순서"), BlockType.Numbered),
    Quote("인용", "다른 사람 말이나 글 옮기기", SlashSection.Basic, listOf("quote", "인용구", ">"), BlockType.Quote),
    Callout("콜아웃", "눈에 띄게 강조한 상자", SlashSection.Basic, listOf("callout", "강조", "알림", "note", "tip", "박스", "상자"), BlockType.Callout),
    Code("코드", "고정폭 글씨의 코드 블록", SlashSection.Basic, listOf("code", "코드블록", "codeblock", "```"), BlockType.Code),
    Divider("구분선", "내용을 가르는 가로줄", SlashSection.Basic, listOf("divider", "hr", "line", "선", "줄", "---"), BlockType.Divider),

    Table("표", "칸으로 정리", SlashSection.Media, listOf("table", "테이블", "grid"), BlockType.Table),
    Image("이미지", "사진 넣기", SlashSection.Media, listOf("image", "사진", "photo", "picture", "img", "그림 파일"), BlockType.Image),
    File("파일", "아무 파일이나 첨부", SlashSection.Media, listOf("file", "첨부", "attach", "attachment"), BlockType.File),
    Drawing("그리기", "손글씨·그림 그리기", SlashSection.Media, listOf("draw", "drawing", "손글씨", "펜", "pen", "그림", "sketch")),

    SubPage("하위 페이지", "이 메모 안에 새 페이지", SlashSection.Page, listOf("page", "페이지", "subpage", "하위", "새 페이지")),
    Link("메모 링크", "[[다른 메모]] 연결", SlashSection.Page, listOf("link", "링크", "mention", "연결", "[[")),

    Date("오늘 날짜", "예: 2026. 12. 8. (화)", SlashSection.Insert, listOf("date", "날짜", "today", "오늘")),
    Time("지금 시각", "예: 오후 5:05", SlashSection.Insert, listOf("time", "시간", "시각", "now", "지금")),
    DateTime("날짜와 시각", "오늘 날짜와 지금 시각", SlashSection.Insert, listOf("datetime", "일시", "타임스탬프", "timestamp")),
    Tag("태그", "#태그 붙이기", SlashSection.Insert, listOf("tag", "#", "해시태그", "hashtag")),

    Big("큰 글씨", "여기서부터 24pt로 쓰기", SlashSection.Text, listOf("big", "large", "크게", "큰", "글자 크기")),
    Huge("아주 큰 글씨", "여기서부터 32pt로 쓰기", SlashSection.Text, listOf("huge", "아주", "매우", "제일 크게")),
    Small("작은 글씨", "여기서부터 12pt로 쓰기", SlashSection.Text, listOf("small", "작게", "작은")),
    NormalSize("기본 크기", "글자 크기를 기본으로", SlashSection.Text, listOf("normal", "보통", "기본", "reset")),

    Duplicate("복제", "이 줄을 하나 더", SlashSection.Action, listOf("duplicate", "copy", "복사", "copy line")),
    MoveUp("위로 이동", "이 줄을 한 칸 위로", SlashSection.Action, listOf("up", "move up", "위로", "올리기")),
    MoveDown("아래로 이동", "이 줄을 한 칸 아래로", SlashSection.Action, listOf("down", "move down", "아래로", "내리기")),
    Delete("삭제", "이 줄 지우기", SlashSection.Action, listOf("delete", "remove", "지우기", "삭제", "del")),

    ReadMode("읽기 모드", "실수로 고치지 않게 보기만", SlashSection.App, listOf("read", "읽기", "보기", "view", "잠금")),
    Font("글꼴 설정", "기본 글자 크기·줄 간격·글꼴", SlashSection.App, listOf("font", "글꼴", "폰트", "설정", "줄 간격")),
    Export("내보내기", "PDF·Word·마크다운 등으로 저장", SlashSection.App, listOf("export", "pdf", "word", "docx", "공유", "share", "저장")),
    Versions("버전 기록", "예전 내용으로 되돌리기", SlashSection.App, listOf("version", "history", "기록", "되돌리기", "버전")),
    ;
}

private const val CHO = "ㄱㄲㄴㄷㄸㄹㅁㅂㅃㅅㅆㅇㅈㅉㅊㅋㅌㅍㅎ"

/** 한글 글자들의 초성만 뽑는다(한글이 아닌 글자는 그대로). "표 만들기" → "ㅍ ㅁㄷㄱ" */
fun chosung(s: String): String = buildString {
    s.forEach { ch -> append(if (ch in '가'..'힣') CHO[(ch - '가') / 588] else ch) }
}

private fun isAllCho(q: String) = q.isNotEmpty() && q.all { it in CHO }

/** 찾는 말에 맞는 명령들. 이름이 그 말로 시작하는 것을 먼저, 그다음 별칭·포함 순. 빈 말이면 전부. */
fun filterSlash(query: String): List<SlashCommand> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return SlashCommand.entries
    fun score(c: SlashCommand): Int? {
        val title = c.title.lowercase()
        val names = listOf(title, title.replace(" ", "")) + c.keywords.map { it.lowercase() }
        return when {
            names.take(2).any { it.startsWith(q) } -> 0
            names.any { it.startsWith(q) } -> 1
            names.any { it.contains(q) } -> 2
            isAllCho(q) && names.any { chosung(it).replace(" ", "").startsWith(q) } -> 3
            isAllCho(q) && names.any { chosung(it).replace(" ", "").contains(q) } -> 4
            else -> null
        }
    }
    return SlashCommand.entries.mapNotNull { c -> score(c)?.let { c to it } }.sortedBy { it.second }.map { it.first }
}

/**
 * 커서 바로 앞이 '/명령' 입력 중인지. 맞으면 (‘/’ 위치, '/' 뒤의 글자). [text]는 입력칸 글 그대로.
 * '/'는 줄 처음이거나 띄어쓰기 바로 뒤여야 한다(주소 "a/b"나 "http://"에서는 열리지 않음).
 */
fun slashQueryAt(text: String, cursor: Int): Pair<Int, String>? {
    if (cursor < 1 || cursor > text.length) return null
    var i = cursor - 1
    while (i >= 0 && text[i] != '/') {
        if (text[i].isWhitespace() || cursor - i > 16) return null
        i--
    }
    if (i < 0) return null
    val before = if (i == 0) null else text[i - 1]
    if (before != null && !before.isWhitespace() && before != ZWSP) return null
    return i to text.substring(i + 1, cursor)
}
