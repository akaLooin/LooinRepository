package com.looin.finance.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.looin.finance.core.model.Account
import com.looin.finance.core.model.AccountRole
import com.looin.finance.core.model.AccountType
import com.looin.finance.core.model.Budget
import com.looin.finance.core.model.FinanceSettings
import com.looin.finance.core.model.Transaction
import com.looin.finance.core.model.TransactionStatus
import com.looin.finance.core.model.TransactionType
import com.looin.finance.core.period.PeriodBasis
import com.looin.finance.core.recurring.Frequency
import com.looin.finance.core.recurring.RecurringRule
import com.looin.finance.data.FinanceDatabase
import com.looin.finance.data.FinanceRepository
import com.looin.finance.data.build
import com.looin.finance.ui.history.HistoryScreen
import com.looin.finance.ui.home.FreshStartScreen
import com.looin.finance.ui.home.HomeScreen
import com.looin.finance.ui.platform.InMemoryKeyValueStore
import com.looin.finance.ui.theme.LooinTheme
import com.looin.finance.ui.theme.ThemePrefs
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 리뉴얼 화면: 홈 흐름(쓸 돈 → 월급 전날 예상, 나갈 돈 묶음, 모자랄 때 안내), 내역 접기, 새로 시작하기. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h1400dp")
class RenewalUiTest {
    @get:Rule val rule = createComposeRule()
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val db = run { context.deleteDatabase("renewal.db"); FinanceDatabase.build(context, "renewal.db") }
    private val today = LocalDate(2026, 12, 11)
    private val repo = FinanceRepository(db, now = { 1 }, today = { today })
    @Before fun prefs() { ThemePrefs.init(InMemoryKeyValueStore()); ThemePrefs.chooseIncludeDaily(false) }
    @After fun tearDown() { db.close(); context.deleteDatabase("renewal.db") }

    private fun await(cond: () -> Boolean) {
        val until = System.currentTimeMillis() + 15_000
        while (!cond()) { check(System.currentTimeMillis() < until); Thread.sleep(20); org.robolectric.shadows.ShadowLooper.idleMainLooper() }
        rule.waitForIdle()
    }
    private fun has(text: String, substring: Boolean = false) = assertTrue("'$text' 없음",
        rule.onAllNodes(hasText(text, substring = substring), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())

    /** 토스 통장(쓸 돈) 199,600원, 키워봐요 매일 5,000원 → 월급(1.10) 전날 예상 49,600원. 예정 지출이 더 있으면 모자라다고 알려 준다. */
    @Test fun homeFlow() {
        val toss = runBlocking {
            repo.ensureInitialized()
            repo.updateSettings(FinanceSettings(10, PeriodBasis.PAYDAY))
            val toss = repo.saveAccount(Account(name = "토스뱅크 통장", type = AccountType.CHECKING, openingBalance = 199_600, includeInAvailable = true, role = AccountRole.SPEND))
            repo.saveAccount(Account(name = "Secret Money", type = AccountType.SAVINGS, openingBalance = 1_310_105, role = AccountRole.ASIDE, groupName = "토스뱅크 나눠모으기"))
            val kiwo = repo.saveAccount(Account(name = "키워봐요 31일적금", type = AccountType.SAVINGS, openingBalance = 10_000, role = AccountRole.SAVINGS))
            repo.saveRule(RecurringRule(name = "키워봐요 31일적금", type = TransactionType.TRANSFER, amount = 5_000, fromAccountId = toss, toAccountId = kiwo,
                frequency = Frequency.DAILY, startDate = today))
            toss
        }
        val vm = MainViewModel(repo)
        rule.setContent {
            val state by vm.state.collectAsState()
            LooinTheme { HomeScreen(state, vm, PaddingValues(), {}, { _, _ -> }, {}, {}, {}) }
        }
        await { vm.state.value.data.loaded }
        has("199,600원")
        has("49,600원")
        has("1월 9일(월급 전날)", substring = true)
        has("× 30회", substring = true)
        // 직접 넣는 적금: 오늘 몫을 "넣었어요"로 완료 → 잔액 194,600원, 여윳돈은 그대로 49,600원
        rule.onNodeWithText("✓ 넣었어요").performClick()
        await { vm.state.value.data.transactions.any { it.isCompleted && it.recurringId != null } }
        has("194,600원")
        has("49,600원")
        // 한 번만 나갈 예정 지출 100,000원 → −50,400원, Secret Money 에서 옮기라고 안내
        runBlocking { repo.saveTransaction(Transaction(type = TransactionType.EXPENSE, status = TransactionStatus.PLANNED, amount = 100_000,
            date = LocalDate(2026, 12, 24), fromAccountId = toss, memo = "선물")) }
        vm.refreshToday()
        await { vm.state.value.data.transactions.any { it.memo == "선물" } }
        has("-50,400원")
        has("Secret Money에서 옮겨 오세요", substring = true)
    }

    /** 내역: 같은 주머니에 넣었다 뺀 두 옮김은 "넣었다 뺌" 한 줄로 접힌다. */
    @Test fun historyFolds() {
        runBlocking {
            repo.ensureInitialized()
            val toss = repo.saveAccount(Account(name = "토스뱅크 통장", type = AccountType.CHECKING, openingBalance = 1_000_000, includeInAvailable = true, role = AccountRole.SPEND))
            val food = repo.saveAccount(Account(name = "식비", type = AccountType.SAVINGS, openingBalance = 0, role = AccountRole.ASIDE))
            repo.saveTransaction(Transaction(type = TransactionType.TRANSFER, status = TransactionStatus.COMPLETED, amount = 400_000, date = today, fromAccountId = toss, toAccountId = food))
            repo.saveTransaction(Transaction(type = TransactionType.TRANSFER, status = TransactionStatus.COMPLETED, amount = 400_000, date = today, fromAccountId = food, toAccountId = toss))
            repo.saveTransaction(Transaction(type = TransactionType.EXPENSE, status = TransactionStatus.COMPLETED, amount = 8_100, date = today, fromAccountId = toss, memo = "카페"))
        }
        val vm = MainViewModel(repo)
        rule.setContent {
            val state by vm.state.collectAsState()
            LooinTheme { HistoryScreen(state, vm, PaddingValues(), {}, today.toEpochDays().toLong(), {}, {}) }
        }
        await { vm.state.value.data.loaded }
        // 처음엔 달력 → 맨 위 "전체"로 목록(달력 안에도 "전체" 거르기가 있어 첫 번째)
        rule.onAllNodes(hasText("전체")).onFirst().performClick()
        rule.waitForIdle()
        has("식비에 넣었다 뺌 2건")
        has("카페")
        has("800,000") // 옮김 합계
    }

    /** 새로 시작하기: 계좌와 지금 잔액만 남고 거래·예산·고정 비용은 지워진다. 한 달 시작일은 월급 기준. */
    @Test fun freshStart() {
        runBlocking {
            repo.ensureInitialized()
            val main = repo.saveAccount(Account(name = "주거래", type = AccountType.CHECKING, openingBalance = 500_000, includeInAvailable = true))
            val saving = repo.saveAccount(Account(name = "비상금", type = AccountType.SAVINGS, openingBalance = 300_000, role = AccountRole.ASIDE))
            repo.saveTransaction(Transaction(type = TransactionType.EXPENSE, status = TransactionStatus.COMPLETED, amount = 120_000, date = today, fromAccountId = main))
            repo.saveRule(RecurringRule(name = "월세", type = TransactionType.EXPENSE, amount = 1, fromAccountId = main, dayOfMonth = 25, startDate = today))
            val p = repo.snapshot().let { s -> com.looin.finance.core.period.PeriodCalculator.periodContaining(today, s.settings.primaryBasis, s.settings.paydayDay) }
            repo.saveBudget(Budget(basis = p.basis, periodStart = p.start, periodEndExclusive = p.endExclusive, categoryId = null, amount = 100_000))
            check(saving > 0)
        }
        val vm = MainViewModel(repo)
        var done = false
        rule.setContent {
            val state by vm.state.collectAsState()
            LooinTheme { FreshStartScreen(state, vm) { done = true } }
        }
        await { vm.state.value.data.loaded }
        has("380,000원") // 주거래 지금 잔액
        rule.onNodeWithText("2개 계좌로 새로 시작").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("새로 시작").performClick()
        await { done }
        val s = runBlocking { repo.snapshot() }
        assertEquals(listOf(380_000L, 300_000L), s.accounts.map { it.openingBalance })
        assertEquals(listOf(AccountRole.SPEND, AccountRole.ASIDE), s.accounts.map { it.role })
        assertTrue(s.transactions.isEmpty() && s.budgets.isEmpty() && s.rules.isEmpty())
        assertEquals(PeriodBasis.PAYDAY, s.settings.primaryBasis)
        assertTrue(ThemePrefs.renewalDone)
    }
}
