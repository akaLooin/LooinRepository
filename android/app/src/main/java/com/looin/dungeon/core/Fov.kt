package com.looin.dungeon.core

import kotlin.math.abs

/**
 * 플레이어 시야. 반지름 둘레의 칸마다 선을 쏴서 벽에 막히기 전까지 보이게 한다.
 * 벽 자체는 보이고, 그 너머는 안 보인다. 결과는 칸 번호 집합.
 */
fun computeFov(level: Level, ox: Int, oy: Int, radius: Int): HashSet<Int> {
    val vis = HashSet<Int>()
    vis.add(level.idx(ox, oy))
    val r2 = radius * radius + radius
    for (ty in oy - radius..oy + radius) for (tx in ox - radius..ox + radius) {
        if (tx != ox - radius && tx != ox + radius && ty != oy - radius && ty != oy + radius) continue
        castLine(level, ox, oy, tx, ty, r2, vis)
    }
    return vis
}

private fun castLine(level: Level, x0: Int, y0: Int, x1: Int, y1: Int, r2: Int, vis: HashSet<Int>) {
    val dx = abs(x1 - x0)
    val dy = abs(y1 - y0)
    val sx = if (x0 < x1) 1 else -1
    val sy = if (y0 < y1) 1 else -1
    var err = dx - dy
    var x = x0
    var y = y0
    while (!(x == x1 && y == y1)) {
        val e2 = 2 * err
        if (e2 > -dy) {
            err -= dy; x += sx
        }
        if (e2 < dx) {
            err += dx; y += sy
        }
        if (!level.inBounds(x, y)) return
        if ((x - x0) * (x - x0) + (y - y0) * (y - y0) > r2) return
        vis.add(level.idx(x, y))
        if (opaque(level.tileAt(x, y))) return
    }
}
