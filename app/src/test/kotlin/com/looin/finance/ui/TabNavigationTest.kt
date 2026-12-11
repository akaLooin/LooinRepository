package com.looin.finance.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import kotlinx.datetime.plus
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import com.looin.finance.LooinApp
import com.looin.finance.MainActivity
import com.looin.finance.core.model.Account
import com.looin.finance.core.model.AccountType
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 회귀 테스트: 다른 탭(계획·내역·계좌)에 갔다가 하단 "홈"을 누르면 반드시 홈으로 돌아와야 한다.
 * (예전에는 저장해 둔 화면 묶음이 되살아나 다른 탭이 다시 열렸다)
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h860dp")
class TabNavigationTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    // 홈에만 있는 것: 맨 위 "지금 쓸 수 있는 돈"
    private fun homeShown() = rule.waitUntilAtLeastOneExists(hasText("지금 쓸 수 있는 돈"), 5_000)
    private fun tab(label: String) = rule.onNode(hasContentDescription(label) and androidx.compose.ui.test.hasClickAction()).performClick()

    @Test fun homeTabAlwaysReturnsHome() {
        runBlocking { (rule.activity.application as LooinApp).repository.saveAccount(Account(name = "주거래", type = AccountType.CHECKING, openingBalance = 10_000, includeInAvailable = true)) }
        homeShown()
        tab("계획"); rule.waitUntilAtLeastOneExists(hasText("한 달 시작일"), 5_000)
        tab("홈"); homeShown()
        tab("내역"); rule.waitUntilAtLeastOneExists(hasText("달력"), 5_000)
        tab("홈"); homeShown()
        tab("계좌"); rule.waitUntilAtLeastOneExists(hasText("전체 자산"), 5_000)
        tab("홈"); homeShown(); tab("홈"); homeShown()
        rule.waitUntilDoesNotExist(hasText("한 달 시작일"), 2_000)
        // 고정 지출 추가 → 뒤로 → 홈
        rule.onNode(hasText("+ 고정 지출")).performClick()
        rule.waitUntilAtLeastOneExists(hasText("고정 지출 추가", substring = true), 5_000)
        rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        homeShown()
    }

    /** 내역 → 달력: 왼쪽으로 밀면 다음 달, "오늘"을 누르면 이번 달로 */
    @Test fun calendarSwipesBetweenMonths() {
        val app = rule.activity.application as LooinApp
        runBlocking { app.repository.saveAccount(Account(name = "주거래", type = AccountType.CHECKING, openingBalance = 10_000, includeInAvailable = true)) }
        homeShown()
        tab("내역")
        rule.waitUntilAtLeastOneExists(hasText("달력"), 5_000)
        rule.onNode(hasText("달력")).performClick()
        val today = app.repository.today()
        val next = kotlinx.datetime.LocalDate(today.year, today.month, 1).plus(kotlinx.datetime.DatePeriod(months = 1))
        fun label(d: kotlinx.datetime.LocalDate) = "${d.year}년 ${d.month.ordinal + 1}월"
        rule.waitUntilAtLeastOneExists(hasText(label(today)), 5_000)
        rule.onRoot().performTouchInput {
            swipe(androidx.compose.ui.geometry.Offset(width * 0.9f, height * 0.5f), androidx.compose.ui.geometry.Offset(width * 0.1f, height * 0.5f), 300)
        }
        rule.waitUntilAtLeastOneExists(hasText(label(next)), 5_000)
        rule.onNode(hasText("오늘")).performClick()
        rule.waitUntilAtLeastOneExists(hasText(label(today)), 5_000)
    }
}
