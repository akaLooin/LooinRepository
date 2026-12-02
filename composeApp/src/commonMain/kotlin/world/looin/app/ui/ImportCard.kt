package world.looin.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import world.looin.app.AppController
import world.looin.app.rememberLargeFilePicker
import world.looin.shared.ImportJob
import world.looin.shared.ImportTextRequest

private fun phaseLabel(j: ImportJob) = when (j.phase) {
    "UPLOADED" -> "파일을 받았어요"
    "READING" -> "대화를 읽는 중…"
    "EXTRACTING" -> "나에 대한 사실을 찾는 중… (${j.done}/${j.total})"
    "CONSOLIDATING" -> "찾은 사실 ${j.factsFound}개를 정리하는 중…"
    "REFLECTING" -> "아카엘이 나를 다시 이해하는 중…"
    "DONE" -> "완료! 기억 ${j.memoriesSaved}개가 쌓였어요"
    else -> "실패: ${j.error ?: "알 수 없는 오류"}"
}

/**
 * ChatGPT 에서 가져오기: 데이터 내보내기 파일(.zip)을 올리거나, 저장된 메모리/요약을 붙여넣는다.
 * 진행 상황은 몇 초마다 서버에 물어 보여준다.
 */
@Composable
fun ImportCard(c: AppController) {
    var job by remember { mutableStateOf<ImportJob?>(null) }
    var uploading by remember { mutableStateOf(false) }
    var readBytes by remember { mutableStateOf(0L) }
    var totalBytes by remember { mutableStateOf(0L) }
    var howTo by remember { mutableStateOf(false) }
    var pasting by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { c.run({ it.importStatus() }) { job = it } }
    val running = job?.let { it.phase !in setOf("DONE", "FAILED") } == true
    LaunchedEffect(running) {
        while (running) {
            delay(2500)
            c.run({ it.importStatus() }) { j ->
                job = j
                if (j?.phase == "DONE") c.refresh()
            }
        }
    }
    val pick = rememberLargeFilePicker { f ->
        if (f == null) return@rememberLargeFilePicker
        uploading = true; readBytes = 0; totalBytes = f.size
        // zip 이면 올리는 크기를 미리 알 수 없다(대화 글만 골라 다시 압축하므로) → 진행률은 원본을 읽은 양으로
        val uploadSize = if (f.name.endsWith(".json", ignoreCase = true)) f.size else -1L
        c.run({ it.importChatGpt(f.name, uploadSize) { f.open { n -> readBytes = n } } }) { j -> job = j; uploading = false }
    }

    SectionCard {
        Text("🧳 ChatGPT 에서 나를 가져오기", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(
            "ChatGPT 와 나눈 대화에서 '내가 한 말'만 읽어, 나에 대한 사실을 아카엘의 기억으로 옮겨요. " +
                "끝나면 아카엘이 나를 다시 이해하고 프로필도 새로 정리해요. ChatGPT 의 답변은 가져오지 않아요.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        job?.let { j ->
            Spacer(Modifier.height(10.dp))
            Text(phaseLabel(j), fontWeight = FontWeight.SemiBold,
                color = if (j.phase == "FAILED") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            if (j.phase !in setOf("DONE", "FAILED")) {
                Spacer(Modifier.height(6.dp))
                if (j.phase == "EXTRACTING" && j.total > 0) LinearProgressIndicator(progress = { j.done.toFloat() / j.total }, modifier = Modifier.fillMaxWidth())
                else LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            if (j.userMessages > 0) Text(
                "대화 ${j.conversations}개 · 내 메시지 ${j.userMessages}개" + if (j.factsFound > 0) " · 찾은 사실 ${j.factsFound}개" else "",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (uploading) {
            Spacer(Modifier.height(10.dp))
            Text(
                "대화 글만 골라 올리는 중… ${readBytes / 1_000_000}MB" + (if (totalBytes > 0) " / ${totalBytes / 1_000_000}MB" else "") +
                    "\n사진·음성은 올리지 않아요. 앱을 켜둬 주세요.",
                style = MaterialTheme.typography.bodySmall,
            )
            if (totalBytes > 0) LinearProgressIndicator(progress = { (readBytes.toFloat() / totalBytes).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
            else LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = pick, enabled = !uploading && !running, modifier = Modifier.weight(1f)) { Text("📦 파일 올리기") }
            OutlinedButton(onClick = { pasting = true }, enabled = !uploading && !running, modifier = Modifier.weight(1f)) { Text("📋 붙여넣기") }
        }
        TextButton(onClick = { howTo = !howTo }) { Text(if (howTo) "방법 닫기" else "📋 ChatGPT 데이터 받는 방법") }
        if (howTo) Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(
                "【전체 기록】",
                "1. ChatGPT 앱/웹 → 설정 → 데이터 제어 → '데이터 내보내기' → 확인",
                "2. 몇 분~몇 시간 뒤 이메일로 온 링크에서 .zip 파일을 받아요 (24시간 안에)",
                "3. 위의 '📦 파일 올리기'로 그 .zip 을 그대로 골라요. 수백 MB 여도 괜찮아요 — 대화 글만 골라 올리고 사진·음성은 올리지 않아요",
                "【저장된 메모리만 빠르게】",
                "ChatGPT → 설정 → 개인 맞춤 설정 → 메모리 관리 → 목록을 복사해서 '📋 붙여넣기'.",
                "또는 ChatGPT 에게 \"네가 나에 대해 기억하는 걸 모두 목록으로 알려줘\" 라고 물어 그 답을 붙여넣어도 돼요.",
            ).forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }

    if (pasting) {
        var text by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pasting = false },
            title = { Text("ChatGPT 메모리 붙여넣기") },
            text = {
                OutlinedTextField(
                    text, { text = it }, modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp),
                    placeholder = { Text("ChatGPT 의 저장된 메모리 목록이나 '나에 대한 요약'을 그대로 붙여넣으세요") },
                    shape = RoundedCornerShape(14.dp),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pasting = false
                    c.run({ it.importText(ImportTextRequest(text)) }) { job = it }
                }, enabled = text.isNotBlank()) { Text("가져오기") }
            },
            dismissButton = { TextButton(onClick = { pasting = false }) { Text("취소") } },
        )
    }
}
