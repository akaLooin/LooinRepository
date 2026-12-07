package com.looin.memo.draw

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.hypot

/*
 * 손글씨·그림. 그림 하나는 첨부 두 개로 저장한다.
 *   drawing-<id>.png  보여주기·내보내기·다른 앱용 이미지
 *   drawing-<id>.ink  다시 고칠 수 있는 획 데이터(JSON)
 * 고쳐 그리면 새 id로 저장한다. 예전 파일은 버전 기록이 계속 가리킬 수 있게 남긴다.
 */

/** 획 하나. [points]는 x, y를 번갈아 담는다(캔버스 픽셀). [color]는 ARGB. */
class InkStroke(val color: Int, val width: Float, val highlighter: Boolean, val points: FloatArray) {
    val size get() = points.size / 2
    fun x(i: Int) = points[2 * i]
    fun y(i: Int) = points[2 * i + 1]
}

/** 그림 전체. [width]·[height]는 그릴 때의 캔버스 크기(다른 화면에서 고칠 때 맞춰 줄인다). */
class Ink(val strokes: List<InkStroke>, val width: Int, val height: Int)

const val DRAWING_PREFIX = "drawing-"
private const val INK_FORMAT = 1

/** 그림 이미지(png) 첨부에 짝지어진 획 데이터의 이름. 그림이 아니면 null. */
fun inkRefFor(pngRef: String): String? =
    if (pngRef.startsWith(DRAWING_PREFIX) && pngRef.endsWith(".png")) pngRef.removeSuffix(".png") + ".ink" else null

object InkJson {
    fun encode(ink: Ink): String {
        val root = JSONObject()
        root.put("kind", "ink")
        root.put("format", INK_FORMAT)
        root.put("width", ink.width)
        root.put("height", ink.height)
        root.put("strokes", JSONArray().apply {
            ink.strokes.forEach { s ->
                put(JSONObject().apply {
                    put("color", s.color)
                    put("width", s.width.toDouble())
                    put("highlighter", s.highlighter)
                    // 소수 한 자리면 충분하다(파일이 작아진다)
                    put("points", JSONArray().apply { s.points.forEach { put(Math.round(it * 10) / 10.0) } })
                })
            }
        })
        return root.toString()
    }

    /** 읽을 수 없으면 null(그때는 이미지로만 남는다). */
    fun decode(text: String): Ink? = try {
        val root = JSONObject(text)
        if (root.optString("kind") != "ink" || root.optInt("format", 0) !in 1..INK_FORMAT) null
        else {
            val arr = root.getJSONArray("strokes")
            val strokes = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val p = o.getJSONArray("points")
                InkStroke(
                    color = o.getInt("color"),
                    width = o.getDouble("width").toFloat(),
                    highlighter = o.optBoolean("highlighter", false),
                    points = FloatArray(p.length() - p.length() % 2) { k -> p.getDouble(k).toFloat() },
                )
            }.filter { it.size > 0 }
            Ink(strokes, root.optInt("width", 0), root.optInt("height", 0))
        }
    } catch (e: JSONException) {
        null
    }
}

/** 획들이 차지하는 영역 [왼, 위, 오른, 아래](선 굵기 포함). 획이 없으면 null. */
fun inkBounds(strokes: List<InkStroke>): FloatArray? {
    if (strokes.none { it.size > 0 }) return null
    var l = Float.MAX_VALUE
    var t = Float.MAX_VALUE
    var r = -Float.MAX_VALUE
    var b = -Float.MAX_VALUE
    strokes.forEach { s ->
        val half = s.width / 2
        for (i in 0 until s.size) {
            l = minOf(l, s.x(i) - half); r = maxOf(r, s.x(i) + half)
            t = minOf(t, s.y(i) - half); b = maxOf(b, s.y(i) + half)
        }
    }
    return floatArrayOf(l, t, r, b)
}

/** 지우개: (x, y)에서 [radius] 안에 닿는 획인지. */
fun strokeHit(s: InkStroke, x: Float, y: Float, radius: Float): Boolean {
    val reach = radius + s.width / 2
    if (s.size == 1) return hypot(s.x(0) - x, s.y(0) - y) <= reach
    for (i in 0 until s.size - 1) {
        if (distanceToSegment(x, y, s.x(i), s.y(i), s.x(i + 1), s.y(i + 1)) <= reach) return true
    }
    return false
}

private fun distanceToSegment(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
    val dx = bx - ax
    val dy = by - ay
    val len2 = dx * dx + dy * dy
    if (len2 < 1e-6f) return hypot(px - ax, py - ay)
    val t = (((px - ax) * dx + (py - ay) * dy) / len2).coerceIn(0f, 1f)
    return hypot(px - (ax + t * dx), py - (ay + t * dy))
}

/** 그리는 중 너무 촘촘한 점은 버린다(파일 크기와 그리기 속도). */
fun shouldAddPoint(lastX: Float, lastY: Float, x: Float, y: Float, minStep: Float = 1.5f): Boolean =
    abs(x - lastX) >= minStep || abs(y - lastY) >= minStep

/** 다른 크기의 화면에서 고칠 때: 넓은 화면에서 그린 그림이 잘리지 않게 줄인다(키우지는 않는다). */
fun fitInk(ink: Ink, width: Int): List<InkStroke> {
    if (ink.width <= 0 || width <= 0 || ink.width <= width) return ink.strokes
    val k = width.toFloat() / ink.width
    return ink.strokes.map { s -> InkStroke(s.color, s.width * k, s.highlighter, FloatArray(s.points.size) { s.points[it] * k }) }
}
