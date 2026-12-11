package com.looin.finance.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.looin.finance.core.model.Account
import com.looin.finance.core.model.AccountRole
import com.looin.finance.core.model.AccountType
import com.looin.finance.core.model.TransactionType
import com.looin.finance.core.statement.OcrLine
import com.looin.finance.core.statement.OcrPage
import com.looin.finance.data.FinanceDatabase
import com.looin.finance.data.FinanceRepository
import com.looin.finance.data.build
import com.looin.finance.ui.importer.BalanceSyncScreen
import com.looin.finance.ui.importer.StatementImportScreen
import com.looin.finance.ui.platform.LocalScreenTextReader
import com.looin.finance.ui.platform.ScreenTextReader
import com.looin.finance.ui.theme.LooinTheme
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 은행 앱 스크린샷(글자 배치는 만든 값)을 읽어 확인 후 기록, 계좌 화면으로 잔액 맞추기. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h1400dp")
class ScreenshotImportUiTest {
    @get:Rule val rule = createComposeRule()
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val db = run { context.deleteDatabase("shot.db"); FinanceDatabase.build(context, "shot.db") }
    private val repo = FinanceRepository(db, now = { 1 }, today = { LocalDate(2026, 12, 11) })
    @After fun tearDown() { db.close(); context.deleteDatabase("shot.db") }

    private fun await(cond: () -> Boolean) {
        val until = System.currentTimeMillis() + 15_000
        while (!cond()) { check(System.currentTimeMillis() < until); Thread.sleep(20); org.robolectric.shadows.ShadowLooper.idleMainLooper() }
        rule.waitForIdle()
    }

    private fun reader(pages: List<OcrPage>) = object : ScreenTextReader {
        override val supported = true
        override fun pick(onResult: (List<OcrPage>, String?) -> Unit) = onResult(pages, null)
    }

    private fun l(t: String, y: Int, right: Boolean = false) =
        if (right) OcrLine(t, 1020 - 22 * t.length, y, 1020, y + 40) else OcrLine(t, 160, y, 160 + 20 * t.length, y + 40)

    @Test fun importHistoryThenMatchBalance() {
        val (toss, secret) = runBlocking {
            repo.ensureInitialized()
            repo.saveAccount(Account(name = "토스뱅크 통장", type = AccountType.CHECKING, openingBalance = 1_099_600, includeInAvailable = true, role = AccountRole.SPEND)) to
                repo.saveAccount(Account(name = "Secret Money", type = AccountType.SAVINGS, openingBalance = 10_000, includeInAvailable = true, role = AccountRole.SPEND))
        }
        val page = OcrPage(1080, 2400, listOf(
            l("12월 10일", 300),
            l("편의점", 400), l("-3,800원", 400, true), l("20:00", 450), l("95,800원", 450, true),
            l("Secret Money", 600), l("-1,000,000원", 600, true), l("09:00", 650), l("99,600원", 650, true),
        ))
        val vm = MainViewModel(repo)
        rule.setContent {
            val state by vm.state.collectAsState()
            LooinTheme { CompositionLocalProvider(LocalScreenTextReader provides reader(listOf(page))) { StatementImportScreen(state, vm, onBack = {}) } }
        }
        await { vm.state.value.data.loaded }
        rule.onNodeWithText("스크린샷 고르기").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("→ 옮김 → Secret Money · 내 계좌 이름").assertExists()
        rule.onNodeWithText("2건 기록하기").performClick()
        await { vm.state.value.data.transactions.size >= 2 }
        val txs = runBlocking { repo.snapshot().transactions }
        assertTrue(txs.any { it.type == TransactionType.TRANSFER && it.fromAccountId == toss && it.toAccountId == secret && it.amount == 1_000_000L })
        assertTrue(txs.any { it.type == TransactionType.EXPENSE && it.amount == 3_800L && it.memo == "편의점" })
        // 앱 잔액 95,800원 = 은행 화면 → 같다고 알려 줌
        rule.onNodeWithText("✓ 앱 잔액이 은행 화면(95,800원)과 같아요").assertExists()
    }

    @Test fun syncBalancesFromAccountScreen() {
        val secret = runBlocking {
            repo.ensureInitialized()
            repo.saveAccount(Account(name = "Secret Money", type = AccountType.SAVINGS, openingBalance = 1_310_000, includeInAvailable = true, role = AccountRole.SPEND))
        }
        val page = OcrPage(1080, 2400, listOf(l("Secret Money", 700), l("1,310,155원", 750)))
        val vm = MainViewModel(repo)
        rule.setContent {
            val state by vm.state.collectAsState()
            LooinTheme { CompositionLocalProvider(LocalScreenTextReader provides reader(listOf(page))) { BalanceSyncScreen(state, vm, onBack = {}) } }
        }
        await { vm.state.value.data.loaded }
        rule.onNodeWithText("스크린샷 고르기").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("+155원").assertExists()
        rule.onNodeWithText("1개 잔액 맞추기").performClick()
        await { vm.state.value.data.transactions.isNotEmpty() }
        val bal = runBlocking { repo.snapshot() }.let { s ->
            com.looin.finance.core.calc.BalanceCalculator.balanceOn(s.accounts.first { it.id == secret }, s.transactions, LocalDate(2026, 12, 11), LocalDate(2026, 12, 11))
        }
        assertEquals(1_310_155L, bal)
    }
}
