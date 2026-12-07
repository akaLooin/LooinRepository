package com.looin.dungeon.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameTest {
    private val hero = Hero("테스트", 1, 0)

    @Test fun 어느_씨앗에서든_계단까지_걸어갈_수_있다() {
        for (seed in 1..200) {
            var id = 1
            val g = generateLevel(Rng(seed), 1 + seed % 9) { id++ }
            val lv = g.level
            val stairs = lv.tiles.indexOf(Tile.STAIRS)
            assertTrue(stairs >= 0)
            assertNotNull("seed $seed", findPath(lv, g.start, Pos(stairs % lv.w, stairs / lv.w)))
            assertTrue("seed $seed 물웅덩이", lv.tiles.contains(Tile.WATER))
            // 문이 두 개 나란히 붙지 않는다
            for (y in 0 until lv.h) for (x in 0 until lv.w - 1)
                assertFalse(lv.tileAt(x, y) == Tile.DOOR && lv.tileAt(x + 1, y) == Tile.DOOR)
        }
    }

    @Test fun 괴물과_물건은_걸을_수_있는_칸에만() {
        var id = 1
        val lv = generateLevel(Rng(7), 5) { id++ }.level
        for (m in lv.monsters) assertTrue(walkable(lv.tileAt(m.x, m.y)))
        for (it in lv.items) assertTrue(walkable(lv.tileAt(it.x, it.y)))
    }

    @Test fun 같은_씨앗이면_같은_층() {
        val a = generateLevel(Rng(42), 3) { 1 }.level.tiles.joinToString("")
        val b = generateLevel(Rng(42), 3) { 1 }.level.tiles.joinToString("")
        assertEquals(a, b)
    }

    @Test fun 벽_너머는_보이지_않는다() {
        val rows = listOf("#########", "#...#...#", "#...#...#", "#...#...#", "#########")
        val w = rows[0].length
        val h = rows.size
        val tiles = rows.joinToString("").map { if (it == '#') Tile.WALL else Tile.FLOOR }.toIntArray()
        val lv = Level(w, h, 1, tiles, BooleanArray(tiles.size))
        val vis = computeFov(lv, 2, 2, 8)
        assertTrue(lv.idx(3, 2) in vis)
        assertTrue(lv.idx(4, 2) in vis)
        assertFalse(lv.idx(6, 2) in vis)
        assertFalse(lv.idx(7, 1) in vis)
    }

    @Test fun 기다리면_턴이_흐르고_허기가_준다() {
        val s = newGame(11, hero)
        val g = Game(s)
        val before = s.player.hunger
        g.waitTurn()
        assertEquals(1, s.turn)
        assertEquals(before - 1, s.player.hunger)
    }

    @Test fun 괴물을_쓰러뜨리면_경험치가_오른다() {
        val s = newGame(5, hero)
        val g = Game(s)
        val p = s.player
        val spot = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1).first { (dx, dy) -> walkable(s.level.tileAt(p.x + dx, p.y + dy)) }
        s.level.monsters = mutableListOf(Monster(999, MonsterKind.RAT, p.x + spot.first, p.y + spot.second, 1, 4, true))
        var i = 0
        while (i++ < 10 && s.level.monsters.isNotEmpty()) g.move(spot.first, spot.second)
        assertEquals(0, s.level.monsters.size)
        assertEquals(1, s.stats.kills)
        assertEquals(MONSTERS.getValue(MonsterKind.RAT).xp, s.stats.xpGained)
    }

    @Test fun 체력이_0이면_쓰러지고_기록이_남는다() {
        val s = newGame(9, hero)
        val g = Game(s)
        s.player.hp = 1
        s.player.hunger = 0
        s.level.monsters.clear()
        var i = 0
        while (i++ < 10 && s.dead == null) g.waitTurn()
        assertEquals("굶주림", s.dead?.cause)
        val meta = Meta()
        s.player.gold = 101
        val rec = settleRun(meta, s, 0L)
        assertEquals(50, rec.goldKept)
        assertEquals(50, meta.bank)
        assertEquals(1, meta.runs[0].no)
    }

    @Test fun 치유_물약() {
        val s = newGame(13, hero)
        val g = Game(s)
        s.player.hp = 5
        val i = s.player.inv.indexOfFirst { it.kind == ItemKind.POTION_HEAL }
        g.useItem(i)
        assertTrue(s.player.hp > 5)
        assertEquals(1, s.player.inv.first { it.kind == ItemKind.POTION_HEAL }.qty)
    }

    @Test fun 저장하고_불러와도_같은_결과() {
        val s = newGame(21, hero)
        val text = SaveJson.encodeToString(GameState.serializer(), s)
        val copy = SaveJson.decodeFromString(GameState.serializer(), text)
        val a = Game(s)
        val b = Game(copy)
        repeat(30) { a.waitTurn(); b.waitTurn() }
        assertEquals(SaveJson.encodeToString(GameState.serializer(), a.state), SaveJson.encodeToString(GameState.serializer(), b.state))
    }

    @Test fun 조사() {
        assertEquals("고블린을", eul("고블린"))
        assertEquals("거대 쥐를", eul("거대 쥐"))
        assertEquals("해골 기사가", iga("해골 기사"))
        assertEquals("고블린 전사가", iga("고블린 전사"))
        assertEquals("횃불을", eul("횃불"))
    }

    /** 무작위로 오래 놀아도 예외 없이 돌아간다 */
    @Test fun 무작위_플레이() {
        for (seed in 1..40) {
            val g = Game(newGame(seed, hero))
            val r = Rng(seed * 7)
            var n = 0
            while (n++ < 3000 && g.state.dead == null) {
                when (r.int(0, 9)) {
                    0 -> g.pickup()
                    1 -> g.descend()
                    2 -> g.drink()
                    3 -> if (g.p.inv.isNotEmpty()) g.useItem(r.int(0, g.p.inv.size - 1))
                    4 -> g.useSkill(r.pick(SKILL_ORDER), g.nearestTarget())
                    5 -> if (g.hereTile() == Tile.STAIRS) g.descend() else g.waitTurn()
                    else -> { val d = r.pick(DIRS); if (!g.move(d.x, d.y)) g.waitTurn() }
                }
            }
        }
    }
}
