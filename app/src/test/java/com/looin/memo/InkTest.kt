package com.looin.memo

import android.app.Application
import com.looin.memo.draw.DrawingSession
import com.looin.memo.draw.Ink
import com.looin.memo.draw.InkJson
import com.looin.memo.draw.InkStroke
import com.looin.memo.draw.InkTool
import com.looin.memo.draw.fitInk
import com.looin.memo.draw.inkBounds
import com.looin.memo.draw.inkRefFor
import com.looin.memo.draw.renderInk
import com.looin.memo.draw.strokeHit
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class InkTest {
    private fun line(vararg p: Float, width: Float = 4f) = InkStroke(0xFF111111.toInt(), width, false, p)

    @Test
    fun jsonRoundTrip() {
        val ink = Ink(listOf(line(1.25f, 2f, 30f, 40.04f), InkStroke(0x5900FF7F, 20f, true, floatArrayOf(5f, 5f))), 1080, 1800)
        val back = InkJson.decode(InkJson.encode(ink))!!
        assertEquals(1080, back.width)
        assertEquals(2, back.strokes.size)
        assertArrayEquals(floatArrayOf(1.3f, 2f, 30f, 40f), back.strokes[0].points, 0.051f)
        assertTrue(back.strokes[1].highlighter)
        assertEquals(0x5900FF7F, back.strokes[1].color)
        assertNull(InkJson.decode("{망가진"))
        assertNull(InkJson.decode("""{"kind":"ink","format":99,"strokes":[]}"""))
    }

    @Test
    fun eraserHitsNearSegmentsOnly() {
        val s = line(0f, 0f, 100f, 0f)
        assertTrue(strokeHit(s, 50f, 5f, 4f))
        assertFalse(strokeHit(s, 50f, 30f, 4f))
        assertTrue(strokeHit(line(10f, 10f), 12f, 12f, 2f))
    }

    @Test
    fun boundsAndFit() {
        val b = inkBounds(listOf(line(10f, 20f, 110f, 220f, width = 10f)))!!
        assertArrayEquals(floatArrayOf(5f, 15f, 115f, 225f), b, 0.001f)
        assertNull(inkBounds(emptyList()))
        val fitted = fitInk(Ink(listOf(line(1000f, 1000f)), 2000, 3000), 1000)
        assertEquals(500f, fitted[0].x(0), 0.001f)
        // 좁은 화면에서 그린 것은 그대로
        assertEquals(1000f, fitInk(Ink(listOf(line(1000f, 1000f)), 800, 3000), 1000)[0].x(0), 0.001f)
    }

    @Test
    fun rendersCroppedWhiteImage() {
        val bmp = renderInk(listOf(line(100f, 100f, 300f, 100f, width = 10f)), margin = 20f)!!
        assertEquals(210 + 40, bmp.width)
        assertEquals(10 + 40, bmp.height)
        // (Robolectric 기본 모드는 픽셀을 그리지 않아 색은 확인하지 않는다)
        assertNull(renderInk(emptyList()))
        // 아주 큰 그림은 줄인다
        val big = renderInk(listOf(line(0f, 0f, 10000f, 0f)), maxSide = 1000)!!
        assertTrue(big.width <= 1000)
    }

    @Test
    fun sessionUndoRedoAndErase() {
        val s = DrawingSession("n", null, null)
        s.add(line(0f, 0f, 10f, 0f))
        s.add(line(0f, 50f, 10f, 50f))
        assertTrue(s.dirty)
        s.tool = InkTool.Eraser
        s.beginErase()
        s.eraseAt(5f, 0f, 3f)
        s.endErase()
        assertEquals(1, s.strokes.size)
        s.undo()
        assertEquals(2, s.strokes.size)
        s.redo()
        assertEquals(1, s.strokes.size)
        s.clear()
        assertEquals(0, s.strokes.size)
        s.undo()
        assertEquals(1, s.strokes.size)
    }

    @Test
    fun editingLoadsAndFitsExistingDrawing() {
        val s = DrawingSession("n", 7L, Ink(listOf(line(2000f, 100f)), 4000, 4000))
        s.prepare(1000, 1500)
        assertEquals(500f, s.strokes[0].x(0), 0.001f)
        assertFalse(s.dirty)
        s.prepare(1000, 1400) // 크기가 다시 바뀌어도 다시 불러오지 않는다
        assertEquals(1, s.strokes.size)
    }

    @Test
    fun highlighterIsTranslucent() {
        val s = DrawingSession("n", null, null)
        s.tool = InkTool.Highlighter
        assertEquals(0x59, s.strokeColor() ushr 24)
        assertNotNull(inkRefFor("drawing-abc.png"))
        assertNull(inkRefFor("photo.png"))
    }
}
