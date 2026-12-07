package com.looin.memo.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * 앱 전체에서 쓰는 얇은 선 아이콘(24 격자, 선 굵기 1.7). 한 벌로 그려 모양과 굵기를 맞춘다.
 * 색은 Icon(tint = …)으로 입힌다.
 */
object LineIcons {
    private fun icon(name: String, vararg strokes: String, fills: List<String> = emptyList()): ImageVector {
        val b = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        strokes.forEach { d ->
            b.addPath(
                pathData = addPathNodes(d),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        fills.forEach { d -> b.addPath(pathData = addPathNodes(d), fill = SolidColor(Color.Black)) }
        return b.build()
    }

    val Back = icon("back", "M15 4.5L7.5 12L15 19.5")
    val Plus = icon("plus", "M12 4.5V19.5M4.5 12H19.5")
    val More = icon(
        "more",
        fills = listOf(
            "M12 5.2m-1.6 0a1.6 1.6 0 1 0 3.2 0a1.6 1.6 0 1 0 -3.2 0",
            "M12 12m-1.6 0a1.6 1.6 0 1 0 3.2 0a1.6 1.6 0 1 0 -3.2 0",
            "M12 18.8m-1.6 0a1.6 1.6 0 1 0 3.2 0a1.6 1.6 0 1 0 -3.2 0",
        ),
    )
    /** 읽기 모드(펼친 책). */
    val Book = icon(
        "book",
        "M12 7.2C10.6 5.9 8.4 5.2 4 5.3V18c4.4 -0.1 6.6 0.6 8 1.8",
        "M12 7.2C13.4 5.9 15.6 5.2 20 5.3V18c-4.4 -0.1 -6.6 0.6 -8 1.8",
        "M12 7.2V19.8",
    )
    /** 쓰기 모드(연필). */
    val Pencil = icon("pencil", "M4.5 19.5l1 -4.2L15.8 5a2.1 2.1 0 0 1 3 3L8.5 18.4z", "M13.8 7l3 3")
    /** 손글씨(그리기). */
    val Scribble = icon("scribble", "M4 16.5c1.6 -1.2 3.2 -4.8 4.6 -6.4c1.3 -1.5 2.5 -0.6 1.3 1.6c-1.1 2 -2.3 4.4 -0.6 4.2c1.6 -0.2 2.9 -3.4 4.2 -3.6c1.2 -0.2 0.5 2.4 1.7 2.5c1 0.1 2 -1.4 3.2 -2.6")
    val Checkbox = icon("checkbox", "M6 4.5h12a1.5 1.5 0 0 1 1.5 1.5v12a1.5 1.5 0 0 1 -1.5 1.5H6a1.5 1.5 0 0 1 -1.5 -1.5V6A1.5 1.5 0 0 1 6 4.5z", "M8.3 12.2l2.5 2.5l4.9 -5.2")
    val Bullets = icon(
        "bullets", "M9.5 7H19.5M9.5 12H19.5M9.5 17H19.5",
        fills = listOf(
            "M5.5 7m-1.3 0a1.3 1.3 0 1 0 2.6 0a1.3 1.3 0 1 0 -2.6 0",
            "M5.5 12m-1.3 0a1.3 1.3 0 1 0 2.6 0a1.3 1.3 0 1 0 -2.6 0",
            "M5.5 17m-1.3 0a1.3 1.3 0 1 0 2.6 0a1.3 1.3 0 1 0 -2.6 0",
        ),
    )
    val Image = icon(
        "image",
        "M5.5 4.5h13a1.5 1.5 0 0 1 1.5 1.5v12a1.5 1.5 0 0 1 -1.5 1.5h-13A1.5 1.5 0 0 1 4 18V6a1.5 1.5 0 0 1 1.5 -1.5z",
        "M4.5 16.5l4.3 -4.3l3.4 3.4l2.3 -2.3l5 5",
        "M15 9m-1.4 0a1.4 1.4 0 1 0 2.8 0a1.4 1.4 0 1 0 -2.8 0",
    )
    val Table = icon(
        "table",
        "M5.5 4.5h13a1.5 1.5 0 0 1 1.5 1.5v12a1.5 1.5 0 0 1 -1.5 1.5h-13A1.5 1.5 0 0 1 4 18V6a1.5 1.5 0 0 1 1.5 -1.5z",
        "M4 9.7H20M4 14.5H20M10 9.7V19.5",
    )
    val Tag = icon("tag", "M9.5 4.5L7.5 19.5M16.5 4.5L14.5 19.5M5 9H19.5M4.5 15H19")
    /** [[메모 링크]]. */
    val Link = icon("link", "M8.5 5H5.5V19H8.5", "M15.5 5H18.5V19H15.5", "M9.5 12H14.5")
    val Attach = icon("attach", "M19 11.5l-7 7a4.6 4.6 0 0 1 -6.5 -6.5l7.6 -7.6a3.1 3.1 0 0 1 4.4 4.4l-7.6 7.6a1.5 1.5 0 0 1 -2.2 -2.2l6.9 -6.9")
    val Undo = icon("undo", "M8.5 6.5L4.5 10.5L8.5 14.5", "M4.5 10.5H14.5a4.8 4.8 0 0 1 0 9.6H11")
    val Redo = icon("redo", "M15.5 6.5L19.5 10.5L15.5 14.5", "M19.5 10.5H9.5a4.8 4.8 0 0 0 0 9.6H13")
    val Indent = icon("indent", "M4.5 5.5H19.5M11 10H19.5M11 14H19.5M4.5 18.5H19.5", "M4.5 9.5l3 2.5l-3 2.5")
    val Outdent = icon("outdent", "M4.5 5.5H19.5M11 10H19.5M11 14H19.5M4.5 18.5H19.5", "M7.5 9.5l-3 2.5l3 2.5")
}
