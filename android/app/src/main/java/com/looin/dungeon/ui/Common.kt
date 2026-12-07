package com.looin.dungeon.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight

/** 누르면 살짝 내려가는 버튼 상자 */
@Composable
fun Press(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
    align: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    Box(
        Modifier
            .graphicsLayer { translationY = if (pressed && enabled) 2.dp.toPx() else 0f }
            .then(modifier)
            .clickable(interactionSource = src, indication = null, enabled = enabled, onClick = onClick),
        contentAlignment = align,
        content = content,
    )
}

fun Modifier.panel(bg: Color = C.Panel, line: Color = C.Line, radius: Dp = 10.dp, width: Dp = 1.dp): Modifier {
    val s = RoundedCornerShape(radius)
    return this.clip(s).background(bg, s).border(width, line, s)
}

fun Modifier.panel(bg: Color, line: Color, shape: Shape, width: Dp = 1.dp): Modifier =
    this.clip(shape).background(bg, shape).border(width, line, shape)

/** 가로 막대(체력·마나·경험치) */
@Composable
fun Bar(value: Float, fg: Color, bg: Color, height: Dp, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(3.dp)).background(bg)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(value.coerceIn(0f, 1f)).clip(RoundedCornerShape(3.dp)).background(fg))
    }
}

/** 레벨이 붙은 초상화 */
@Composable
fun Avatar(level: Int, size: Dp = 46.dp) {
    Box(Modifier.size(size + 6.dp)) {
        Box(Modifier.size(size).panel(Color(0xFF1E1A24), C.Gold, 8.dp, 2.dp), contentAlignment = Alignment.Center) {
            Sprite("hero", size * 36 / 46)
        }
        Box(
            Modifier.align(Alignment.BottomEnd).clip(RoundedCornerShape(4.dp)).background(C.Gold)
        ) {
            Txt(" $level ", size = 10.sp, color = C.Ink, weight = FontWeight.Bold)
        }
    }
}

@Composable
fun Tag(text: String, realtime: Boolean) {
    Box(Modifier.clip(RoundedCornerShape(4.dp)).background(if (realtime) Color(0xFF3A1418) else Color(0xFF14223A))) {
        Txt(
            " $text ", size = 10.sp,
            color = if (realtime) Color(0xFFFF8A8A) else C.Solo, weight = FontWeight.Bold,
        )
    }
}

@Composable
fun CloseButton(onClick: () -> Unit) {
    Press(Modifier.size(36.dp).panel(C.Cell, C.Line2, RoundedCornerShape(50)), onClick = onClick) {
        LineIcon(Ico.CLOSE, 14.dp, C.Text, view = 18f, stroke = 2.4f)
    }
}
