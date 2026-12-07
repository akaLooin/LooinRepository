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
    strokes.forEach { canvas.drawPath(strokePath(it), strokePaint(it)) }
    return bmp
}
