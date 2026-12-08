package com.looin.memo.ui

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import com.looin.memo.data.parseStyled
import androidx.compose.runtime.LaunchedEffect
import com.looin.memo.data.SizeSpan
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.text.TextLayoutResult
import kotlinx.coroutines.delay
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.PopupProperties
import com.looin.memo.data.Attachments
import com.looin.memo.data.BlockType
import com.looin.memo.data.tagQueryAt
import com.looin.memo.draw.inkRefFor
import com.looin.memo.editor.BlockEditor
import com.looin.memo.editor.EditBlock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val Hint = Color(0xFF8A8A85)

/** 도구 모음과 '/' 메뉴에서 고를 수 있는 블록. */
val BLOCK_CHOICES = listOf(
    "본문" to BlockType.Paragraph,
    "제목 1" to BlockType.H1,
    "제목 2" to BlockType.H2,
    "제목 3" to BlockType.H3,
    "글머리 목록" to BlockType.Bullet,
    "번호 목록" to BlockType.Numbered,
    "체크리스트" to BlockType.Todo,
    "인용" to BlockType.Quote,
    "콜아웃" to BlockType.Callout,
    "코드" to BlockType.Code,
    "구분선" to BlockType.Divider,
    "표" to BlockType.Table,
    "이미지" to BlockType.Image,
    "파일" to BlockType.File,
)

private val MARKER_W = 30.dp
private val CODE_BG = Color(0xFFF3F3F1)

/** 글자 모양은 글꼴 설정(크기·줄 간격·글꼴)을 따른다. 제목은 본문보다 비율로 크다. */
private fun styleFor(type: BlockType, checked: Boolean, p: TextPrefs): TextStyle {
    val body = p.style()
    return when (type) {
        BlockType.H1 -> p.style(1.625f, FontWeight.Bold).copy(lineHeight = (p.size * 1.625f * 1.3f).sp)
        BlockType.H2 -> p.style(1.3125f, FontWeight.Bold).copy(lineHeight = (p.size * 1.3125f * 1.38f).sp)
        BlockType.H3 -> p.style(1.125f, FontWeight.SemiBold).copy(lineHeight = (p.size * 1.125f * 1.45f).sp)
        BlockType.Quote -> body.copy(color = Color(0xFF3A3A3A))
        BlockType.Code -> p.style(0.9f).copy(fontFamily = FontFamily.Monospace, lineHeight = (p.size * 0.9f * 1.5f).sp, color = Color(0xFF2B2B2B))
        BlockType.Todo -> if (checked) body.copy(color = Muted, textDecoration = TextDecoration.LineThrough) else body
        else -> body
    }
}

/** 커서: 삼성 노트처럼 가늘고(1.5dp) 글자 높이만큼만(줄 간격은 빼고). */
private val CURSOR_W = 1.5.dp
private const val CURSOR_H = 1.4f // 글자 크기의 배수
private const val BLINK_MS = 500L

/** 깜빡임 상태. 글자를 치거나 커서를 옮기면([restart]가 바뀌면) 다시 켜진 채로 시작한다. */
@Composable
internal fun rememberBlink(show: Boolean, restart: Any?): Boolean {
    var on by remember { mutableStateOf(true) }
    LaunchedEffect(show, restart) {
        on = true
        while (show) {
            delay(BLINK_MS)
            on = !on
        }
    }
    return show && on
}

/**
 * 가는 커서를 그린다(입력칸의 기본 커서는 투명하게 두고 쓴다). [offset]은 화면에 그려진 글 기준 위치,
 * [fontPx]는 커서 자리 글자의 크기(px). 줄 높이 안에서 가운데에 글자 크기의 1.4배 높이로 그린다.
 */
internal fun Modifier.thinCursor(
    layout: () -> TextLayoutResult?,
    offset: () -> Int,
    visible: () -> Boolean,
    fontPx: androidx.compose.ui.unit.Density.() -> Float,
): Modifier = drawWithContent {
    drawContent()
    if (!visible()) return@drawWithContent
    val l = layout() ?: return@drawWithContent
    val line = l.getCursorRect(offset().coerceIn(0, l.layoutInput.text.length))
    val h = (fontPx() * CURSOR_H).coerceAtMost(line.height)
    val w = CURSOR_W.toPx()
    val x = line.left.coerceIn(0f, (size.width - w).coerceAtLeast(0f))
    drawRect(AccentDark, Offset(x, line.center.y - h / 2), Size(w, h))
}

/** 큰 글자가 있으면 줄 높이도 그 비율로 키운다(위아래 줄과 겹치지 않게). */
internal fun TextStyle.fitSizes(sizes: List<SizeSpan>): TextStyle {
    val biggest = sizes.maxOfOrNull { it.size } ?: return this
    return if (biggest > fontSize.value) copy(lineHeight = (biggest * lineHeight.value / fontSize.value).sp) else this
}

private fun placeholderFor(type: BlockType): String = when (type) {
    BlockType.H1 -> "제목 1"
    BlockType.H2 -> "제목 2"
    BlockType.H3 -> "제목 3"
    BlockType.Todo -> "할 일"
    BlockType.Quote -> "인용"
    BlockType.Callout -> "강조할 내용"
    BlockType.Code -> "코드"
    BlockType.Bullet, BlockType.Numbered -> "목록"
    else -> ""
}

/**
 * [[메모 링크]]는 연한 초록 배경, #태그는 초록 글자, 크기를 바꾼 글자는 그 크기로 보여준다.
 * 글자 위치는 그대로라 커서와 어긋나지 않는다. 입력칸 맨 앞의 보이지 않는 글자 때문에 크기 구간은 한 칸 밀린다.
 */
private class LinkHighlight(private val sizes: List<SizeSpan>, private val shift: Int = 1) : VisualTransformation {
    override fun equals(other: Any?) = other is LinkHighlight && other.sizes == sizes && other.shift == shift
    override fun hashCode() = sizes.hashCode() * 31 + shift

    private val LINK = Regex("""\[\[[^\[\]\n]+]]""")
    private val TAG = Regex("""(?<![^\s\u200B])#[\p{L}\p{N}_\-/]*[\p{L}_][\p{L}\p{N}_\-/]*""")
    override fun filter(text: AnnotatedString): TransformedText {
        val links = LINK.findAll(text.text).toList()
        val tags = TAG.findAll(text.text).toList()
        if (links.isEmpty() && tags.isEmpty() && sizes.isEmpty()) return TransformedText(text, OffsetMapping.Identity)
        val styled = buildAnnotatedString {
            append(text)
            val n = text.length
            sizes.forEach { s ->
                val a = (s.start + shift).coerceAtMost(n)
                val e = (s.end + shift).coerceAtMost(n)
                if (a < e) addStyle(SpanStyle(fontSize = s.size.sp), a, e)
            }
            links.forEach { addStyle(SpanStyle(background = AccentSoft), it.range.first, it.range.last + 1) }
            tags.forEach { addStyle(SpanStyle(color = AccentText, fontWeight = FontWeight.Medium), it.range.first, it.range.last + 1) }
        }
        return TransformedText(styled, OffsetMapping.Identity)
    }
}

@Composable
fun TextBlock(
    eb: EditBlock,
    number: Int,
    ed: BlockEditor,
    requester: FocusRequester,
    onChoose: (BlockType) -> Unit,
    allTags: List<String> = emptyList(),
    readOnly: Boolean = false,
) {
    val b = eb.block
    var focused by remember { mutableStateOf(false) }
    var tagDismissed by remember { mutableStateOf<String?>(null) }
    val prefs = LocalTextPrefs.current
    val baseStyle = styleFor(b.type, b.checked, prefs)
    // 큰 글자가 있는 줄은 줄 높이도 그만큼 키워서 위아래 줄과 겹치지 않게 한다.
    val style = baseStyle.fitSizes(b.sizes)
    val look = remember(b.sizes, b.type) { if (b.type == BlockType.Code) VisualTransformation.None else LinkHighlight(b.sizes) }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    // 깜빡임: 글자를 치거나 커서를 옮기면 다시 켜진 채로 시작한다.
    val cursorOn = rememberBlink(focused && !readOnly && eb.field.selection.collapsed, eb.field.selection to eb.field.text)
    val top = when (b.type) {
        BlockType.H1 -> 18.dp
        BlockType.H2 -> 14.dp
        BlockType.H3 -> 10.dp
        BlockType.Callout, BlockType.Code -> 6.dp
        else -> 2.dp
    }
    val bottom = if (b.type == BlockType.Callout || b.type == BlockType.Code) 6.dp else 2.dp
    val frame = when (b.type) {
        BlockType.Quote -> Modifier.drawBehind { drawRect(Line, size = Size(3.dp.toPx(), size.height)) }.padding(start = 15.dp)
        // 콜아웃: 옅은 상자 + 앞에 전구. 코드: 회색 상자 + 고정폭 글씨.
        BlockType.Callout -> Modifier.clip(RoundedCornerShape(10.dp)).background(Paper).padding(horizontal = 12.dp, vertical = 10.dp)
        BlockType.Code -> Modifier.clip(RoundedCornerShape(8.dp)).background(CODE_BG).border(1.dp, Line, RoundedCornerShape(8.dp)).padding(12.dp)
        else -> Modifier
    }

    Row(Modifier.fillMaxWidth().padding(top = top, bottom = bottom).then(frame), verticalAlignment = Alignment.Top) {
        if (b.indent > 0) Spacer(Modifier.width(22.dp * b.indent))
        when (b.type) {
            // 글머리·번호·체크 칸은 모두 같은 폭이라 글자 시작이 한 줄로 맞는다
            BlockType.Bullet -> Text("•", style = style, modifier = Modifier.width(MARKER_W).padding(start = 5.dp))
            BlockType.Numbered -> Text("$number.", style = style, modifier = Modifier.widthIn(min = MARKER_W).padding(end = 6.dp))
            BlockType.Todo -> TodoBox(b.checked) { ed.toggleChecked(eb.id) }
            BlockType.Callout -> Text("💡", style = style.copy(fontSize = (style.fontSize.value * 1.05f).sp), modifier = Modifier.padding(end = 10.dp))
            else -> {}
        }
        Box(Modifier.weight(1f)) {
            BasicTextField(
                value = eb.field,
                onValueChange = { ed.onFieldChange(eb.id, it) },
                readOnly = readOnly,
                textStyle = style,
                cursorBrush = SolidColor(Color.Transparent), // 기본 커서 대신 아래에서 직접 그린다
                visualTransformation = look,
                onTextLayout = { layout = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(requester)
                    .onFocusChanged {
                        focused = it.isFocused
                        if (it.isFocused) {
                            ed.focusedId = eb.id
                            ed.focusedCell = null
                        }
                    },
                decorationBox = { inner ->
                    Box(
                        Modifier.thinCursor(
                            layout = { layout },
                            offset = { eb.field.selection.end },
                            visible = { cursorOn },
                            fontPx = { ed.cursorSize(eb.id)?.sp?.toPx() ?: style.fontSize.toPx() },
                        ),
                    ) {
                        // 빈 본문 줄에는 안내를 띄우지 않는다. 메모가 통째로 비었을 때만 하나.
                        val hint = if (b.type == BlockType.Paragraph) {
                            if (ed.blocks.size == 1 && !readOnly) "메모 입력" else null
                        } else placeholderFor(b.type)
                        if (b.text.isEmpty() && hint != null) {
                            Text(hint, style = style.copy(color = Hint, textDecoration = null))
                        }
                        inner()
                    }
                },
            )
            // '/' 명령 메뉴(노션처럼). 줄 처음이나 띄어쓰기 뒤의 '/'에서 열린다. 엔터로 맨 위 항목.
            val slash = if (focused && !readOnly) ed.slashMenu(eb.id) else null
            SlashMenu(
                expanded = slash != null,
                commands = slash?.second.orEmpty(),
                grouped = slash != null && slash.second.size == com.looin.memo.editor.SlashCommand.entries.size,
                onDismiss = { ed.closeSlash(eb.id) },
                onPick = { ed.runSlash(eb.id, it) },
            )
            // "#"을 치면 쓰던 태그를 보여준다
            val tagQuery = if (focused && eb.field.selection.collapsed) tagQueryAt(eb.field.text, eb.field.selection.end) else null
            val tagChoices = tagQuery?.let { (_, typed) ->
                allTags.filter { it.startsWith(typed, ignoreCase = true) && !it.equals(typed, ignoreCase = true) }.take(6)
            }.orEmpty()
            DropdownMenu(
                expanded = slash == null && tagChoices.isNotEmpty() && eb.field.text != tagDismissed,
                onDismissRequest = { tagDismissed = eb.field.text },
                properties = PopupProperties(focusable = false),
            ) {
                tagChoices.forEach { t ->
                    DropdownMenuItem(text = { Text("#$t", color = AccentText) }, onClick = { ed.completeTag(eb.id, t) })
                }
            }
        }
    }
}

@Composable
private fun TodoBox(checked: Boolean, onToggle: () -> Unit) {
    Box(
        Modifier
            .size(width = MARKER_W, height = 26.dp)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle() }),
        contentAlignment = Alignment.CenterStart,
    ) {
        val fill by animateColorAsState(if (checked) Accent else Color.Transparent, tween(160), label = "fill")
        val edge by animateColorAsState(if (checked) AccentDark else Muted, tween(160), label = "edge")
        Box(
            Modifier
                .size(18.dp)
                .background(fill, RoundedCornerShape(4.dp))
                .border(1.5.dp, edge, RoundedCornerShape(4.dp)),
            contentAlignment = Alignment.Center,
        ) {
            // 체크 표시는 톡 튀어나오듯이
            AnimatedVisibility(
                visible = checked,
                enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)) + fadeIn(tween(120)),
                exit = scaleOut(tween(120)) + fadeOut(tween(120)),
            ) { Icon(Icons.Filled.Check, contentDescription = null, tint = Ink, modifier = Modifier.size(14.dp)) }
        }
    }
}

private val CELL_W = 128.dp

/** 표 칸 하나. 칸 글은 저장 형식(크기 표시 포함)이고, 화면에는 글자만 보이며 크기는 모양으로 입힌다. */
@Composable
private fun TableCell(id: Long, r: Int, c: Int, raw: String, ed: BlockEditor, base: TextStyle, readOnly: Boolean) {
    val (plain, sizes) = remember(raw) { parseStyled(raw) }
    var field by remember { mutableStateOf(TextFieldValue(plain)) }
    // 되돌리기처럼 밖에서 칸 글이 바뀌면 그 글로 맞춘다(커서는 끝으로).
    val shown = if (field.text == plain) field else TextFieldValue(plain, TextRange(plain.length))
    var focused by remember { mutableStateOf(false) }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val style = base.fitSizes(sizes)
    val look = remember(sizes) { LinkHighlight(sizes, shift = 0) }
    val cursorOn = rememberBlink(focused && !readOnly && shown.selection.collapsed, shown.selection to shown.text)
    BasicTextField(
        value = shown,
        onValueChange = {
            field = it
            ed.editCell(id, r, c, it)
        },
        readOnly = readOnly,
        textStyle = style,
        cursorBrush = SolidColor(Color.Transparent),
        visualTransformation = look,
        onTextLayout = { layout = it },
        modifier = Modifier
            .width(CELL_W)
            .heightIn(min = 40.dp)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) ed.focusCell(id, r, c, shown.selection)
            }
            .padding(horizontal = 10.dp, vertical = 10.dp),
        decorationBox = { inner ->
            Box(
                Modifier.thinCursor(
                    layout = { layout },
                    offset = { shown.selection.end },
                    visible = { cursorOn },
                    fontPx = { ed.cellCursorSize(id, r, c)?.sp?.toPx() ?: style.fontSize.toPx() },
                ),
            ) { inner() }
        },
    )
}

@Composable
fun TableBlock(eb: EditBlock, ed: BlockEditor, onDeleted: () -> Unit, readOnly: Boolean = false) {
    val rows = eb.block.rows
    var menu by remember { mutableStateOf(false) }
    val prefs = LocalTextPrefs.current
    val cellStyle = prefs.style(0.875f).copy(lineHeight = (prefs.size * 0.875f * 1.43f).sp)
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Box(Modifier.horizontalScroll(rememberScrollState())) {
            Column(Modifier.border(1.dp, Line, RoundedCornerShape(6.dp)).clip(RoundedCornerShape(6.dp))) {
                rows.forEachIndexed { r, cells ->
                    Row(
                        Modifier
                            .background(if (r == 0) Paper else Color.White)
                            .drawBehind {
                                val w = CELL_W.toPx()
                                for (k in 1 until cells.size) drawLine(Line, Offset(k * w, 0f), Offset(k * w, size.height), 1.dp.toPx())
                                if (r < rows.lastIndex) drawLine(Line, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
                            },
                        verticalAlignment = Alignment.CenterVertically, // 한 칸에 큰 글자가 있어도 옆 칸 글이 가운데에
                    ) {
                        cells.forEachIndexed { c, raw ->
                            TableCell(eb.id, r, c, raw, ed, cellStyle.copy(fontWeight = if (r == 0) FontWeight.SemiBold else FontWeight.Normal), readOnly)
                        }
                    }
                }
            }
        }
        if (!readOnly) Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            SmallAction("+ 행") { ed.addRow(eb.id) }
            SmallAction("+ 열") { ed.addColumn(eb.id) }
            Box {
                SmallAction("표 메뉴") { menu = true }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    MenuItem("마지막 행 삭제") { menu = false; ed.removeRow(eb.id); onDeleted() }
                    MenuItem("마지막 열 삭제") { menu = false; ed.removeColumn(eb.id); onDeleted() }
                    MenuItem("위로 이동") { menu = false; ed.move(eb.id, -1) }
                    MenuItem("아래로 이동") { menu = false; ed.move(eb.id, 1) }
                    MenuItem("아래에 줄 추가") { menu = false; ed.addTextBelow(eb.id) }
                    MenuItem("표 삭제") { menu = false; ed.delete(eb.id); onDeleted() }
                }
            }
        }
    }
}

/** 구분선, 이미지, 파일. 누르면 메뉴가 열린다. */
@Composable
fun MediaBlock(eb: EditBlock, ed: BlockEditor, onDeleted: () -> Unit, onEditDrawing: (Long) -> Unit = {}) {
    val ctx = LocalContext.current
    val b = eb.block
    var menu by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        val open = Modifier.clickable(onClickLabel = "블록 메뉴") { menu = true }
        when (b.type) {
            BlockType.Divider -> Box(open.fillMaxWidth().height(28.dp), contentAlignment = Alignment.Center) {
                HorizontalDivider(color = Line)
            }
            BlockType.Image -> AttachmentImage(b.ref, b.text, open)
            else -> Row(
                open.fillMaxWidth().border(1.dp, Line, RoundedCornerShape(8.dp)).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(b.text.ifEmpty { "첨부 파일" }, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    val size = remember(b.ref) { Attachments.sizeText(ctx, b.ref) }
                    Text(if (size == null) "파일을 찾을 수 없어요" else "$size · 눌러서 열기", color = Muted, fontSize = 13.sp)
                }
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            val isDrawing = b.type == BlockType.Image && inkRefFor(b.ref) != null
            if (isDrawing) MenuItem("그림 고치기") { menu = false; onEditDrawing(eb.id) }
            if (b.type != BlockType.Divider) MenuItem("열기") { menu = false; Attachments.open(ctx, b.ref) }
            MenuItem("위로 이동") { menu = false; ed.move(eb.id, -1) }
            MenuItem("아래로 이동") { menu = false; ed.move(eb.id, 1) }
            MenuItem("아래에 줄 추가") { menu = false; ed.addTextBelow(eb.id) }
            MenuItem("삭제") { menu = false; ed.delete(eb.id); onDeleted() }
        }
    }
}

private sealed interface ImageLoad {
    data object Loading : ImageLoad
    data object Missing : ImageLoad
    data class Ready(val bitmap: ImageBitmap) : ImageLoad
}

@Composable
private fun AttachmentImage(ref: String, name: String, modifier: Modifier) {
    val ctx = LocalContext.current.applicationContext
    val state by produceState<ImageLoad>(Attachments.cached(ref)?.let { ImageLoad.Ready(it) } ?: ImageLoad.Loading, ref) {
        if (value is ImageLoad.Ready) return@produceState
        value = withContext(Dispatchers.IO) { Attachments.loadImage(ctx, ref) }?.let { ImageLoad.Ready(it) } ?: ImageLoad.Missing
    }
    val shape = RoundedCornerShape(8.dp)
    when (val s = state) {
        is ImageLoad.Ready -> Image(
            s.bitmap,
            contentDescription = name.ifEmpty { "첨부 이미지" },
            contentScale = ContentScale.Fit,
            modifier = modifier
                .fillMaxWidth()
                .aspectRatio(s.bitmap.width.toFloat() / s.bitmap.height.coerceAtLeast(1))
                .clip(shape),
        )
        else -> Box(modifier.fillMaxWidth().height(160.dp).background(Paper, shape), contentAlignment = Alignment.Center) {
            Text(if (s == ImageLoad.Missing) "이미지를 찾을 수 없어요 · $name" else "불러오는 중…", color = Muted, fontSize = 13.sp)
        }
    }
}

@Composable
private fun SmallAction(label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) { Text(label, color = Muted, fontSize = 13.sp) }
}

@Composable
private fun MenuItem(label: String, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(label) }, onClick = onClick)
}
