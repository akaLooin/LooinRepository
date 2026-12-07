package com.looin.dungeon.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.looin.dungeon.Store
import com.looin.dungeon.core.Game
import com.looin.dungeon.core.ITEMS
import com.looin.dungeon.core.ItemKind
import com.looin.dungeon.core.MONSTERS
import com.looin.dungeon.core.Meta
import com.looin.dungeon.core.Monster
import com.looin.dungeon.core.Pos
import com.looin.dungeon.core.RunRecord
import com.looin.dungeon.core.SKILLS
import com.looin.dungeon.core.SkillId
import com.looin.dungeon.core.Tile
import com.looin.dungeon.core.dist
import com.looin.dungeon.core.idx
import com.looin.dungeon.core.iga
import com.looin.dungeon.core.newGame
import com.looin.dungeon.core.settleRun
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

enum class Screen { LOBBY, GAME, DEATH, RECORDS }

/** 지도 위에 잠깐 떠오르는 숫자 */
class LiveFx(val x: Int, val y: Int, val text: String, val color: Long, val born: Long)

val QUICK = listOf(ItemKind.POTION_HEAL, ItemKind.BREAD, ItemKind.TORCH, ItemKind.POTION_MANA)
private const val STEP_MS = 110L

/** 앱 전체 상태와 입력 처리. 게임 규칙은 core.Game이 맡고, 여기서는 화면·저장·자동 걷기만 다룬다. */
class AppState(private val store: Store) {
    private val scope = MainScope()

    var screen by mutableStateOf(Screen.LOBBY)
        private set
    var meta: Meta = store.loadMeta()
        private set
    var game: Game? by mutableStateOf(null)
        private set
    /** 게임 상태가 바뀔 때마다 올려서 화면을 다시 그리게 한다 */
    var tick by mutableIntStateOf(0)
        private set
    var savedRun by mutableStateOf(store.loadRun())
        private set
    var lastRecord: RunRecord? = null
        private set

    var ascii by mutableStateOf(false)
    var skills by mutableStateOf(false)
    var bag by mutableStateOf(false)
    var bagSel by mutableIntStateOf(0)
    var log by mutableStateOf(false)
    var menu by mutableStateOf(false)
    var help by mutableStateOf(false)
    var toast by mutableStateOf("")
        private set
    var path by mutableStateOf<List<Pos>>(emptyList())
        private set
    var targetId by mutableStateOf<Int?>(null)
        private set
    var recOpen by mutableStateOf<Int?>(null)
    var recTab by mutableIntStateOf(0)
    val fx = mutableStateListOf<LiveFx>()

    private var chase: Int? = null
    private var autoJob: Job? = null
    private var toastJob: Job? = null

    // ───────── 화면 전환 ─────────

    fun show(s: Screen) {
        stopAuto()
        closeSheets()
        screen = s
    }

    fun startRun(fresh: Boolean) {
        if (fresh) store.saveRun(null)
        val saved = if (fresh) null else store.loadRun()
        val state = saved ?: newGame(Random.nextInt(1, Int.MAX_VALUE), meta.hero)
        game = Game(state)
        closeSheets()
        path = emptyList(); chase = null; targetId = null; toast = ""
        fx.clear()
        store.saveRun(state)
        savedRun = state
        show(Screen.GAME)
        bump()
        if (saved == null) toast("지하 1층 · 내가 움직일 때만 시간이 흘러요")
    }

    fun saveNow() {
        val g = game ?: return
        if (g.state.dead == null && screen == Screen.GAME) store.saveRun(g.state)
    }

    fun closeSheets() {
        skills = false; bag = false; log = false; menu = false; help = false
    }

    /** 뒤로 가기 버튼. 처리했으면 true */
    fun onBack(): Boolean {
        if (skills || bag || log || menu || help) {
            closeSheets(); return true
        }
        return when (screen) {
            Screen.GAME -> {
                if (path.isNotEmpty()) stopAuto() else menu = true
                true
            }
            Screen.RECORDS, Screen.DEATH -> {
                show(Screen.LOBBY); true
            }
            Screen.LOBBY -> false
        }
    }

    private fun bump() {
        tick++
    }

    fun toast(msg: String) {
        toast = msg
        toastJob?.cancel()
        toastJob = scope.launch {
            delay(1700)
            toast = ""
        }
    }

    // ───────── 게임 입력 ─────────

    fun move(dx: Int, dy: Int) {
        val g = game ?: return
        stopAuto()
        act { g.move(dx, dy) }
    }

    fun waitTurn() {
        val g = game ?: return
        stopAuto()
        act { g.waitTurn() }
    }

    fun toggleSkills() {
        skills = !skills
    }

    fun useSkill(id: SkillId) {
        val g = game ?: return
        skills = false
        stopAuto()
        if (act { g.useSkill(id, target()) }) toast("${SKILLS.getValue(id).name}!")
    }

    fun quick(kind: ItemKind) {
        val g = game ?: return
        val i = g.p.inv.indexOfFirst { it.kind == kind }
        if (i < 0) return toast("${iga(ITEMS.getValue(kind).name)} 없어요")
        stopAuto()
        act { g.useItem(i) }
    }

    fun openBag() {
        bag = true; bagSel = 0
    }

    fun useBagItem(i: Int) {
        val g = game ?: return
        act { g.useItem(i) }
        bagSel = bagSel.coerceAtMost((g.p.inv.size - 1).coerceAtLeast(0))
    }

    fun dropBagItem(i: Int) {
        val g = game ?: return
        act { g.dropItem(i) }
        bagSel = bagSel.coerceAtMost((g.p.inv.size - 1).coerceAtLeast(0))
    }

    fun giveUp() {
        val g = game ?: return
        closeSheets()
        g.giveUp()
        afterAction()
    }

    fun target(): Monster? {
        val g = game ?: return null
        val chosen = g.lv.monsters.firstOrNull { it.id == targetId && g.isVisible(it.x, it.y) }
        return chosen ?: g.nearestTarget()
    }

    fun attack() {
        val g = game ?: return
        stopAuto()
        val t = target() ?: return toast("보이는 적이 없어요")
        targetId = t.id
        if (dist(t.x, t.y, g.p.x, g.p.y) == 1) {
            if (!act { g.move(t.x - g.p.x, t.y - g.p.y) }) toast("문틀에서는 대각선으로 공격할 수 없어요")
            return
        }
        val p = g.pathTo(Pos(t.x, t.y))
        if (p.isNullOrEmpty()) return toast("대상에게 가는 길이 없어요")
        act { g.move(p[0].x - g.p.x, p[0].y - g.p.y) }
    }

    fun contextAction() {
        val g = game ?: return
        stopAuto()
        if (g.itemsHere().isNotEmpty()) {
            act { g.pickup() }; return
        }
        when (g.hereTile()) {
            Tile.STAIRS -> act { g.descend() }
            Tile.WATER -> act { g.drink() }
            else -> toast("여기에는 할 일이 없어요")
        }
    }

    fun look() {
        val g = game ?: return
        val t = target()
        if (t != null) {
            val md = MONSTERS.getValue(t.kind)
            val r = t.hp.toDouble() / t.maxHp
            val st = if (r > 0.75) "멀쩡하다" else if (r > 0.4) "다쳤다" else "비틀거린다"
            g.say("${md.name}: ${if (t.awake) "당신을 노려본다" else "잠들어 있다"}. $st. (공격 ${md.atk}, 방어 ${md.def})")
        } else {
            val here = g.itemsHere().map { g.describeItem(g.lv.items[it].item) }
            g.say(if (here.isNotEmpty()) "발밑: ${here.joinToString(", ")}." else if (g.visibleMonsters().isEmpty()) "주위에 적은 보이지 않는다." else "조용하다.")
        }
        bump()
    }

    /** 지도의 칸을 눌렀을 때 */
    fun onMapTap(t: Pos) {
        val g = game ?: return
        if (g.state.dead != null) return
        if (t.x == g.p.x && t.y == g.p.y) {
            if (path.isNotEmpty()) stopAuto() else contextAction()
            return
        }
        val m = g.monsterAt(t.x, t.y)
        if (m != null && g.isVisible(m.x, m.y)) {
            targetId = m.id
            if (dist(m.x, m.y, g.p.x, g.p.y) == 1) {
                stopAuto()
                act { g.move(m.x - g.p.x, m.y - g.p.y) }
                return
            }
            startAuto(t, m.id)
            return
        }
        if (!g.lv.inBoundsSafe(t) || !g.lv.seen[g.lv.idx(t.x, t.y)]) return toast("가 본 적 없는 곳으로는 길을 그릴 수 없어요")
        val p = g.pathTo(t)
        if (p.isNullOrEmpty()) return toast("그곳으로 가는 길이 없어요")
        startAuto(t, null)
    }

    // ───────── 눌러서 이동: 한 칸씩 자동으로 걷는다 ─────────

    private fun startAuto(to: Pos, chaseId: Int?) {
        val g = game ?: return
        stopAuto()
        chase = chaseId
        val seenAtStart = g.visibleMonsters().map { it.id }.toSet()
        val hpAtStart = g.p.hp
        fun plan(): List<Pos>? {
            val c = chase
            if (c != null) {
                val m = g.lv.monsters.firstOrNull { it.id == c } ?: return null
                if (!g.isVisible(m.x, m.y)) return null
                return g.pathTo(Pos(m.x, m.y))
            }
            return g.pathTo(to)
        }
        path = plan() ?: emptyList()
        autoJob = scope.launch {
            while (true) {
                delay(STEP_MS)
                val p = plan()
                if (p.isNullOrEmpty()) break
                val next = p[0]
                val m = g.monsterAt(next.x, next.y)
                if (m != null && chase == null) break
                val ok = act { g.move(next.x - g.p.x, next.y - g.p.y) }
                if (!ok || g.state.dead != null || m != null) break
                val fresh = g.visibleMonsters().filter { it.id !in seenAtStart }
                if (fresh.isNotEmpty()) {
                    toast("${iga(MONSTERS.getValue(fresh[0].kind).name)} 보여서 멈췄어요")
                    targetId = fresh[0].id
                    break
                }
                if (g.p.hp < hpAtStart) {
                    toast("공격받아서 멈췄어요")
                    break
                }
                val rest = plan()
                if (rest.isNullOrEmpty()) break
                path = rest
            }
            path = emptyList()
            chase = null
            autoJob = null
        }
    }

    fun stopAuto() {
        autoJob?.cancel()
        autoJob = null
        path = emptyList()
        chase = null
    }

    // ───────── 행동 한 번 ─────────

    private fun act(fn: () -> Boolean): Boolean {
        val g = game ?: return false
        if (g.state.dead != null) return false
        val ok = fn()
        afterAction()
        return ok
    }

    private fun afterAction() {
        val g = game ?: return
        if (g.fx.isNotEmpty()) {
            val now = System.nanoTime() / 1_000_000
            g.fx.forEachIndexed { i, f -> fx.add(LiveFx(f.x, f.y, f.text, f.color, now + i * 60)) }
            g.fx.clear()
        }
        val t = target()
        if (t != null && !g.isVisible(t.x, t.y)) targetId = null
        if (g.state.dead != null) {
            stopAuto()
            store.saveRun(null)
            savedRun = null
            lastRecord = settleRun(meta, g.state, System.currentTimeMillis())
            store.saveMeta(meta)
            bump()
            scope.launch {
                delay(900)
                show(Screen.DEATH)
            }
            return
        }
        store.saveRun(g.state)
        bump()
    }
}

private fun com.looin.dungeon.core.Level.inBoundsSafe(p: Pos) = p.x >= 0 && p.y >= 0 && p.x < w && p.y < h
