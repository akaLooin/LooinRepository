package world.looin.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import world.looin.app.AppController
import world.looin.shared.ConnectorInfo

/**
 * Claude 와 연동: Claude 앱에 아카엘을 "커넥터"로 등록하면, Claude 가 나에 대해 새로 알게 된 것을
 * 아카엘의 기억으로 넘겨준다. 주 1회 예약 작업으로 걸어두면 알아서 이어진다.
 */
@Composable
fun ClaudeLinkCard(c: AppController) {
    var info by remember { mutableStateOf<ConnectorInfo?>(null) }
    var guide by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf("") }
    @Suppress("DEPRECATION") val clipboard = LocalClipboardManager.current
    LaunchedEffect(Unit) { c.run({ it.connector() }) { info = it } }
    val i = info

    SectionCard {
        Text("🔗 Claude 와 연동", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(
            "Claude 가 나에 대해 새로 알게 된 것을 일주일에 한 번 아카엘의 기억으로 넘겨줘요.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (i != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                if (i.lastSyncAt == null) "아직 넘겨받은 적 없음"
                else "마지막: ${timeAgo(i.lastSyncAt!!)} (${i.lastSaved}개) · 지금까지 ${i.totalFromClaude}개",
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { clipboard.setText(AnnotatedString(i.url)); copied = "주소" }, modifier = Modifier.weight(1f)) {
                    Text(if (copied == "주소") "복사됨 ✓" else "① 주소 복사")
                }
                OutlinedButton(onClick = { clipboard.setText(AnnotatedString(i.weeklyPrompt)); copied = "지시문" }, modifier = Modifier.weight(1f)) {
                    Text(if (copied == "지시문") "복사됨 ✓" else "② 지시문 복사")
                }
            }
            TextButton(onClick = { guide = !guide }) { Text(if (guide) "방법 닫기" else "📋 연결 방법") }
            if (guide) Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(
                    "1. 위의 '① 주소 복사'를 눌러요.",
                    "2. Claude(claude.ai) → 사용자 지정(또는 설정) → 커넥터 → '커스텀 커넥터 추가' → 이름 '아카엘', 주소 붙여넣기 → 로그인 방식은 '없음'.",
                    "3. Claude 새 대화에서 커넥터 '아카엘'을 켜고 '② 지시문'을 붙여넣어 한 번 실행해 보세요. (처음엔 지금까지 아는 걸 모두 넘겨달라고 해도 돼요)",
                    "4. Claude 의 '예약됨'에서 새 예약 작업 → 같은 지시문, 주기 '매주', 커넥터 '아카엘' 선택.",
                    "⚠ 이 주소는 열쇠예요. 남에게 보여주지 마세요. 새어 나갔다면 아래에서 새로 만들면 예전 주소는 막혀요.",
                ).forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                TextButton(onClick = { c.run({ it.rotateConnector() }) { info = it; copied = "" } }) {
                    Text("주소 새로 만들기 (Claude 에도 다시 등록해야 해요)", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
