package com.looin.memo.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.looin.memo.MemoViewModel
import com.looin.memo.data.Note
import com.looin.memo.data.displayTitle
import com.looin.memo.data.matches
import com.looin.memo.data.preview

@Composable
fun HomeScreen(vm: MemoViewModel) {
    val notes by vm.notes.collectAsStateWithLifecycle()
    val folders by vm.folders.collectAsStateWithLifecycle()
    val shown = remember(notes, vm.query, vm.folderFilter) {
        notes.filter { (vm.folderFilter == null || it.folderId == vm.folderFilter) && it.matches(vm.query.trim()) }
    }
    val pinned = shown.filter { it.pinned }
    val recent = shown.filter { !it.pinned }
    var addingFolder by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("내 메모", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Ink, modifier = Modifier.weight(1f))
            TextButton(onClick = vm::openTrash) { Text("휴지통", color = Muted) }
        }

        SearchField(vm.query, { vm.query = it }, Modifier.padding(horizontal = 20.dp, vertical = 8.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { Pill("전체", vm.folderFilter == null) { vm.folderFilter = null } }
            items(folders, key = { it.id }) { f ->
                Pill(f.name, vm.folderFilter == f.id) { vm.folderFilter = f.id }
            }
            item { Pill("+ 폴더", false) { addingFolder = true } }
        }

        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)) {
            if (shown.isEmpty()) {
                item {
                    Text(
                        if (notes.isEmpty()) "아직 메모가 없어요. 아래에 바로 적어보세요." else "조건에 맞는 메모가 없어요.",
                        color = Muted, modifier = Modifier.padding(vertical = 32.dp),
                    )
                }
            }
            if (pinned.isNotEmpty()) {
                item { SectionLabel("고정") }
                items(pinned, key = { it.id }) { NoteRow(it) { vm.openNote(it) } }
            }
            if (recent.isNotEmpty()) {
                item { SectionLabel("최근") }
                items(recent, key = { it.id }) { NoteRow(it) { vm.openNote(it) } }
            }
        }

        QuickBar(onSave = vm::quickSave, onNew = { vm.newNote() })
    }

    if (addingFolder) {
        NameDialog("새 폴더", "폴더 이름", onDismiss = { addingFolder = false }) {
            vm.addFolder(it)
            addingFolder = false
        }
    }
}

@Composable
private fun SearchField(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = TextStyle(color = Ink, fontSize = 15.sp),
        modifier = modifier.fillMaxWidth(),
        decorationBox = { inner ->
            Row(
                Modifier
                    .background(Paper, RoundedCornerShape(10.dp))
                    .border(1.dp, Line, RoundedCornerShape(10.dp))
                    .heightIn(min = 44.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Search, contentDescription = null, tint = Muted, modifier = Modifier.size(18.dp))
                Box(Modifier.padding(start = 8.dp).weight(1f)) {
                    if (value.isEmpty()) Text("검색", color = Muted, fontSize = 15.sp)
                    inner()
                }
            }
        },
    )
}

@Composable
fun Pill(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(99.dp),
        color = if (selected) Accent else Color.White,
        border = if (selected) null else BorderStroke(1.dp, Line),
    ) {
        Box(Modifier.heightIn(min = 40.dp).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
            Text(label, color = Ink, fontSize = 14.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
}

@Composable
fun NoteRow(note: Note, trailing: @Composable (() -> Unit)? = null, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (note.pinned) {
                        Icon(Icons.Filled.Star, contentDescription = "고정됨", tint = AccentDark, modifier = Modifier.size(16.dp).padding(end = 4.dp))
                    }
                    Text(note.displayTitle, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                val preview = note.preview()
                Text(
                    if (preview.isEmpty()) formatWhen(note.updatedAt) else "${formatWhen(note.updatedAt)} · $preview",
                    color = Muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            trailing?.invoke()
        }
        HorizontalDivider(color = Line)
    }
}

/** 화면 맨 아래 빠른 메모 입력줄. 적고 보내면 메모가 바로 생긴다. */
@Composable
private fun QuickBar(onSave: (String) -> Unit, onNew: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val submit = {
        onSave(text)
        text = ""
    }
    Column(Modifier.windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))) {
        HorizontalDivider(color = Line)
        Row(
            Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BasicTextField(
                value = text,
                onValueChange = { text = it },
                textStyle = TextStyle(color = Ink, fontSize = 15.sp),
                maxLines = 4,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { submit() }),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    Box(
                        Modifier
                            .border(1.dp, Line, RoundedCornerShape(12.dp))
                            .heightIn(min = 52.dp)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (text.isEmpty()) Text("지금 떠오른 생각 적기", color = Muted, fontSize = 15.sp)
                        inner()
                    }
                },
            )
            val hasText = text.isNotBlank()
            Surface(
                onClick = { if (hasText) submit() else onNew() },
                shape = RoundedCornerShape(12.dp),
                color = Accent,
                modifier = Modifier.size(52.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (hasText) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "빠른 메모 저장", tint = Ink)
                    } else {
                        Icon(Icons.Filled.Add, contentDescription = "새 메모", tint = Ink)
                    }
                }
            }
        }
    }
}

@Composable
fun NameDialog(title: String, label: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(name, { name = it }, label = { Text(label) }, singleLine = true) },
        confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onConfirm(name) }) { Text("만들기") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } },
    )
}

@Composable
fun TrashScreen(vm: MemoViewModel) {
    val trash by vm.trash.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = vm::back) { Text("‹ 내 메모", color = Ink) }
        }
        Text("휴지통", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Ink, modifier = Modifier.padding(horizontal = 20.dp))
        Text("지운 메모는 30일 동안 여기에 남아 있어요.", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
        LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)) {
            if (trash.isEmpty()) {
                item { Text("휴지통이 비어 있어요.", color = Muted, modifier = Modifier.padding(vertical = 32.dp)) }
            }
            items(trash, key = { it.id }) { note ->
                NoteRow(note, trailing = { TextButton(onClick = { vm.restore(note) }) { Text("복원", color = AccentText) } }) {}
            }
        }
    }
}
