package com.looin.finance.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.looin.finance.core.calc.AvailableFundsCalculator
import com.looin.finance.core.calc.BalanceCalculator
import com.looin.finance.core.model.AccountRole
import com.looin.finance.core.model.Transaction
import com.looin.finance.core.model.TransactionType
import com.looin.finance.core.money.MoneyFormat
import com.looin.finance.ui.MainViewModel
import com.looin.finance.ui.UiState
import com.looin.finance.ui.components.AmountText
import com.looin.finance.ui.components.AppIcons
import com.looin.finance.ui.components.BreakdownSheet
import com.looin.finance.ui.components.Card
import com.looin.finance.ui.components.DateField
import com.looin.finance.ui.components.FieldGroup
import com.looin.finance.ui.components.GUTTER
import com.looin.finance.ui.components.PrimaryButton
import com.looin.finance.ui.components.Section
import com.looin.finance.ui.components.SmallLabel
import com.looin.finance.ui.components.TextAction
import com.looin.finance.ui.components.korean
import com.looin.finance.ui.components.liveRates
import com.looin.finance.ui.platform.LocalAppInfo
import com.looin.finance.ui.platform.LocalFileActions
import com.looin.finance.ui.theme.Looin
import com.looin.finance.ui.theme.LooinType
import com.looin.finance.ui.theme.ThemePrefs
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import kotlinx.datetime.plus

/** 월급까지 나갈 돈 한 줄: 고정 지출이면 규칙 단위로 묶고, 한 번만 나갈 돈은 하나씩. */
private data class Outgoing(val title: String, val sub: String, val amount: Long, val firstDate: LocalDate, val ruleId: Long?, val tx: Transaction?, val isMove: Boolean,
                            /** 오늘까지 처리할 예정(직접 넣는 적금 등): 한 번에 완료 처리. */
                            val due: List<Transaction> = emptyList())

/**
 * 홈(리뉴얼): "지금 쓸 수 있는 돈 → 월급 전날 예상" 흐름 하나만 보여 준다.
 *  - 쓸 돈 = 계좌 묶음이 "쓸 돈"인 통장 잔액 합
 *  - 월급 전날 예상 = 쓸 돈 − 월급 전까지 나갈 돈(예정 지출·옮김) − (설정 시) 평소 생활비 예상
 *  - 아래 목록에서 나갈 돈을 고치거나 미뤄서 조절한다
 */
@Composable
fun HomeScreen(
    state: UiState,
    vm: MainViewModel,
    padding: PaddingValues,
    onOpenTx: (Transaction) -> Unit,
    /** 새 거래(유형, 예정 여부). */
    onAddTx: (TransactionType?, Boolean) -> Unit,
    onAddAccount: () -> Unit,
    /** 고정 지출 편집(null 이면 새로). */
    onOpenRule: (Long?) -> Unit,
    onFreshStart: () -> Unit,
    onImport: () -> Unit = {},
) {
    val c = Looin.colors
    val data = state.data
    val txs = data.transactions
    val files = LocalFileActions.current
    val appInfo = LocalAppInfo.current
    var showPayday by remember { mutableStateOf(false) }
    var showFree by remember { mutableStateOf(false) }
    val contentPadding = PaddingValues(start = GUTTER, end = GUTTER, top = padding.calculateTopPadding() + 4.dp, bottom = padding.calculateBottomPadding() + 32.dp)

    if (data.loaded && data.accounts.isEmpty()) {
        // 처음 설치(계좌 없음)는 이미 새 구조라 "새로 시작하기" 안내가 필요 없다
        androidx.compose.runtime.LaunchedEffect(Unit) { if (!ThemePrefs.renewalDone) ThemePrefs.markRenewalDone() }
        LazyColumn(contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Card {
                    Text("지금 가진 돈에서 시작해요", style = LooinType.monthTitle, color = c.text)
                    Spacer(Modifier.height(8.dp))
                    Text("실제로 돈을 쓰는 통장과 지금 잔액을 등록하면, 월급 전날까지 얼마가 남을지 미리 보여 드려요.", style = LooinType.bodyLg, color = c.textSecondary)
                    Spacer(Modifier.height(16.dp))
                    PrimaryButton("쓸 돈 통장 추가", onAddAccount, strong = true)
                    Spacer(Modifier.height(8.dp))
                    SmallLabel("비상금·주머니·적금은 계좌 탭에서 '따로 둔 돈'·'저축'으로 추가하세요.")
                }
            }
        }
        return
    }

    val spend = data.accounts.filter { it.includeInAvailable && !it.archived }
    val spendIds = spend.map { it.id }.toSet()
    val live = liveRates()
    val cash = spend.sumOf { BalanceCalculator.actualBalance(it, txs) }
    val asideTotal = data.accounts.filter { !it.archived && !it.includeInAvailable && !it.type.isLiability }
        .sumOf { BalanceCalculator.valuationKrw(it, BalanceCalculator.actualBalance(it, txs), txs, live) ?: 0 }
    val regularPayday = AvailableFundsCalculator.nextRegularPayday(state.today, state.settings.paydayDay)
    val paydayAnswer = ThemePrefs.paydayAnswers[regularPayday.toEpochDays().toLong()]?.let { LocalDate.fromEpochDays(it) }
    val forecast = AvailableFundsCalculator.untilPayday(data.accounts, txs, state.today, state.settings.paydayDay, data.goalStatuses,
        basis = ThemePrefs.dailyBasis, includeDaily = ThemePrefs.includeDailyEstimate, paydayOverride = paydayAnswer)
    // 여윳돈: 지금 쓸 수 있는 돈 − 월급 전까지 나갈 돈(고정 지출·예정) − 저축 목표. 평소 생활비 예상은 따로(속도 비교)
    val free = AvailableFundsCalculator.untilPayday(data.accounts, txs, state.today, state.settings.paydayDay, data.goalStatuses,
        includeDaily = false, paydayOverride = paydayAnswer).amount
    val days = forecast.days.coerceAtLeast(1)
    val perDay = if (free > 0) free / days / 100 * 100 else 0L
    val todaySpent = txs.filter { it.isCompleted && it.type == TransactionType.EXPENSE && it.effectiveDate == state.today && it.fromAccountId in
        data.accounts.filter { a -> a.includeInAvailable }.map { a -> a.id } }.sumOf { it.amount }
    val payday = forecast.nextPayday
    val lastDay = LocalDate.fromEpochDays(payday.toEpochDays() - 1)

    // 월급 전까지 나갈 돈: 쓸 돈 통장에서 나가는 예정 지출, 쓸 돈 밖으로 옮기는 예정 이체(지난 미처리 포함)
    val planned = txs.filter {
        it.isPlanned && it.date < payday && it.fromAccountId in spendIds &&
            (it.type == TransactionType.EXPENSE || (it.type == TransactionType.TRANSFER && it.toAccountId !in spendIds))
    }
    val outgoing = buildList {
        planned.filter { it.recurringId != null }.groupBy { it.recurringId }.forEach { (rid, list) ->
            val rule = data.rules.firstOrNull { it.id == rid }
            val first = list.minBy { it.date }
            val isMove = first.type == TransactionType.TRANSFER
            add(Outgoing(rule?.name ?: first.memo.ifBlank { data.categoryName(first.categoryId) },
                (rule?.scheduleLabel ?: "고정") + (if (list.size > 1) " × ${list.size}회" else " · ${first.date.korean()}") + if (isMove) " · 옮김" else "",
                list.sumOf { it.amount }, first.date, rid, null, isMove, due = list.filter { it.date <= state.today }))
        }
        planned.filter { it.recurringId == null }.forEach { t ->
            val isMove = t.type == TransactionType.TRANSFER
            add(Outgoing(if (isMove) "${data.accountName(t.toAccountId)}(으)로 옮김" else t.memo.ifBlank { data.categoryName(t.categoryId) },
                t.date.korean() + (if (t.date < state.today) " · 날짜 지남" else "") + if (isMove) " · 옮김" else " · 예정", t.amount, t.date, null, t, isMove))
        }
    }.sortedBy { it.firstDate }
    val outgoingTotal = outgoing.sumOf { it.amount }
    val goalsReserved = cash - outgoingTotal - free

    // 하루하루 예상 잔고(그래프): 지금 − 저축 목표 − 그날까지 나갈 돈 − 평소 생활비(고르게)
    val savings = cash - forecast.amount - planned.sumOf { it.amount } - forecast.estimatedSpending
    val path = (0 until forecast.days.coerceAtLeast(1)).map { i ->
        val day = LocalDate.fromEpochDays(state.today.toEpochDays() + i)
        cash - savings - planned.filter { maxOf(it.date, state.today) <= day }.sumOf { it.amount } -
            forecast.estimatedSpending * (i + 1) / forecast.days.coerceAtLeast(1)
    }
    val biggestAside = data.accounts.filter { !it.archived && it.role == AccountRole.ASIDE && it.currency == com.looin.finance.core.model.KRW }
        .maxByOrNull { BalanceCalculator.actualBalance(it, txs) }?.takeIf { BalanceCalculator.actualBalance(it, txs) > 0 }

    LazyColumn(contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!ThemePrefs.renewalDone && txs.isNotEmpty()) item {
            Card {
                Text("새 페즈뱅크로 새로 시작해요", style = LooinType.sheetTitle, color = c.text)
                Spacer(Modifier.height(6.dp))
                SmallLabel("지금 계좌와 잔액만 가져오고, 거래 내역·예산·고정 지출은 지운 뒤 새 구조(쓸 돈·따로 둔 돈·저축)로 시작해요.", color = c.textSecondary)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton("새로 시작하기", onFreshStart, Modifier.weight(1f), strong = true)
                    PrimaryButton("지금은 그대로", { ThemePrefs.markRenewalDone() }, Modifier.weight(1f))
                }
            }
        }
        if (regularPayday.toEpochDays() - state.today.toEpochDays() in 0..3 && paydayAnswer == null) item { PaydayQuestion(regularPayday, state.today) }
        item {
            Card {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("이번 달 ${state.currentPeriod.rangeLabel}", style = LooinType.body.copy(fontWeight = FontWeight.SemiBold), color = c.textSecondary,
                        modifier = Modifier.weight(1f))
                    Box(Modifier.clip(RoundedCornerShape(8.dp)).background(c.primarySoft).padding(horizontal = 8.dp, vertical = 3.dp)) {
                        Text("월급까지 ${forecast.days}일", style = LooinType.helper.copy(fontWeight = FontWeight.Bold), color = c.primary)
                    }
                }
                Spacer(Modifier.height(14.dp))
                // 메인: 여윳돈(월급 전날까지)과 하루에 쓸 수 있는 돈
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { showFree = true }
                    .semantics(mergeDescendants = true) { contentDescription = "여윳돈 ${MoneyFormat.format(free)}, 계산 근거 보기" }) {
                    SmallLabel("여윳돈 · ${lastDay.month.number}월 ${lastDay.day}일(월급 전날)까지 ⓘ")
                    AmountText(free, style = LooinType.bigAmount, color = if (free < 0) c.danger else c.text)
                }
                if (free >= 0) Text("하루 ${MoneyFormat.format(perDay)}씩 쓸 수 있어요", style = LooinType.bodyLg.copy(fontWeight = FontWeight.SemiBold), color = c.primary)
                else Text("${MoneyFormat.format(-free)} 모자라요", style = LooinType.bodyLg.copy(fontWeight = FontWeight.SemiBold), color = c.danger)
                if (todaySpent > 0) SmallLabel("오늘 ${MoneyFormat.format(todaySpent)} 썼어요" +
                    if (perDay in 1 until todaySpent) " · 하루 몫보다 ${MoneyFormat.format(todaySpent - perDay)} 더 썼어요" else "",
                    color = if (perDay in 1 until todaySpent) c.danger else c.textSecondary)
                Spacer(Modifier.height(12.dp))
                // 계산 줄: 지금 쓸 수 있는 돈 − 나갈 돈 = 여윳돈
                CalcRow("지금 쓸 수 있는 돈", cash, if (spend.isEmpty()) "쓸 돈 통장이 없어요. 계좌 탭에서 실제로 쓰는 통장을 '쓸 돈'으로 정해 주세요."
                    else spend.joinToString { it.name } + if (asideTotal > 0) " · 따로 둔 돈·저축 ${MoneyFormat.format(asideTotal)}은 빼고" else "")
                CalcRow("월급까지 나갈 돈", -outgoingTotal, "고정 지출·예정 ${outgoing.size}건 · 아래 목록")
                if (goalsReserved > 0) CalcRow("저축 목표", -goalsReserved, null)
                // 평소 속도와 비교(설정에서 끌 수 있음)
                if (forecast.includeDaily && forecast.dailyAverage > 0) {
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { showPayday = true }.padding(vertical = 4.dp)) {
                        SmallLabel("평소처럼 하루 ${MoneyFormat.format(forecast.dailyAverage)}씩 쓰면 월급 전날 ", color = c.textSecondary)
                        SmallLabel(MoneyFormat.format(forecast.amount), color = if (forecast.amount < 0) c.danger else c.text, weight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(10.dp))
                FlowGraph(path, Modifier.fillMaxWidth().height(72.dp))
                Row(Modifier.fillMaxWidth()) {
                    SmallLabel("오늘", modifier = Modifier.weight(1f))
                    if (forecast.days > 4) {
                        val mid = LocalDate.fromEpochDays(state.today.toEpochDays() + forecast.days / 2)
                        SmallLabel("${mid.month.number}.${mid.day}", modifier = Modifier.weight(1f))
                    }
                    SmallLabel("${lastDay.month.number}.${lastDay.day}")
                }
                if (free < 0) {
                    Spacer(Modifier.height(10.dp))
                    Text("이대로면 월급 전날 ${MoneyFormat.format(-free)} 모자라요.\n아래 나갈 돈을 줄이거나" +
                        (biggestAside?.let { ", ${it.name}에서 옮겨 오세요." } ?: " 쓸 돈 통장에 돈을 넣어 주세요."),
                        style = LooinType.body, color = c.danger,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.danger.copy(alpha = 0.08f)).padding(12.dp))
                }
            }
        }
        item {
            Section("월급까지 나갈 돈", dot = c.planned, trailing = { SmallLabel(MoneyFormat.format(outgoingTotal)) }) {
                if (outgoing.isEmpty()) SmallLabel("월급 전까지 나갈 돈이 없어요. 고정 지출이나 예정 지출을 추가해 보세요.")
                outgoing.forEach { o ->
                    OutRow(if (o.isMove) AppIcons.Transfer else AppIcons.Expense, if (o.isMove) c.transfer else c.expense, o.title, o.sub, o.amount,
                        // 직접 넣는 적금처럼 오늘(또는 지난) 몫이 남았으면 한 번에 완료
                        action = o.due.takeIf { it.isNotEmpty() }?.let { due ->
                            (if (due.size == 1) "${if (o.isMove) "넣었어요" else "냈어요"}" else "${due.size}번 ${if (o.isMove) "넣었어요" else "냈어요"}") to {
                                due.forEach { t -> vm.completeTransaction(t.id, t.date, null) }
                            }
                        }) {
                        if (o.ruleId != null) onOpenRule(o.ruleId) else o.tx?.let(onOpenTx)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextAction("+ 예정 지출", { onAddTx(TransactionType.EXPENSE, true) }, color = c.textSecondary)
                    TextAction("+ 고정 지출", { onOpenRule(null) }, color = c.textSecondary)
                }
                SmallLabel("항목을 누르면 날짜 미루기 · 금액 바꾸기 · 빼기를 할 수 있어요.")
                Spacer(Modifier.height(4.dp))
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton("+ 기록", { onAddTx(null, false) }, strong = true)
                if (com.looin.finance.ui.platform.LocalScreenTextReader.current.supported && data.accounts.isNotEmpty())
                    PrimaryButton("은행 앱 스크린샷으로 가져오기", onImport)
            }
        }
        BackupReminder.message(txs, state.today, ThemePrefs.lastBackupDay, ThemePrefs.backupSnoozeUntil)?.let { msg ->
            item {
                Card {
                    Text(msg, style = LooinType.body.copy(fontWeight = FontWeight.Bold), color = c.text)
                    SmallLabel("데이터는 이 기기에만 있어요. 백업 파일을 만들어 안전한 곳에 두세요.")
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryButton("지금 백업", {
                            files.saveText("looin-backup-${state.today}.json") { write -> vm.exportBackup("${appInfo.versionName} (${appInfo.platform.label})", write) }
                        }, Modifier.weight(1f), strong = true)
                        PrimaryButton("${BackupReminder.SNOOZE_DAYS}일 뒤에", {
                            ThemePrefs.snoozeBackup(state.today.toEpochDays() + BackupReminder.SNOOZE_DAYS)
                        }, Modifier.weight(1f))
                    }
                }
            }
        }
    }
    if (showPayday) BreakdownSheet(forecast.breakdown) { showPayday = false }
    if (showFree) BreakdownSheet(AvailableFundsCalculator.untilPayday(data.accounts, txs, state.today, state.settings.paydayDay, data.goalStatuses,
        includeDaily = false, paydayOverride = paydayAnswer).breakdown.copy(title = "여윳돈")) { showFree = false }
}

@Composable
private fun OutRow(icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color, title: String, sub: String, amount: Long,
                   action: Pair<String, () -> Unit>? = null, onClick: () -> Unit) {
    val c = Looin.colors
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(vertical = 8.dp)
        .semantics(mergeDescendants = true) { contentDescription = "$title ${MoneyFormat.format(amount)}" },
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(34.dp).clip(CircleShape).background(color.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = color, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = LooinType.bodyLg.copy(fontWeight = FontWeight.SemiBold), color = c.text, maxLines = 1)
            SmallLabel(sub)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text("−${MoneyFormat.format(amount)}", style = LooinType.body.copy(fontWeight = FontWeight.Bold), color = c.text)
            action?.let { (label, run) -> Spacer(Modifier.height(4.dp)); com.looin.finance.ui.components.ChipPill("✓ $label", false, run) }
        }
    }
}

/** 오늘부터 월급 전날까지 예상 잔고 선. 0원 아래로 내려가면 0원 점선과 빨간 끝점. */
@Composable
private fun FlowGraph(values: List<Long>, modifier: Modifier) {
    val c = Looin.colors
    val line = c.primary
    val danger = c.danger
    val zero = c.danger.copy(alpha = 0.35f)
    Canvas(modifier) {
        if (values.isEmpty()) return@Canvas
        val max = maxOf(values.max(), 0L).toFloat()
        val min = minOf(values.min(), 0L).toFloat()
        val span = (max - min).takeIf { it > 0f } ?: 1f
        val pad = 6f
        fun y(v: Long) = pad + (size.height - 2 * pad) * (1f - (v - min) / span)
        fun x(i: Int) = if (values.size == 1) size.width / 2 else size.width * i / (values.size - 1)
        if (min < 0f) drawLine(zero, Offset(0f, y(0)), Offset(size.width, y(0)), strokeWidth = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)))
        val p = Path().apply { values.forEachIndexed { i, v -> if (i == 0) moveTo(x(i), y(v)) else lineTo(x(i), y(v)) } }
        drawPath(p, line, style = Stroke(width = 5f, cap = StrokeCap.Round))
        drawCircle(line, 7f, Offset(x(0), y(values.first())))
        drawCircle(if (values.last() < 0) danger else line, 7f, Offset(x(values.size - 1), y(values.last())))
    }
}

/** 월급날 확인 카드: 설정 급여일 그대로 들어오는지, 다른 날인지(이번 월급에만 적용). */
@Composable
private fun PaydayQuestion(regular: LocalDate, today: LocalDate) {
    val c = Looin.colors
    var other by remember { mutableStateOf(false) }
    var picked by remember(regular) { mutableStateOf(maxOf(today.plus(kotlinx.datetime.DatePeriod(days = 1)), LocalDate.fromEpochDays(regular.toEpochDays() - 1))) }
    Card {
        Text("월급날 확인", style = LooinType.sheetTitle, color = c.text)
        Spacer(Modifier.height(8.dp))
        Text("이번 월급이 ${regular.korean()}에 들어오나요?", style = LooinType.body, color = c.text)
        SmallLabel("주말·휴일이라 앞당겨 들어오면 '다른 날'을 골라 주세요. 이번 월급에만 쓰고 한 달 시작일은 그대로예요.")
        Spacer(Modifier.height(10.dp))
        if (!other) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton("네, 그날이에요", { ThemePrefs.answerPayday(regular.toEpochDays().toLong(), regular.toEpochDays().toLong()) }, Modifier.weight(1f), strong = true)
            PrimaryButton("다른 날이에요", { other = true }, Modifier.weight(1f))
        } else {
            FieldGroup { DateField("이번 월급이 들어오는 날", picked, { picked = it }) }
            Spacer(Modifier.height(8.dp))
            val ok = picked > today
            if (!ok) SmallLabel("오늘 이후 날짜를 골라 주세요.", color = c.danger)
            PrimaryButton("이 날로 계산하기", { ThemePrefs.answerPayday(regular.toEpochDays().toLong(), picked.toEpochDays().toLong()) }, enabled = ok, strong = true)
        }
    }
}

/** 금액 표시(원). 여러 화면에서 쓴다. */
fun fmt(v: Long) = MoneyFormat.format(v)

/** 여윳돈 계산 줄: 이름(+설명) · 금액(부호). */
@Composable
private fun CalcRow(label: String, amount: Long, sub: String?) {
    val c = Looin.colors
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = LooinType.body, color = c.text)
            if (sub != null) SmallLabel(sub)
        }
        AmountText(amount, style = LooinType.body.copy(fontWeight = FontWeight.SemiBold), color = if (amount < 0) c.textSecondary else c.text)
    }
}
