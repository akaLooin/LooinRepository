package com.looin.dungeon.core

import kotlinx.serialization.Serializable

// 게임 상태는 모두 직렬화 가능한 평범한 데이터로 둔다. 저장·불러오기, 나중에 서버로 보내기가 쉽다.

object Tile {
    const val ROCK = 0
    const val FLOOR = 1
    const val WALL = 2
    const val CORRIDOR = 3
    const val DOOR = 4
    const val WATER = 5
    const val STAIRS = 6
    const val TRAP = 7
}

@Serializable
data class Pos(val x: Int, val y: Int)

enum class MonsterKind { RAT, GOBLIN, BAT, GOBLIN_WARRIOR, SKELETON, GOBLIN_SHAMAN, SKELETON_KNIGHT }

@Serializable
class Monster(
    val id: Int,
    val kind: MonsterKind,
    var x: Int,
    var y: Int,
    var hp: Int,
    val maxHp: Int,
    var awake: Boolean,
    /** 이 턴까지 움직이지 못한다(전투 함성) */
    var stunnedUntil: Int = 0,
)

enum class ItemKind {
    GOLD, POTION_HEAL, POTION_MANA, POTION_CURE, BREAD, MEAT, TORCH,
    SCROLL_TELEPORT, SCROLL_MAP, SCROLL_FIRE,
    DAGGER, LONGSWORD, AXE, LEATHER, CHAIN, PLATE
}

@Serializable
class Item(val kind: ItemKind, var qty: Int)

@Serializable
class FloorItem(var x: Int, var y: Int, val item: Item)

enum class SkillId { DASH, SPIN, SHIELD, SHOUT, FIRST_AID, EXECUTE }

enum class LogKind { SYS, HIT, HURT, GOOD, ITEM, CRIT }

@Serializable
class LogLine(val t: String, val k: LogKind, val turn: Int)

@Serializable
class Player(
    var name: String,
    var x: Int = 0,
    var y: Int = 0,
    var hp: Int,
    var maxHp: Int,
    var mp: Int,
    var maxMp: Int,
    var level: Int,
    var xp: Int,
    var baseAtk: Int,
    var baseDef: Int,
    /** 0~1000. 0이 되면 굶주려 체력이 깎인다 */
    var hunger: Int = 900,
    /** 0~1000. 물을 마시면 다시 찬다 */
    var thirst: Int = 900,
    var gold: Int = 0,
    val inv: MutableList<Item> = mutableListOf(),
    var weapon: ItemKind? = null,
    var armor: ItemKind? = null,
    var shieldUntil: Int = 0,
    var torchUntil: Int = 0,
    var poison: Int = 0,
    val cooldowns: MutableMap<SkillId, Int> = mutableMapOf(),
)

@Serializable
class Level(
    val w: Int,
    val h: Int,
    val depth: Int,
    val tiles: IntArray,
    val seen: BooleanArray,
    /** 아직 밟지 않아 숨어 있는 함정(칸 번호) */
    val hiddenTraps: MutableList<Int> = mutableListOf(),
    var monsters: MutableList<Monster> = mutableListOf(),
    val items: MutableList<FloorItem> = mutableListOf(),
)

@Serializable
class RunStats(var kills: Int = 0, var goldFound: Int = 0, var maxDepth: Int = 1, var xpGained: Int = 0)

@Serializable
class Dead(val cause: String, val depth: Int, val turn: Int)

@Serializable
class GameState(
    val version: Int = 1,
    val seed: Int,
    var rngState: Int = 0,
    val mode: String = "solo",
    var turn: Int = 0,
    var nextId: Int = 1,
    val player: Player,
    var level: Level,
    val log: MutableList<LogLine> = mutableListOf(),
    val stats: RunStats = RunStats(),
    /** 읽기 전 두루마리의 가짜 이름(원정마다 섞인다) */
    val scrollNames: MutableMap<ItemKind, String> = mutableMapOf(),
    val known: MutableList<ItemKind> = mutableListOf(),
    var dead: Dead? = null,
)
