package com.looin.dungeon.core

const val MAP_W = 48
const val MAP_H = 32

data class Room(val x: Int, val y: Int, val w: Int, val h: Int) {
    val center get() = Pos(x + w / 2, y + h / 2)
}

fun Level.idx(x: Int, y: Int) = y * w + x
fun Level.inBounds(x: Int, y: Int) = x >= 0 && y >= 0 && x < w && y < h
fun Level.tileAt(x: Int, y: Int): Int = if (inBounds(x, y)) tiles[idx(x, y)] else Tile.ROCK

/** 걸어 들어갈 수 있는 칸인가(괴물·물건은 따로 본다) */
fun walkable(t: Int) = t == Tile.FLOOR || t == Tile.CORRIDOR || t == Tile.DOOR || t == Tile.STAIRS || t == Tile.TRAP || t == Tile.WATER

/** 시야를 가리는 칸인가 */
fun opaque(t: Int) = t == Tile.WALL || t == Tile.ROCK

private fun overlaps(a: Room, b: Room): Boolean =
    // 벽 바깥에 바위가 한 칸 이상 남도록 띄운다(벽 두 겹이 붙으면 문이 두 칸 연달아 생긴다)
    a.x - 3 < b.x + b.w && a.x + a.w + 3 > b.x && a.y - 3 < b.y + b.h && a.y + a.h + 3 > b.y

class Generated(val level: Level, val start: Pos, val rooms: List<Room>)

/** 방과 복도로 이루어진 한 층을 만든다. 방 테두리는 벽, 복도가 벽을 뚫는 곳은 문. */
fun generateLevel(rng: Rng, depth: Int, nextId: () -> Int): Generated {
    val w = MAP_W
    val h = MAP_H
    val level = Level(w, h, depth, IntArray(w * h) { Tile.ROCK }, BooleanArray(w * h))
    fun set(x: Int, y: Int, t: Int) {
        level.tiles[level.idx(x, y)] = t
    }

    // 1) 방 배치
    val rooms = mutableListOf<Room>()
    var tries = 0
    while (tries < 300 && rooms.size < 10) {
        tries++
        val rw = rng.int(5, 11)
        val rh = rng.int(4, 7)
        val r = Room(rng.int(1, w - rw - 2), rng.int(1, h - rh - 2), rw, rh)
        if (rooms.any { overlaps(r, it) }) continue
        rooms.add(r)
    }
    rooms.sortBy { it.x }
    for (r in rooms) {
        for (y in r.y - 1..r.y + r.h) for (x in r.x - 1..r.x + r.w) {
            val edge = y == r.y - 1 || y == r.y + r.h || x == r.x - 1 || x == r.x + r.w
            set(x, y, if (edge) Tile.WALL else Tile.FLOOR)
        }
    }

    // 2) 복도: 이웃한 방끼리 ㄱ자로 잇고, 몇 개는 고리로 한 번 더 잇는다
    fun dig(x: Int, y: Int) {
        when (level.tileAt(x, y)) {
            Tile.ROCK -> set(x, y, Tile.CORRIDOR)
            Tile.WALL -> {
                val vert = walkable(level.tileAt(x, y - 1)) || walkable(level.tileAt(x, y + 1))
                val horz = walkable(level.tileAt(x - 1, y)) || walkable(level.tileAt(x + 1, y))
                set(x, y, if (vert || horz) Tile.DOOR else Tile.CORRIDOR)
            }
        }
    }

    fun connect(a: Room, b: Room) {
        val p = a.center
        val q = b.center
        var x = p.x
        var y = p.y
        val horizFirst = rng.chance(0.5)
        fun stepX() {
            while (x != q.x) {
                x += Integer.signum(q.x - x); dig(x, y)
            }
        }

        fun stepY() {
            while (y != q.y) {
                y += Integer.signum(q.y - y); dig(x, y)
            }
        }
        if (horizFirst) {
            stepX(); stepY()
        } else {
            stepY(); stepX()
        }
    }
    for (i in 1 until rooms.size) connect(rooms[i - 1], rooms[i])
    if (rooms.size > 3) repeat(2) { connect(rng.pick(rooms), rng.pick(rooms)) }
    fixDoors(level)

    // 3) 물웅덩이(갈증 때문에 층마다 하나는 반드시), 계단, 함정
    var pools = 0
    rooms.forEachIndexed { i, r ->
        val must = pools == 0 && i == rooms.size - 2
        if (r.w >= 6 && r.h >= 4 && (must || rng.chance(0.25))) {
            val px = r.x + rng.int(1, r.w - 4)
            val py = r.y + rng.int(1, r.h - 3)
            val pw = rng.int(2, 3)
            for (y in py until py + 2) for (x in px until px + pw) set(x, y, Tile.WATER)
            pools++
        }
    }
    if (pools == 0) {
        val r = rooms.drop(1).maxByOrNull { it.w * it.h } ?: rooms[0]
        set(r.x + 1, r.y + 1, Tile.WATER)
        set(r.x + 2, r.y + 1, Tile.WATER)
    }
    val start = rooms[0].center
    set(start.x, start.y, Tile.FLOOR)
    val sp = rooms.last().center
    set(sp.x, sp.y, Tile.STAIRS)

    fun freeFloor(room: Room): Pos? {
        repeat(30) {
            val x = rng.int(room.x, room.x + room.w - 1)
            val y = rng.int(room.y, room.y + room.h - 1)
            if (level.tileAt(x, y) != Tile.FLOOR) return@repeat
            if (x == start.x && y == start.y) return@repeat
            if (level.monsters.any { it.x == x && it.y == y }) return@repeat
            if (level.items.any { it.x == x && it.y == y }) return@repeat
            return Pos(x, y)
        }
        return null
    }

    val others = if (rooms.size > 1) rooms.drop(1) else rooms
    repeat(minOf(1 + depth / 2, 6)) {
        freeFloor(rng.pick(others))?.let { level.hiddenTraps.add(level.idx(it.x, it.y)) }
    }

    // 4) 괴물: 첫 방은 비워 둔다
    repeat(3 + depth + rng.int(0, 2)) {
        val p = freeFloor(rng.pick(others)) ?: return@repeat
        val kind = pickMonster(rng, depth)
        val hp = MONSTERS.getValue(kind).hp + depth / 3
        level.monsters.add(Monster(nextId(), kind, p.x, p.y, hp, hp, rng.chance(0.2)))
    }

    // 5) 물건
    repeat(5 + rng.int(0, 3)) {
        val p = freeFloor(rng.pick(rooms)) ?: return@repeat
        val kind = pickItem(rng, depth)
        val qty = if (kind == ItemKind.GOLD) rng.int(5, 15) * depth + rng.int(0, 9) else 1
        level.items.add(FloorItem(p.x, p.y, Item(kind, qty)))
    }
    return Generated(level, start, rooms)
}

/** 복도가 벽을 따라 지나가며 생긴 이상한 문을 정리한다 */
private fun fixDoors(level: Level) {
    for (y in 0 until level.h) for (x in 0 until level.w) {
        if (level.tileAt(x, y) != Tile.DOOR) continue
        val wallsLR = opaque(level.tileAt(x - 1, y)) && opaque(level.tileAt(x + 1, y))
        val wallsUD = opaque(level.tileAt(x, y - 1)) && opaque(level.tileAt(x, y + 1))
        if (!wallsLR && !wallsUD) level.tiles[level.idx(x, y)] = Tile.FLOOR
        else if (level.tileAt(x - 1, y) == Tile.DOOR || level.tileAt(x, y - 1) == Tile.DOOR) level.tiles[level.idx(x, y)] = Tile.CORRIDOR
    }
}

private fun <T> weighted(rng: Rng, entries: List<Pair<T, Int>>): T {
    val total = entries.sumOf { it.second }
    var r = rng.next() * total
    for ((k, wt) in entries) {
        r -= wt
        if (r < 0) return k
    }
    return entries.last().first
}

fun pickMonster(rng: Rng, depth: Int): MonsterKind =
    weighted(rng, MonsterKind.entries.filter { MONSTERS.getValue(it).minDepth <= depth && MONSTERS.getValue(it).maxDepth >= depth }
        .map { it to MONSTERS.getValue(it).weight })

fun pickItem(rng: Rng, depth: Int): ItemKind =
    weighted(rng, ItemKind.entries.filter { ITEMS.getValue(it).minDepth <= depth }.map { it to ITEMS.getValue(it).weight })
