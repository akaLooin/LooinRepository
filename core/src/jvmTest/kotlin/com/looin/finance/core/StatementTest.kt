package com.looin.finance.core

import com.looin.finance.core.model.Account
import com.looin.finance.core.model.AccountRole
import com.looin.finance.core.model.AccountType
import com.looin.finance.core.model.Category
import com.looin.finance.core.model.CategoryKind
import com.looin.finance.core.model.Transaction
import com.looin.finance.core.model.TransactionStatus
import com.looin.finance.core.model.TransactionType
import com.looin.finance.core.statement.BalanceScreenParser
import com.looin.finance.core.statement.OcrLine
import com.looin.finance.core.statement.OcrPage
import com.looin.finance.core.statement.StatementImport
import com.looin.finance.core.statement.StatementImport.Kind
import com.looin.finance.core.statement.StatementParser
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 은행 앱 화면을 옮겨 적은 글자 배치(좌표는 만든 값, 이름은 가명). */
class StatementTest {
    private val today = LocalDate(2026, 12, 11)

    private class PageBuilder(val w: Int = 1080, val h: Int = 2400) {
        val lines = mutableListOf<OcrLine>()
        fun left(t: String, y: Int, x: Int = 160) { lines += OcrLine(t, x, y, x + 20 * t.length, y + 40) }
        fun right(t: String, y: Int) { lines += OcrLine(t, 1020 - 22 * t.length, y, 1020, y + 40) }
        /** 토스 모양: 이름(왼쪽)·금액(오른쪽) 한 줄, 그 아래 시각·잔액. */
        fun tx(y: Int, name: String, amount: String, time: String, balance: String, name2: String? = null): Int {
            left(name, y); right(amount, y)
            var yy = y + 50
            if (name2 != null) { left(name2, yy); yy += 50 }
            left(time, yy); right(balance, yy)
            return yy + 110
        }
        fun page() = OcrPage(w, h, lines.toList())
    }

    private fun tossPages(): List<OcrPage> {
        val p1 = PageBuilder().apply {
            left("20:15", 20); right("5G 80%", 20)          // 상태 표시줄
            left("토스뱅크 통장", 140); right("191,500원", 220) // 상단 잔액
            left("12월 10일", 420)
            var y = 500
            y = tx(y, "잔돈모으기", "-104원", "20:10", "191,500원")
            y = tx(y, "카드 캐시백", "+104원", "20:09", "191,604원")
            left("AD", y); left("• AD 오늘만 최대 혜택", y + 50); right("최대 10,000원 받기", y + 50); y += 160
            y = tx(y, "삼성웰스토리(주)", "-8,100원", "12:05", "191,500원", name2 = "서울RD캠퍼스2")
            tx(y, "Secret Money", "-1,300,000원", "09:00", "199,600원")
        }.page()
        val p2 = PageBuilder().apply {
            left("20:16", 20)
            var y = 200
            y = tx(y, "Secret Money", "-1,300,000원", "09:00", "199,600원")  // 앞 장과 겹침
            y = tx(y, "식비 해지", "+400,000원", "08:59", "1,499,600원")
            left("12월 9일", y); y += 80
            tx(y, "통장 이자", "+12원", "00:30", "1,099,600원")
        }.page()
        return listOf(p1, p2)
    }

    @Test fun parsesTossHistoryAcrossPages() {
        val rows = StatementParser.parse(tossPages(), today)
        assertEquals(listOf("잔돈모으기", "카드 캐시백", "삼성웰스토리(주) 서울RD캠퍼스2", "Secret Money", "식비 해지", "통장 이자"), rows.map { it.name })
        assertEquals(listOf(-104L, 104, -8_100, -1_300_000, 400_000, 12), rows.map { it.amount })
        assertEquals(LocalDate(2026, 12, 10), rows[4].date)
        assertEquals(LocalDate(2026, 12, 9), rows[5].date)
        assertEquals("20:10", rows[0].time)
        // 잔액 이어짐 확인: 위 5건은 맞고, 마지막(12/9)은 이전 잔액이 없어 확인 안 됨
        assertTrue(rows.take(4).all { it.checked && !it.mismatch })
        assertFalse(rows[4].mismatch)
        assertFalse(rows[5].checked)
    }

    @Test fun flagsMisreadNumbers() {
        val p = PageBuilder().apply {
            left("12월 10일", 200)
            var y = 300
            y = tx(y, "편의점", "-3,800원", "10:00", "96,200원")
            tx(y, "카페", "-5,000원", "09:00", "100,500원")   // 원래 101,000원 → 위 거래가 어긋남
        }.page()
        val rows = StatementParser.parse(listOf(p), today)
        assertTrue(rows[0].checked && rows[0].mismatch)
    }

    @Test fun parsesKakaoHistory() {
        val p = PageBuilder().apply {
            left("12.10", 300)
            left("홍길동", 400); right("500,000원", 400)
            left("05:50", 450); right("500,015원", 450)
            left("입출금통장 이자", 600); right("0원", 600)
            left("05:46 #예금이자", 650); right("15원", 650)
        }.page()
        val rows = StatementParser.parse(listOf(p), today)
        assertEquals(2, rows.size)
        assertEquals(500_000L, rows[0].amount)   // 카카오 입금은 + 없음
        assertEquals(500_015L, rows[0].balance)
        assertEquals(LocalDate(2026, 12, 10), rows[0].date)
        assertEquals("#예금이자", rows[1].tag)
        assertEquals(0L, rows[1].amount)
        assertTrue(rows[0].checked && !rows[0].mismatch)
    }

    @Test fun yearRollsBackForLaterMonth() {
        val p = PageBuilder().apply { left("2월 3일", 200); left("가게", 300); right("-1,000원", 300); left("10:00", 350); right("0원", 350) }.page()
        assertEquals(LocalDate(2027, 2, 3), StatementParser.parse(listOf(p), LocalDate(2027, 3, 1)).single().date)
        assertEquals(LocalDate(2026, 2, 3), StatementParser.parse(listOf(p), LocalDate(2027, 1, 5)).single().date)
    }

    @Test fun matchesAccountListBalances() {
        val p = PageBuilder().apply {
            left("토스뱅크 통장", 300, x = 200); left("194,600원", 350, x = 200); right("송금", 330)
            left("토스뱅크 나눠모으기 · 4개", 500, x = 200); left("2,650,155원", 550, x = 200)
            left("Secret Money", 700, x = 240); left("1,310,155원", 750, x = 240)
            left("잔돈모으기", 900, x = 240); left("71,410원", 950, x = 240)
            left("이번 달 이자 +1,204원", 1100, x = 200)
            left("엔화 통장", 1300, x = 200); left("118,360 JPY 973,463원", 1350, x = 200)
        }.page()
        val accounts = listOf(
            Triple(1L, "토스뱅크 통장", "KRW"), Triple(2L, "Secret Money", "KRW"), Triple(3L, "잔돈모으기", "KRW"),
            Triple(4L, "토스뱅크 엔화", "JPY"), Triple(5L, "청년미래적금", "KRW"),
        )
        val m = BalanceScreenParser.match(listOf(p), accounts).associate { it.accountId to it.balance }
        assertEquals(194_600L, m[1]); assertEquals(1_310_155L, m[2]); assertEquals(71_410L, m[3]); assertEquals(118_360L, m[4])
        assertFalse(5L in m)
    }

    @Test fun proposesActions() {
        val toss = Account(id = 1, name = "토스뱅크 통장", type = AccountType.CHECKING, includeInAvailable = true, role = AccountRole.SPEND)
        val secret = Account(id = 2, name = "Secret Money", type = AccountType.SAVINGS, includeInAvailable = true, role = AccountRole.SPEND)
        val change = Account(id = 3, name = "잔돈모으기", type = AccountType.SAVINGS, role = AccountRole.ASIDE)
        val foodBox = Account(id = 4, name = "식비", type = AccountType.SAVINGS, role = AccountRole.ASIDE)
        val save = Account(id = 8, name = "키워봐요 31일적금", type = AccountType.SAVINGS, role = AccountRole.SAVINGS)
        val cats = listOf(Category(10, "식비", CategoryKind.EXPENSE), Category(20, "이자·배당", CategoryKind.INCOME), Category(21, "기타 수입", CategoryKind.INCOME))
        val planned = Transaction(id = 50, type = TransactionType.TRANSFER, status = TransactionStatus.PLANNED, amount = 5_000,
            date = LocalDate(2026, 12, 12), fromAccountId = 1, toAccountId = 8)
        val existing = Transaction(id = 51, type = TransactionType.EXPENSE, status = TransactionStatus.COMPLETED, amount = 4_500,
            date = LocalDate(2026, 12, 10), completedDate = LocalDate(2026, 12, 10), fromAccountId = 1)
        val d = LocalDate(2026, 12, 10)
        fun row(name: String, amount: Long, tag: String? = null) =
            com.looin.finance.core.statement.StatementRow(d, "10:00", name, amount, null, tag)
        val rows = listOf(
            row("Secret Money", -1_300_000), row("식비 해지", 400_000), row("카드 캐시백", 104), row("잔돈모으기", -104),
            row("키워봐요 31일적금 저금", -5_000), row("스타벅스", -4_500), row("통장 이자", 12), row("이자", 0),
            row("동네마트", -12_000), row("모르는 입금", 30_000),
        )
        val learned = mapOf(StatementImport.key("동네 마트") to StatementImport.Learned(Kind.EXPENSE, 10))
        val p = StatementImport.propose(rows, 1, listOf(toss, secret, change, foodBox, save), cats, listOf(planned, existing), learned)
        assertEquals(Kind.TRANSFER_OUT to 2L, p[0].kind to p[0].target)
        assertEquals(Kind.TRANSFER_IN to 4L, p[1].kind to p[1].target)
        assertEquals(Kind.INCOME to 21L, p[2].kind to p[2].target)
        assertEquals(Kind.TRANSFER_OUT to 3L, p[3].kind to p[3].target)
        assertEquals(Kind.COMPLETE_PLANNED to 50L, p[4].kind to p[4].target)
        assertEquals(Kind.SKIP, p[5].kind)                       // 이미 기록됨
        assertEquals(Kind.INCOME to 20L, p[6].kind to p[6].target)
        assertEquals(Kind.SKIP, p[7].kind)                       // 0원
        assertEquals(Kind.EXPENSE to 10L, p[8].kind to p[8].target)  // 기억해 둔 이름
        assertEquals(Kind.INCOME, p[9].kind)
    }

    /** 토스 화면을 옮겨 적음: 상단 잔액·이자 받기·광고 아래 거래 하나. 글자 읽기가 이름과 금액을 한 줄로 붙인 경우. */
    @Test fun tossTopOfListWithMergedLines() {
        fun l(t: String, x1: Int, y: Int, x2: Int) = OcrLine(t, x1, y, x2, y + 50)
        val base = listOf(
            l("카드", 735, 50, 815), l("관리", 948, 50, 1025),
            l("토스뱅크 1000-0000-0000", 68, 248, 486), OcrLine("189,600원", 68, 318, 465, 395),
            l("이자 28원", 188, 525, 378), l("받기", 908, 528, 970),
            l("전체", 58, 752, 128), l("AD", 68, 858, 118),
            l("무신사 최대 30% 쿠폰", 205, 955, 620), l("무신사 2026 결산 빅세일 • AD", 205, 1012, 652),
            l("12월 12일", 68, 1133, 214),
        )
        val separate = base + listOf(
            l("키워봐요 31일적금 저금", 215, 1215, 660), l("-5,000원", 818, 1248, 1012),
            l("(6723)", 215, 1280, 358), l("189,600원", 848, 1308, 1012), l("10:07", 215, 1340, 305),
        )
        val merged = base + listOf(
            l("키워봐요 31일적금 저금 -5,000원", 215, 1230, 1012),
            l("(6723)", 215, 1280, 358), l("10:07 189,600윈", 215, 1325, 1012),
        )
        for (lines in listOf(separate, merged)) {
            val row = StatementParser.parse(listOf(OcrPage(1080, 1404, lines)), LocalDate(2026, 12, 12)).single()
            assertEquals(LocalDate(2026, 12, 12), row.date)
            assertEquals(-5_000L, row.amount)
            assertEquals(189_600L, row.balance)
            assertTrue(row.name.startsWith("키워봐요 31일적금 저금"))
            assertEquals(StatementImport.key("키워봐요 31일적금 저금"), StatementImport.key(row.name))
        }
    }

    /** 휴대폰이 실제로 읽은 글자(원이 빠짐) 그대로. 계좌번호만 바꿈. */
    @Test fun tossRealReadWithoutWonSign() {
        val dump = """
652,50,1038,104 | 카드 후 관리
54,52,104,102 | ←
57,252,495,287 | 토스뱅크 1000-0000-0000
73,320,462,401 | 189,600
188,529,377,572 | 이자 28원
896,532,983,572 | 받기
57,754,167,795 | 전체 v
68,867,116,894 | AD
204,957,620,1000 | 무신사 최대 30% 쿠폰
84,991,150,1010 | MUSINSA
192,1019,650,1055 | 무신사 2026 결산 빅세일 AD
70,1139,212,1170 | 12월 12일
216,1220,658,1263 | 키워봐요 31일적금 저금
818,1251,1006,1299 | -5,000
216,1286,357,1328 | (6723)
849,1314,1009,1350 | 189,600
216,1347,302,1377 | 10:07
"""
        val lines = dump.trim().lines().map { ln ->
            val (pos, text) = ln.split(" | ", limit = 2)
            val (a, b, c, d) = pos.split(",").map { it.toInt() }
            OcrLine(text, a, b, c, d)
        }
        val row = StatementParser.parse(listOf(OcrPage(1080, 1412, lines)), LocalDate(2026, 12, 12)).single()
        assertEquals(LocalDate(2026, 12, 12), row.date)
        assertEquals("10:07", row.time)
        assertEquals("키워봐요 31일적금 저금 (6723)", row.name)
        assertEquals(-5_000L, row.amount)
        assertEquals(189_600L, row.balance)
    }

    @Test fun moneyWithoutUnitNeedsSignOrComma() {
        assertEquals(-5_000L, StatementParser.money("-5,000")!!.let { it.value * it.sign!! })
        assertEquals(189_600L, StatementParser.money("189,600")!!.value)
        assertEquals(null, StatementParser.money("6723"))
        assertEquals(null, StatementParser.money("(6723)"))
        assertEquals(15L, StatementParser.money("15원")!!.value)
    }

    @Test fun balanceScreenWithoutWonSign() {
        val p = OcrPage(1080, 2400, listOf(
            OcrLine("Secret Money", 240, 700, 480, 740), OcrLine("1,310,155", 240, 750, 440, 790),
            OcrLine("토스뱅크 1000-0000-0000", 200, 300, 600, 340),
        ))
        val m = BalanceScreenParser.match(listOf(p), listOf(Triple(2L, "Secret Money", "KRW")))
        assertEquals(1_310_155L, m.single().balance)
    }
}
