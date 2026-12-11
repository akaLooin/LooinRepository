package com.looin.finance.data

import androidx.test.core.app.ApplicationProvider
import com.looin.finance.core.calc.BalanceCalculator
import com.looin.finance.core.model.Account
import com.looin.finance.core.model.AccountRole
import com.looin.finance.core.model.AccountType
import com.looin.finance.core.model.TransactionType
import com.looin.finance.core.recurring.Frequency
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Claude 와 함께 고치기: 요약 → 변경 코드 미리보기 → 그 부분만 적용. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChangeCodeTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val db = run { context.deleteDatabase("cc.db"); FinanceDatabase.build(context, "cc.db") }
    private val today = LocalDate(2026, 12, 11)
    private val repo = FinanceRepository(db, now = { 1 }, today = { today })
    @After fun tearDown() { db.close(); context.deleteDatabase("cc.db") }

    @Test fun summaryPreviewAndApply() = runBlocking {
        repo.ensureInitialized()
        val toss = repo.saveAccount(Account(name = "토스뱅크 통장", type = AccountType.CHECKING, openingBalance = 199_600, includeInAvailable = true))
        val secret = repo.saveAccount(Account(name = "Secret Money", type = AccountType.SAVINGS, openingBalance = 1_310_105, role = AccountRole.ASIDE))
        val kiwo = repo.saveAccount(Account(name = "키워봐요 31일적금", type = AccountType.SAVINGS, openingBalance = 10_000, role = AccountRole.SAVINGS))
        val youth = repo.saveAccount(Account(name = "청년미래적금", type = AccountType.SAVINGS, openingBalance = 500_000, role = AccountRole.SAVINGS))
        var d = repo.snapshot()
        val summary = ChangeCode.summary(d, today)
        assertTrue(summary, summary.contains("A$secret | Secret Money | 따로 둔 돈 | 저축 | KRW | 1,310,105 | -"))
        assertFalse(summary.contains("[거래")) // 거래 내역은 넣지 않음

        val code = """
            ${ChangeCode.MARKER}
            {"changes":[
              {"op":"account.update","id":"A$secret","role":"쓸 돈","group":"토스뱅크 나눠모으기"},
              {"op":"account.balance","id":"A$secret","balance":"1,310,106","memo":"이자"},
              {"op":"rule.add","name":"키워봐요 31일적금","type":"옮김","amount":5000,"from":"A$toss","to":"A$kiwo","frequency":"매일","autopay":true},
              {"op":"rule.add","name":"청년미래적금","type":"옮김","amount":"500,000","from":"A$toss","to":"A$youth","frequency":"매월","day":10},
              {"op":"account.add","ref":"rent","name":"월세 통장","role":"따로 둔 돈","balance":0},
              {"op":"planned.add","type":"옮김","amount":300000,"date":"2026-12-20","from":"A$toss","to":"rent","memo":"월세 첫 달"},
              {"op":"settings.payday","day":10}
            ]}
        """.trimIndent()
        val p = ChangeCode.parse(code, d, today)
        assertTrue(p.errors.toString(), p.ok)
        assertEquals(7, p.lines.size)
        assertEquals("Secret Money: 묶음 따로 둔 돈 → 쓸 돈, 묶음 이름 → 토스뱅크 나눠모으기", p.lines[0])
        assertTrue(p.lines[2], p.lines[2].startsWith("고정 지출 추가: 키워봐요 31일적금 · 매일 5,000원 · 옮김 토스뱅크 통장 → 키워봐요 31일적금 · 자동이체"))
        assertEquals(7, repo.applyChanges(p.ops))

        d = repo.snapshot()
        val s = d.accounts.first { it.id == secret }
        assertEquals(AccountRole.SPEND, s.role); assertTrue(s.includeInAvailable); assertEquals("토스뱅크 나눠모으기", s.groupName)
        assertEquals(1_310_106L, BalanceCalculator.actualBalance(s, d.transactions))
        assertEquals(listOf(Frequency.DAILY, Frequency.MONTHLY), d.rules.map { it.frequency })
        assertTrue(d.rules.first().autoComplete)
        val rent = d.accounts.first { it.name == "월세 통장" }
        assertEquals(AccountRole.ASIDE, rent.role)
        assertTrue(d.transactions.any { it.isPlanned && it.toAccountId == rent.id && it.amount == 300_000L && it.type == TransactionType.TRANSFER })
        assertEquals(10, d.settings.paydayDay)
    }

    @Test fun errorsBlockApply() = runBlocking {
        repo.ensureInitialized()
        repo.saveAccount(Account(name = "토스뱅크 통장", type = AccountType.CHECKING, openingBalance = 1, includeInAvailable = true))
        val d = repo.snapshot()
        val p = ChangeCode.parse("""${ChangeCode.MARKER} {"changes":[{"op":"account.update","id":"A999","role":"쓸 돈"},{"op":"magic"}]}""", d, today)
        assertFalse(p.ok)
        assertEquals(2, p.errors.size)
        assertTrue(p.errors[0], p.errors[0].contains("찾을 수 없어요"))
        assertFalse(ChangeCode.parse("그냥 글", d, today).ok)
    }

    /** 사용자에게 줄 코드 확인: 기존 고정 지출을 자동이체로, 묶음 이름을 메모로 옮기기. */
    @Test fun updateRuleAndClearGroup() = runBlocking {
        repo.ensureInitialized()
        val toss = repo.saveAccount(Account(name = "토스뱅크", type = AccountType.CHECKING, openingBalance = 194_600, includeInAvailable = true, groupName = "주 계좌"))
        val kiwo = repo.saveAccount(Account(name = "키워봐요 31일적금", type = AccountType.SAVINGS, openingBalance = 15_000, role = AccountRole.SAVINGS))
        val rid = repo.saveRule(com.looin.finance.core.recurring.RecurringRule(name = "키워봐요 적금", type = TransactionType.TRANSFER, amount = 5_000,
            fromAccountId = toss, toAccountId = kiwo, frequency = Frequency.DAILY, startDate = LocalDate(2026, 12, 12)))
        val d = repo.snapshot()
        val p = ChangeCode.parse("""${ChangeCode.MARKER}
            {"changes":[
              {"op":"rule.update","id":"R$rid","name":"키워봐요 31일적금","autopay":true},
              {"op":"account.update","id":"A$toss","group":"","memo":"주 계좌"}
            ]}""", d, today)
        assertTrue(p.errors.toString(), p.ok)
        println(p.lines)
        repo.applyChanges(p.ops)
        val after = repo.snapshot()
        val r = after.rules.single()
        assertTrue(r.autoComplete); assertEquals("키워봐요 31일적금", r.name); assertEquals(Frequency.DAILY, r.frequency)
        assertEquals(toss, r.fromAccountId); assertEquals(kiwo, r.toAccountId)
        val a = after.accounts.first { it.id == toss }
        assertEquals("", a.groupName); assertEquals("주 계좌", a.memo)
    }

    /** 엔화 통장 추가: 잔액(엔)과 넣은 원화 원금 → 평균 환율, 원금(기록 기준 원화) 계산. */
    @Test fun addYenAccountWithPrincipal() = runBlocking {
        repo.ensureInitialized()
        val d = repo.snapshot()
        val p = ChangeCode.parse("""${ChangeCode.MARKER}
            {"changes":[{"op":"account.add","name":"토스뱅크 외화통장","role":"따로 둔 돈","currency":"JPY","balance":"100,000","principal":"1,000,000","group":"토스뱅크 외화통장"}]}""", d, today)
        assertTrue(p.errors.toString(), p.ok)
        assertTrue(p.lines[0], p.lines[0].contains("1 JPY = 10원") && p.lines[0].contains("원금 1,000,000원"))
        repo.applyChanges(p.ops)
        val a = repo.snapshot().accounts.single()
        assertEquals("JPY", a.currency); assertEquals(AccountType.FOREIGN, a.type); assertEquals(100_000L, a.openingBalance)
        assertEquals(100_000L, a.openingRateX10000)
        assertEquals(1_000_000L, com.looin.finance.core.money.AccountFx.bookValueKrw(a, emptyList()))
    }
}
