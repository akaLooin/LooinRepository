package com.looin.dungeon.ui

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import com.looin.dungeon.Store
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * 에뮬레이터 없이 화면을 그려 보는 테스트. 평소에는 건너뛰고,
 * SHOTS=1 ./gradlew testDebugUnitTest 로 돌리면 app/build/shots/에 PNG가 남는다.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenshotTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun shot(name: String) {
        rule.waitForIdle()
        val v = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(android.graphics.Canvas(bmp))
        val dir = File("build/shots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun app(): AppState {
        assumeTrue(System.getenv("SHOTS") == "1")
        Motion.frozen = true
        return AppState(Store(ApplicationProvider.getApplicationContext()))
    }

    @Test @Config(qualifiers = "w393dp-h852dp-port-xxhdpi")
    fun portrait() {
        val app = app()
                rule.setContent { AppRoot(app) }
        rule.mainClock.advanceTimeBy(500)
        shot("1-lobby")
        rule.runOnIdle { app.startRun(true) }
        rule.mainClock.advanceTimeBy(500)
        shot("2-game")
        rule.runOnIdle { app.toggleSkills() }
        rule.mainClock.advanceTimeBy(300)
        shot("3-skills")
        rule.runOnIdle { app.closeSheets(); app.openBag() }
        rule.mainClock.advanceTimeBy(300)
        shot("4-bag")
        rule.runOnIdle { app.closeSheets(); app.ascii = true }
        rule.mainClock.advanceTimeBy(300)
        shot("5-ascii")
        rule.runOnIdle { app.ascii = false; app.giveUp() }
        rule.mainClock.advanceTimeBy(1500); rule.waitForIdle()
        shot("6-death")
        rule.runOnIdle { app.show(Screen.RECORDS); app.recOpen = app.meta.runs.firstOrNull()?.no }
        rule.mainClock.advanceTimeBy(300)
        shot("7-records")
    }

    @Test @Config(qualifiers = "w852dp-h393dp-land-xxhdpi")
    fun landscape() {
        val app = app()
                rule.setContent { AppRoot(app) }
        rule.runOnIdle { app.startRun(true) }
        rule.mainClock.advanceTimeBy(500)
        shot("8-land")
    }
}
