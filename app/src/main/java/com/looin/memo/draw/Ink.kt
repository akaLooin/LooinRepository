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

/**
 * 획 하나. [points]는 x, y를 번갈아 담는다(캔버스 픽셀). [color]는 ARGB.
 * [pressures]는 점마다 굵기 배율(필압). 없으면 일정한 굵기(예전 그림, 형광펜).
 */
class InkStroke(
    val color: Int,
    val width: Float,
    val highlighter: Boolean,
    val points: FloatArray,
    val pressures: FloatArray? = null,
) {
    val size get() = points.size / 2
    fun x(i: Int) = points[2 * i]
    fun y(i: Int) = points[2 * i + 1]

    /** i번째 점의 굵기 배율. */
    fun factor(i: Int): Float = pressures?.getOrNull(i) ?: 1f

    /** 가장 굵은 곳의 굵기. */
    val maxWidth: Float get() = width * (pressures?.maxOrNull() ?: 1f).coerceAtLeast(1f)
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
                    s.pressures?.let { pr -> put("pressures", JSONArray().apply { pr.forEach { put(Math.round(it * 100) / 100.0) } }) }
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
                val points = FloatArray(p.length() - p.length() % 2) { k -> p.getDouble(k).toFloat() }
                // 필압은 없어도 되고, 개수가 맞지 않으면 버린다(일정한 굵기로)
                val pressures = o.optJSONArray("pressures")
                    ?.takeIf { it.length() == points.size / 2 }
                    ?.let { pr -> FloatArray(pr.length()) { k -> pr.getDouble(k).toFloat().coerceIn(0.05f, 3f) } }
                InkStroke(
                    color = o.getInt("color"),
                    width = o.getDouble("width").toFloat(),
                    highlighter = o.optBoolean("highlighter", false),
                    points = points,
                    pressures = pressures,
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
        val half = s.maxWidth / 2
        for (i in 0 until s.size) {
            l = minOf(l, s.x(i) - half); r = maxOf(r, s.x(i) + half)
            t = minOf(t, s.y(i) - half); b = maxOf(b, s.y(i) + half)
        }
    }
    return floatArrayOf(l, t, r, b)
}

/** 지우개: (x, y)에서 [radius] 안에 닿는 획인지. */
fun strokeHit(s: InkStroke, x: Float, y: Float, radius: Float): Boolean {
    val reach = radius + s.maxWidth / 2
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
    return ink.strokes.map { s -> InkStroke(s.color, s.width * k, s.highlighter, FloatArray(s.points.size) { s.points[it] * k }, s.pressures) }
}

/**
 * 점마다 굵기 배율을 정한다.
 * - 펜(스타일러스): 펜이 알려주는 실제 필압을 쓴다. 살짝 부드럽게 해서 떨림을 줄인다.
 * - 손가락: 필압을 알 수 없으니 속도로 흉내 낸다. 빠르면 가늘고 천천히 쓰면 굵다.
 *   시작은 가늘게 들어가고, 끝은 [taperEnd]로 가늘게 빠진다.
 * [density]는 화면 밀도(1dp의 픽셀 수). 기기마다 같은 느낌이 나게 속도를 dp로 잰다.
 */
class PressureModel(private val stylus: Boolean, private val density: Float) {
    private var lastX = 0f
    private var lastY = 0f
    private var lastT = 0L
    private var value = -1f

    fun next(x: Float, y: Float, timeMs: Long, pressure: Float): Float {
        val target = if (stylus) {
            stylusFactor(pressure)
        } else if (value < 0) {
            FINGER_START
        } else {
            val dt = (timeMs - lastT).coerceAtLeast(1L).toFloat()
            val speed = hypot(x - lastX, y - lastY) / density / dt // dp/ms
            (1.2f - 0.25f * speed).coerceIn(FINGER_MIN, 1.2f)
        }
        value = if (value < 0) target else value + (target - value) * if (stylus) 0.5f else 0.2f
        lastX = x
        lastY = y
        lastT = timeMs
        return value
    }

    /** 획을 다 그었을 때 끝을 다듬는다. 손가락은 끝을 가늘게 빼고, 펜은 그대로. */
    fun finish(factors: FloatArray): FloatArray = if (stylus) factors else taperEnd(factors)

    companion object {
        const val FINGER_START = 0.6f
        const val FINGER_MIN = 0.45f

        /** 필압 0~1을 굵기 배율로. 살짝만 눌러도 선이 보이고, 세게 누르면 1.4배까지. */
        fun stylusFactor(pressure: Float): Float =
            0.25f + 1.15f * Math.pow(pressure.coerceIn(0f, 1f).toDouble(), 0.75).toFloat()
    }
}

/** 마지막 몇 점을 점점 가늘게(붓을 떼는 느낌). */
fun taperEnd(factors: FloatArray, count: Int = 4): FloatArray {
    val out = factors.copyOf()
    val n = minOf(count, out.size - 1)
    for (k in 0 until n) {
        val i = out.size - 1 - k
        val keep = 0.55f + 0.45f * k / n // 마지막 점 0.55배 … 안쪽으로 갈수록 그대로
        out[i] = out[i] * keep
    }
    return out
}

/**
 * 그리기용으로 촘촘하게 다시 뽑은 점들: x, y, 굵기(px)를 차례로 담는다.
 * 점 사이 중간점을 지나는 2차 곡선을 따라 [step]px 간격으로 나누고, 굵기는 사이를 이어 준다.
 */
fun inkSamples(s: InkStroke, step: Float = 2f): FloatArray {
    val n = s.size
    if (n == 0) return FloatArray(0)
    val out = ArrayList<Float>(n * 6)
    fun add(x: Float, y: Float, w: Float) { out += x; out += y; out += w }
    fun w(i: Int) = s.width * s.factor(i)
    add(s.x(0), s.y(0), w(0))
    if (n == 1) return out.toFloatArray()
    var sx = s.x(0)
    var sy = s.y(0)
    var sw = w(0)
    fun curve(cx: Float, cy: Float, cw: Float, ex: Float, ey: Float, ew: Float) {
        val len = hypot(cx - sx, cy - sy) + hypot(ex - cx, ey - cy)
        val steps = maxOf(1, (len / step).toInt())
        for (k in 1..steps) {
            val t = k.toFloat() / steps
            val a = (1 - t) * (1 - t)
            val b = 2 * (1 - t) * t
            val c = t * t
            add(a * sx + b * cx + c * ex, a * sy + b * cy + c * ey, a * sw + b * cw + c * ew)
        }
        sx = ex; sy = ey; sw = ew
    }
    for (i in 1 until n - 1) {
        curve(s.x(i), s.y(i), w(i), (s.x(i) + s.x(i + 1)) / 2, (s.y(i) + s.y(i + 1)) / 2, (w(i) + w(i + 1)) / 2)
    }
    val lx = s.x(n - 1)
    val ly = s.y(n - 1)
    curve((sx + lx) / 2, (sy + ly) / 2, (sw + w(n - 1)) / 2, lx, ly, w(n - 1))
    return out.toFloatArray()
}
