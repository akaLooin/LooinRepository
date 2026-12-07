package com.looin.memo.draw

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path

/** 점들을 부드러운 곡선으로 잇는다(점 사이 중간점을 지나는 2차 곡선). */
fun strokePath(s: InkStroke): Path {
    val path = Path()
    if (s.size == 0) return path
    path.moveTo(s.x(0), s.y(0))
    if (s.size == 1) {
        path.lineTo(s.x(0) + 0.1f, s.y(0)) // 콕 찍은 점
        return path
    }
    for (i in 1 until s.size - 1) {
        val mx = (s.x(i) + s.x(i + 1)) / 2
        val my = (s.y(i) + s.y(i + 1)) / 2
        path.quadTo(s.x(i), s.y(i), mx, my)
    }
    path.lineTo(s.x(s.size - 1), s.y(s.size - 1))
    return path
}

fun strokePaint(s: InkStroke) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeCap = if (s.highlighter) Paint.Cap.SQUARE else Paint.Cap.ROUND
    strokeJoin = Paint.Join.ROUND
    strokeWidth = s.width
    color = s.color
}

/**
 * 획 하나를 그린다. 필압이 있는 펜 획은 짧은 조각마다 굵기를 바꿔 그리고,
 * 형광펜과 필압 없는 획은 한 번에 그린다(형광펜은 겹치면 진해지므로 일정한 굵기).
 * [paint]는 다시 쓰는 그리기 도구(매번 새로 만들지 않게).
 */
fun drawStroke(canvas: Canvas, s: InkStroke, paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG), path: Path? = null) {
    if (s.pressures == null || s.highlighter) {
        val p = strokePaint(s)
        canvas.drawPath(path ?: strokePath(s), p)
        return
    }
    paint.isAntiAlias = true
    paint.color = s.color
    paint.style = Paint.Style.STROKE
    paint.strokeCap = Paint.Cap.ROUND
    val pts = inkSamples(s)
    if (pts.size == 3) {
        paint.style = Paint.Style.FILL
        canvas.drawCircle(pts[0], pts[1], pts[2] / 2, paint)
        return
    }
    var i = 0
    while (i + 5 < pts.size) {
        paint.strokeWidth = (pts[i + 2] + pts[i + 5]) / 2
        canvas.drawLine(pts[i], pts[i + 1], pts[i + 3], pts[i + 4], paint)
        i += 3
    }
}

/**
 * 그린 부분만 잘라 흰 바탕 이미지로 만든다. 긴 변은 [maxSide]를 넘지 않게 줄인다.
 * 흰 바탕이라 어떤 앱·PDF·문서에서 열어도 똑같이 보인다.
 */
fun renderInk(strokes: List<InkStroke>, maxSide: Int = 2048, margin: Float = 24f): Bitmap? {
    val b = inkBounds(strokes) ?: return null
    val w = (b[2] - b[0]) + margin * 2
    val h = (b[3] - b[1]) + margin * 2
    val scale = minOf(1f, maxSide / maxOf(w, h))
    val bmp = Bitmap.createBitmap((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    canvas.drawColor(Color.WHITE)
    canvas.scale(scale, scale)
    canvas.translate(margin - b[0], margin - b[1])
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    strokes.forEach { drawStroke(canvas, it, paint) }
    return bmp
}
