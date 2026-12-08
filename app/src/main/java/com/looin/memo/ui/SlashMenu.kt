package com.looin.memo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.PopupProperties
import com.looin.memo.editor.SlashCommand

/** 명령 옆의 작은 그림: 선 아이콘이 있으면 그것, 없으면 짧은 글자. */
private sealed interface Badge
private data class IconBadge(val icon: ImageVector) : Badge
private data class TextBadge(val text: String, val size: TextUnit = 14.sp, val bold: Boolean = true, val mono: Boolean = false) : Badge

private fun badgeOf(c: SlashCommand): Badge = when (c) {
    SlashCommand.Text -> TextBadge("T", 17.sp)
    SlashCommand.H1 -> TextBadge("H1")
    SlashCommand.H2 -> TextBadge("H2")
    SlashCommand.H3 -> TextBadge("H3")
    SlashCommand.Todo -> IconBadge(LineIcons.Checkbox)
    SlashCommand.Bullet -> IconBadge(LineIcons.Bullets)
    SlashCommand.Numbered -> TextBadge("1.", 15.sp)
    SlashCommand.Quote -> TextBadge("❝", 18.sp)
    SlashCommand.Callout -> TextBadge("💡", 16.sp, bold = false)
    SlashCommand.Code -> TextBadge("</>", 12.sp, mono = true)
    SlashCommand.Divider -> TextBadge("—", 16.sp)
    SlashCommand.Table -> IconBadge(LineIcons.Table)
    SlashCommand.Image -> IconBadge(LineIcons.Image)
    SlashCommand.File -> IconBadge(LineIcons.Attach)
    SlashCommand.Drawing -> IconBadge(LineIcons.Scribble)
    SlashCommand.SubPage -> IconBadge(LineIcons.Book)
    SlashCommand.Link -> IconBadge(LineIcons.Link)
    SlashCommand.Date -> TextBadge("31", 13.sp)
    SlashCommand.Time -> TextBadge("🕒", 15.sp, bold = false)
    SlashCommand.DateTime -> TextBadge("📅", 15.sp, bold = false)
    SlashCommand.Tag -> IconBadge(LineIcons.Tag)
    SlashCommand.Big -> TextBadge("가", 19.sp)
    SlashCommand.Huge -> TextBadge("가", 23.sp)
    SlashCommand.Small -> TextBadge("가", 11.sp)
    SlashCommand.NormalSize -> TextBadge("가", 15.sp, bold = false)
    SlashCommand.Duplicate -> TextBadge("⧉", 17.sp, bold = false)
    SlashCommand.MoveUp -> TextBadge("↑", 17.sp)
    SlashCommand.MoveDown -> TextBadge("↓", 17.sp)
    SlashCommand.Delete -> TextBadge("✕", 15.sp)
    SlashCommand.ReadMode -> IconBadge(LineIcons.Book)
    SlashCommand.Font -> TextBadge("Aa", 14.sp)
    SlashCommand.Export -> TextBadge("↗", 17.sp)
    SlashCommand.Versions -> IconBadge(LineIcons.Undo)
}

/**
 * '/' 메뉴(노션처럼). 찾는 말이 없으면 묶음별로 모두, 있으면 맞는 순서대로 보여준다.
 * 맨 위 항목은 엔터로 고를 수 있다는 뜻으로 옅게 칠해 둔다. 입력 포커스를 가져가지 않아 계속 칠 수 있다.
 */
@Composable
fun SlashMenu(
    expanded: Boolean,
    commands: List<SlashCommand>,
    grouped: Boolean,
    onDismiss: () -> Unit,
    onPick: (SlashCommand) -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = false),
        containerColor = Color.White,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.width(288.dp).heightIn(max = 360.dp),
    ) {
        var section: Any? = null
        commands.forEachIndexed { i, c ->
            if (grouped && c.section != section) {
                section = c.section
                Text(
                    c.section.label,
                    color = Muted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(start = 14.dp, top = if (i == 0) 4.dp else 10.dp, bottom = 4.dp),
                )
            }
            SlashRow(c, highlighted = i == 0) { onPick(c) }
        }
    }
}

@Composable
private fun SlashRow(c: SlashCommand, highlighted: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (highlighted) Paper else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(Color.White).border(1.dp, Line, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            when (val b = badgeOf(c)) {
                is IconBadge -> Icon(b.icon, contentDescription = null, tint = Ink, modifier = Modifier.size(22.dp))
                is TextBadge -> Text(
                    b.text,
                    color = Ink,
                    fontSize = b.size,
                    fontWeight = if (b.bold) FontWeight.SemiBold else FontWeight.Normal,
                    fontFamily = if (b.mono) FontFamily.Monospace else null,
                )
            }
        }
        Column(Modifier.weight(1f)) {
            Text(c.title, color = Ink, fontSize = 15.sp, maxLines = 1)
            Text(c.description, color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
