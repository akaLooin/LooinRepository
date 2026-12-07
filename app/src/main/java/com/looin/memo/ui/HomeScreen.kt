package com.looin.memo.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.LaunchedEffect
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
import com.looin.memo.data.childFolders
import com.looin.memo.data.descendantIds
import com.looin.memo.data.displayTitle
import com.looin.memo.data.folderPath
import com.looin.memo.data.topLevel
import com.looin.memo.data.matches
import com.looin.memo.data.preview
import com.looin.memo.data.hasTag
import com.looin.memo.data.tagCounts

@Composable
fun HomeScreen(vm: MemoViewModel) {
    val notes by vm.notes.collectAsStateWithLifecycle()
    val folders by vm.folders.collectAsStateWithLifecycle()
    val current = vm.folderFilter?.takeIf { id -> folders.any { it.id == id } }
    val query = vm.query.trim()
    val tag = vm.tagFilter
    val tags = remember(notes) { tagCounts(notes) }
    val shown = remember(notes, folders, query, current, tag) {
        // 태그로 거를 때는 폴더와 상관없이 전체에서, 하위 페이지까지
        if (tag != null) return@remember notes.filter { it.hasTag(tag) && it.matches(query) }
        val inFolder = if (current == null) notes else {
            val ids = descendantIds(current, folders.map { it.id to it.parentId })
            notes.filter { it.folderId in ids }
        }
        // 검색할 때는 하위 페이지까지 모두, 아니면 상위 페이지만(하위는 상위 페이지 안에서 연다).
        if (query.isEmpty()) topLevel(inFolder) else inFolder.filter { it.matches(query) }
    }
    val childCounts = remember(notes) { notes.groupingBy { it.parentId }.eachCount() }
    val pinned = shown.filter { it.pinned }
    val recent = shown.filter { !it.pinned }
    val path = folderPath(folders, current)
    val subfolders = childFolders(folders, current)
    var dialog by remember { mutableStateOf<FolderDialogKind?>(null) }
    var folderMenu by remember { mutableStateOf(false) }

    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(vm.notice) {
        val n = vm.notice ?: return@LaunchedEffect
        val result = snackbar.showSnackbar(n.text, actionLabel = if (n.restoreId != null) "되살리기" else null, duration = SnackbarDuration.Short)
        if (result == SnackbarResult.ActionPerformed) n.restoreId?.let(vm::restoreById)
        vm.notice = null
    }

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(tag?.let { "#$it" } ?: path.lastOrNull()?.name ?: "내 메모", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Ink,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (tag != null) {
                TextButton(onClick = { dialog = FolderDialogKind.RenameTag }) { Text("태그 이름 바꾸기", color = Muted) }
            } else if (current != null) {
                Box {
                    TextButton(onClick = { folderMenu = true }) { Text("폴더 메뉴", color = Muted) }
                    DropdownMenu(expanded = folderMenu, onDismissRequest = { folderMenu = false }) {
                        DropdownMenuItem(text = { Text("이름 바꾸기") }, onClick = { folderMenu = false; dialog = FolderDialogKind.Rename })
                        DropdownMenuItem(text = { Text("하위 폴더 만들기") }, onClick = { folderMenu = false; dialog = FolderDialogKind.Create })
                        DropdownMenuItem(text = { Text("폴더 삭제") }, onClick = { folderMenu = false; dialog = FolderDialogKind.Delete })
                    }
                }
            }
            Box {
                var more by remember { mutableStateOf(false) }
                IconButton(onClick = { more = true }) { Icon(Icons.Default.MoreVert, contentDescription = "더보기", tint = Muted) }
                DropdownMenu(expanded = more, onDismissRequest = { more = false }) {
                    DropdownMenuItem(text = { Text("휴지통") }, onClick = { more = false; vm.openTrash() })
                    DropdownMenuItem(text = { Text("백업 및 복원") }, onClick = { more = false; vm.openBackup() })
                }
            }
        }

        if (current != null && tag == null) {
            // 경로: 전체 › 업무 › 회의록 (누르면 그 폴더로)
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Crumb("전체") { vm.folderFilter = null }
                path.dropLast(1).forEach { f ->
                    Text("›", color = Muted, fontSize = 13.sp)
                    Crumb(f.name) { vm.folderFilter = f.id }
                }
            }
        }

        SearchField(vm.query, { vm.query = it }, Modifier.padding(horizontal = 20.dp, vertical = 8.dp))

        // 태그로 거를 때는 폴더와 상관없이 전체에서 찾으므로 폴더 줄은 숨긴다
        AnimatedVisibility(tag == null, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) { LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (current == null) {
                item { Pill("전체", true) { } }
            } else {
                item { Pill("‹ 위로", false) { vm.folderFilter = path.dropLast(1).lastOrNull()?.id } }
            }
            items(subfolders, key = { it.id }) { f ->
                Pill(f.name, false, Modifier.animateItem()) { vm.folderFilter = f.id }
            }
            item { Pill("+ 폴더", false) { dialog = FolderDialogKind.Create } }
        } }
        if (tags.isNotEmpty()) {
            // 태그: 누르면 그 태그만, 다시 누르면 해제
            LazyRow(
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val selected = tags.firstOrNull { it.first.equals(tag, ignoreCase = true) }
                val ordered = listOfNotNull(selected) + tags.filter { it !== selected }
                items(ordered, key = { it.first.lowercase() }) { (name, count) ->
                    TagPill(name, count, selected = name.equals(tag, ignoreCase = true), Modifier.animateItem()) {
                        vm.tagFilter = if (name.equals(tag, ignoreCase = true)) null else name
                    }
                }
            }
        }

        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)) {
            if (shown.isEmpty()) {
                item(key = "empty") {
                    Text(
                        when {
                            notes.isEmpty() -> "아직 메모가 없어요. 아래에 바로 적어보세요."
                            query.isNotEmpty() -> "검색 결과가 없어요."
                            tag != null -> "#$tag 태그가 붙은 메모가 없어요."
                            else -> "이 폴더에는 메모가 없어요."
                        },
                        color = Muted, modifier = Modifier.animateItem().padding(vertical = 32.dp),
                    )
                }
            }
            if (pinned.isNotEmpty()) {
                item(key = "label-pinned") { SectionLabel("고정", Modifier.animateItem()) }
                items(pinned, key = { it.id }) { NoteRow(it, Modifier.animateItem(), childCount = childCounts[it.id] ?: 0) { vm.openNote(it) } }
            }
            if (recent.isNotEmpty()) {
                item(key = "label-recent") { SectionLabel("최근", Modifier.animateItem()) }
                items(recent, key = { it.id }) { NoteRow(it, Modifier.animateItem(), childCount = childCounts[it.id] ?: 0) { vm.openNote(it) } }
            }
        }

        QuickBar(onSave = vm::quickSave, onNew = { vm.newNote() })
    }
    SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 88.dp))
    }

    val folder = path.lastOrNull()
    when (dialog) {
        FolderDialogKind.Create -> NameDialog(
            if (folder == null) "새 폴더" else "'${folder.name}' 안에 새 폴더", "폴더 이름",
            onDismiss = { dialog = null },
        ) {
            vm.addFolder(it)
            dialog = null
        }
        FolderDialogKind.Rename -> if (folder != null) NameDialog("폴더 이름 바꾸기", "폴더 이름", initial = folder.name, confirm = "바꾸기",
            onDismiss = { dialog = null }) {
            vm.renameFolder(folder.id, it)
            dialog = null
        }
        FolderDialogKind.Delete -> if (folder != null) AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("'${folder.name}' 폴더를 지울까요?") },
            text = { Text("안에 있는 메모와 하위 폴더는 지우지 않고 '${path.dropLast(1).lastOrNull()?.name ?: "전체"}'(으)로 옮겨요.") },
            confirmButton = { TextButton(onClick = { vm.deleteFolder(folder.id); dialog = null }) { Text("폴더만 지우기") } },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("취소") } },
        )
        FolderDialogKind.RenameTag -> if (tag != null) NameDialog("모든 메모의 #$tag 바꾸기", "새 태그 이름", initial = tag, confirm = "바꾸기",
            onDismiss = { dialog = null }) {
            if (vm.renameTag(tag, it)) dialog = null
        }
        null -> {}
    }
}

private enum class FolderDialogKind { Create, Rename, Delete, RenameTag }

@Composable
private fun Crumb(label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, contentPadding = PaddingValues(horizontal = 8.dp)) {
        Text(label, color = Muted, fontSize = 13.sp, maxLines = 1)
    }
}

@Composable
private fun SearchField(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = BaseText.copy(color = Ink, fontSize = 15.sp),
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
fun TagPill(name: String, count: Int, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val press = remember { MutableInteractionSource() }
    val bg by animateColorAsState(if (selected) Accent else AccentSoft, tween(180), label = "tag")
    Surface(
        onClick = onClick,
        modifier = modifier.pressScale(press),
        shape = RoundedCornerShape(99.dp),
        color = bg,
        interactionSource = press,
    ) {
        Row(Modifier.height(36.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("#$name", color = if (selected) Ink else AccentText, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(" $count", color = if (selected) Ink else Muted, fontSize = 12.sp)
            if (selected) Text("  ✕", color = Ink, fontSize = 12.sp)
        }
    }
}

@Composable
fun Pill(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val press = remember { MutableInteractionSource() }
    val bg by animateColorAsState(if (selected) Accent else Color.White, tween(180), label = "pill")
    Surface(
        onClick = onClick,
        modifier = modifier.pressScale(press),
        interactionSource = press,
        shape = RoundedCornerShape(99.dp),
        color = bg,
        border = if (selected) null else BorderStroke(1.dp, Line),
    ) {
        Box(Modifier.height(36.dp).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
            Text(label, color = Ink, fontSize = 14.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
        }
    }
}

@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, color = Muted, fontSize = 12.sp, modifier = modifier.padding(top = 14.dp, bottom = 4.dp))
}

@Composable
fun NoteRow(note: Note, modifier: Modifier = Modifier, childCount: Int = 0, trailing: @Composable (() -> Unit)? = null, onClick: () -> Unit) {
    val press = remember { MutableInteractionSource() }
    Column(modifier.fillMaxWidth().pressScale(press, 0.98f).clickable(interactionSource = press, indication = LocalIndication.current, onClick = onClick)) {
        Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (note.pinned) {
                        Icon(Icons.Filled.Star, contentDescription = "고정됨", tint = AccentDark, modifier = Modifier.size(16.dp).padding(end = 4.dp))
                    }
                    Text(note.displayTitle, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                val meta = listOfNotNull(
                    formatWhen(note.updatedAt),
                    "하위 페이지 $childCount".takeIf { childCount > 0 },
                    note.preview().ifEmpty { null },
                ).joinToString(" · ")
                Text(
                    meta,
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
                textStyle = BaseText.copy(color = Ink, fontSize = 15.sp),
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
fun NameDialog(
    title: String,
    label: String,
    initial: String = "",
    confirm: String = "만들기",
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(name, { name = it }, label = { Text(label) }, singleLine = true) },
        confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onConfirm(name) }) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } },
    )
}

@Composable
fun TrashScreen(vm: MemoViewModel) {
    val trash by vm.trash.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding()) {
        TopBar(backLabel = "내 메모", onBack = vm::back)
        Text("휴지통", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Ink, modifier = Modifier.padding(horizontal = 20.dp))
        Text("지운 메모는 30일 동안 여기에 남아 있어요.", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
        LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)) {
            if (trash.isEmpty()) {
                item(key = "empty") { Text("휴지통이 비어 있어요.", color = Muted, modifier = Modifier.animateItem().padding(vertical = 32.dp)) }
            }
            items(trash, key = { it.id }) { note ->
                NoteRow(note, modifier = Modifier.animateItem(), trailing = { TextButton(onClick = { vm.restore(note) }) { Text("복원", color = AccentText) } }) {}
            }
        }
    }
}
