package com.looin.dungeon.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.looin.dungeon.core.ItemKind
import com.looin.dungeon.core.MonsterKind
import kotlin.math.cos
import kotlin.math.sin

/** 12×12 픽셀 그림을 비트맵으로 한 번만 만들어 두고 계속 쓴다 */
object Sprites {
    private val cache = HashMap<String, ImageBitmap>()

    fun get(key: String): ImageBitmap? = cache.getOrPut(key) {
        val px = SpriteData.ALL[key] ?: return null
        Bitmap.createBitmap(px, 12, 12, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    private fun camel(name: String): String {
        val parts = name.lowercase().split('_')
        return parts[0] + parts.drop(1).joinToString("") { it.replaceFirstChar(Char::uppercase) }
    }

    fun item(kind: ItemKind): String = if (kind.name.startsWith("SCROLL")) "scroll" else camel(kind.name)
    fun monster(kind: MonsterKind): String = camel(kind.name)
}

fun DrawScope.drawSprite(key: String, x: Float, y: Float, size: Float, filter: ColorFilter? = null, alpha: Float = 1f) {
    val bmp = Sprites.get(key) ?: return
    drawImage(
        bmp, srcOffset = IntOffset.Zero, srcSize = IntSize(12, 12),
        dstOffset = IntOffset(x.toInt(), y.toInt()), dstSize = IntSize(size.toInt(), size.toInt()),
        filterQuality = FilterQuality.None, colorFilter = filter, alpha = alpha,
    )
}

@Composable
fun Sprite(key: String, size: Dp, modifier: Modifier = Modifier, filter: ColorFilter? = null, alpha: Float = 1f) {
    Canvas(modifier.size(size)) { drawSprite(key, 0f, 0f, this.size.width, filter, alpha) }
}

/** CSS hue-rotate와 같은 색 돌리기 */
fun hueRotate(deg: Float): ColorFilter {
    val a = Math.toRadians(deg.toDouble())
    val c = cos(a).toFloat()
    val s = sin(a).toFloat()
    val m = floatArrayOf(
        0.213f + c * 0.787f - s * 0.213f, 0.715f - c * 0.715f - s * 0.715f, 0.072f - c * 0.072f + s * 0.928f, 0f, 0f,
        0.213f - c * 0.213f + s * 0.143f, 0.715f + c * 0.285f + s * 0.140f, 0.072f - c * 0.072f - s * 0.283f, 0f, 0f,
        0.213f - c * 0.213f - s * 0.787f, 0.715f - c * 0.715f + s * 0.715f, 0.072f + c * 0.928f + s * 0.072f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )
    return ColorFilter.colorMatrix(ColorMatrix(m))
}

/** 흑백에 가깝게 + 어둡게(쓰러진 모습) */
fun grayDim(): ColorFilter {
    val k = 0.7f
    val m = floatArrayOf(
        0.33f * k, 0.5f * k, 0.17f * k, 0f, 0f,
        0.33f * k, 0.5f * k, 0.17f * k, 0f, 0f,
        0.33f * k, 0.5f * k, 0.17f * k, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )
    return ColorFilter.colorMatrix(ColorMatrix(m))
}

private val pathCache = HashMap<String, Path>()
fun svgPath(d: String): Path = pathCache.getOrPut(d) { PathParser().parsePathString(d).toPath() }

/** SVG 경로로 그린 선 아이콘. view = 원래 viewBox 크기 */
@Composable
fun LineIcon(d: String, size: Dp, color: Color, view: Float = 24f, stroke: Float = 2.2f, modifier: Modifier = Modifier, fill: Boolean = false) {
    val path = remember(d) { svgPath(d) }
    Canvas(modifier.size(size)) {
        val k = this.size.width / view
        scale(k, k, pivot = Offset.Zero) {
            if (fill) drawPath(path, color)
            else drawPath(path, color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
fun SkillIcon(key: String, size: Dp, color: Color) = LineIcon(SpriteData.ICONS[key] ?: "", size, color)

// 화면에서 쓰는 작은 선 아이콘(20×20 기준)
object Ico {
    const val MENU = "M3 5h14M3 10h14M3 15h14"
    const val CLOSE = "M4 4l10 10M14 4L4 14" // 18 기준
    const val BACK = "M10 3L5 8l5 5" // 16 기준
    const val CHEVRON = "M6 3l5 5-5 5" // 16 기준
    const val BAG = "M4 7h12l-1 10H5z M7 7V5a3 3 0 0 1 6 0v2"
    const val PICK = "M10 3v9M6 8l4 4 4-4M4 16h12"
    const val STAIRS = "M4 4h4v4h4v4h4v4"
    const val DROP = "M10 3c3 4 5 7 5 9a5 5 0 0 1-10 0c0-2 2-5 5-9z"
    const val LOOK = "M4 9a5 5 0 1 0 10 0a5 5 0 1 0-10 0M13 13l4 4"
    const val HOME = "M3 9l7-6 7 6v8H3z"
    const val STASH = "M3 6h14v11H3zM3 10h14M8 13h4"
    const val SHOP = "M3 8l1-4h12l1 4M4 8v9h12V8M3 8h14"
    const val FRIENDS = "M4 7a3 3 0 1 0 6 0a3 3 0 1 0-6 0M11.5 8a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0-5 0M2 17c0-3 2-5 5-5s5 2 5 5M12 13c3 0 6 1 6 4"
    const val RECORDS = "M5 17V9M10 17V4M15 17v-6"
}

/** 펼친 책 그림(10×8) */
fun DrawScope.drawBook(x: Float, y: Float, unit: Float, cover: Color) {
    translate(x, y) {
        fun r(rx: Int, ry: Int, w: Int, h: Int, c: Color) = drawRect(c, Offset(rx * unit, ry * unit), androidx.compose.ui.geometry.Size(w * unit, h * unit))
        r(0, 1, 4, 6, cover); r(6, 1, 4, 6, cover)
        r(1, 2, 3, 4, Color(0xFFF4ECD8)); r(6, 2, 3, 4, Color(0xFFF4ECD8))
        r(4, 2, 2, 5, Color(0xFF3A2A10))
        r(2, 3, 2, 1, Color(0xFF8A7A6A)); r(6, 4, 2, 1, Color(0xFF8A7A6A))
    }
}
