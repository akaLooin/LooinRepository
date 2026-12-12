package com.looin.finance.ui.importer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.looin.finance.core.calc.BalanceCalculator
import com.looin.finance.core.model.Account
import com.looin.finance.core.model.CategoryKind
import com.looin.finance.core.money.MoneyFormat
import com.looin.finance.core.statement.BalanceScreenParser
import com.looin.finance.core.statement.OcrPage
import com.looin.finance.core.statement.StatementImport
import com.looin.finance.core.statement.StatementImport.Kind
import com.looin.finance.core.statement.StatementParser
import com.looin.finance.ui.MainViewModel
import com.looin.finance.ui.UiState
import com.looin.finance.ui.components.AmountField
import com.looin.finance.ui.components.ChipPill
import com.looin.finance.ui.components.GUTTER
import com.looin.finance.ui.components.PrimaryButton
import com.looin.finance.ui.components.ScreenHeader
import com.looin.finance.ui.components.SmallLabel
import com.looin.finance.ui.platform.LocalScreenTextReader
import com.looin.finance.ui.theme.Looin
import com.looin.finance.ui.theme.LooinType
import com.looin.finance.ui.theme.ThemePrefs

/** 사용자가 고친 처리(행 번호별). */
private data class Edit(val kind: Kind, val target: Long?, val amount: Long, val remember: Boolean = false)

/**
 * 거래내역 스크린샷 가져오기: 고르기 → 읽은 거래와 제안(지출·수입·옮김·예정 완료·건너뛰기) 확인·수정 → 한꺼번에 저장.
 * 저장 뒤 은행 화면의 마지막 잔액과 앱 잔액을 비교해, 다르면 잔액 맞추기를 권한다(막지 않음).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatementImportScreen(state: UiState, vm: MainViewModel, onBack: () -> Unit, initialPages: List<OcrPage> = emptyList()) {
    val c = Looin.colors
    val data = state.data
    if (!data.loaded) return
    val reader = LocalScreenTextReader.current
    var pages by remember { mutableStateOf(initialPages) }
    var error by remember { mutableStateOf<String?>(null) }
    val accounts = data.accounts.filter { !it.archived }
    var accountId by remember {
        mutableStateOf(ThemePrefs.importAccount?.takeIf { id -> accounts.any { it.id == id } }
            ?: accounts.firstOrNull { it.includeInAvailable }?.id ?: accounts.firstOrNull()?.id)
    }
    val rows = remember(pages) { StatementParser.parse(pages, state.today) }
    val proposals = remember(rows, accountId, data) {
        accountId?.let { StatementImport.propose(rows, it, data.accounts, data.categories, data.transactions, ThemePrefs.importLearned) }.orEmpty()
    }
    val edits = remember(rows, accountId) { mutableStateMapOf<Int, Edit>() }
    var open by remember(rows) { mutableStateOf<Int?>(null) }
    var saved by remember { mutableStateOf<Pair<Long, Long>?>(null) } // (계좌, 은행 화면 잔액)

    fun decision(i: Int): StatementImport.Decision {
        val p = proposals[i]
        val e = edits[i]
        return StatementImport.Decision(p.row, e?.kind ?: p.kind, e?.target ?: if (e != null) null else p.target, e?.amount ?: kotlin.math.abs(p.row.amount))
    }
    val toSave = proposals.indices.map { decision(it) }.filter { it.kind != Kind.SKIP }

    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding().navigationBarsPadding().imePadding()) {
        ScreenHeader("스크린샷으로 가져오기", onBack)
        LazyColumn(Modifier.weight(1f).padding(horizontal = GUTTER), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallLabel("은행 앱의 거래내역 화면을 캡처해서 골라 주세요(토스뱅크·카카오뱅크). 여러 장이면 겹치는 거래는 하나로 합쳐요. 글자는 휴대폰 안에서만 읽고, 사진은 저장하지 않아요.",
                        color = c.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChipPill(if (pages.isEmpty()) "스크린샷 고르기" else "다른 스크린샷 고르기", pages.isEmpty(), {
                            reader.pick { p, err -> error = err; if (p.isNotEmpty()) { pages = p; saved = null } }
                        }, enabled = reader.supported)
                        if (pages.isNotEmpty()) CopyDump(pages)
                    }
                    if (!reader.supported) SmallLabel("이 기기에서는 스크린샷 읽기를 쓸 수 없어요(Android 전용).", color = c.danger)
                    error?.let { SmallLabel(it, color = c.danger) }
                }
            }
            if (pages.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("어느 계좌의 내역인가요?", style = LooinType.body.copy(fontWeight = FontWeight.Bold), color = c.text)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            accounts.forEach { a -> ChipPill(a.name, a.id == accountId, { accountId = a.id }) }
                        }
                        SmallLabel(if (rows.isEmpty()) "거래를 찾지 못했어요. 거래내역 화면(날짜·시각·금액이 보이는 화면)인지 확인해 주세요. 맞는데도 안 되면 '읽은 글자 복사'를 눌러 Claude에게 붙여 넣어 주세요."
                        else "${rows.size}건을 읽었어요 · 기록할 것 ${toSave.size}건. 항목을 누르면 바꿀 수 있어요.",
                            color = if (rows.isEmpty()) c.danger else c.textSecondary)
                        if (rows.any { it.mismatch }) SmallLabel("⚠ 표시는 잔액으로 맞춰 보니 숫자가 어긋난 거래예요. 금액을 확인해 주세요.", color = c.danger)
                    }
                }
            }
            itemsIndexed(proposals) { i, p ->
                val d = decision(i)
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.card).clickable { open = if (open == i) null else i }.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text((if (p.row.mismatch) "⚠ " else "") + p.row.name, style = LooinType.body, color = if (d.kind == Kind.SKIP) c.textMuted else c.text)
                            SmallLabel(listOfNotNull(p.row.date?.let { "${it.month.ordinal + 1}/${it.day}" }, p.row.time).joinToString(" "))
                        }
                        Text((if (p.row.amount < 0) "-" else "+") + MoneyFormat.format(d.amount), style = LooinType.body.copy(fontWeight = FontWeight.SemiBold),
                            color = if (d.kind == Kind.SKIP) c.textMuted else if (p.row.amount < 0) c.text else c.income)
                    }
                    SmallLabel("→ " + label(d, data.accounts, data.categories, data.transactions) + if (edits[i] == null) " · ${p.reason}" else "",
                        color = if (d.kind == Kind.SKIP) c.textMuted else c.primary)
                    if (open == i) Editor(p, d, accounts.filter { it.id != accountId }, data, remember = edits[i]?.remember ?: false) { edits[i] = it }
                }
            }
            saved?.let { (accId, bankBal) ->
                val acc = data.accounts.firstOrNull { it.id == accId }
                if (acc != null) item {
                    val appBal = BalanceCalculator.balanceOn(acc, data.transactions, state.today, state.today)
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.card).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (appBal == bankBal) Text("✓ 앱 잔액이 은행 화면(${MoneyFormat.format(bankBal)})과 같아요", style = LooinType.body, color = c.text)
                        else {
                            Text("은행 화면 잔액 ${MoneyFormat.format(bankBal)} · 앱 ${MoneyFormat.format(appBal)}", style = LooinType.body, color = c.text)
                            SmallLabel("스크린샷 뒤에 생긴 거래가 있으면 다를 수 있어요. 지금 은행 잔액이 화면과 같다면 맞춰 주세요.")
                            ChipPill("${MoneyFormat.format(bankBal)}으로 맞추기", false, { vm.adjustBalance(accId, bankBal, state.today, "잔액 맞추기 · 스크린샷"); saved = null })
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
        if (pages.isNotEmpty() && saved == null) {
            PrimaryButton(if (toSave.isEmpty()) "기록할 거래가 없어요" else "${toSave.size}건 기록하기", {
                val acc = accountId ?: return@PrimaryButton
                val learn = edits.filter { it.value.remember }.mapKeys { StatementImport.key(proposals[it.key].row.name) }
                    .mapValues { StatementImport.Learned(it.value.kind, it.value.target) }
                val bankBal = rows.firstOrNull { it.balance != null }?.balance
                vm.importStatement(acc, toSave) {
                    if (learn.isNotEmpty()) ThemePrefs.learnImport(learn)
                    ThemePrefs.chooseImportAccount(acc)
                    edits.clear()
                    pages = emptyList()
                    saved = bankBal?.let { acc to it }
                    if (bankBal == null) onBack()
                }
            }, Modifier.padding(horizontal = GUTTER, vertical = 12.dp), enabled = toSave.isNotEmpty() && accountId != null, strong = true)
        } else if (saved != null) {
            PrimaryButton("다 했어요", onBack, Modifier.padding(horizontal = GUTTER, vertical = 12.dp))
        }
    }
}

private fun label(d: StatementImport.Decision, accounts: List<Account>, cats: List<com.looin.finance.core.model.Category>, txs: List<com.looin.finance.core.model.Transaction>): String {
    fun acc(id: Long?) = accounts.firstOrNull { it.id == id }?.name ?: "계좌 고르기"
    fun cat(id: Long?) = cats.firstOrNull { it.id == id }?.name ?: "미분류"
    return when (d.kind) {
        Kind.EXPENSE -> "지출 · ${cat(d.target)}"
        Kind.INCOME -> "수입 · ${cat(d.target)}"
        Kind.TRANSFER_OUT -> "옮김 → ${acc(d.target)}"
        Kind.TRANSFER_IN -> "옮김 ← ${acc(d.target)}"
        Kind.COMPLETE_PLANNED -> "예정 완료 · " + (txs.firstOrNull { it.id == d.target }?.let { t -> t.memo.ifBlank { cat(t.categoryId) } } ?: "")
        Kind.SKIP -> "건너뛰기"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Editor(p: StatementImport.Proposal, d: StatementImport.Decision, others: List<Account>, data: com.looin.finance.data.FinanceData,
                   remember: Boolean, onChange: (Edit) -> Unit) {
    val c = Looin.colors
    val out = p.row.amount < 0
    var amountText by androidx.compose.runtime.remember(p) { mutableStateOf(d.amount.toString()) }
    fun set(kind: Kind, target: Long?) = onChange(Edit(kind, target, d.amount, remember))
    Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val transfer = if (out) Kind.TRANSFER_OUT else Kind.TRANSFER_IN
            ChipPill(if (out) "지출" else "수입", d.kind == Kind.EXPENSE || d.kind == Kind.INCOME, { set(if (out) Kind.EXPENSE else Kind.INCOME, null) })
            ChipPill("옮김", d.kind == transfer, { set(transfer, others.firstOrNull()?.id) })
            if (p.kind == Kind.COMPLETE_PLANNED) ChipPill("예정 완료", d.kind == Kind.COMPLETE_PLANNED, { set(Kind.COMPLETE_PLANNED, p.target) })
            ChipPill("건너뛰기", d.kind == Kind.SKIP, { set(Kind.SKIP, null) })
        }
        when (d.kind) {
            Kind.EXPENSE, Kind.INCOME -> FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val kind = if (d.kind == Kind.EXPENSE) CategoryKind.EXPENSE else CategoryKind.INCOME
                data.categories.filter { it.kind == kind && !it.archived }.forEach { cat -> ChipPill(cat.name, d.target == cat.id, { set(d.kind, cat.id) }) }
            }
            Kind.TRANSFER_OUT, Kind.TRANSFER_IN -> FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                others.forEach { a -> ChipPill(a.name, d.target == a.id, { set(d.kind, a.id) }) }
            }
            else -> Unit
        }
        if (d.kind != Kind.SKIP) AmountField(amountText, { t ->
            amountText = t
            MoneyFormat.parse(t)?.takeIf { it > 0 }?.let { onChange(Edit(d.kind, d.target, it, remember)) }
        }, "금액")
        if (d.kind != Kind.COMPLETE_PLANNED) Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(remember, { onChange(Edit(d.kind, d.target, d.amount, it)) })
            SmallLabel("'${p.row.name}'은(는) 다음에도 이렇게", color = c.textSecondary)
        }
    }
}

/**
 * 계좌 화면 스크린샷으로 잔액 맞추기: 계좌 목록·나눠모으기·외화 통장 화면을 고르면 이름 옆 잔액을 읽어
 * 앱 잔액과 비교한다. 고른 계좌만 '잔액 맞추기' 기록(이자·캐시백 등)으로 맞춘다.
 */
@Composable
fun BalanceSyncScreen(state: UiState, vm: MainViewModel, onBack: () -> Unit, initialPages: List<OcrPage> = emptyList()) {
    val c = Looin.colors
    val data = state.data
    if (!data.loaded) return
    val reader = LocalScreenTextReader.current
    var pages by remember { mutableStateOf(initialPages) }
    var error by remember { mutableStateOf<String?>(null) }
    val accounts = data.accounts.filter { !it.archived && !it.type.isLiability }
    val matches = remember(pages, data) { BalanceScreenParser.match(pages, accounts.map { Triple(it.id, it.name, it.currency) }) }
    val unchecked = remember(pages) { mutableStateMapOf<Long, Boolean>() }
    val rows = matches.mapNotNull { m ->
        val a = accounts.firstOrNull { it.id == m.accountId } ?: return@mapNotNull null
        Triple(a, BalanceCalculator.balanceOn(a, data.transactions, state.today, state.today), m.balance)
    }
    val chosen = rows.filter { (a, app, bank) -> app != bank && unchecked[a.id] != true }

    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding().navigationBarsPadding()) {
        ScreenHeader("스크린샷으로 잔액 맞추기", onBack)
        LazyColumn(Modifier.weight(1f).padding(horizontal = GUTTER), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallLabel("은행 앱의 계좌 목록·나눠모으기·외화 통장 화면을 캡처해서 골라 주세요. 앱의 계좌 이름과 같은 이름 옆 잔액을 읽어요. 차이(이자·캐시백 등)는 '잔액 맞추기' 기록으로 남아요.",
                        color = c.textSecondary)
                    ChipPill(if (pages.isEmpty()) "스크린샷 고르기" else "다른 스크린샷 고르기", pages.isEmpty(), {
                        reader.pick { p, err -> error = err; if (p.isNotEmpty()) pages = p }
                    }, enabled = reader.supported)
                    if (pages.isNotEmpty()) CopyDump(pages)
                    if (!reader.supported) SmallLabel("이 기기에서는 스크린샷 읽기를 쓸 수 없어요(Android 전용).", color = c.danger)
                    error?.let { SmallLabel(it, color = c.danger) }
                    if (pages.isNotEmpty() && rows.isEmpty()) SmallLabel("앱의 계좌 이름을 화면에서 찾지 못했어요. 계좌 이름이 은행 앱과 같은지 확인해 주세요.", color = c.danger)
                }
            }
            rows.forEach { (a, app, bank) ->
                item {
                    val diff = bank - app
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.card).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(a.name, style = LooinType.body, color = c.text)
                            SmallLabel("앱 ${MoneyFormat.format(app, a.currency)} → 화면 ${MoneyFormat.format(bank, a.currency)}")
                            SmallLabel(if (diff == 0L) "같아요" else (if (diff > 0) "+" else "") + MoneyFormat.format(diff, a.currency),
                                color = if (diff == 0L) c.textMuted else if (diff > 0) c.income else c.danger)
                        }
                        if (diff != 0L) Checkbox(unchecked[a.id] != true, { unchecked[a.id] = !it })
                    }
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
        if (pages.isNotEmpty()) PrimaryButton(if (chosen.isEmpty()) "맞출 계좌가 없어요" else "${chosen.size}개 잔액 맞추기", {
            vm.syncBalances(chosen.associate { it.first.id to it.third }) { onBack() }
        }, Modifier.padding(horizontal = GUTTER, vertical = 12.dp), enabled = chosen.isNotEmpty(), strong = true)
    }
}

/** 잘 안 읽힐 때: 읽은 글자와 위치를 복사해 Claude 와의 대화에 붙여 넣으면 원인을 찾을 수 있다. */
@Suppress("DEPRECATION")
@Composable
private fun CopyDump(pages: List<OcrPage>) {
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    var copied by remember(pages) { mutableStateOf(false) }
    ChipPill(if (copied) "✓ 복사했어요" else "읽은 글자 복사", copied, {
        clipboard.setText(androidx.compose.ui.text.AnnotatedString(StatementParser.dump(pages))); copied = true
    })
}
