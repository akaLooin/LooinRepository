package com.looin.finance.ui

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.looin.finance.core.model.Account
import com.looin.finance.core.model.AccountRole
import com.looin.finance.core.model.AccountType
import com.looin.finance.data.ChangeCode
import com.looin.finance.data.FinanceDatabase
import com.looin.finance.data.FinanceRepository
import com.looin.finance.data.build
import com.looin.finance.ui.settings.ChangeCodeScreen
import com.looin.finance.ui.theme.LooinTheme
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 변경 코드를 붙여 넣으면 바뀔 내용을 보여 주고, 적용하면 그 부분만 바뀐다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h1200dp")
class ChangeCodeUiTest {
    @get:Rule val rule = createComposeRule()
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val db = run { context.deleteDatabase("ccui.db"); FinanceDatabase.build(context, "ccui.db") }
    private val repo = FinanceRepository(db, now = { 1 }, today = { LocalDate(2026, 12, 11) })
    @After fun tearDown() { db.close(); context.deleteDatabase("ccui.db") }

    private fun await(cond: () -> Boolean) {
        val until = System.currentTimeMillis() + 15_000
        while (!cond()) { check(System.currentTimeMillis() < until); Thread.sleep(20); org.robolectric.shadows.ShadowLooper.idleMainLooper() }
        rule.waitForIdle()
    }

    @Test fun previewAndApply() {
        val secret = runBlocking {
            repo.ensureInitialized()
            repo.saveAccount(Account(name = "토스뱅크 통장", type = AccountType.CHECKING, openingBalance = 199_600, includeInAvailable = true))
            repo.saveAccount(Account(name = "Secret Money", type = AccountType.SAVINGS, openingBalance = 1_310_105, role = AccountRole.ASIDE))
        }
        val vm = MainViewModel(repo)
        rule.setContent { val state by vm.state.collectAsState(); LooinTheme { ChangeCodeScreen(state, vm) {} } }
        await { vm.state.value.data.loaded }
        rule.onNode(hasSetTextAction() and hasContentDescription("변경 코드"))
            .performTextInput("""${ChangeCode.MARKER} {"changes":[{"op":"account.update","id":"A$secret","role":"쓸 돈"}]}""")
        rule.waitForIdle()
        rule.onNode(hasText("• Secret Money: 묶음 따로 둔 돈 → 쓸 돈")).assertExists()
        rule.onNodeWithText("1개 적용하기").performClick()
        await { vm.state.value.data.accounts.first { it.id == secret }.role == AccountRole.SPEND }
        assertEquals(true, runBlocking { repo.snapshot().accounts.first { it.id == secret }.includeInAvailable })
    }
}
