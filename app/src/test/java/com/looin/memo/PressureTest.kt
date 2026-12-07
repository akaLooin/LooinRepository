package com.looin.memo

import com.looin.memo.draw.InkStroke
import com.looin.memo.draw.PressureModel
import com.looin.memo.draw.inkSamples
import com.looin.memo.draw.taperEnd
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.PI
import kotlin.math.sin

class PressureTest {
    @Test
    fun stylusFollowsPressure() {
        assertTrue(PressureModel.stylusFactor(1f) > PressureModel.stylusFactor(0.5f))
        assertTrue(PressureModel.stylusFactor(0f) > 0f) // 살짝 대도 선이 보인다
        assertEquals(1.4f, PressureModel.stylusFactor(2f), 0.001f) // 1을 넘는 값은 1로
        val m = PressureModel(stylus = true, density = 3f)
        val light = m.next(0f, 0f, 0, 0.1f)
        var heavy = light
        repeat(10) { heavy = m.next(it * 10f, 0f, it * 10L, 1f) }
        assertTrue(heavy > light * 2)
    }

    @Test
    fun fingerFastIsThinnerThanSlow() {
        fun settle(dpPerMs: Float): Float {
            val m = PressureModel(stylus = false, density = 3f)
            var v = 0f
            repeat(40) { v = m.next(it * dpPerMs * 3f * 10, 0f, it * 10L, 1f) }
            return v
        }
        val slow = settle(0.2f)
        val fast = settle(3f)
        assertTrue("slow=$slow fast=$fast", slow > fast + 0.4f)
        assertTrue(fast >= PressureModel.FINGER_MIN - 0.001f)
    }

    @Test
    fun fingerStartsThinAndTapersOut() {
        val m = PressureModel(stylus = false, density = 3f)
        assertEquals(PressureModel.FINGER_START, m.next(0f, 0f, 0, 1f), 0.001f)
        val f = taperEnd(floatArrayOf(1f, 1f, 1f, 1f, 1f, 1f))
        assertEquals(1f, f[0], 0.001f)
        assertEquals(0.55f, f[5], 0.001f)
        assertTrue(f[4] > f[5] && f[3] > f[4])
        assertEquals(1, taperEnd(floatArrayOf(1f)).size)
        // 펜은 끝을 건드리지 않는다
        assertEquals(1f, PressureModel(stylus = true, density = 3f).finish(floatArrayOf(1f, 1f))[1], 0.001f)
    }

    @Test
    fun samplesInterpolateWidthAndKeepEnds() {
        val s = InkStroke(0, 10f, false, floatArrayOf(0f, 0f, 50f, 0f, 100f, 0f), floatArrayOf(0.5f, 1f, 1.5f))
        val p = inkSamples(s)
        assertEquals(0f, p[0], 0.001f)
        assertEquals(5f, p[2], 0.001f) // 첫 점 굵기 10 × 0.5
        assertEquals(100f, p[p.size - 3], 0.001f)
        assertEquals(15f, p[p.size - 1], 0.001f) // 끝 점 굵기 10 × 1.5
        for (i in 5 until p.size step 3) assertTrue(p[i] >= p[i - 3] - 0.001f) // 굵기가 매끄럽게 늘어난다
        // 필압 없는 획과 점 하나도 된다
        assertEquals(3, inkSamples(InkStroke(0, 4f, false, floatArrayOf(1f, 2f))).size)
        assertTrue(inkSamples(InkStroke(0, 4f, false, floatArrayOf(0f, 0f, 30f, 0f))).size > 6)
    }

    /** 눈으로 확인하려고 계산 결과를 파일로 남긴다(app/build/pressure-samples.txt). */
    @Test
    fun writeSamplesForManualCheck() {
        val out = StringBuilder()
        fun stroke(label: String, stylus: Boolean, pressure: (Float) -> Float, speed: (Float) -> Float) {
            val m = PressureModel(stylus, 3f)
            val pts = mutableListOf<Float>()
            val fs = mutableListOf<Float>()
            var t = 0L
            var x = 0f
            while (x <= 900f) {
                val k = x / 900f
                pts += 60f + x; pts += 0f + 40f * sin(k * 4 * PI).toFloat()
                fs += m.next(pts[pts.size - 2], pts.last(), t, pressure(k))
                x += speed(k) * 3f * 8
                t += 8
            }
            val s = InkStroke(0, 12f, false, pts.toFloatArray(), m.finish(fs.toFloatArray()))
            out.append(label).append('\n').append(inkSamples(s).joinToString(",")).append('\n')
        }
        stroke("손가락: 천천히 → 빠르게", false, { 1f }) { 0.15f + it * 3f }
        stroke("손가락: 일정한 보통 속도", false, { 1f }) { 0.6f }
        stroke("S펜: 약하게 → 세게 → 약하게", true, { sin(it * PI).toFloat() }) { 0.6f }
        File("build/pressure-samples.txt").writeText(out.toString())
    }
}
