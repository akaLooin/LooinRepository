package com.looin.dungeon.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** 끝난 원정 하나의 기록 = 차원의 도서관 서가에 꽂힌 책 한 권 */
@Serializable
class RunRecord(
    val no: Int,
    val time: Long,
    val mode: String = "solo",
    val depth: Int,
    val cause: String,
    val turns: Int,
    val kills: Int,
    val goldFound: Int,
    val goldKept: Int,
    val xpGained: Int,
    val level: Int,
    val lastLog: List<LogLine>,
)

@Serializable
class Best(var depth: Int = 0, var turns: Int = 0)

@Serializable
class Meta(
    var hero: Hero = Hero("로완", 1, 0),
    /** 도서관에 맡겨 둔 금화 */
    var bank: Int = 0,
    var runs: MutableList<RunRecord> = mutableListOf(),
    val best: Best = Best(),
    var totalKills: Int = 0,
)

val SaveJson = Json { ignoreUnknownKeys = true; encodeDefaults = true; allowStructuredMapKeys = true }

/** 원정이 끝났을 때: 기록을 남기고, 금화 절반과 경험치는 캐릭터에게 남긴다 */
fun settleRun(meta: Meta, s: GameState, now: Long): RunRecord {
    val p = s.player
    val goldKept = p.gold / 2
    val rec = RunRecord(
        no = (meta.runs.firstOrNull()?.no ?: 0) + 1,
        time = now,
        depth = s.stats.maxDepth,
        cause = s.dead?.cause ?: "알 수 없음",
        turns = s.turn,
        kills = s.stats.kills,
        goldFound = s.stats.goldFound,
        goldKept = goldKept,
        xpGained = s.stats.xpGained,
        level = p.level,
        lastLog = s.log.takeLast(4),
    )
    meta.runs.add(0, rec)
    if (meta.runs.size > 50) meta.runs = meta.runs.take(50).toMutableList()
    meta.bank += goldKept
    meta.hero = Hero(p.name, p.level, p.xp)
    meta.totalKills += s.stats.kills
    if (rec.depth > meta.best.depth) meta.best.depth = rec.depth
    if (rec.turns > meta.best.turns) meta.best.turns = rec.turns
    return rec
}
