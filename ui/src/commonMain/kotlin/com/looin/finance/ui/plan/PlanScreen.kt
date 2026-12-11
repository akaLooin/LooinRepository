package com.looin.finance.ui.plan

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.looin.finance.core.calc.AvailableFundsCalculator
import com.looin.finance.core.calc.BudgetCalculator
import com.looin.finance.core.model.Budget
import com.looin.finance.core.model.FinanceSettings
import com.looin.finance.core.model.Transaction
import com.looin.finance.core.model.TransactionType
import com.looin.finance.core.money.MoneyFormat
import com.looin.finance.core.money.krwAmount
import com.looin.finance.core.period.PeriodBasis
import com.looin.finance.core.period.PeriodCalculator
import com.looin.finance.core.recurring.RecurrenceCalculator
import com.looin.finance.ui.MainViewModel
import com.looin.finance.ui.UiState
import com.looin.finance.ui.components.Card
import com.looin.finance.ui.components.ChipPill
import com.looin.finance.ui.components.AmountField
import com.looin.finance.ui.components.UnderlineField
import androidx.compose.ui.text.input.KeyboardType
import com.looin.finance.ui.components.GUTTER
import com.looin.finance.ui.components.HBar
import com.looin.finance.ui.components.PrimaryButton
import com.looin.finance.ui.components.Section
import com.looin.finance.ui.components.SmallLabel
import com.looin.finance.ui.components.TextAction
import com.looin.finance.ui.components.TransactionRow
import com.looin.finance.ui.theme.Looin
import com.looin.finance.ui.theme.LooinType
import com.looin.finance.ui.theme.ThemePrefs
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number

/**
 * 계획(리뉴얼): 한 달 시작일 · 고정 지출 · 이번 달 예정 · 생활비 예산(선택, 하나).
 * 월급 금액은 정하지 않고 지난 월급을 참고로만 보여 준다.
 */
@Composable
fun PlanScreen(
    state: UiState,
    vm: MainViewModel,
    padding: PaddingValues,
    onOpenTx: (Transaction) -> Unit,
    onAddPlanned: (LocalDate) -> Unit,
    onOpenRule: (Long?) -> Unit = {},
) {
    val c = Looin.colors
    val data = state.data
    val period = state.currentPeriod
    val txs = data.transactions
    var editDay by remember { mutableStateOf(false) }
    var dayText by remember(state.settings.paydayDay) { mutableStateOf(state.settings.paydayDay.toString()) }
    var editBudget by remember { mutableStateOf(false) }
    var budgetText by remember { mutableStateOf("") }

    // 지난 월급: 카테고리가 "급여"인 가장 최근 수입(없으면 표시 안 함)
    val salary = txs.filter { it.isCompleted && it.type == TransactionType.INCOME && data.categoryName(it.categoryId) == "급여" }
        .maxWithOrNull(compareBy<Transaction> { it.effectiveDate }.thenBy { it.id })
    val rules = data.rules.filter { it.active }
    val ruleAmounts = rules.associate { r -> r.id to RecurrenceCalculator.occurrences(r, period.start, period.lastDay).size * r.amount }
    val fixedOut = rules.filter { it.type != TransactionType.INCOME }.sumOf { ruleAmounts[it.id] ?: 0 }
    val oneOff = txs.filter { it.isPlanned && it.recurringId == null && it.date < period.endExclusive }.sortedBy { it.date }
    val overall = BudgetCalculator.budgetsFor(data.budgets, period).firstOrNull { it.isOverall }
    val previousOverall = BudgetCalculator.budgetsFor(data.budgets, PeriodCalculator.previous(period, state.settings.paydayDay)).firstOrNull { it.isOverall }
    // 예산은 실제 지출만: 고정 지출(반복)·옮김은 빼고
    val spent = txs.filter { it.isCompleted && it.type == TransactionType.EXPENSE && it.recurringId == null && it.effectiveDate in period }
        .sumOf { it.krwAmount() ?: 0 }

    LazyColumn(contentPadding = PaddingValues(start = GUTTER, end = GUTTER, top = padding.calculateTopPadding() + 4.dp, bottom = padding.calculateBottomPadding() + 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        SmallLabel("한 달 시작일")
                        Text("매월 ${state.settings.paydayDay}일", style = LooinType.sheetTitle, color = c.text)
                    }
                    ChipPill(if (editDay) "취소" else "바꾸기", editDay, { editDay = !editDay; dayText = state.settings.paydayDay.toString() })
                }
                if (editDay) {
                    Spacer(Modifier.height(8.dp))
                    val d = dayText.toIntOrNull()?.takeIf { it in 1..31 }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        UnderlineField(dayText, { v -> dayText = v.filter { it.isDigit() }.take(2) }, "매월 며칠부터 (1~31)", Modifier.weight(1f),
                            keyboardType = KeyboardType.Number, isError = d == null, suffix = "일")
                        ChipPill("저장", true, { d?.let { vm.updateSettings(FinanceSettings(it, PeriodBasis.PAYDAY)); editDay = false } }, enabled = d != null)
                    }
                    SmallLabel("월급날로 정하면 홈 예측이 '월급 전날까지'가 돼요.")
                }
                Spacer(Modifier.height(6.dp))
                SmallLabel("이번 달 ${period.rangeLabel} · 월급 금액은 정하지 않아요." +
                    (salary?.let { " 지난 월급 ${MoneyFormat.format(it.amount)}(${it.effectiveDate.month.number}.${it.effectiveDate.day})을 참고로만 보여 줘요." } ?: ""))
            }
        }
        item {
            Section("고정 지출", dot = c.menuSoft, onAdd = { onOpenRule(null) }, addLabel = "고정 지출 추가",
                trailing = { SmallLabel("이번 달 ${MoneyFormat.format(fixedOut)}") }) {
                if (rules.isEmpty()) SmallLabel("매일·매주·매월 나가는 돈(적금 납입, 월세, 통신비)을 넣으면 홈 예측에 자동으로 들어가요.",
                    modifier = Modifier.padding(bottom = 8.dp))
                rules.forEach { r ->
                    val kind = when (r.type) { TransactionType.TRANSFER -> "옮김 → ${data.accountName(r.toAccountId)}"; TransactionType.INCOME -> "수입"; else -> "지출" }
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onOpenRule(r.id) }.padding(vertical = 8.dp)
                        .semantics(mergeDescendants = true) { contentDescription = "${r.name} ${r.scheduleLabel}" },
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(r.name, style = LooinType.bodyLg.copy(fontWeight = FontWeight.SemiBold), color = c.text)
                            SmallLabel("${r.scheduleLabel} ${MoneyFormat.format(r.amount, r.currency)} · $kind" + if (r.autoComplete) " · 자동이체" else "")
                        }
                        Text(MoneyFormat.format(ruleAmounts[r.id] ?: 0, r.currency), style = LooinType.body.copy(fontWeight = FontWeight.Bold),
                            color = if (r.type == TransactionType.INCOME) c.income else c.text)
                    }
                }
            }
        }
        item {
            Section("이번 달 예정", dot = c.planned, onAdd = { onAddPlanned(state.today) }, addLabel = "예정 추가",
                trailing = { SmallLabel("한 번만 나갈 돈") }) {
                if (oneOff.isEmpty()) SmallLabel("계약금·경조사·여행처럼 한 번만 나갈 돈을 미리 넣어 두세요.", modifier = Modifier.padding(bottom = 8.dp))
                oneOff.forEach { t -> TransactionRow(t, data, onClick = { onOpenTx(t) }, showDate = true) }
            }
        }
        item {
            Section("생활비 예산", dot = c.accent, trailing = { SmallLabel("선택") }) {
                if (overall == null) {
                    SmallLabel("정해 두면 이번 달 지출이 얼마 남았는지 보여 줘요. 고정 지출·옮김은 빼고 실제 지출만 세요.")
                    Spacer(Modifier.height(8.dp))
                    if (!editBudget) {
                        PrimaryButton(previousOverall?.let { "지난달처럼 ${MoneyFormat.format(it.amount)}로 정하기" } ?: "예산 정하기", {
                            if (previousOverall != null) vm.saveBudget(Budget(basis = period.basis, periodStart = period.start, periodEndExclusive = period.endExclusive,
                                categoryId = null, amount = previousOverall.amount))
                            else { editBudget = true; budgetText = "" }
                        })
                        if (previousOverall != null) TextAction("다른 금액으로", { editBudget = true; budgetText = "" }, color = c.textSecondary)
                    }
                } else {
                    val left = overall.amount - spent
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { editBudget = true; budgetText = overall.amount.toString() }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text("이번 달 ${MoneyFormat.format(overall.amount)}", style = LooinType.bodyLg.copy(fontWeight = FontWeight.Bold), color = c.text,
                            modifier = Modifier.weight(1f))
                        SmallLabel(if (left >= 0) "남은 ${MoneyFormat.format(left)}" else "${MoneyFormat.format(-left)} 넘음", color = if (left >= 0) c.textSecondary else c.danger)
                    }
                    Spacer(Modifier.height(6.dp))
                    HBar(if (overall.amount <= 0) 0f else spent.toFloat() / overall.amount, if (left < 0) c.danger else c.accent)
                    Spacer(Modifier.height(6.dp))
                    val f = AvailableFundsCalculator.untilPayday(data.accounts, txs, state.today, state.settings.paydayDay,
                        basis = ThemePrefs.dailyBasis, includeDaily = true)
                    val atEnd = left - f.dailyAverage * f.days
                    SmallLabel("사용 ${MoneyFormat.format(spent)} · 고정 지출·옮김은 빼고 실제 지출만 세요" +
                        if (f.dailyAverage > 0) " · 평소 속도면 월급 전날 약 ${MoneyFormat.format(atEnd)} ${if (atEnd >= 0) "남아요" else "넘어요"}" else "")
                }
                if (editBudget) {
                    Spacer(Modifier.height(8.dp))
                    AmountField(budgetText, { budgetText = it }, "이번 달 생활비 예산")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val amount = MoneyFormat.parse(budgetText)
                        ChipPill("저장", true, {
                            val a = amount ?: return@ChipPill
                            if (a <= 0L) overall?.let { vm.deleteBudget(it.id) }
                            else vm.saveBudget((overall ?: Budget(basis = period.basis, periodStart = period.start, periodEndExclusive = period.endExclusive,
                                categoryId = null, amount = 0)).copy(amount = a))
                            editBudget = false
                        }, enabled = amount != null)
                        ChipPill("취소", false, { editBudget = false })
                        if (overall != null) ChipPill("예산 지우기", false, { vm.deleteBudget(overall.id); editBudget = false })
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}
