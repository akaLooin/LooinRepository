package com.looin.memo.ui

import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.ui.text.style.TextAlign
import kotlin.math.roundToInt
import android.app.Activity
import java.util.Locale
import java.time.format.DateTimeFormatter
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.LocalDate
import com.looin.memo.editor.SlashCommand
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import com.looin.memo.data.stripSpans
import androidx.compose.ui.window.PopupProperties
import com.looin.memo.data.MIXED
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.floor
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import com.looin.memo.export.ExportFormat
import com.looin.memo.export.ExportRequest
import kotlinx.coroutines.launch
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import com.looin.memo.MemoViewModel
import com.looin.memo.Notice
import com.looin.memo.data.BlockType
import com.looin.memo.data.ancestorIds
import com.looin.memo.data.backlinksTo
import com.looin.memo.data.descendantIds
import com.looin.memo.data.displayTitle
import com.looin.memo.data.flattenFolders
import com.looin.memo.data.folderPath
import com.looin.memo.data.extractLinks
import com.looin.memo.data.listNumbers
import com.looin.memo.data.extractTags
import com.looin.memo.data.tagCounts
import com.looin.memo.data.normalizeTag

private enum class Sheet { Folder, Parent, Versions, Export, ConfirmTrash, AddTag, Font }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditorScreen(vm: MemoViewModel, noteId: String) {
    val notes by vm.notes.collectAsStateWithLifecycle()
    val stored = notes.firstOrNull { it.id == noteId }
    val ed = vm.editor
    var menuOpen by remember { mutableStateOf(false) }
    var typeMenu by remember { mutableStateOf(false) }
    var sizeMenu by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf<Sheet?>(null) }
    val requesters = remember(noteId) { mutableMapOf<Long, FocusRequester>() }
    val snackbar = remember { SnackbarHostState() }

    val body = ed.body()
    val outgoing = remember(body) { extractLinks(body) }
    val myTags = remember(body, vm.editTitle) { extractTags(vm.editTitle + "\n" + stripSpans(body)) }
    val allTags = remember(notes) { tagCounts(notes).map { it.first } }
    val backlinks = remember(stored, notes) { stored?.let { backlinksTo(it, notes) }.orEmpty() }
    val folders by vm.folders.collectAsStateWithLifecycle()
    val children = remember(notes, noteId) { notes.filter { it.parentId == noteId }.sortedBy { it.createdAt } }
    val childCounts = remember(notes) { notes.groupingBy { it.parentId }.eachCount() }
    val byId = remember(notes) { notes.associateBy { it.id } }
    val ancestors = remember(notes, vm.editParentId, noteId) {
        val parentOf = notes.associate { it.id to it.parentId } + (noteId to vm.editParentId)
        ancestorIds(noteId, parentOf).mapNotNull { byId[it] }.reversed()
    }
    val folderTrail = remember(folders, vm.editFolderId) { folderPath(folders, vm.editFolderId) }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.attach(uri, image = true)
    }
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.attach(uri, image = false)
    }
    val choose: (BlockType) -> Unit = { type ->
        when (type) {
            BlockType.Image -> pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            BlockType.File -> pickFile.launch(arrayOf("*/*"))
            else -> ed.setType(type)
        }
    }
    val onDeleted = { vm.notice = Notice("지웠어요", undo = true) }
    val saveExport = rememberLauncherForActivityResult(CreateDocument()) { uri ->
        val req = vm.pendingExport
        vm.pendingExport = null
        if (uri != null && req != null) vm.saveExport(req, uri)
    }

    LaunchedEffect(ed.pendingFocus) {
        val id = ed.pendingFocus ?: return@LaunchedEffect
        withFrameNanos { } // 새 블록이 화면에 붙은 뒤에 옮긴다
        runCatching { requesters[id]?.requestFocus() }
        ed.pendingFocus = null
    }
    LaunchedEffect(vm.notice) {
        val n = vm.notice ?: return@LaunchedEffect
        val result = snackbar.showSnackbar(n.text, actionLabel = if (n.undo) "되돌리기" else null, duration = SnackbarDuration.Short)
        if (result == SnackbarResult.ActionPerformed) ed.undo()
        vm.notice = null
    }

    val focusManager = LocalFocusManager.current

    // '/' 메뉴에서 고른 명령을 실행한다.
    LaunchedEffect(ed.command) {
        val cmd = ed.command ?: return@LaunchedEffect
        ed.command = null
        val here = ed.focusedId
        when (cmd) {
            SlashCommand.Drawing -> vm.startDrawing()
            SlashCommand.SubPage -> vm.newChildPage()
            SlashCommand.Link -> ed.insertLink()
            SlashCommand.Date -> ed.insertText(LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy. M. d. (E)", Locale.KOREAN)))
            SlashCommand.Time -> ed.insertText(LocalTime.now().format(DateTimeFormatter.ofPattern("a h:mm", Locale.KOREAN)))
            SlashCommand.DateTime -> ed.insertText(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy. M. d. (E) a h:mm", Locale.KOREAN)))
            SlashCommand.Tag -> ed.insertText("#")
            SlashCommand.Big -> ed.setSize(24)
            SlashCommand.Huge -> ed.setSize(32)
            SlashCommand.Small -> ed.setSize(12)
            SlashCommand.NormalSize -> ed.setSize(null)
            SlashCommand.Duplicate -> here?.let(ed::duplicate)
            SlashCommand.MoveUp -> here?.let { ed.move(it, -1); ed.pendingFocus = it }
            SlashCommand.MoveDown -> here?.let { ed.move(it, 1); ed.pendingFocus = it }
            SlashCommand.Delete -> here?.let { ed.delete(it); onDeleted() }
            SlashCommand.ReadMode -> { focusManager.clearFocus(); vm.readMode = true }
            SlashCommand.Font -> sheet = Sheet.Font
            SlashCommand.Export -> sheet = Sheet.Export
            SlashCommand.Versions -> sheet = Sheet.Versions
            else -> cmd.type?.let(choose)
        }
    }
    val read = vm.readMode
    var insertMenu by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(Color.White)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            // 위 막대: 뒤로 · 제목 · 읽기/쓰기 · 넣기 · 더 보기
            Row(
                Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BarIcon(LineIcons.Back, "뒤로", onClick = vm::back)
                val titleStyle = BaseText.copy(color = Ink, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                // 제목도 본문과 같은 가는 커서를 쓴다(커서 위치를 알려고 TextFieldValue로 다룬다).
                var titleField by remember(noteId) { mutableStateOf(TextFieldValue(vm.editTitle, TextRange(vm.editTitle.length))) }
                val shownTitle = if (titleField.text == vm.editTitle) titleField else TextFieldValue(vm.editTitle, TextRange(vm.editTitle.length))
                var titleFocused by remember { mutableStateOf(false) }
                var titleLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
                val titleCursor = rememberBlink(titleFocused && !read && shownTitle.selection.collapsed, shownTitle.selection to shownTitle.text)
                BasicTextField(
                    value = shownTitle,
                    onValueChange = {
                        titleField = it
                        vm.onTitleChange(it.text)
                    },
                    readOnly = read,
                    textStyle = titleStyle,
                    singleLine = true,
                    cursorBrush = SolidColor(Color.Transparent),
                    onTextLayout = { titleLayout = it },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { ed.focusFirst() }),
                    modifier = Modifier.weight(1f).padding(start = 2.dp, end = 8.dp).onFocusChanged { titleFocused = it.isFocused },
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (vm.editTitle.isEmpty()) Text("제목", style = titleStyle.copy(color = Hint))
                            Box(
                                Modifier.thinCursor(
                                    layout = { titleLayout },
                                    offset = { shownTitle.selection.end },
                                    visible = { titleCursor },
                                    fontPx = { titleStyle.fontSize.toPx() },
                                ),
                            ) { inner() }
                        }
                    },
                )
                Crossfade(targetState = read, animationSpec = tween(160), label = "mode") { r ->
                    BarIcon(if (r) LineIcons.Pencil else LineIcons.Book, if (r) "쓰기 모드" else "읽기 모드") {
                        focusManager.clearFocus()
                        vm.readMode = !r
                    }
                }
                Box {
                    BarIcon(LineIcons.Plus, "넣기") { insertMenu = true }
                    DropdownMenu(expanded = insertMenu, onDismissRequest = { insertMenu = false }) {
                        MenuRow("그리기") { insertMenu = false; vm.startDrawing() }
                        MenuRow("이미지") { insertMenu = false; choose(BlockType.Image) }
                        MenuRow("파일") { insertMenu = false; choose(BlockType.File) }
                        MenuRow("표") { insertMenu = false; choose(BlockType.Table) }
                        MenuRow("구분선") { insertMenu = false; choose(BlockType.Divider) }
                        MenuRow("태그") { insertMenu = false; sheet = Sheet.AddTag }
                        MenuRow("메모 링크 [[ ]]") { insertMenu = false; ed.insertLink() }
                        MenuRow("하위 페이지") { insertMenu = false; vm.newChildPage() }
                    }
                }
                Box {
                    BarIcon(LineIcons.More, "더 보기") { menuOpen = true }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { SaveStatus(vm.saved) },
                            onClick = {},
                            enabled = false,
                        )
                        HorizontalDivider(color = Line)
                        if (stored != null) MenuRow(if (stored.pinned) "고정 해제" else "맨 위에 고정") { menuOpen = false; vm.togglePin(stored) }
                        MenuRow("폴더 이동") { menuOpen = false; sheet = Sheet.Folder }
                        MenuRow("다른 페이지 아래로 이동") { menuOpen = false; sheet = Sheet.Parent }
                        MenuRow("글꼴 설정") { menuOpen = false; sheet = Sheet.Font }
                        MenuRow("내보내기") { menuOpen = false; sheet = Sheet.Export }
                        MenuRow("버전 기록") { menuOpen = false; sheet = Sheet.Versions }
                        MenuRow("휴지통으로 이동") { menuOpen = false; sheet = Sheet.ConfirmTrash }
                    }
                }
            }
            HorizontalDivider(color = Line)

            val density = LocalDensity.current
            var viewportPx by remember { mutableIntStateOf(0) }
            var blocksPx by remember { mutableIntStateOf(0) }
            Column(
                Modifier
                    .weight(1f)
                    .onSizeChanged { viewportPx = it.height }
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
              Column(Modifier.fillMaxWidth().onSizeChanged { blocksPx = it.height }) {
                // 경로: 폴더 › 상위 페이지 › … (누르면 그리로)
                if (folderTrail.isNotEmpty() || ancestors.isNotEmpty()) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        var first = true
                        folderTrail.forEach { f ->
                            if (!first) Text("›", color = Muted, fontSize = 13.sp)
                            first = false
                            Crumb(f.name) { vm.openFolder(f.id) }
                        }
                        ancestors.forEach { n ->
                            if (!first) Text("›", color = Muted, fontSize = 13.sp)
                            first = false
                            Crumb(n.displayTitle) { vm.openNote(n) }
                        }
                    }
                }
                val numbers = listNumbers(ed.blocks.map { it.block })
                ed.blocks.forEachIndexed { i, eb ->
                    key(eb.id) {
                        // 새로 넣은 표·그림·이미지는 펼쳐지며 나타난다. 글 줄은 바로 보여서 입력이 느려 보이지 않게.
                        AppearOnInsert(fresh = !eb.block.type.isText && eb.id > ed.loadedMaxId) {
                            when {
                                eb.block.type.isText -> TextBlock(eb, numbers[i], ed, requesters.getOrPut(eb.id) { FocusRequester() }, choose, allTags, readOnly = read)
                                eb.block.type == BlockType.Table -> TableBlock(eb, ed, onDeleted, readOnly = read)
                                else -> MediaBlock(eb, ed, onDeleted, onEditDrawing = { vm.startDrawing(it) })
                            }
                        }
                    }
                }
              }

                // 빈 곳을 누르면 그 높이의 줄에서 바로 쓴다(엔터를 여러 번 누른 것처럼).
                // 화면 아래 끝까지 채워서 어디를 눌러도 반응한다.
                val rowPx = with(density) { vm.textPrefs.lineSp.sp.toPx() + 4.dp.toPx() }
                val restPx = viewportPx - blocksPx - with(density) { 48.dp.toPx() }
                val tapHeight = with(density) { restPx.toDp() }.coerceAtLeast(240.dp)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(tapHeight)
                        .pointerInput(read) {
                            if (!read) detectTapGestures { pos -> ed.focusRowBelowEnd(floor(pos.y / rowPx).toInt()) }
                        },
                )

                if (children.isNotEmpty()) {
                    SmallLabel("하위 페이지")
                    children.forEach { child -> NoteRow(child, childCount = childCounts[child.id] ?: 0) { vm.openNote(child) } }
                }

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
                Spacer(Modifier.height(24.dp))
            }

            if (read) Spacer(Modifier.windowInsetsPadding(WindowInsets.navigationBars))
            // 아래 도구 막대: 읽기 모드에서는 아래로 미끄러져 사라진다.
            AnimatedVisibility(
                visible = !read,
                enter = expandVertically(tween(220), expandFrom = Alignment.Top) + fadeIn(tween(220)),
                exit = shrinkVertically(tween(180), shrinkTowards = Alignment.Top) + fadeOut(tween(140)),
            ) {
                // 아래 도구 막대: 자주 쓰는 것만 아이콘으로
                Column(Modifier.background(Color.White).windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))) {
                    HorizontalDivider(color = Line)
                    Row(
                        Modifier.fillMaxWidth().height(60.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        // 손글씨는 원으로 강조
                        Box(
                            Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .border(1.dp, Line, CircleShape)
                                .clickable(onClickLabel = "그리기") { vm.startDrawing() },
                            contentAlignment = Alignment.Center,
                        ) { Icon(LineIcons.Scribble, contentDescription = "그리기", tint = Ink, modifier = Modifier.size(22.dp)) }
                        Spacer(Modifier.width(4.dp))
                        ToolIcon(LineIcons.Checkbox, "체크리스트") { choose(BlockType.Todo) }
                        ToolIcon(LineIcons.Bullets, "글머리 목록") { choose(BlockType.Bullet) }
                        Box {
                            Box(
                                Modifier.size(width = 56.dp, height = 44.dp).clip(RoundedCornerShape(10.dp)).clickable(onClickLabel = "글자 종류") { typeMenu = true },
                                contentAlignment = Alignment.Center,
                            ) { Text("Aa ▾", color = Ink, fontSize = 17.sp) }
                            DropdownMenu(expanded = typeMenu, onDismissRequest = { typeMenu = false }) {
                                BLOCK_CHOICES.forEach { (label, type) -> MenuRow(label) { typeMenu = false; choose(type) } }
                            }
                        }
                        // 글자 크기(pt): 삼성 노트의 "15 ▾"처럼. 고른 글자에, 고른 게 없으면 이어서 칠 글자에 적용된다.
                        // 메뉴가 입력 포커스를 가져가지 않게 해서 골라 둔 글자가 풀리지 않는다.
                        Box {
                            val here = ed.sizeAtCursor()
                            val label = when (here) {
                                MIXED -> "–"
                                null -> "${vm.textPrefs.size}"
                                else -> "$here"
                            }
                            Box(
                                Modifier.size(width = 56.dp, height = 44.dp).clip(RoundedCornerShape(10.dp)).clickable(onClickLabel = "글자 크기") { sizeMenu = true },
                                contentAlignment = Alignment.Center,
                            ) { Text("$label ▾", color = if (here != null) AccentText else Ink, fontSize = 17.sp, fontWeight = if (here != null) FontWeight.SemiBold else FontWeight.Normal) }
                            DropdownMenu(
                                expanded = sizeMenu,
                                onDismissRequest = { sizeMenu = false },
                                properties = PopupProperties(focusable = false),
                                modifier = Modifier.heightIn(max = 380.dp),
                            ) {
                                DropdownMenuItem(
                                    text = { Text("기본 (${vm.textPrefs.size})", color = if (here == null) AccentText else Ink, fontWeight = if (here == null) FontWeight.Bold else FontWeight.Normal) },
                                    onClick = { sizeMenu = false; ed.setSize(null) },
                                )
                                HorizontalDivider(color = Line)
                                TextPrefs.SIZES.forEach { pt ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                "$pt",
                                                color = if (pt == here) AccentText else Ink,
                                                fontWeight = if (pt == here) FontWeight.Bold else FontWeight.Normal,
                                            )
                                        },
                                        onClick = { sizeMenu = false; ed.setSize(pt) },
                                    )
                                }
                                HorizontalDivider(color = Line)
                                MenuRow("글꼴 설정…") { sizeMenu = false; sheet = Sheet.Font }
                            }
                        }
                        ToolIcon(LineIcons.Image, "이미지") { choose(BlockType.Image) }
                        ToolIcon(LineIcons.Table, "표") { choose(BlockType.Table) }
                        ToolIcon(LineIcons.Tag, "태그") { sheet = Sheet.AddTag }
                        ToolIcon(LineIcons.Link, "메모 링크") { ed.insertLink() }
                        ToolIcon(LineIcons.Attach, "파일") { choose(BlockType.File) }
                        ToolIcon(LineIcons.Outdent, "내어쓰기") { ed.indent(-1) }
                        ToolIcon(LineIcons.Indent, "들여쓰기") { ed.indent(1) }
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 64.dp))
    }

    when (sheet) {
        Sheet.Folder -> FolderDialog(vm) { sheet = null }
        Sheet.Font -> FontSheet(vm) { sheet = null }
        Sheet.Parent -> ParentDialog(vm, noteId) { sheet = null }
        Sheet.Versions -> VersionSheet(vm, noteId) { sheet = null }
        Sheet.Export -> ExportSheet(vm, onSave = { req ->
            sheet = null
            vm.pendingExport = req
            saveExport.launch(req)
        }) { sheet = null }
        Sheet.AddTag -> AddTagDialog(allTags.filter { t -> myTags.none { it.equals(t, ignoreCase = true) } }, onDismiss = { sheet = null }) {
            if (vm.addTag(it)) sheet = null
        }
        Sheet.ConfirmTrash -> AlertDialog(
            onDismissRequest = { sheet = null },
            title = { Text("휴지통으로 이동할까요?") },
            text = {
                val count = remember(notes) { descendantIds(noteId, notes.map { it.id to it.parentId }).size - 1 }
                Text(
                    (if (count > 0) "하위 페이지 ${count}개도 함께 옮겨져요. " else "") +
                        "30일 안에는 휴지통에서 복원할 수 있어요.",
                )
            },
            confirmButton = { TextButton(onClick = { sheet = null; vm.trashCurrent() }) { Text("이동") } },
            dismissButton = { TextButton(onClick = { sheet = null }) { Text("취소") } },
        )
        null -> {}
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddTagDialog(existing: List<String>, onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    val valid = normalizeTag(text) != null
    val typed = text.trim().trimStart('#')
    val suggestions = existing.filter { typed.isEmpty() || it.contains(typed, ignoreCase = true) }.take(12)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("태그 붙이기") },
        text = {
            Column {
                OutlinedTextField(
                    text, { text = it },
                    label = { Text("태그 이름") },
                    prefix = { Text("#") },
                    singleLine = true,
                    isError = text.isNotBlank() && !valid,
                    supportingText = { Text(if (text.isNotBlank() && !valid) "글자·숫자·_·-·/ 만 쓸 수 있어요" else "/로 나누면 하위 태그예요 (업무/회의)") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (valid) onAdd(text) }),
                )
                if (suggestions.isNotEmpty()) {
                    Text("쓰던 태그", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp, bottom = 6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        suggestions.forEach { t ->
                            Surface(onClick = { onAdd(t) }, shape = RoundedCornerShape(8.dp), color = AccentSoft) {
                                Box(Modifier.heightIn(min = 32.dp).padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                                    Text("#$t", color = AccentText, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(enabled = valid, onClick = { onAdd(text) }) { Text("붙이기") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } },
    )
}

@Composable
private fun ToolIcon(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = label, tint = Ink, modifier = Modifier.size(24.dp)) }
}

/** 글꼴 설정: 크기(pt)·줄 간격·글꼴. 바꾸면 모든 메모에 바로 적용되고 아래 미리보기로 확인한다. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun FontSheet(vm: MemoViewModel, onDone: () -> Unit) {
    val p = vm.textPrefs
    ModalBottomSheet(onDismissRequest = onDone, containerColor = Color.White) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Text("글꼴 설정", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Ink)
            Text("모든 메모의 기본 글자 모양이에요. 단어만 크기를 바꾸려면 글자를 고르고 아래 막대의 크기 버튼을 누르세요.", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))

            SmallLabel("기본 글자 크기")
            Row(verticalAlignment = Alignment.CenterVertically) {
                StepButton("−", enabled = p.size > TextPrefs.MIN) { vm.updateTextPrefs(p.copy(size = p.size - 1)) }
                Text("${p.size}pt", color = Ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(64.dp), textAlign = TextAlign.Center)
                StepButton("+", enabled = p.size < TextPrefs.MAX) { vm.updateTextPrefs(p.copy(size = p.size + 1)) }
                Spacer(Modifier.weight(1f))
                if (p.size != TextPrefs.DEFAULT_SIZE) {
                    TextButton(onClick = { vm.updateTextPrefs(p.copy(size = TextPrefs.DEFAULT_SIZE)) }) { Text("기본 크기", color = AccentText) }
                }
            }
            Slider(
                value = p.size.toFloat(),
                onValueChange = { vm.updateTextPrefs(p.copy(size = it.roundToInt())) },
                valueRange = TextPrefs.MIN.toFloat()..TextPrefs.MAX.toFloat(),
                steps = TextPrefs.MAX - TextPrefs.MIN - 1,
                colors = SliderDefaults.colors(thumbColor = AccentDark, activeTrackColor = Accent, inactiveTrackColor = Line,
                    activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent),
            )

            SmallLabel("줄 간격")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LineSpacing.entries.forEach { s -> Pill(s.label, p.spacing == s) { vm.updateTextPrefs(p.copy(spacing = s)) } }
            }
            SmallLabel("글꼴")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NoteFont.entries.forEach { f -> Pill(f.label, p.font == f) { vm.updateTextPrefs(p.copy(font = f)) } }
            }

            SmallLabel("미리보기")
            Column(
                Modifier.fillMaxWidth().border(1.dp, Line, RoundedCornerShape(12.dp)).padding(16.dp),
            ) {
                Text("오늘 할 일", style = p.style(1.3125f, FontWeight.Bold))
                Text("페네노트로 생각을 빠르게 적어요.\n줄 간격과 글자 크기를 확인해 보세요.", style = p.style())
            }
        }
    }
}

@Composable
private fun StepButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = Color.White,
        border = BorderStroke(1.dp, Line),
        modifier = Modifier.size(40.dp),
    ) {
        Box(contentAlignment = Alignment.Center) { Text(label, color = if (enabled) Ink else Hint, fontSize = 20.sp) }
    }
}

@Composable
private fun MenuRow(label: String, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(label) }, onClick = onClick)
}

@Composable
private fun SmallLabel(text: String) {
    Text(text, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
}

@Composable
private fun FolderDialog(vm: MemoViewModel, onDone: () -> Unit) {
    val folders by vm.folders.collectAsStateWithLifecycle()
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text("폴더 이동") },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                FolderChoice("폴더 없음", vm.editFolderId == null) { vm.moveCurrentToFolder(null); onDone() }
                flattenFolders(folders).forEach { (f, depth) ->
                    FolderChoice(f.name, vm.editFolderId == f.id, depth) { vm.moveCurrentToFolder(f.id); onDone() }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDone) { Text("닫기") } },
    )
}

@Composable
private fun FolderChoice(name: String, selected: Boolean, depth: Int = 0, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .background(if (selected) AccentSoft else Color.Transparent, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(start = 12.dp + 18.dp * depth, end = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(name, color = Ink, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
    }
}

/** 이 페이지를 어느 페이지 아래로 옮길지 고른다. 자기 자신과 자기 하위 페이지는 목록에서 뺀다. */
@Composable
private fun ParentDialog(vm: MemoViewModel, noteId: String, onDone: () -> Unit) {
    val notes by vm.notes.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    val blocked = remember(notes, noteId) { descendantIds(noteId, notes.map { it.id to it.parentId }) }
    val candidates = remember(notes, blocked, query) {
        notes.filter { it.id !in blocked && it.displayTitle.contains(query.trim(), ignoreCase = true) }
    }
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text("어느 페이지 아래로 옮길까요?") },
        text = {
            Column {
                OutlinedTextField(query, { query = it }, label = { Text("페이지 찾기") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                LazyColumn(Modifier.heightIn(max = 360.dp).padding(top = 8.dp)) {
                    item { FolderChoice("최상위 페이지로 (상위 없음)", vm.editParentId == null) { vm.moveCurrentUnder(null); onDone() } }
                    items(candidates, key = { it.id }) { n ->
                        FolderChoice(n.displayTitle, vm.editParentId == n.id) { vm.moveCurrentUnder(n.id); onDone() }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDone) { Text("닫기") } },
    )
}

@Composable
private fun Crumb(label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, contentPadding = PaddingValues(horizontal = 6.dp)) {
        Text(label, color = Muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 160.dp))
    }
}

/** 저장 위치를 고르는 시스템 화면. 형식마다 이름과 종류가 달라서 직접 만든다. */
private class CreateDocument : ActivityResultContract<ExportRequest, Uri?>() {
    override fun createIntent(context: Context, input: ExportRequest) =
        Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType(input.mime)
            .putExtra(Intent.EXTRA_TITLE, input.fileName)

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
        if (resultCode == Activity.RESULT_OK) intent?.data else null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExportSheet(vm: MemoViewModel, onSave: (ExportRequest) -> Unit, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDone, containerColor = Color.White) {
        Text("내보내기", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Ink, modifier = Modifier.padding(horizontal = 20.dp))
        Text("지금 보이는 내용 그대로 파일로 만들어요. 원본 메모는 바뀌지 않아요.", color = Muted, fontSize = 13.sp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
        Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
            ExportFormat.entries.forEach { format ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(format.label, color = Ink, fontWeight = FontWeight.Medium)
                        Text(format.description, color = Muted, fontSize = 13.sp)
                    }
                    TextButton(enabled = !busy, onClick = {
                        onSave(vm.exportRequest(format))
                    }) { Text("저장", color = AccentText) }
                    TextButton(enabled = !busy, onClick = {
                        val req = vm.exportRequest(format)
                        busy = true
                        scope.launch {
                            val file = vm.exportForShare(req)
                            busy = false
                            if (file != null) {
                                val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", file)
                                val send = Intent(Intent.ACTION_SEND)
                                    .setType(req.mime)
                                    .putExtra(Intent.EXTRA_STREAM, uri)
                                    .putExtra(Intent.EXTRA_SUBJECT, req.fileName)
                                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                send.clipData = ClipData.newRawUri(req.fileName, uri)
                                runCatching { ctx.startActivity(Intent.createChooser(send, req.fileName)) }
                                onDone()
                            }
                        }
                    }) { Text("공유", color = Ink) }
                }
                HorizontalDivider(color = Line)
            }
            if (busy) Text("파일을 만드는 중…", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
            Spacer(Modifier.height(16.dp))
        }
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
                            (v.title + " " + stripSpans(v.body)).replace('\n', ' ').trim().ifEmpty { "(빈 메모)" },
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
