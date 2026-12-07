package com.looin.dungeon.core

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

const val MAX_INV = 14
private const val BASE_SIGHT = 5
private const val TORCH_SIGHT = 3

/** 원정과 원정 사이에 남는 캐릭터 정보 */
@kotlinx.serialization.Serializable
data class Hero(val name: String, val level: Int, val xp: Int)

class LevelStats(val maxHp: Int, val maxMp: Int, val atk: Int, val def: Int)

fun statsForLevel(level: Int) = LevelStats(
    maxHp = 30 + (level - 1) * 6,
    maxMp = 12 + (level - 1) * 3,
    atk = 3 + (level - 1) / 2,
    def = (level - 1) / 4,
)

/** 화면이 그릴 짧은 효과(떠오르는 피해 숫자 등) */
class Fx(val x: Int, val y: Int, val text: String, val color: Long)

fun dist(ax: Int, ay: Int, bx: Int, by: Int) = max(abs(ax - bx), abs(ay - by))
fun dist(a: Pos, b: Pos) = dist(a.x, a.y, b.x, b.y)

fun newGame(seed: Int, hero: Hero): GameState {
    val rng = Rng(seed)
    val s = statsForLevel(hero.level)
    val player = Player(
        name = hero.name, hp = s.maxHp, maxHp = s.maxHp, mp = s.maxMp, maxMp = s.maxMp,
        level = hero.level, xp = hero.xp, baseAtk = s.atk, baseDef = s.def,
        inv = mutableListOf(Item(ItemKind.POTION_HEAL, 2), Item(ItemKind.BREAD, 2), Item(ItemKind.TORCH, 1)),
        weapon = ItemKind.DAGGER,
    )
    val fake = rng.shuffle(SCROLL_FAKE_NAMES.toMutableList())
    var nextId = 1
    val gen = generateLevel(rng, 1) { nextId++ }
    player.x = gen.start.x
    player.y = gen.start.y
    val state = GameState(seed = seed, player = player, level = gen.level, nextId = nextId)
    SCROLLS.forEachIndexed { i, k -> state.scrollNames[k] = fake[i] }
    state.rngState = rng.state
    val g = Game(state)
    g.say("차원의 문을 지나 지하 1층에 내려섰다.")
    g.say("발소리가 돌벽에 울린다. 내 차례다.")
    return g.state
}

class SkillState(val ok: Boolean, val why: String)

class Game(val state: GameState) {
    val rng = Rng(1).also { it.state = state.rngState }
    var visible: HashSet<Int> = HashSet()
        private set
    val fx = mutableListOf<Fx>()

    init {
        updateFov()
    }

    val p get() = state.player
    val lv get() = state.level

    // ───────── 보조 ─────────

    fun say(t: String, k: LogKind = LogKind.SYS) {
        state.log.add(LogLine(t, k, state.turn))
        if (state.log.size > 200) state.log.subList(0, state.log.size - 200).clear()
    }

    fun itemName(kind: ItemKind): String =
        if (kind in SCROLLS && kind !in state.known) state.scrollNames[kind] ?: "정체 모를 두루마리" else ITEMS.getValue(kind).name

    fun atk() = p.baseAtk + (p.weapon?.let { ITEMS.getValue(it).atk } ?: 0)
    fun def() = p.baseDef + (p.armor?.let { ITEMS.getValue(it).def } ?: 0)
    fun sight() = BASE_SIGHT + if (p.torchUntil > state.turn) TORCH_SIGHT else 0

    fun updateFov() {
        visible = computeFov(lv, p.x, p.y, sight())
        for (i in visible) lv.seen[i] = true
    }

    fun isVisible(x: Int, y: Int) = lv.idx(x, y) in visible
    fun monsterAt(x: Int, y: Int) = lv.monsters.firstOrNull { it.x == x && it.y == y }
    fun visibleMonsters() = lv.monsters.filter { isVisible(it.x, it.y) }

    /** 가장 가까운 보이는 적 */
    fun nearestTarget(): Monster? = visibleMonsters().minByOrNull { dist(it.x, it.y, p.x, p.y) }

    fun itemsHere(): List<Int> = lv.items.indices.filter { lv.items[it].x == p.x && lv.items[it].y == p.y }
    fun hereTile() = lv.tileAt(p.x, p.y)
    fun canAct() = state.dead == null

    fun describeItem(item: Item): String {
        val n = itemName(item.kind)
        return if (item.qty > 1) "$n ${item.qty}개" else n
    }

    // ───────── 플레이어 행동: 하나가 끝나면 1턴 ─────────

    /** 한 칸 움직이거나, 그 칸에 적이 있으면 공격. 턴을 썼으면 true */
    fun move(dx: Int, dy: Int): Boolean {
        if (!canAct()) return false
        val nx = p.x + dx
        val ny = p.y + dy
        val m = monsterAt(nx, ny)
        if (m != null) {
            if (!canStep(lv, p.x, p.y, dx, dy) && lv.tileAt(nx, ny) != Tile.ROCK) {
                say("문틀에서는 대각선으로 공격할 수 없다.")
                return false
            }
            attackMonster(m, 1.0)
            endTurn()
            return true
        }
        if (!canStep(lv, p.x, p.y, dx, dy)) {
            if (lv.tileAt(nx, ny) == Tile.DOOR || hereTile() == Tile.DOOR) say("문틀에서는 대각선으로 움직일 수 없다.")
            return false
        }
        p.x = nx
        p.y = ny
        afterStep()
        endTurn()
        return true
    }

    private fun afterStep() {
        val i = lv.idx(p.x, p.y)
        val trap = lv.hiddenTraps.indexOf(i)
        if (trap >= 0) {
            lv.hiddenTraps.removeAt(trap)
            lv.tiles[i] = Tile.TRAP
            springTrap()
        } else if (lv.tiles[i] == Tile.TRAP) say("드러난 함정을 조심스럽게 밟고 지나갔다.")
        // 금화는 밟으면 바로 줍는다
        val gold = lv.items.filter { it.x == p.x && it.y == p.y && it.item.kind == ItemKind.GOLD }
        for (it in gold) {
            p.gold += it.item.qty
            state.stats.goldFound += it.item.qty
            say("금화 ${it.item.qty}개를 주웠다.", LogKind.ITEM)
            fx += Fx(p.x, p.y, "+${it.item.qty}", 0xFFF2C14E)
            lv.items.remove(it)
        }
        val here = itemsHere()
        if (here.size == 1) say("여기에 ${iga(describeItem(lv.items[here[0]].item))} 있다.", LogKind.ITEM)
        else if (here.size > 1) say("여기에 물건이 ${here.size}개 있다.", LogKind.ITEM)
        when (hereTile()) {
            Tile.STAIRS -> say("아래로 내려가는 계단이 있다.", LogKind.GOOD)
            Tile.WATER -> say("발밑에 맑은 물이 고여 있다. 마실 수 있다.")
        }
    }

    private fun springTrap() {
        if (rng.chance(0.5)) {
            p.poison += 6
            say("딸깍! 독침이 다리에 박혔다. 독에 걸렸다.", LogKind.HURT)
            fx += Fx(p.x, p.y, "독!", 0xFF7EE06A)
        } else {
            val d = 2 + lv.depth + rng.int(0, 2)
            say("딸깍! 벽에서 화살이 날아왔다. ${d}의 피해.", LogKind.HURT)
            hurtPlayer(d, "화살 함정")
        }
    }

    fun waitTurn(): Boolean {
        if (!canAct()) return false
        endTurn()
        return true
    }

    fun pickup(): Boolean {
        if (!canAct()) return false
        val here = itemsHere()
        if (here.isEmpty()) {
            say("여기에는 주울 것이 없다.")
            return false
        }
        var took = 0
        for (k in here.reversed()) {
            val fi = lv.items[k]
            if (!addToInv(fi.item)) {
                say("가방이 가득 찼다.", LogKind.HURT)
                break
            }
            say("${eul(describeItem(fi.item))} 주웠다.", LogKind.ITEM)
            lv.items.removeAt(k)
            took++
        }
        if (took > 0) endTurn()
        return took > 0
    }

    fun drink(): Boolean {
        if (!canAct() || hereTile() != Tile.WATER) return false
        p.thirst = 1000
        say("차가운 물을 실컷 마셨다. 갈증이 풀렸다.", LogKind.GOOD)
        endTurn()
        return true
    }

    fun addToInv(item: Item): Boolean {
        if (ITEMS.getValue(item.kind).stack) {
            val same = p.inv.firstOrNull { it.kind == item.kind }
            if (same != null) {
                same.qty += item.qty
                return true
            }
        }
        if (p.inv.size >= MAX_INV) return false
        p.inv.add(Item(item.kind, item.qty))
        return true
    }

    fun descend(): Boolean {
        if (!canAct() || hereTile() != Tile.STAIRS) return false
        val depth = lv.depth + 1
        val gen = generateLevel(rng, depth) { state.nextId++ }
        state.level = gen.level
        p.x = gen.start.x
        p.y = gen.start.y
        state.stats.maxDepth = max(state.stats.maxDepth, depth)
        say("계단을 내려가 지하 ${depth}층에 도착했다.", LogKind.GOOD)
        if (depth % 3 == 0) say("공기가 더 차가워졌다. 이 아래는 더 위험하다.")
        endTurn()
        return true
    }

    fun useItem(i: Int): Boolean {
        if (!canAct()) return false
        val it = p.inv.getOrNull(i) ?: return false
        val def = ITEMS.getValue(it.kind)
        fun consume() {
            it.qty--
            if (it.qty <= 0) p.inv.removeAt(i)
        }
        when (it.kind) {
            ItemKind.POTION_HEAL -> {
                val h = max(15, (p.maxHp * 0.4).roundToInt())
                val got = min(h, p.maxHp - p.hp)
                p.hp += got
                say("치유 물약을 마셨다. 체력 $got 회복.", LogKind.GOOD)
                fx += Fx(p.x, p.y, "+$got", 0xFF7EE06A)
                consume()
            }
            ItemKind.POTION_MANA -> {
                p.mp = min(p.maxMp, p.mp + 15)
                say("마나 물약을 마셨다. 머리가 맑아진다.", LogKind.GOOD)
                consume()
            }
            ItemKind.POTION_CURE -> {
                p.poison = 0
                p.thirst = min(1000, p.thirst + 150)
                say("해독 물약을 마셨다. 독이 빠져나간다.", LogKind.GOOD)
                consume()
            }
            ItemKind.BREAD, ItemKind.MEAT -> {
                val bread = it.kind == ItemKind.BREAD
                p.hunger = min(1000, p.hunger + if (bread) 450 else 350)
                say(if (bread) "빵을 먹었다. 든든하다." else "말린 고기를 씹었다. 짜지만 힘이 난다.", LogKind.GOOD)
                consume()
            }
            ItemKind.TORCH -> {
                p.torchUntil = max(p.torchUntil, state.turn) + 300
                say("횃불을 밝혔다. 더 멀리까지 보인다.", LogKind.GOOD)
                consume()
            }
            ItemKind.SCROLL_TELEPORT, ItemKind.SCROLL_MAP, ItemKind.SCROLL_FIRE -> {
                readScroll(it.kind)
                consume()
            }
            else -> when (def.use) {
                ItemUse.WIELD -> {
                    val old = p.weapon
                    p.weapon = it.kind
                    p.inv.removeAt(i)
                    if (old != null) p.inv.add(Item(old, 1))
                    say("${eul(def.name)} 손에 쥐었다. 공격 ${atk()}.", LogKind.GOOD)
                }
                ItemUse.WEAR -> {
                    val old = p.armor
                    p.armor = it.kind
                    p.inv.removeAt(i)
                    if (old != null) p.inv.add(Item(old, 1))
                    say("${eul(def.name)} 입었다. 방어 ${def()}.", LogKind.GOOD)
                }
                else -> return false
            }
        }
        endTurn()
        return true
    }

    private fun readScroll(kind: ItemKind) {
        val wasKnown = kind in state.known
        val shown = itemName(kind)
        if (!wasKnown) state.known.add(kind)
        when (kind) {
            ItemKind.SCROLL_TELEPORT -> {
                randomFloor()?.let { p.x = it.x; p.y = it.y }
                say("${eul(shown)} 읽었다. 몸이 휙 사라졌다가 다른 곳에 나타났다!", LogKind.GOOD)
            }
            ItemKind.SCROLL_MAP -> {
                for (i in lv.tiles.indices) if (lv.tiles[i] != Tile.ROCK) lv.seen[i] = true
                say("${eul(shown)} 읽었다. 이 층의 지도가 머릿속에 그려진다.", LogKind.GOOD)
            }
            else -> {
                say("${eul(shown)} 읽었다. 불꽃이 사방으로 터진다!", LogKind.CRIT)
                val dmg = 10 + lv.depth
                for (m in lv.monsters.toList()) if (dist(m.x, m.y, p.x, p.y) <= 3 && isVisible(m.x, m.y)) damageMonster(m, dmg, false)
            }
        }
        if (!wasKnown) say("이것은 ${ITEMS.getValue(kind).name}였다.", LogKind.ITEM)
    }

    fun dropItem(i: Int): Boolean {
        if (!canAct()) return false
        val it = p.inv.getOrNull(i) ?: return false
        p.inv.removeAt(i)
        lv.items.add(FloorItem(p.x, p.y, it))
        say("${eul(describeItem(it))} 내려놓았다.", LogKind.ITEM)
        endTurn()
        return true
    }

    // ───────── 능력 ─────────

    fun skillState(id: SkillId): SkillState {
        val s = SKILLS.getValue(id)
        if (p.level < s.learn) return SkillState(false, "Lv.${s.learn}에 배움")
        val cd = (p.cooldowns[id] ?: 0) - state.turn
        if (cd > 0) return SkillState(false, "${cd}턴")
        if (p.mp < s.mp) return SkillState(false, "마나 부족")
        return SkillState(true, "")
    }

    fun useSkill(id: SkillId, target: Monster?): Boolean {
        if (!canAct()) return false
        val st = skillState(id)
        val s = SKILLS.getValue(id)
        if (!st.ok) {
            say("${s.name}: 지금은 쓸 수 없다 (${st.why}).")
            return false
        }
        val adjacent = lv.monsters.filter { dist(it.x, it.y, p.x, p.y) == 1 }
        when (id) {
            SkillId.DASH -> {
                if (target == null || dist(target.x, target.y, p.x, p.y) > 3 || !isVisible(target.x, target.y)) {
                    say("돌진할 대상이 3칸 안에 없다.")
                    return false
                }
                val path = findPath(lv, Pos(p.x, p.y), Pos(target.x, target.y), blocked = monsterCells(), maxLen = 4)
                if (path == null || path.size > 3) {
                    say("돌진할 길이 막혀 있다.")
                    return false
                }
                path.dropLast(1).lastOrNull()?.let { p.x = it.x; p.y = it.y }
                say("${MONSTERS.getValue(target.kind).name}에게 돌진했다!", LogKind.HIT)
                attackMonster(target, 1.5)
            }
            SkillId.SPIN -> {
                if (adjacent.isEmpty()) {
                    say("주위에 벨 적이 없다.")
                    return false
                }
                say("검을 크게 휘둘러 회전 베기!", LogKind.HIT)
                for (m in adjacent) attackMonster(m, 1.0)
            }
            SkillId.SHIELD -> {
                p.shieldUntil = state.turn + 5
                say("방패를 들어 올렸다. 5턴 동안 받는 피해가 절반.", LogKind.GOOD)
            }
            SkillId.SHOUT -> {
                val vis = visibleMonsters()
                for (m in vis) {
                    m.stunnedUntil = state.turn + 2; m.awake = true
                }
                say(if (vis.isNotEmpty()) "우렁찬 함성! 적 ${vis.size}마리가 얼어붙었다." else "함성이 빈 복도에 메아리친다.", LogKind.HIT)
            }
            SkillId.FIRST_AID -> {
                val got = min((p.maxHp * 0.3).roundToInt(), p.maxHp - p.hp)
                p.hp += got
                p.poison = max(0, p.poison - 3)
                say("상처를 묶었다. 체력 $got 회복.", LogKind.GOOD)
                fx += Fx(p.x, p.y, "+$got", 0xFF7EE06A)
            }
            SkillId.EXECUTE -> {
                if (target == null || dist(target.x, target.y, p.x, p.y) != 1) {
                    say("처형하려면 대상이 바로 옆에 있어야 한다.")
                    return false
                }
                if (target.hp > target.maxHp * 0.3) {
                    say("아직 너무 쌩쌩하다. 체력이 30% 이하일 때만 가능하다.")
                    return false
                }
                say("${eul(MONSTERS.getValue(target.kind).name)} 단칼에 처형했다!", LogKind.CRIT)
                damageMonster(target, target.hp, true)
            }
        }
        p.mp -= s.mp
        if (s.cd > 0) p.cooldowns[id] = state.turn + s.cd + 1
        endTurn()
        return true
    }

    // ───────── 전투 ─────────

    private fun monsterCells(): Set<Int> = lv.monsters.map { lv.idx(it.x, it.y) }.toSet()

    private fun attackMonster(m: Monster, mult: Double) {
        val md = MONSTERS.getValue(m.kind)
        m.awake = true
        if (!rng.chance(0.85 - md.def * 0.03)) {
            say("${eul(md.name)} 노렸지만 빗나갔다.")
            fx += Fx(m.x, m.y, "빗나감", 0xFFA59CB3)
            return
        }
        val crit = rng.chance(0.1)
        var dmg = max(1, atk() + rng.int(0, 2) - md.def)
        dmg = (dmg * mult * (if (crit) 2 else 1)).roundToInt()
        say(if (crit) "${eul(md.name)} 깊게 벴다. 치명타! ${dmg}의 피해." else "${eul(md.name)} 벴다. ${dmg}의 피해.", if (crit) LogKind.CRIT else LogKind.HIT)
        damageMonster(m, dmg, crit)
    }

    private fun damageMonster(m: Monster, dmg: Int, crit: Boolean) {
        m.hp -= dmg
        fx += Fx(m.x, m.y, "-$dmg${if (crit) "!" else ""}", if (crit) 0xFFFFD23F else 0xFFFFFFFF)
        if (m.hp <= 0) killMonster(m)
    }

    private fun killMonster(m: Monster) {
        val md = MONSTERS.getValue(m.kind)
        lv.monsters.remove(m)
        state.stats.kills++
        say("${eul(md.name)} 쓰러뜨렸다. 경험치 +${md.xp}.", LogKind.GOOD)
        if (rng.chance(0.3)) lv.items.add(FloorItem(m.x, m.y, Item(ItemKind.GOLD, rng.int(3, 8) * lv.depth)))
        gainXp(md.xp)
    }

    private fun gainXp(n: Int) {
        p.xp += n
        state.stats.xpGained += n
        while (p.xp >= xpForLevel(p.level)) {
            p.xp -= xpForLevel(p.level)
            p.level++
            val s = statsForLevel(p.level)
            p.maxHp = s.maxHp; p.maxMp = s.maxMp; p.baseAtk = s.atk; p.baseDef = s.def
            p.hp = min(p.maxHp, p.hp + 6)
            say("레벨이 올랐다! 이제 Lv.${p.level}.", LogKind.CRIT)
            for ((id, sk) in SKILLS) if (sk.learn == p.level) say("새 능력 ${eul(sk.name)} 배웠다.", LogKind.GOOD)
            fx += Fx(p.x, p.y, "LEVEL UP", 0xFFFFD23F)
        }
    }

    private fun hurtPlayer(dmg0: Int, cause: String) {
        val dmg = if (p.shieldUntil > state.turn) (dmg0 + 1) / 2 else dmg0
        p.hp -= dmg
        fx += Fx(p.x, p.y, "-$dmg", 0xFFFF6A6A)
        if (p.hp <= 0 && state.dead == null) {
            p.hp = 0
            state.dead = Dead(cause, lv.depth, state.turn)
            say("당신은 쓰러졌다… 지하 ${lv.depth}층.", LogKind.HURT)
        }
    }

    private fun monsterAttack(m: Monster) {
        val md = MONSTERS.getValue(m.kind)
        if (!rng.chance(0.75 - def() * 0.02)) {
            say("${md.name}의 공격을 피했다.")
            return
        }
        val dmg = max(1, md.atk + rng.int(-1, 1) - def())
        val shown = if (p.shieldUntil > state.turn) (dmg + 1) / 2 else dmg
        say("${md.name}의 공격! ${shown}의 피해.", LogKind.HURT)
        hurtPlayer(dmg, md.name)
    }

    // ───────── 턴 끝: 괴물이 움직이고 시간이 흐른다 ─────────

    private fun endTurn() {
        if (state.dead != null) return finish()
        state.turn++
        val turn = state.turn
        updateFov()
        for (m in lv.monsters.toList()) {
            if (state.dead != null) break
            if (m !in lv.monsters) continue
            monsterAct(m)
        }
        p.hunger = max(0, p.hunger - 1)
        if (turn % 2 == 0) p.thirst = max(0, p.thirst - 1)
        if (p.hunger == 150) say("배가 고프다. 뭔가 먹어야 한다.", LogKind.HURT)
        if (p.thirst == 150) say("목이 탄다. 물을 찾아야 한다.", LogKind.HURT)
        if (p.hunger == 0 && turn % 5 == 0) {
            say("굶주림에 힘이 빠진다.", LogKind.HURT); hurtPlayer(1, "굶주림")
        }
        if (p.thirst == 0 && turn % 4 == 0) {
            say("목이 말라 정신이 흐려진다.", LogKind.HURT); hurtPlayer(1, "갈증")
        }
        if (p.poison > 0 && state.dead == null) {
            p.poison--
            hurtPlayer(1, "독")
            if (p.poison == 0) say("독이 다 빠졌다.", LogKind.GOOD)
        }
        if (turn % 4 == 0) p.mp = min(p.maxMp, p.mp + 1)
        if (turn % 8 == 0 && p.hunger > 0 && p.thirst > 0 && p.poison == 0) p.hp = min(p.maxHp, p.hp + 1)
        if (p.torchUntil == turn) say("횃불이 다 타 버렸다. 주위가 어두워졌다.")
        if (p.shieldUntil == turn) say("방패를 내렸다.")
        updateFov()
        finish()
    }

    private fun finish() {
        state.rngState = rng.state
    }

    private fun monsterAct(m: Monster) {
        val md = MONSTERS.getValue(m.kind)
        val seen = isVisible(m.x, m.y)
        val d = dist(m.x, m.y, p.x, p.y)
        if (!m.awake) {
            if (seen && rng.chance(if (d <= 3) 0.6 else 0.25)) {
                m.awake = true
                say("${iga(md.name)} 당신을 알아챘다!", LogKind.HURT)
            }
            return
        }
        if (m.stunnedUntil > state.turn) return
        // 주술사: 3칸 안에서 보이면 멀리서 저주를 쏜다
        if (m.kind == MonsterKind.GOBLIN_SHAMAN && seen && d in 2..3 && rng.chance(0.5)) {
            say("고블린 주술사가 저주의 화살을 쏜다!", LogKind.HURT)
            monsterAttack(m)
            return
        }
        if (md.erratic > 0 && rng.chance(md.erratic)) return randomStep(m)
        if (d == 1 && canStep(lv, m.x, m.y, p.x - m.x, p.y - m.y)) return monsterAttack(m)
        if (d > 12) return
        val blocked = monsterCells().toMutableSet().apply { remove(lv.idx(m.x, m.y)) }
        val path = findPath(lv, Pos(m.x, m.y), Pos(p.x, p.y), blocked = blocked, maxLen = 16)
        if (!path.isNullOrEmpty()) {
            val step = path[0]
            if (step.x == p.x && step.y == p.y) monsterAttack(m)
            else if (monsterAt(step.x, step.y) == null) {
                m.x = step.x; m.y = step.y
            }
        } else randomStep(m)
    }

    private fun randomStep(m: Monster) {
        for (dd in rng.shuffle(DIRS.toMutableList())) {
            val nx = m.x + dd.x
            val ny = m.y + dd.y
            if (nx == p.x && ny == p.y) return monsterAttack(m)
            if (canStep(lv, m.x, m.y, dd.x, dd.y) && monsterAt(nx, ny) == null) {
                m.x = nx; m.y = ny
                return
            }
        }
    }

    private fun randomFloor(): Pos? {
        repeat(500) {
            val x = rng.int(1, lv.w - 2)
            val y = rng.int(1, lv.h - 2)
            val t = lv.tileAt(x, y)
            if ((t == Tile.FLOOR || t == Tile.CORRIDOR) && monsterAt(x, y) == null) return Pos(x, y)
        }
        return null
    }

    /** 이미 본 칸만 지나 목적지까지 가는 길(눌러서 이동) */
    fun pathTo(to: Pos): List<Pos>? {
        if (!lv.inBounds(to.x, to.y)) return null
        if (!walkable(lv.tileAt(to.x, to.y)) || !lv.seen[lv.idx(to.x, to.y)]) return null
        val blocked = visibleMonsters().map { lv.idx(it.x, it.y) }.toSet()
        return findPath(lv, Pos(p.x, p.y), to, known = lv.seen, blocked = blocked)
    }

    /** 원정을 스스로 멈춘다(쓰러진 것과 똑같이 정산) */
    fun giveUp() {
        if (state.dead == null) {
            state.dead = Dead(GIVE_UP, lv.depth, state.turn)
            say("원정을 멈추고 차원의 문으로 돌아섰다.")
        }
    }

    companion object {
        const val GIVE_UP = "스스로 도서관으로 돌아감"
    }
}
