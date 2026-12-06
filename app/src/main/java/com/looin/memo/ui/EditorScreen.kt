package com.looin.memo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.looin.memo.MemoViewModel
import com.looin.memo.data.Note
import com.looin.memo.data.backlinksTo
import com.looin.memo.data.displayTitle
import com.looin.memo.data.extractLinks

private enum class Sheet { Folder, Versions, ConfirmTrash }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditorScreen(vm: MemoViewModel, noteId: String) {
    val notes by vm.notes.collectAsStateWithLifecycle()
    val stored = notes.firstOrNull { it.id == noteId }
    var menuOpen by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf<Sheet?>(null) }

    val outgoing = remember(vm.editBody.text) { extractLinks(vm.editBody.text) }
    val backlinks = remember(stored, notes) { stored?.let { backlinksTo(it, notes) }.orEmpty() }

    Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = vm::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로", tint = Ink) }
            SaveStatus(vm.saved, Modifier.weight(1f))
            if (stored != null) {
                IconButton(onClick = { vm.togglePin(stored) }) {
                    Icon(Icons.Filled.Star, contentDescription = if (stored.pinned) "고정 해제" else "고정", tint = if (stored.pinned) AccentDark else Line)
                }
            }
            Box {
                IconButton(onClick = { menuOpen = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "더 보기", tint = Ink) }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text("폴더 이동") }, onClick = { menuOpen = false; sheet = Sheet.Folder })
                    DropdownMenuItem(text = { Text("버전 기록") }, onClick = { menuOpen = false; sheet = Sheet.Versions })
                    DropdownMenuItem(text = { Text("휴지통으로 이동") }, onClick = { menuOpen = false; sheet = Sheet.ConfirmTrash })
                }
            }
        }

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PlainField(
                value = vm.editTitle,
                onChange = vm::onTitleChange,
                hint = "제목",
                style = TextStyle(color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Bold, lineHeight = 36.sp),
            )
            BasicTextField(
                value = vm.editBody,
                onValueChange = vm::onBodyChange,
                textStyle = TextStyle(color = Ink, fontSize = 16.sp, lineHeight = 26.sp),
                cursorBrush = SolidColor(AccentDark),
                modifier = Modifier.fillMaxWidth().heightIn(min = 240.dp),
                decorationBox = { inner ->
                    Box {
                        if (vm.editBody.text.isEmpty()) Text("내용을 적어보세요", color = Muted, fontSize = 16.sp)
                        inner()
                    }
                },
            )

            if (outgoing.isNotEmpty()) {
                SmallLabel("이 메모의 링크")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    outgoing.forEach { title ->
                        Surface(onClick = { vm.openLink(title) }, shape = RoundedCornerShape(8.dp), color = AccentSoft) {
                            Box(Modifier.heightIn(min = 40.dp).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                Text(title, color = Ink, fontSize = 14.sp)
                            }
                        }
                    }
                }
            }
            if (backlinks.isNotEmpty()) {
                SmallLabel("이 메모를 링크한 메모")
                backlinks.forEach { other -> NoteRow(other) { vm.openNote(other) } }
            }
        }

        Column(Modifier.windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))) {
            HorizontalDivider(color = Line)
            Row(Modifier.padding(horizontal = 8.dp)) {
                TextButton(onClick = { vm.insertAtCursor("- [ ] ") }) { Text("체크", color = Ink) }
                TextButton(onClick = { vm.insertAtCursor("- ") }) { Text("목록", color = Ink) }
                TextButton(onClick = { vm.insertAtCursor("[[", "]]") }) { Text("[[링크]]", color = Ink) }
            }
        }
    }

    when (sheet) {
        Sheet.Folder -> FolderDialog(vm) { sheet = null }
        Sheet.Versions -> VersionSheet(vm, noteId) { sheet = null }
        Sheet.ConfirmTrash -> AlertDialog(
            onDismissRequest = { sheet = null },
            title = { Text("휴지통으로 이동할까요?") },
            text = { Text("30일 안에는 휴지통에서 복원할 수 있어요.") },
            confirmButton = { TextButton(onClick = { sheet = null; vm.trashCurrent() }) { Text("이동") } },
            dismissButton = { TextButton(onClick = { sheet = null }) { Text("취소") } },
        )
        null -> {}
    }
}

@Composable
private fun PlainField(value: String, onChange: (String) -> Unit, hint: String, style: TextStyle) {
    BasicTextField(
        value = value,
        onValueChange = onChange,
        textStyle = style,
        cursorBrush = SolidColor(AccentDark),
        modifier = Modifier.fillMaxWidth(),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text(hint, style = style, color = Line)
                inner()
            }
        },
    )
}

@Composable
private fun SmallLabel(text: String) {
    Text(text, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp))
}

@Composable
private fun FolderDialog(vm: MemoViewModel, onDone: () -> Unit) {
    val folders by vm.folders.collectAsStateWithLifecycle()
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text("폴더 이동") },
        text = {
            Column {
                FolderChoice("폴더 없음", vm.editFolderId == null) { vm.moveCurrentToFolder(null); onDone() }
                folders.forEach { f ->
                    FolderChoice(f.name, vm.editFolderId == f.id) { vm.moveCurrentToFolder(f.id); onDone() }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDone) { Text("닫기") } },
    )
}

@Composable
private fun FolderChoice(name: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .background(if (selected) AccentSoft else Color.Transparent, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(name, color = Ink, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VersionSheet(vm: MemoViewModel, noteId: String, onDone: () -> Unit) {
    val versions by remember(noteId) { vm.versions(noteId) }.collectAsStateWithLifecycle(emptyList())
    ModalBottomSheet(onDismissRequest = onDone, containerColor = Color.White) {
        Text("버전 기록", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Ink, modifier = Modifier.padding(horizontal = 20.dp))
        Text("메모를 닫을 때마다 자동으로 남고, 최근 50개를 보관해요.", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
        LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)) {
            if (versions.isEmpty()) {
                item { Text("아직 남은 버전이 없어요.", color = Muted, modifier = Modifier.padding(vertical = 24.dp)) }
            }
            items(versions, key = { it.id }) { v ->
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(formatWhen(v.savedAt), color = Ink, fontWeight = FontWeight.Medium)
                        Text(
                            (v.title + " " + v.body).replace('\n', ' ').trim().ifEmpty { "(빈 메모)" },
                            color = Muted, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TextButton(onClick = { vm.restoreVersion(v); onDone() }) { Text("되돌리기", color = AccentText) }
                }
                HorizontalDivider(color = Line)
            }
        }
    }
}
