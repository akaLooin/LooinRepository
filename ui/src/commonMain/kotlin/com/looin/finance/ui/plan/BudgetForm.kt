package com.looin.finance.ui.plan
import com.looin.finance.core.money.krwAmount
import androidx.compose.foundation.background
import kotlinx.datetime.number
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.looin.finance.core.calc.AvailableFundsCalculator
import com.looin.finance.core.calc.BalanceCalculator
import com.looin.finance.core.calc.Breakdown
import com.looin.finance.core.calc.BreakdownLine
import com.looin.finance.core.calc.BudgetCalculator
import com.looin.finance.core.calc.BudgetStatus
import com.looin.finance.core.calc.StatisticsCalculator
import com.looin.finance.core.model.Budget
import com.looin.finance.core.model.CategoryKind
import com.looin.finance.core.model.KRW
import com.looin.finance.core.model.Transaction
import com.looin.finance.core.model.TransactionType
import com.looin.finance.core.recurring.RecurrenceCalculator
import com.looin.finance.ui.components.typeColor
import com.looin.finance.core.money.MoneyFormat
import com.looin.finance.core.period.PeriodCalculator
import com.looin.finance.data.FinanceData
import com.looin.finance.ui.MainViewModel
import com.looin.finance.ui.UiState
import com.looin.finance.ui.components.AmountField
import com.looin.finance.ui.components.AmountText
import com.looin.finance.ui.components.BreakdownSheet
import com.looin.finance.ui.components.BudgetBar
import com.looin.finance.ui.components.ChipPill
import com.looin.finance.ui.components.CompleteSheet
import com.looin.finance.ui.components.DangerButton
import com.looin.finance.ui.components.EmptyHint
import com.looin.finance.ui.components.GUTTER
import com.looin.finance.ui.components.LooinSheet
import com.looin.finance.ui.components.MetricRow
import com.looin.finance.ui.components.PeriodSwitcher
import com.looin.finance.ui.components.PrimaryButton
import com.looin.finance.core.money.AmountExpression
import com.looin.finance.ui.components.PillTabs
import com.looin.finance.ui.components.PickItem
import com.looin.finance.ui.components.accountColor
import com.looin.finance.ui.components.PickerField
import com.looin.finance.ui.components.Section
import com.looin.finance.ui.components.SmallLabel
import com.looin.finance.ui.components.TransactionRow
import com.looin.finance.ui.components.amountToInput
import com.looin.finance.ui.home.fmt
import com.looin.finance.ui.theme.Looin
import com.looin.finance.ui.theme.LooinType
import kotlinx.datetime.LocalDate

private fun glue(text: String) = text.replace(' ', '\u00A0').toList().joinToString("\u2060")

/** 예산 대상 종류. */
private enum class BudgetKind(val label: String) { ALL("전체 생활비"), CATEGORY("카테고리"), ACCOUNT("계좌") }

/**
 * 예산 입력 폼(시트 내용). categoryId: -1 = 미선택(신규).
 * 대상: 전체 생활비 / 카테고리 / 계좌(경고용). 금액 + 경고 시점. 범위 안의 고정 지출은 자동으로 더해진다([fixedFor]).
 */
@Composable
fun BudgetForm(
    budget: Budget,
    data: FinanceData,
    existing: List<BudgetStatus>,
    onSave: (Budget) -> Unit,
    onDelete: () -> Unit,
    fixedFor: (Budget) -> Long = { 0 },
) {
    val c = Looin.colors
    val isNew = budget.id == 0L
    var kind by remember {
        mutableStateOf(when { budget.accountId != null -> BudgetKind.ACCOUNT; budget.categoryId == null -> BudgetKind.ALL; else -> BudgetKind.CATEGORY })
    }
    var categoryId by remember { mutableStateOf(budget.categoryId?.takeIf { it != -1L }) }
    var accountId by remember { mutableStateOf(budget.accountId) }
    var warn by remember { mutableStateOf(budget.warnPercent) }
    var text by remember { mutableStateOf(if (isNew) "" else amountToInput(budget.amount, KRW)) }
    val usedCats = existing.filter { it.budget.id != budget.id }.mapNotNull { it.budget.categoryId }.toSet()
    val usedAccs = existing.filter { it.budget.id != budget.id }.mapNotNull { it.budget.accountId }.toSet()
    val hasOverall = existing.any { it.budget.isOverall && it.budget.id != budget.id }
    val amount = AmountExpression.parse(text)
    val draft = budget.copy(
        categoryId = if (kind == BudgetKind.CATEGORY) categoryId else null,
        accountId = if (kind == BudgetKind.ACCOUNT) accountId else null,
        amount = amount ?: 0, warnPercent = warn,
    )
    val ready = amount != null && amount >= 0 && when (kind) {
        BudgetKind.ALL -> !hasOverall
        BudgetKind.CATEGORY -> categoryId != null
        BudgetKind.ACCOUNT -> accountId != null
    }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (isNew) {
            PillTabs(BudgetKind.entries, kind, { it.label }, { kind = it })
            when (kind) {
                BudgetKind.ALL -> if (hasOverall) SmallLabel("이 기간에는 전체 생활비 예산이 이미 있어요.", color = c.danger)
                BudgetKind.CATEGORY -> PickerField("카테고리",
                    data.categories.filter { it.kind == CategoryKind.EXPENSE && !it.archived && it.id !in usedCats }.map { PickItem(it.id, it.name, Color(it.colorArgb)) },
                    categoryId, emptyList(), { categoryId = it })
                BudgetKind.ACCOUNT -> PickerField("출금 계좌",
                    data.accounts.filter { !it.archived && it.id !in usedAccs }.map { PickItem(it.id, it.name, accountColor(it)) }, accountId, emptyList(), { accountId = it })
            }
        } else {
            Text(budgetName(budget, data), style = LooinType.pill, color = c.text)
        }
        AmountField(text, { text = it }, "예산 금액 (직접 정하는 금액)", calculator = true)
        val fixed = if (ready) fixedFor(draft) else 0
        if (fixed > 0 && amount != null) SmallLabel("이 범위의 고정 지출 ${fmt(fixed)}이 자동으로 더해져 예산은 ${fmt(amount + fixed)}이 돼요.",
            color = c.textSecondary, weight = FontWeight.SemiBold)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallLabel("경고를 보여 줄 시점")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(70, 80, 90).forEach { p -> ChipPill("$p%", warn == p, { warn = p }) }
            }
        }
        SmallLabel(when (kind) {
            BudgetKind.ACCOUNT -> "계좌 예산은 그 계좌(예: 신용카드)에서 나간 지출을 봐요. 경고용이라 사용 가능 금액 계산에는 들어가지 않아요."
            BudgetKind.ALL -> "전체 생활비 예산이 있으면 사용 가능 금액은 전체 예산 기준으로 계산하고, 카테고리 예산은 하위 한도로만 봐요."
            BudgetKind.CATEGORY -> "예정 지출은 이 예산 안에서 확보돼요. 넘어도 저장은 되고, 경고로 알려 줘요."
        })
        PrimaryButton("저장", { onSave(draft) }, enabled = ready, strong = true)
        if (!isNew) DangerButton("예산 삭제", onDelete)
    }
}

