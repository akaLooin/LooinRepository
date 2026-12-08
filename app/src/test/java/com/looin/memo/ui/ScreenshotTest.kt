package com.looin.memo.ui

import android.graphics.Bitmap
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.looin.memo.MainActivity
import com.looin.memo.MemoApp
import com.looin.memo.MemoViewModel
import com.looin.memo.draw.InkStroke
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.sin

/**
 * 주요 화면을 실제 픽셀로 그려 build/screens/ 에 PNG로 남긴다(정렬·여백을 눈으로 확인하는 용도).
 * 에뮬레이터 없이 Robolectric의 실제 그래픽 모드로 그린다. 떠 있는 메뉴·대화상자는 따로 그려지지 않는다.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = MemoApp::class, qualifiers = "w393dp-h852dp-xxhdpi")
class ScreenshotTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val vm get() = ViewModelProvider(rule.activity)[MemoViewModel::class.java]
    private val repo get() = (rule.activity.application as MemoApp).repo

    private fun shot(name: String) {
        rule.waitForIdle()
        Thread.sleep(200)
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        view.draw(canvas)
        // 팝업(메뉴)은 따로 떠 있는 창이라 위에 겹쳐 그린다.
        popupViews().filter { it !== view && it.isShown && it.width > 0 }.forEach { v ->
            val at = IntArray(2).also(v::getLocationOnScreen)
            canvas.save()
            canvas.translate(at[0].toFloat(), at[1].toFloat())
            v.draw(canvas)
            canvas.restore()
        }
        val dir = File("build/screens").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Suppress("UNCHECKED_CAST")
    private fun popupViews(): List<android.view.View> = runCatching {
        val global = Class.forName("android.view.WindowManagerGlobal")
        val inst = global.getMethod("getInstance").invoke(null)
        val f = global.getDeclaredField("mViews").apply { isAccessible = true }
        (f.get(inst) as List<android.view.View>).toList()
    }.getOrDefault(emptyList())

    private fun seed() = runBlocking {
        repo.addFolder("업무", null)
        repo.addFolder("개인", null)
        repo.save("a", "주간 회의록", "## 안건\n이번 주 <span style=\"font-size:28pt\">꼭</span> 정할 것\n- [x] 디자인 시안 고르기\n- [ ] 내보내기 형식 확정\n- 다음 주 일정 정리\n\n| 항목 | 담당 |\n| --- | --- |\n| 디자인 | <span style=\"font-size:24pt\">지우</span> |\n\n#회의 #업무", null)
        repo.save("b", "", "장보기\n우유, 빵, 계란 #장보기", null)
        repo.save("c", "아이디어", "그래프 보기, 위젯 #아이디어", null)
        repo.setPinned("c", true)
        repo.save("t", "지난 메모", "지운 메모", null)
        repo.moveToTrash("t")
        repeat(50) { if (repo.activeNotes().first().size >= 3) return@runBlocking; Thread.sleep(20) }
    }

    @Test
    fun screens() {
        seed()
        shot("1-home")

        rule.runOnUiThread { vm.tagFilter = "회의" }
        shot("2-home-tag")
        rule.runOnUiThread { vm.tagFilter = null }

        rule.runOnUiThread { vm.newNote() }
        shot("3-editor-new")
        rule.runOnUiThread { vm.back() }

        val note = runBlocking { repo.activeNotes().first().first { it.id == "a" } }
        rule.runOnUiThread { vm.openNote(note) }
        shot("4-editor")

        rule.runOnUiThread { vm.updateTextPrefs(TextPrefs(size = 22, spacing = LineSpacing.Wide)) }
        shot("9-editor-big")
        rule.runOnUiThread { vm.updateTextPrefs(TextPrefs()) }

        rule.runOnUiThread { vm.readMode = true }
        shot("5-editor-read")
        rule.runOnUiThread { vm.readMode = false }

        rule.runOnUiThread { vm.startDrawing() }
        rule.waitForIdle()
        rule.runOnUiThread {
            val s = vm.drawing!!
            fun wave(y0: Float, color: Int, width: Float, pressure: (Float) -> Float) {
                val n = 120
                val pts = FloatArray(n * 2) { i -> if (i % 2 == 0) 80f + (i / 2) * 7.5f else y0 + 60f * sin((i / 2) / 12f) }
                s.add(InkStroke(color, width, false, pts, FloatArray(n) { pressure(it / (n - 1f)) }))
            }
            wave(400f, 0xFF111111.toInt(), 12f) { 0.3f + 1.1f * sin(it * Math.PI).toFloat() }
            wave(700f, 0xFF1E63E9.toInt(), 12f) { 1.2f - 0.7f * it }
            s.add(InkStroke(0x59FFC400, 60f, true, floatArrayOf(80f, 1000f, 900f, 1000f)))
        }
        shot("6-drawing")
        rule.runOnUiThread { vm.back() }
        rule.waitForIdle()
        rule.runOnUiThread { vm.back() }

        // 콜아웃·코드 블록과 '/' 메뉴
        rule.runOnUiThread { vm.newNote() }
        rule.waitForIdle()
        rule.runOnUiThread {
            vm.onTitleChange("블록 모음")
            vm.editor.load("> [!NOTE] 금요일까지 시안을 정해요\n```\nfun main() {\n    println(\"페네노트\")\n}\n```\n")
        }
        shot("10-blocks")
        rule.runOnUiThread {
            val ed = vm.editor
            val last = ed.blocks.last()
            ed.focusedId = last.id
            ed.pendingFocus = last.id
        }
        rule.waitForIdle()
        rule.runOnUiThread {
            val ed = vm.editor
            ed.onFieldChange(ed.blocks.last().id, androidx.compose.ui.text.input.TextFieldValue("\u200B/", androidx.compose.ui.text.TextRange(2)))
        }
        shot("11-slash")
        rule.runOnUiThread {
            val ed = vm.editor
            ed.onFieldChange(ed.blocks.last().id, androidx.compose.ui.text.input.TextFieldValue("\u200B/ㅍ", androidx.compose.ui.text.TextRange(3)))
        }
        shot("12-slash-search")
        rule.runOnUiThread { vm.back() }
        rule.waitForIdle()

        rule.runOnUiThread { vm.openBackup() }
        shot("7-backup")
        rule.runOnUiThread { vm.back() }

        rule.runOnUiThread { vm.openTrash() }
        shot("8-trash")
    }

    /** 앱 흐름 그대로: 새 메모에 썼다가 모두 지우고 나가면 메모가 남지 않는다. */
    @Test
    fun clearedNewNoteLeavesNothing() {
        rule.runOnUiThread { vm.newNote() }
        rule.runOnUiThread { vm.onTitleChange("잠깐") }
        Thread.sleep(800) // 입력이 멈추면 저장된다
        assertEquals(1, runBlocking { repo.activeNotes().first().size })
        rule.runOnUiThread { vm.onTitleChange("") }
        rule.runOnUiThread { vm.back() }
        var left = -1
        repeat(50) {
            Thread.sleep(40)
            left = runBlocking { repo.activeNotes().first().size + repo.trashedNotes().first().size }
            if (left == 0) return@repeat
        }
        assertEquals(0, left)
        // 아무것도 안 쓰고 나가도 남지 않는다
        rule.runOnUiThread { vm.newNote() }
        rule.runOnUiThread { vm.back() }
        Thread.sleep(300)
        assertEquals(0, runBlocking { repo.activeNotes().first().size })
    }
}
