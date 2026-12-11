package com.looin.finance.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.looin.finance.data.ChangeCode
import com.looin.finance.ui.MainViewModel
import com.looin.finance.ui.UiState
import com.looin.finance.ui.components.ChipPill
import com.looin.finance.ui.components.GUTTER
import com.looin.finance.ui.components.PrimaryButton
import com.looin.finance.ui.components.ScreenHeader
import com.looin.finance.ui.components.SmallLabel
import com.looin.finance.ui.components.UnderlineField
import com.looin.finance.ui.theme.Looin
import com.looin.finance.ui.theme.LooinType

/**
 * Claude 와 함께 고치기: ① 요약 복사 → 대화에 붙여 넣고 원하는 걸 말하기 → ② Claude 가 준 변경 코드 붙여 넣기 → 미리보기 → 적용.
 * 백업 파일을 주고받지 않고, 전체를 덮어쓰지 않는다(코드에 적힌 것만 바뀜).
 */
@Suppress("DEPRECATION")
@Composable
fun ChangeCodeScreen(state: UiState, vm: MainViewModel, onBack: () -> Unit) {
    val c = Looin.colors
    val data = state.data
    if (!data.loaded) return
    val clipboard = LocalClipboardManager.current
    var code by rememberSaveable { mutableStateOf("") }
    var copied by remember { mutableStateOf(false) }
    val parsed = remember(code, data) { if (code.isBlank()) null else ChangeCode.parse(code, data, state.today) }

    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding().navigationBarsPadding().imePadding()) {
        ScreenHeader("Claude와 함께 고치기", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = GUTTER), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Step("1", "요약 복사", "계좌·잔액·묶음·고정 지출·예정·카테고리만 글로 복사해요(거래 내역은 넣지 않아요). 대화에 붙여 넣고 바꾸고 싶은 걸 말해 주세요.")
            ChipPill(if (copied) "✓ 복사했어요" else "요약 복사", copied, {
                clipboard.setText(AnnotatedString(ChangeCode.summary(data, state.today))); copied = true
            })
            Spacer(Modifier.height(4.dp))
            Step("2", "변경 코드 붙여 넣기", "Claude가 준 '${ChangeCode.MARKER}' 코드를 그대로 붙여 넣으면, 바뀔 내용을 먼저 보여 줘요. 적힌 것만 바뀌고 나머지는 그대로예요.")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChipPill("붙여넣기", false, { clipboard.getText()?.text?.let { code = it } })
                if (code.isNotEmpty()) ChipPill("지우기", false, { code = "" })
            }
            UnderlineField(code, { code = it }, "변경 코드", placeholder = ChangeCode.MARKER, singleLine = false, textStyle = LooinType.helper)
            parsed?.let { p ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.card).padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (p.ok) "바뀔 내용 ${p.lines.size}개" else "적용할 수 없어요", style = LooinType.body.copy(fontWeight = FontWeight.Bold),
                        color = if (p.ok) c.text else c.danger)
                    p.lines.forEach { Text("• $it", style = LooinType.body, color = c.text) }
                    p.errors.forEach { Text("⚠ $it", style = LooinType.body, color = c.danger) }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        PrimaryButton(if (parsed?.ok == true) "${parsed.ops.size}개 적용하기" else "변경 코드를 붙여 넣어 주세요", {
            parsed?.takeIf { it.ok }?.let { p -> vm.applyChanges(p.ops) { code = "" } }
        }, Modifier.padding(horizontal = GUTTER, vertical = 12.dp), enabled = parsed?.ok == true, strong = true)
    }
}

@Composable
private fun Step(n: String, title: String, sub: String) {
    val c = Looin.colors
    Column {
        Text("$n. $title", style = LooinType.sheetTitle, color = c.text)
        SmallLabel(sub, color = c.textSecondary)
    }
}
