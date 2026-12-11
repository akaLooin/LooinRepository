package com.looin.finance.ui

import android.graphics.Bitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import com.looin.finance.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * 실제 MainActivity 를 띄워 핵심 사용 흐름을 끝까지 실행하는 스모크 테스트.
 * 계좌 등록 → 지출 입력 → 예산 추가 → 모든 탭 이동, 그리고 화면 캡처를 build/screenshots 에 저장한다.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
open class AppFlowTest {
    /** 캡처 파일 이름 앞에 붙는 말(다크 모드 실행과 구분). */
    open val prefix = "light"

    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun shot(name: String) {
        rule.waitForIdle()
        val dir = File("build/screenshots").apply { mkdirs() }
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(android.graphics.Canvas(bmp)) }
        File(dir, "${prefix}_$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun waitText(text: String) = waitNode(hasText(text, substring = true))

    /** 목록 위·아래에 있어 아직 그려지지 않은 칸이면 스크롤해서 찾는다. */
    private fun waitNode(m: androidx.compose.ui.test.SemanticsMatcher) {
        val until = System.currentTimeMillis() + 10_000
        while (rule.onAllNodes(m).fetchSemanticsNodes().isEmpty()) {
            runCatching { rule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(m) }
            check(System.currentTimeMillis() < until) { "$m 가 보이지 않음" }
            rule.waitForIdle()
        }
    }
    /** 금액처럼 다른 문장 안에도 들어갈 수 있는 글자는 정확히 일치하는 칸만 찾는다. */
    private fun waitExact(text: String) = waitNode(hasText(text))

    private fun field(label: String) = rule.onNode(hasSetTextAction() and hasContentDescription(label))

    private fun tab(label: String) = rule.onNode(hasContentDescription(label) and androidx.compose.ui.test.hasClickAction()).performClick()

    /** 리뉴얼 흐름: 쓸 돈 통장 → 홈(지금·월급 전날) → 기록 → 따로 둔 돈 → 고정 지출 → 예산 → 내역. 화면마다 캡처. */
    @Test
    fun coreUserFlow() {
        waitText("쓸 돈 통장 추가")
        shot("01_onboarding")
        rule.onNodeWithText("쓸 돈 통장 추가").performClick()

        waitText("계좌 추가")
        field("이름").performTextInput("토스뱅크 통장")
        field("초기 잔고").performTextInput("1000000")
        shot("02_account_edit")
        rule.onNodeWithText("저장").performClick()

        waitText("지금 쓸 수 있는 돈")
        waitExact("1,000,000원")
        shot("03_home")

        // 기록: 지출 12,000원
        rule.onNodeWithText("+ 기록").performClick()
        waitText("거래 추가")
        field("금액").performTextInput("12000")
        rule.onNodeWithText("저장").performClick()
        waitText("지금 쓸 수 있는 돈")
        waitExact("988,000원")

        // 따로 둔 돈: 비상금 300,000원(홈 숫자에는 안 들어감)
        tab("계좌")
        waitText("전체 자산")
        rule.onNodeWithText("+ 계좌 추가").performClick()
        waitText("계좌 추가")
        field("이름").performTextInput("비상금")
        rule.onNodeWithText("따로 둔 돈").performClick()
        field("초기 잔고").performTextInput("300000")
        rule.onNodeWithText("저장").performClick()
        waitText("비상금")
        waitExact("1,288,000원")
        shot("04_accounts")

        // 고정 지출(매일 5,000원 적금 옮김)은 홈의 "월급까지 나갈 돈"에 묶여 보인다
        val app = rule.activity.application as com.looin.finance.LooinApp
        kotlinx.coroutines.runBlocking {
            val r = app.repository
            val s = r.snapshot()
            val toss = s.accounts.first { it.name == "토스뱅크 통장" }.id
            val kiwo = r.saveAccount(com.looin.finance.core.model.Account(name = "적금", type = com.looin.finance.core.model.AccountType.SAVINGS,
                openingBalance = 0, role = com.looin.finance.core.model.AccountRole.SAVINGS))
            r.saveRule(com.looin.finance.core.recurring.RecurringRule(name = "적금 납입", type = com.looin.finance.core.model.TransactionType.TRANSFER,
                amount = 5_000, fromAccountId = toss, toAccountId = kiwo, frequency = com.looin.finance.core.recurring.Frequency.DAILY, startDate = r.today()))
        }
        tab("홈")
        waitText("적금 납입")
        shot("05_home_outgoing")

        // 계획: 생활비 예산 정하기
        tab("계획")
        waitText("한 달 시작일")
        waitText("적금 납입")
        rule.onNodeWithText("예산 정하기").performClick()
        field("이번 달 생활비 예산").performTextInput("300000")
        rule.onNodeWithText("저장").performClick()
        waitText("이번 달 300,000원")
        shot("06_plan")

        // 내역
        tab("내역")
        waitText("달력")
        waitText("12,000")
        shot("07_history")
    }
}

/** 같은 흐름을 다크 모드(시스템 night)로 실행. */
@Config(sdk = [34], qualifiers = "w400dp-h860dp-night-xhdpi")
class AppFlowDarkTest : AppFlowTest() {
    override val prefix = "dark"
}
