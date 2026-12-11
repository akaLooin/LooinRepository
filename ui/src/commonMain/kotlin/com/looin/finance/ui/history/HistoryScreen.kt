package com.looin.finance.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.looin.finance.core.model.Transaction
import com.looin.finance.core.model.TransactionType
import com.looin.finance.core.money.MoneyFormat
import com.looin.finance.core.money.krwAmount
import com.looin.finance.core.period.PeriodCalculator
import com.looin.finance.core.renewal.HistoryFold
import com.looin.finance.ui.MainViewModel
import com.looin.finance.ui.UiState
import com.looin.finance.ui.calendar.CalendarScreen
import com.looin.finance.ui.components.Card
import com.looin.finance.ui.components.ChipPill
import com.looin.finance.ui.components.EmptyHint
import com.looin.finance.ui.components.GUTTER
import com.looin.finance.ui.components.SmallLabel
import com.looin.finance.ui.components.TextAction
import com.looin.finance.ui.components.TransactionRow
import com.looin.finance.ui.components.korean
import com.looin.finance.ui.theme.Looin
import com.looin.finance.ui.theme.LooinType
import kotlinx.datetime.LocalDate

private enum class Filter(val label: String) { ALL("전체"), EXPENSE("지출"), INCOME("수입"), MOVE("옮김") }

/**
 * 내역(리뉴얼): 월급 기간 단위 목록. 수입·지출·옮김 합계, 유형 거르기, 합하면 0원인 움직임은 한 줄로 접기.
 * 처음에는 달력으로 보이고, 전체·지출·수입·옮김을 누르면 목록으로 본다.
 */
@Composable
fun HistoryScreen(
    state: UiState,
    vm: MainViewModel,
    padding: PaddingValues,
    onOpenTx: (Transaction) -> Unit,
    selectedDays: Long,
    onSelectDays: (Long) -> Unit,
    onAddTx: (LocalDate) -> Unit,
) {
    val c = Looin.colors
    val data = state.data
    var offset by rememberSaveable { mutableStateOf(0) }
    var filter by rememberSaveable { mutableStateOf(Filter.ALL) }
    // 처음엔 달력(사용자 요청), 전체·지출·수입·옮김을 누르면 목록
    var calendar by rememberSaveable { mutableStateOf(true) }
    val expanded = remember { mutableStateListOf<Long>() }
    val payday = state.settings.paydayDay
    val period = remember(offset, payday, state.today, state.settings.primaryBasis) {
        var p = state.currentPeriod
        repeat(kotlin.math.abs(offset)) { p = if (offset > 0) PeriodCalculator.next(p, payday) else PeriodCalculator.previous(p, payday) }
        p
    }

    Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = GUTTER, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ChipPill("달력", calendar, { calendar = true })
            Filter.entries.forEach { f -> ChipPill(f.label, !calendar && filter == f, { filter = f; calendar = false }) }
        }
        if (calendar) {
            Box(Modifier.weight(1f)) {
                CalendarScreen(state, vm, PaddingValues(bottom = padding.calculateBottomPadding()), onOpenTx, onAddTx, selectedDays, onSelectDays)
            }
            return@Column
        }
        // 내역은 실제로 있었던 일: 앞으로의 예정(고정 지출 등)은 홈·계획에서 보고, 여기에는 지난 미처리 예정만
        val inPeriod = data.transactions.filter { it.effectiveDate in period && (!it.isPlanned || it.date <= state.today) }
        val done = inPeriod.filter { it.isCompleted }
        val income = done.filter { it.type == TransactionType.INCOME }.sumOf { it.krwAmount() ?: 0 }
        val expense = done.filter { it.type == TransactionType.EXPENSE }.sumOf { it.krwAmount() ?: 0 }
        val moved = done.filter { it.type == TransactionType.TRANSFER }.sumOf { it.krwAmount() ?: 0 }
        val shown = inPeriod.filter {
            when (filter) {
                Filter.ALL -> true
                Filter.EXPENSE -> it.type == TransactionType.EXPENSE
                Filter.INCOME -> it.type == TransactionType.INCOME
                Filter.MOVE -> it.type == TransactionType.TRANSFER
            }
        }
        val days = shown.groupBy { it.effectiveDate }.toList().sortedByDescending { it.first }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = GUTTER, end = GUTTER, top = 6.dp, bottom = padding.calculateBottomPadding() + 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Card {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextAction("‹", { offset-- })
                        Text(period.rangeLabel, style = LooinType.sheetTitle, color = c.text, modifier = Modifier.weight(1f),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        TextAction("›", { offset++ })
                    }
                    if (offset != 0) TextAction("이번 달로", { offset = 0 }, color = c.textSecondary)
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth()) {
                        Total("수입", income, c.income, Modifier.weight(1f))
                        Total("지출", expense, c.expense, Modifier.weight(1f))
                        Total("옮김", moved, c.textSecondary, Modifier.weight(1f))
                    }
                }
            }
            if (days.isEmpty()) item { EmptyHint("이 기간 기록이 없어요.") }
            days.forEach { (date, list) ->
                item(key = date.toEpochDays()) {
                    Card(padding = 14.dp) {
                        SmallLabel(date.korean(), weight = FontWeight.SemiBold)
                        val ordered = list.sortedWith(compareByDescending<Transaction> { it.createdAt }.thenByDescending { it.id })
                        val entries = if (filter == Filter.ALL) HistoryFold.fold(ordered, data.accountById) else ordered.map { HistoryFold.Entry.One(it) }
                        entries.forEach { e ->
                            when (e) {
                                is HistoryFold.Entry.One -> TransactionRow(e.tx, data, onClick = { onOpenTx(e.tx) })
                                is HistoryFold.Entry.Folded -> {
                                    val key = e.first.id
                                    val open = key in expanded
                                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(10.dp)).background(c.surfaceInput)
                                        .clickable { if (open) expanded.remove(key) else expanded.add(key) }.padding(horizontal = 10.dp, vertical = 8.dp)
                                        .semantics(mergeDescendants = true) { contentDescription = "${e.label}, 합계 0원, ${if (open) "접기" else "펼치기"}" },
                                        verticalAlignment = Alignment.CenterVertically) {
                                        Text(e.label, style = LooinType.body, color = c.textSecondary, modifier = Modifier.weight(1f))
                                        Text(if (open) "0원 ⌃" else "0원 ›", style = LooinType.body, color = c.textMuted)
                                    }
                                    if (open) e.txs.forEach { t -> TransactionRow(t, data, onClick = { onOpenTx(t) }) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Total(label: String, amount: Long, color: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Column(modifier) {
        SmallLabel(label)
        Text(MoneyFormat.number(amount), style = LooinType.bodyLg.copy(fontWeight = FontWeight.Bold), color = color)
    }
}
