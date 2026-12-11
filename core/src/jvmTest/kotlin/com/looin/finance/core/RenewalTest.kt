package com.looin.finance.core

import com.looin.finance.core.model.Account
import com.looin.finance.core.model.AccountRole
import com.looin.finance.core.model.AccountType
import com.looin.finance.core.model.Transaction
import com.looin.finance.core.model.TransactionStatus
import com.looin.finance.core.model.TransactionType
import com.looin.finance.core.renewal.FreshStart
import com.looin.finance.core.renewal.HistoryFold
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RenewalTest {
    private val d = LocalDate(2026, 12, 10)
    private val toss = Account(id = 1, name = "토스뱅크 통장", type = AccountType.CHECKING, includeInAvailable = true, role = AccountRole.SPEND)
    private val food = Account(id = 2, name = "식비", type = AccountType.SAVINGS, role = AccountRole.ASIDE)
    private val change = Account(id = 3, name = "잔돈모으기", type = AccountType.SAVINGS, role = AccountRole.ASIDE)
    private val byId = listOf(toss, food, change).associateBy { it.id }
    private fun tx(id: Long, type: TransactionType, amount: Long, from: Long? = null, to: Long? = null, memo: String = "") =
        Transaction(id = id, type = type, status = TransactionStatus.COMPLETED, amount = amount, date = d, fromAccountId = from, toAccountId = to, memo = memo)

    @Test fun foldsZeroNetMovesAndCashback() {
        val day = listOf(
            tx(10, TransactionType.TRANSFER, 400_000, from = 2, to = 1),      // 식비 해지
            tx(11, TransactionType.EXPENSE, 8_100, from = 1, memo = "카페"),
            tx(12, TransactionType.TRANSFER, 400_000, from = 1, to = 2),      // 식비 넣기
            tx(13, TransactionType.TRANSFER, 104, from = 1, to = 3),          // 잔돈모으기
            tx(14, TransactionType.INCOME, 104, to = 1, memo = "카드 캐시백"),
            tx(15, TransactionType.TRANSFER, 5_000, from = 1, to = 2),        // 짝이 없는 옮김은 그대로
        )
        val e = HistoryFold.fold(day, byId)
        assertEquals(4, e.size)
        val f1 = e[0] as HistoryFold.Entry.Folded
        assertEquals("식비에 넣었다 뺌 2건", f1.label)
        assertTrue(e[1] is HistoryFold.Entry.One)
        val f2 = e[2] as HistoryFold.Entry.Folded
        assertEquals("카드 캐시백 → 잔돈모으기", f2.label)
        assertEquals(15L, (e[3] as HistoryFold.Entry.One).tx.id)
    }

    @Test fun freshStartKeepsCurrentBalances() {
        val yen = Account(id = 4, name = "엔화", type = AccountType.FOREIGN, currency = "JPY", openingBalance = 50_000, role = AccountRole.SPEND)
        val card = Account(id = 5, name = "카드", type = AccountType.LIABILITY, openingBalance = -10_000)
        val spend = tx(20, TransactionType.EXPENSE, 30_000, from = 1)
        val c = FreshStart.candidates(listOf(toss.copy(openingBalance = 100_000), yen, card), listOf(spend))
        assertEquals(listOf(70_000L, 50_000L, -10_000L), c.map { it.balance })
        assertEquals(listOf(AccountRole.SPEND, AccountRole.ASIDE, AccountRole.ASIDE), c.map { it.role }) // 외화는 쓸 돈이 될 수 없음
        assertEquals(listOf(true, true, false), c.map { it.include })
        val built = FreshStart.build(c.filter { it.include }.map { if (it.source.id == 4L) it.copy(role = AccountRole.SPEND) else it }, now = 9)
        assertEquals(listOf(0L, 0L), built.map { it.id })
        assertEquals(70_000L, built[0].openingBalance)
        assertEquals(AccountRole.ASIDE, built[1].role) // 외화는 쓸 돈으로 고를 수 없어 따로 둔 돈
        assertEquals(listOf(true, false), built.map { it.includeInAvailable })
    }
}
