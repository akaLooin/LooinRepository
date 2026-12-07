package com.looin.dungeon.core

val DIRS = listOf(Pos(0, -1), Pos(1, 0), Pos(0, 1), Pos(-1, 0), Pos(1, -1), Pos(1, 1), Pos(-1, 1), Pos(-1, -1))

/** 대각선으로 벽 모서리를 비집고 지나가는 것과 문틀에서의 대각선 이동을 막는다 */
fun canStep(level: Level, x: Int, y: Int, dx: Int, dy: Int): Boolean {
    val nx = x + dx
    val ny = y + dy
    if (!level.inBounds(nx, ny) || !walkable(level.tileAt(nx, ny))) return false
    if (dx != 0 && dy != 0) {
        if (level.tileAt(x, y) == Tile.DOOR || level.tileAt(nx, ny) == Tile.DOOR) return false
        if (!walkable(level.tileAt(x + dx, y)) && !walkable(level.tileAt(x, y + dy))) return false
    }
    return true
}

/**
 * 너비 우선 탐색으로 가장 짧은 길. 시작 칸은 빼고 도착 칸까지. 길이 없으면 null.
 * known이 있으면 이미 본 칸만 지나간다. blocked 칸은 지나갈 수 없다(도착 칸은 예외).
 */
fun findPath(level: Level, from: Pos, to: Pos, known: BooleanArray? = null, blocked: Set<Int> = emptySet(), maxLen: Int = 400): List<Pos>? {
    if (from == to) return emptyList()
    val start = level.idx(from.x, from.y)
    val goal = level.idx(to.x, to.y)
    val prev = HashMap<Int, Int>()
    prev[start] = -1
    var frontier = listOf(start)
    var depth = 0
    while (frontier.isNotEmpty() && depth < maxLen) {
        val next = ArrayList<Int>()
        for (cur in frontier) {
            val cx = cur % level.w
            val cy = cur / level.w
            for (d in DIRS) {
                if (!canStep(level, cx, cy, d.x, d.y)) continue
                val n = level.idx(cx + d.x, cy + d.y)
                if (prev.containsKey(n)) continue
                if (known != null && !known[n]) continue
                if (n != goal && n in blocked) continue
                prev[n] = cur
                if (n == goal) {
                    val out = ArrayList<Pos>()
                    var c = n
                    while (c != start) {
                        out.add(Pos(c % level.w, c / level.w)); c = prev.getValue(c)
                    }
                    return out.reversed()
                }
                next.add(n)
            }
        }
        frontier = next
        depth++
    }
    return null
}
