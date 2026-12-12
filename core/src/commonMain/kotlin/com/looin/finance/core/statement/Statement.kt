package com.looin.finance.core.statement

import kotlinx.datetime.LocalDate
import kotlinx.datetime.number

/** 글자 읽기(OCR) 결과 한 줄과 그 위치(픽셀). */
data class OcrLine(val text: String, val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val centerY: Int get() = (top + bottom) / 2
    val centerX: Int get() = (left + right) / 2
    val height: Int get() = (bottom - top).coerceAtLeast(1)
}

/** 스크린샷 한 장의 글자 줄. */
data class OcrPage(val width: Int, val height: Int, val lines: List<OcrLine>)

/**
 * 은행 거래내역 한 줄(스크린샷에서 읽음).
 * [amount] 는 부호 있는 금액(입금 +, 출금 −), [balance] 는 거래 후 잔액(못 읽으면 null).
 * [checked] = 위·아래 거래 후 잔액으로 금액을 맞춰 봤는지, [mismatch] = 맞춰 봤는데 어긋남(숫자를 잘못 읽었을 수 있음).
 */
data class StatementRow(
    val date: LocalDate?,
    val time: String?,
    val name: String,
    val amount: Long,
    val balance: Long?,
    val tag: String? = null,
    val checked: Boolean = false,
    val mismatch: Boolean = false,
)

/**
 * 은행 앱 거래내역 스크린샷 읽기(토스뱅크·카카오뱅크 모양). 은행마다 글자 배치만 다르고 구조는 같다:
 *  - 날짜 줄("12월 10일" / "12.10") 아래로 거래가 최신순
 *  - 거래 한 건: 왼쪽에 이름(1~2줄)과 시각("20:06"), 오른쪽에 금액("-1,300,000원", 카카오는 입금에 + 없음)과 거래 후 잔액
 * 시각 줄을 기준으로 한 건씩 자르고, 그 사이의 오른쪽 금액 두 줄을 금액·잔액으로 본다. 광고·상단 잔액·버튼은 시각 줄이 없어 저절로 빠진다.
 * 여러 장이면 겹치는 거래(날짜·시각·금액·잔액이 같음)는 하나로.
 */
object StatementParser {
    /** 읽은 글자와 위치를 글로(잘 안 읽힐 때 Claude 에게 붙여 넣어 원인을 찾는 용도). */
    fun dump(pages: List<OcrPage>): String = buildString {
        appendLine("페즈뱅크 읽은 글자 v1")
        pages.forEachIndexed { i, p ->
            appendLine("# ${i + 1}장 ${p.width}x${p.height}")
            p.lines.sortedWith(compareBy({ it.top }, { it.left })).forEach { appendLine("${it.left},${it.top},${it.right},${it.bottom} | ${it.text}") }
        }
    }

    private val DATE_KO = Regex("""^(\d{1,2})월\s*(\d{1,2})일""")
    private val DATE_DOT = Regex("""^(?:(\d{4})[.\-/])?(\d{1,2})[.\-/](\d{1,2})\.?(?:\s*\(.\))?$""")
    private val TIME = Regex("""^(\d{1,2})[:;](\d{2})(?::\d{2})?(.*)$""")
    // "원"을 "윈·웜"으로 잘못 읽거나 쉼표를 마침표로 읽는 경우도 받는다
    // "원"이 빠지고 숫자만 읽히는 경우("-5,000", "189,600")도 받되, 그때는 부호나 천 단위 쉼표가 있어야 한다
    private val MONEY = Regex("""^([+\-−–—~])?\s*(\d{1,3}(?:[,.]\d{3})+|\d+)\s*(원|윈|웜|JPY|엔)?$""")
    /** 한 줄로 붙어 읽힌 "이름 … -5,000원" / "10:07 189,600원" 의 끝 금액. */
    private val TRAIL = Regex("""^(.*\S)\s+([+\-−–—]?\s*(?:\d{1,3}(?:[,.]\d{3})+\s*(?:원|윈|웜|JPY)?|\d+\s*(?:원|윈|웜|JPY)))$""")
    private val GROUP_TOTAL = Regex("""·\s*\d+개""")

    data class Money(val value: Long, val sign: Int?, val unit: String)

    fun money(text: String): Money? {
        val m = MONEY.find(text.trim().removePrefix("잔액").replace(" ", "")) ?: return null
        val digits = m.groupValues[2].replace(",", "").replace(".", "")
        if (digits.isEmpty() || digits.length > 13) return null
        val sign = when (m.groupValues[1]) { "" -> null; "+" -> 1; else -> -1 }
        val unit = m.groupValues[3]
        if (unit.isEmpty() && sign == null && !m.groupValues[2].contains(',') && !m.groupValues[2].contains('.')) return null
        return Money(digits.toLong(), sign, if (unit == "JPY" || unit == "엔") "JPY" else "KRW")
    }

    private fun dateOf(text: String, today: LocalDate): LocalDate? {
        val t = text.trim()
        val (y, mo, d) = DATE_KO.find(t)?.let { Triple(null, it.groupValues[1].toInt(), it.groupValues[2].toInt()) }
            ?: DATE_DOT.find(t)?.let { Triple(it.groupValues[1].toIntOrNull(), it.groupValues[2].toInt(), it.groupValues[3].toInt()) }
            ?: return null
        if (mo !in 1..12 || d !in 1..31) return null
        // 연도가 없으면 오늘 기준: 오늘보다 뒤 달이면 작년
        val year = y ?: if (mo > today.month.number || (mo == today.month.number && d > today.day)) today.year - 1 else today.year
        return runCatching { LocalDate(year, mo, d) }.getOrNull()
    }

    /** 글자 읽기가 왼쪽 이름과 오른쪽 금액을 한 줄로 붙였으면 둘로 나눈다(위치는 글자 수 비율로 어림). */
    fun splitMerged(l: OcrLine): List<OcrLine> {
        val t = l.text.trim()
        val m = TRAIL.find(t) ?: return listOf(l)
        val head = m.groupValues[1]
        val w = l.right - l.left
        val cut = l.left + w * head.length / t.length
        val start = l.right - w * m.groupValues[2].length / t.length
        return listOf(OcrLine(head, l.left, l.top, cut, l.bottom), OcrLine(m.groupValues[2], start, l.top, l.right, l.bottom))
    }

    fun parse(pages: List<OcrPage>, today: LocalDate): List<StatementRow> {
        val rows = mutableListOf<StatementRow>()
        var carryDate: LocalDate? = null
        for (page in pages) {
            val lines = page.lines.filter { it.text.isNotBlank() }.flatMap { splitMerged(it) }.sortedWith(compareBy({ it.top }, { it.left }))
            val mid = page.width / 2
            val statusBar = page.height * 0.05
            fun isRight(l: OcrLine) = l.centerX > mid
            val dates = lines.filter { !isRight(it) && dateOf(it.text, today) != null }
            val times = lines.filter { !isRight(it) && it.top > statusBar && TIME.find(it.text.trim()) != null }
            var prevBottom = Int.MIN_VALUE
            for (t in times) {
                // 이 거래의 범위: 앞 거래 시각 줄 아래 ~ 이 시각 줄. 범위 안에 날짜 줄이 있으면 그 아래부터
                val dateLine = dates.lastOrNull { it.top < t.top && it.top > prevBottom }
                val start = dateLine?.bottom ?: prevBottom
                val window = lines.filter { it.top > start && it.top <= t.bottom }
                val moneys = window.filter { isRight(it) && money(it.text) != null }
                if (moneys.isEmpty()) { prevBottom = t.bottom; continue } // 상단 상태 줄 등
                val amountLine = if (moneys.size >= 2) moneys[moneys.size - 2] else moneys.last()
                val balanceLine = if (moneys.size >= 2) moneys.last() else null
                val amt = money(amountLine.text)!!
                val bal = balanceLine?.let { money(it.text) }
                val nameLines = window.filter { l ->
                    !isRight(l) && l !== t && l.top >= amountLine.top - amountLine.height && l.top > statusBar &&
                        TIME.find(l.text.trim()) == null && dateOf(l.text, today) == null && l.text.trim() != "AD" && !l.text.contains("• AD")
                }
                val tm = TIME.find(t.text.trim())!!
                val tagFromTime = tm.groupValues[3].trim().takeIf { it.startsWith("#") }
                val tagLine = nameLines.firstOrNull { it.text.trim().startsWith("#") }
                val name = nameLines.filter { !it.text.trim().startsWith("#") }.joinToString(" ") { it.text.trim() }.trim()
                val date = dates.lastOrNull { it.top < t.top }?.let { dateOf(it.text, today) } ?: carryDate
                // 부호: "-" 면 출금, 그 밖(+ 또는 부호 없음, 카카오 입금)은 입금
                val signed = if (amt.sign == -1) -amt.value else amt.value
                rows += StatementRow(date, "${tm.groupValues[1].padStart(2, '0')}:${tm.groupValues[2]}", name.ifBlank { "(이름 없음)" }, signed, bal?.value,
                    tag = tagFromTime ?: tagLine?.text?.trim())
                prevBottom = t.bottom
            }
            carryDate = dates.lastOrNull()?.let { dateOf(it.text, today) } ?: carryDate
        }
        // 여러 장에서 겹친 거래는 하나로
        val unique = rows.distinctBy { listOf(it.date, it.time, it.amount, it.balance, it.name.take(6)) }
        // 거래 후 잔액으로 확인: (최신순) 이 거래의 잔액 = 바로 이전 거래 잔액 + 이 금액
        return unique.mapIndexed { i, r ->
            val older = unique.getOrNull(i + 1)
            if (r.balance != null && older?.balance != null) {
                val ok = r.balance - older.balance == r.amount
                r.copy(checked = true, mismatch = !ok)
            } else r
        }
    }
}

/**
 * 계좌 목록 화면 스크린샷으로 잔액 맞추기: 계좌 이름이 적힌 줄과 가장 가까운 금액 줄을 짝짓는다.
 * 묶음 합계 줄("토스뱅크 나눠모으기 · 4개")은 건너뛴다. 외화 계좌는 같은 통화 표시("118,360 JPY")만.
 */
object BalanceScreenParser {
    data class Match(val accountId: Long, val balance: Long)

    private fun norm(s: String) = s.replace(" ", "").replace("·", "").lowercase()

    // 원이 빠져 읽혀도 천 단위 쉼표가 있으면 원화 잔액으로 본다
    private val TOKEN = Regex("""(?<![\d,\-])(\d{1,3}(?:,\d{3})+(?![\d,])\s*(원|JPY)?|\d+\s*(원|JPY))""")

    /** [accounts]: (id, 이름, 통화). */
    fun match(pages: List<OcrPage>, accounts: List<Triple<Long, String, String>>): List<Match> {
        val out = linkedMapOf<Long, Match>()
        for (page in pages) {
            val lines = page.lines.filter { it.text.isNotBlank() }
            // 금액 조각(한 줄에 "118,360 JPY 973,463원" 처럼 둘이 붙어 있을 수 있음). 이자·부호 붙은 줄은 빼고
            data class Tok(val line: OcrLine, val value: Long, val unit: String)
            val toks = lines.filter { !it.text.contains("이자") && !it.text.trim().startsWith("+") && !it.text.trim().startsWith("-") }
                .flatMap { l -> TOKEN.findAll(l.text).map { m ->
                    val unit = m.groupValues[2].ifEmpty { m.groupValues[3] }
                    Tok(l, m.groupValues[1].filter { it.isDigit() }.toLong(), if (unit == "JPY") "JPY" else "KRW") } }
            val used = mutableSetOf<Tok>()
            // 이름이 긴 계좌부터(짧은 이름이 긴 이름의 일부일 때 잘못 짝짓지 않게)
            for ((id, name, cur) in accounts.sortedByDescending { it.second.length }) {
                if (id in out) continue
                val n = norm(name)
                val label = lines.filter { l -> !Regex("""·\s*\d+개""").containsMatchIn(l.text) && TOKEN.find(l.text) == null &&
                    (norm(l.text).contains(n) || (n.contains(norm(l.text)) && norm(l.text).length >= 4)) }
                    .minByOrNull { kotlin.math.abs(norm(it.text).length - n.length) }
                val hit = if (label != null) toks.filter { it !in used && it.unit == cur }
                    .minByOrNull { kotlin.math.abs(it.line.centerY - label.centerY) + kotlin.math.abs(it.line.left - label.left) / 4 }
                    ?.takeIf { kotlin.math.abs(it.line.centerY - label.centerY) <= label.height * 3 }
                else if (cur != "KRW") toks.filter { it !in used && it.unit == cur }.singleOrNull() // 외화 통장 화면: 그 통화 잔액이 하나뿐이면
                else null
                hit?.let { used += it; out[id] = Match(id, it.value) }
            }
        }
        return out.values.toList()
    }
}

/**
 * 읽은 거래를 앱 기록으로 바꾸는 제안. 사용자가 확인·수정한 뒤 저장한다.
 */
object StatementImport {
    enum class Kind { EXPENSE, INCOME, TRANSFER_OUT, TRANSFER_IN, COMPLETE_PLANNED, SKIP }

    /** [target]: 옮김의 상대 계좌 또는 지출·수입 카테고리(없으면 미분류), 예정 완료면 그 예정 거래 id. [reason]: 왜 이렇게 제안했는지. */
    data class Proposal(val row: StatementRow, val kind: Kind, val target: Long?, val reason: String)

    /** 이름으로 기억해 둔 처리(같은 이름은 다음에도). */
    data class Learned(val kind: Kind, val target: Long?)

    fun key(name: String): String = name.replace(Regex("""\s+"""), "").replace(Regex("""\(\d+\)"""), "").lowercase()

    fun propose(
        rows: List<StatementRow>,
        accountId: Long,
        accounts: List<com.looin.finance.core.model.Account>,
        categories: List<com.looin.finance.core.model.Category>,
        transactions: List<com.looin.finance.core.model.Transaction>,
        learned: Map<String, Learned>,
    ): List<Proposal> {
        val usedPlanned = mutableSetOf<Long>()
        val others = accounts.filter { it.id != accountId && !it.archived }
        fun cat(name: String, kind: com.looin.finance.core.model.CategoryKind) = categories.firstOrNull { it.name == name && it.kind == kind && !it.archived }?.id
        return rows.map { r ->
            val out = r.amount < 0
            val abs = kotlin.math.abs(r.amount)
            val date = r.date
            when {
                abs == 0L -> Proposal(r, Kind.SKIP, null, "0원")
                date == null -> Proposal(r, Kind.SKIP, null, "날짜를 못 읽음")
                // 이미 있는 기록(같은 날·같은 금액·같은 방향)
                transactions.any { t -> t.isCompleted && t.effectiveDate == date && t.amount == abs && t.deltaFor(accountId) == r.amount } ->
                    Proposal(r, Kind.SKIP, null, "이미 기록됨")
                else -> {
                    // 예정(고정 지출 등)과 같은 금액·방향, 날짜 3일 안 → 그 예정을 완료로
                    val planned = transactions.filter { t -> t.isPlanned && t.id !in usedPlanned && t.amount == abs && t.deltaFor(accountId) == r.amount &&
                        kotlin.math.abs(t.date.toEpochDays() - date.toEpochDays()) <= 3 }
                        .minByOrNull { t -> kotlin.math.abs(t.date.toEpochDays() - date.toEpochDays()) }
                    val l = learned[key(r.name)]
                    val acc = others.filter { a -> val n = key(a.name); n.length >= 2 && (key(r.name).contains(n) || n.contains(key(r.name))) }
                        .maxByOrNull { it.name.length }
                    when {
                        planned != null -> { usedPlanned += planned.id; Proposal(r, Kind.COMPLETE_PLANNED, planned.id, "예정과 같은 금액") }
                        l != null && (l.kind == Kind.SKIP || (l.kind in setOf(Kind.EXPENSE, Kind.TRANSFER_OUT)) == out) -> Proposal(r, l.kind, l.target, "기억해 둔 이름")
                        acc != null -> Proposal(r, if (out) Kind.TRANSFER_OUT else Kind.TRANSFER_IN, acc.id, "내 계좌 이름")
                        !out && r.name.contains("이자") || r.tag?.contains("이자") == true ->
                            Proposal(r, Kind.INCOME, cat("이자·배당", com.looin.finance.core.model.CategoryKind.INCOME), "이자")
                        !out && r.name.contains("캐시백") -> Proposal(r, Kind.INCOME, cat("기타 수입", com.looin.finance.core.model.CategoryKind.INCOME), "캐시백")
                        out -> Proposal(r, Kind.EXPENSE, com.looin.finance.core.receipt.ReceiptParser.parse(r.name, date).categoryHint
                            ?.let { cat(it, com.looin.finance.core.model.CategoryKind.EXPENSE) }, "지출")
                        else -> Proposal(r, Kind.INCOME, null, "수입")
                    }
                }
            }
        }
    }

    /** 사용자가 확인한 처리. [amount] 는 고쳐 쓴 금액(양수). */
    data class Decision(val row: StatementRow, val kind: Kind, val target: Long?, val amount: Long = kotlin.math.abs(row.amount))

    /** 새로 넣을 거래(예정 완료·건너뛰기는 null). 메모는 은행 화면의 이름. */
    fun build(d: Decision, account: com.looin.finance.core.model.Account): com.looin.finance.core.model.Transaction? {
        val date = d.row.date ?: return null
        val (type, from, to, cat) = when (d.kind) {
            Kind.EXPENSE -> Quad(com.looin.finance.core.model.TransactionType.EXPENSE, account.id, null, d.target)
            Kind.INCOME -> Quad(com.looin.finance.core.model.TransactionType.INCOME, null, account.id, d.target)
            Kind.TRANSFER_OUT -> Quad(com.looin.finance.core.model.TransactionType.TRANSFER, account.id, d.target, null)
            Kind.TRANSFER_IN -> Quad(com.looin.finance.core.model.TransactionType.TRANSFER, d.target, account.id, null)
            Kind.COMPLETE_PLANNED, Kind.SKIP -> return null
        }
        return com.looin.finance.core.model.Transaction(
            type = type, status = com.looin.finance.core.model.TransactionStatus.COMPLETED, amount = d.amount,
            currency = account.currency, date = date, completedDate = date, fromAccountId = from, toAccountId = to, categoryId = cat,
            memo = d.row.name, source = com.looin.finance.core.model.TransactionSource.IMPORT,
        )
    }

    private data class Quad(val type: com.looin.finance.core.model.TransactionType, val from: Long?, val to: Long?, val cat: Long?)
}
