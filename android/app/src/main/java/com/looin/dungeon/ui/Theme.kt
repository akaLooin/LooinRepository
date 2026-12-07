package com.looin.dungeon.ui

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.looin.dungeon.core.LogKind

// 디자인 시안의 색
object C {
    val Bg = Color(0xFF0D0B10)
    val Panel = Color(0xFF16131A)
    val Panel2 = Color(0xFF121016)
    val Line = Color(0xFF2E2836)
    val Line2 = Color(0xFF3A3343)
    val Text = Color(0xFFE8E2F0)
    val Muted = Color(0xFF8A8197)
    val Soft = Color(0xFFA59CB3)
    val Gold = Color(0xFFE8B23A)
    val Gold2 = Color(0xFFFFD27A)
    val Coin = Color(0xFFF2C14E)
    val Ink = Color(0xFF1A1208)
    val Cell = Color(0xFF1E1A24)
    val Violet = Color(0xFF7A4AD6)
    val Lilac = Color(0xFFC9B0FF)
    val Solo = Color(0xFF8AB8FF)
    val Red = Color(0xFFFF8A8A)
    val Green = Color(0xFF7EE06A)
}

fun logColor(k: LogKind) = when (k) {
    LogKind.SYS -> Color(0xFFA59CB3)
    LogKind.HIT -> Color(0xFFE8E2F0)
    LogKind.CRIT -> Color(0xFFFFD23F)
    LogKind.HURT -> Color(0xFFFF8A8A)
    LogKind.GOOD -> Color(0xFF7EE06A)
    LogKind.ITEM -> Color(0xFFFFD27A)
}

@Composable
fun Txt(
    text: String,
    modifier: Modifier = Modifier,
    size: TextUnit = 13.sp,
    color: Color = C.Text,
    weight: FontWeight = FontWeight.Normal,
    align: TextAlign = TextAlign.Start,
    maxLines: Int = Int.MAX_VALUE,
    mono: Boolean = false,
    lineHeight: TextUnit = TextUnit.Unspecified,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = TextStyle(
            color = color, fontSize = size, fontWeight = weight, textAlign = align, lineHeight = lineHeight,
            fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
        ),
        maxLines = maxLines,
        overflow = if (maxLines == Int.MAX_VALUE) TextOverflow.Clip else TextOverflow.Ellipsis,
    )
}

@Composable
fun Txt(text: AnnotatedString, modifier: Modifier = Modifier, size: TextUnit = 13.sp, color: Color = C.Text, maxLines: Int = Int.MAX_VALUE, lineHeight: TextUnit = TextUnit.Unspecified) {
    BasicText(
        text = text, modifier = modifier,
        style = TextStyle(color = color, fontSize = size, lineHeight = lineHeight),
        maxLines = maxLines,
        overflow = if (maxLines == Int.MAX_VALUE) TextOverflow.Clip else TextOverflow.Ellipsis,
    )
}

fun fmt(n: Int): String = "%,d".format(n)

/** 화면 확인 테스트에서 끝없는 애니메이션을 멈추는 스위치 */
object Motion {
    @Volatile var frozen = false
}
