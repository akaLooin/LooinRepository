package world.looin.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import world.looin.app.AppController
import world.looin.app.Route
import world.looin.shared.Journal
import world.looin.shared.Project
import world.looin.shared.ProjectDetail

// ───────────── 아카엘 일지 ─────────────

/** 홈의 일지 카드: 가장 최근 일지 한 줄. 누르면 전체 일지로. */
@Composable
fun JournalCard(c: AppController) {
    var latest by remember { mutableStateOf<Journal?>(null) }
    LaunchedEffect(Unit) { c.run({ it.journals() }) { latest = it.firstOrNull() } }
    SectionCard(onClick = { c.push(Route.Journals) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("📔 아카엘 일지", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            latest?.let { Text(it.day, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Text(
            latest?.content?.lineSequence()?.firstOrNull { it.isNotBlank() && !it.startsWith("#") }
                ?: "매일 밤, 이 세계에서 있었던 모든 일을 아카엘이 일지로 남겨요.",
            maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun JournalsScreen(c: AppController) {
    var journals by remember { mutableStateOf<List<Journal>>(emptyList()) }
    var writing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { c.run({ it.journals() }) { journals = it } }
    Column(Modifier.fillMaxSize()) {
        TopBar("📔 아카엘 일지", onBack = { c.pop() }) {
            TextButton(onClick = {
                writing = true
                c.run({ it.writeJournalNow() }) { j -> journals = listOf(j) + journals.filter { it.day != j.day }; writing = false }
            }, enabled = !writing) { Text(if (writing) "쓰는 중…" else "오늘 일지 쓰기") }
        }
        Text(
            "대화·커뮤니티·회의·주민 프로젝트까지, 하루 동안 있었던 일을 아카엘이 정리해요. 이 일지는 아카엘의 기억이 되고, 주간 동기화 때 Claude 에도 전해져요.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        LazyColumn(Modifier.weight(1f)) {
            if (journals.isEmpty()) item {
                Text("아직 일지가 없어요. 매일 밤 11시쯤 자동으로 쓰여요.", modifier = Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(journals, key = { it.id }) { j ->
                SectionCard {
                    Text(j.day, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(6.dp))
                    SelectionContainer { MarkdownText(j.content) }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

// ───────────── 주민 프로젝트 ─────────────

@Composable
private fun StatusChip(status: String) {
    val done = status == "DONE"
    Text(
        if (done) "완료" else "진행 중", style = MaterialTheme.typography.labelSmall,
        color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.background(
            if (done) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(10.dp),
        ).padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

@Composable
fun ProjectsScreen(c: AppController) {
    var projects by remember { mutableStateOf<List<Project>>(emptyList()) }
    LaunchedEffect(Unit) { c.run({ it.projects() }) { projects = it } }
    val spaceName = c.overview?.spaces.orEmpty().associate { it.id to it.name }
    Column(Modifier.fillMaxSize()) {
        TopBar("🧪 주민 프로젝트", onBack = { c.pop() })
        LazyColumn(Modifier.weight(1f)) {
            if (projects.isEmpty()) item {
                Text(
                    "아직 프로젝트가 없어요. 주민들이 활동하다가 스스로 제안하면 여기에 나타나요.",
                    modifier = Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(projects, key = { it.id }) { p ->
                SectionCard(onClick = { c.push(Route.ProjectRoute(p.id)) }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(p.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        StatusChip(p.status)
                    }
                    Text(p.goal, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${spaceName[p.spaceId] ?: ""} · 리더 ${p.leadName} · ${p.memberNames.size}명 · 기록 ${p.entryCount}건 · ${timeAgo(p.updatedAt)}",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
fun ProjectScreen(c: AppController, projectId: String) {
    var detail by remember { mutableStateOf<ProjectDetail?>(null) }
    LaunchedEffect(projectId) { c.run({ it.project(projectId) }) { detail = it } }
    Column(Modifier.fillMaxSize()) {
        TopBar("프로젝트", onBack = { c.pop() })
        val d = detail ?: return@Column
        LazyColumn(Modifier.weight(1f)) {
            item {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(d.project.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        StatusChip(d.project.status)
                    }
                    Text("목표: ${d.project.goal}", style = MaterialTheme.typography.bodyMedium)
                    Text("참여: ${d.project.memberNames.joinToString()} (리더 ${d.project.leadName})", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            // 보고서가 있으면 맨 위에
            items(d.entries.sortedByDescending { it.kind == "REPORT" }, key = { it.id }) { e ->
                SectionCard {
                    Text(
                        (if (e.kind == "REPORT") "📑 " else "") + e.title, fontWeight = FontWeight.Bold,
                        color = if (e.kind == "REPORT") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                    Text("${e.authorName} · ${timeAgo(e.createdAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    SelectionContainer { MarkdownText(e.body) }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}
