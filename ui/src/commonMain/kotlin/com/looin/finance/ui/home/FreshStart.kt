package com.looin.finance.ui.home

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
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.looin.finance.core.model.AccountRole
import com.looin.finance.core.money.MoneyFormat
import com.looin.finance.core.renewal.FreshStart
import com.looin.finance.ui.MainViewModel
import com.looin.finance.ui.UiState
import com.looin.finance.ui.components.ChipPill
import com.looin.finance.ui.components.ConfirmDialog
import com.looin.finance.ui.components.GUTTER
import com.looin.finance.ui.components.PrimaryButton
import com.looin.finance.ui.components.ScreenHeader
import com.looin.finance.ui.components.SmallLabel
import com.looin.finance.ui.components.TextAction
import com.looin.finance.ui.components.UnderlineField
import com.looin.finance.ui.platform.LocalAppInfo
import com.looin.finance.ui.platform.LocalFileActions
import com.looin.finance.ui.theme.Looin
import com.looin.finance.ui.theme.LooinType
import com.looin.finance.ui.theme.ThemePrefs

/**
 * 새로 시작하기: 지금 앱 데이터에서 계좌와 지금 잔액만 가져와 새 구조(쓸 돈·따로 둔 돈·저축)로 시작한다.
 * 거래 내역·예산·고정 지출·저축 목표는 지운다(먼저 백업을 권함). 카테고리는 그대로.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FreshStartScreen(state: UiState, vm: MainViewModel, onDone: () -> Unit) {
    val c = Looin.colors
    val data = state.data
    if (!data.loaded) return
    val files = LocalFileActions.current
    val appInfo = LocalAppInfo.current
    val rows = remember { FreshStart.candidates(data.accounts, data.transactions).toMutableStateList() }
    var dayText by rememberSaveable { mutableStateOf(state.settings.paydayDay.toString()) }
    var confirm by remember { mutableStateOf(false) }
    var confirmWipe by remember { mutableStateOf(false) }
    val day = dayText.toIntOrNull()?.takeIf { it in 1..31 }

    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding().navigationBarsPadding().imePadding()) {
        ScreenHeader("새로 시작하기", onDone)
        LazyColumn(Modifier.weight(1f).padding(horizontal = GUTTER), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surfaceInput).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("계좌와 지금 잔액만 가져와요", style = LooinType.body.copy(fontWeight = FontWeight.Bold), color = c.text)
                    SmallLabel("거래 내역·예산·고정 지출·저축 목표는 모두 지워져요. 카테고리는 그대로 둬요. 혹시 모르니 먼저 백업 파일을 만들어 두세요.", color = c.textSecondary)
                    TextAction("지금 데이터 백업 파일 만들기", {
                        files.saveText("looin-backup-${state.today}.json") { write -> vm.exportBackup("${appInfo.versionName} (${appInfo.platform.label})", write) }
                    })
                }
            }
            item {
                UnderlineField(dayText, { v -> dayText = v.filter { it.isDigit() }.take(2) }, "한 달 시작일 (월급날, 1~31)", keyboardType = KeyboardType.Number,
                    isError = day == null, suffix = "일")
                SmallLabel("예측과 기간을 이 날 기준으로 나눠요. 나중에 계획 탭에서 바꿀 수 있어요.")
            }
            item { Text("가져올 계좌", style = LooinType.sheetTitle, color = c.text) }
            itemsIndexed(rows) { i, r ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.card).padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { rows[i] = r.copy(include = !r.include) }
                        .semantics(mergeDescendants = true) { contentDescription = "${r.source.name} 가져오기 ${if (r.include) "켜짐" else "꺼짐"}" }) {
                        Checkbox(r.include, { rows[i] = r.copy(include = it) }, colors = CheckboxDefaults.colors(checkedColor = c.primary))
                        Column(Modifier.weight(1f)) {
                            Text(r.source.name, style = LooinType.bodyLg.copy(fontWeight = FontWeight.SemiBold), color = if (r.include) c.text else c.textMuted)
                            SmallLabel(r.source.type.label + if (r.source.currency != com.looin.finance.core.model.KRW) " · ${r.source.currency}" else "")
                        }
                        Text(MoneyFormat.format(r.balance, r.source.currency), style = LooinType.body.copy(fontWeight = FontWeight.Bold),
                            color = if (r.include) c.text else c.textMuted)
                    }
                    if (r.include) {
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(start = 12.dp)) {
                            AccountRole.entries.forEach { role ->
                                ChipPill(role.label, r.role == role, { rows[i] = r.copy(role = role) },
                                    enabled = role != AccountRole.SPEND || r.source.canSpend)
                            }
                        }
                    }
                }
            }
            item {
                Spacer(Modifier.height(4.dp))
                TextAction("계좌도 모두 지우고 빈 상태로 시작", { confirmWipe = true }, color = c.danger)
                Spacer(Modifier.height(8.dp))
            }
        }
        val chosen = rows.filter { it.include }
        PrimaryButton(if (chosen.isEmpty()) "가져올 계좌를 골라 주세요" else "${chosen.size}개 계좌로 새로 시작", { confirm = true },
            Modifier.padding(horizontal = GUTTER, vertical = 12.dp), enabled = chosen.isNotEmpty() && day != null, strong = true)
    }
    if (confirm) ConfirmDialog("새로 시작할까요?", "거래 내역·예산·고정 지출·저축 목표가 모두 지워지고, 고른 계좌 ${rows.count { it.include }}개와 지금 잔액만 남아요. 되돌릴 수 없어요(백업 파일로는 복원할 수 있어요).",
        "새로 시작", { confirm = false }, danger = true) {
        vm.startFresh(FreshStart.build(rows.filter { it.include }, 0), day ?: 10) { ThemePrefs.markRenewalDone(); onDone() }
    }
    if (confirmWipe) ConfirmDialog("모든 데이터를 지울까요?", "계좌·거래·예산·고정 지출이 모두 지워지고 처음 상태가 돼요. 되돌릴 수 없어요.", "모두 지우기",
        { confirmWipe = false }, danger = true) {
        vm.startFresh(emptyList(), day ?: 10) { ThemePrefs.markRenewalDone(); onDone() }
    }
}
