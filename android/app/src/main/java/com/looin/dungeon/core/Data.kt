package com.looin.dungeon.core

import kotlin.math.pow
import kotlin.math.roundToInt

class MonsterDef(
    val name: String,
    val glyph: Char,
    val hp: Int,
    val atk: Int,
    val def: Int,
    val xp: Int,
    val minDepth: Int,
    val maxDepth: Int,
    val weight: Int,
    /** 제멋대로 움직일 확률(박쥐) */
    val erratic: Double = 0.0,
)

val MONSTERS: Map<MonsterKind, MonsterDef> = mapOf(
    MonsterKind.RAT to MonsterDef("거대 쥐", 'r', 4, 2, 0, 2, 1, 4, 10),
    MonsterKind.GOBLIN to MonsterDef("고블린", 'g', 7, 3, 0, 4, 1, 6, 10),
    MonsterKind.BAT to MonsterDef("동굴 박쥐", 'b', 5, 2, 0, 3, 2, 7, 6, erratic = 0.5),
    MonsterKind.GOBLIN_WARRIOR to MonsterDef("고블린 전사", 'G', 13, 5, 1, 9, 3, 9, 7),
    MonsterKind.SKELETON to MonsterDef("해골 병사", 'Z', 15, 6, 2, 12, 4, 12, 7),
    MonsterKind.GOBLIN_SHAMAN to MonsterDef("고블린 주술사", 'S', 11, 7, 1, 14, 5, 12, 4),
    MonsterKind.SKELETON_KNIGHT to MonsterDef("해골 기사", 'K', 28, 9, 4, 30, 7, 99, 5),
)

enum class ItemUse { DRINK, EAT, LIGHT, READ, WIELD, WEAR, NONE }

class ItemDef(
    val name: String,
    val glyph: Char,
    val use: ItemUse,
    val stack: Boolean,
    val atk: Int = 0,
    val def: Int = 0,
    val minDepth: Int,
    val weight: Int,
    val price: Int,
)

val ITEMS: Map<ItemKind, ItemDef> = mapOf(
    ItemKind.GOLD to ItemDef("금화", '$', ItemUse.NONE, true, minDepth = 1, weight = 14, price = 1),
    ItemKind.POTION_HEAL to ItemDef("치유 물약", '!', ItemUse.DRINK, true, minDepth = 1, weight = 10, price = 40),
    ItemKind.POTION_MANA to ItemDef("마나 물약", '!', ItemUse.DRINK, true, minDepth = 1, weight = 6, price = 50),
    ItemKind.POTION_CURE to ItemDef("해독 물약", '!', ItemUse.DRINK, true, minDepth = 2, weight = 4, price = 35),
    ItemKind.BREAD to ItemDef("빵", '%', ItemUse.EAT, true, minDepth = 1, weight = 9, price = 12),
    ItemKind.MEAT to ItemDef("말린 고기", '%', ItemUse.EAT, true, minDepth = 2, weight = 5, price = 18),
    ItemKind.TORCH to ItemDef("횃불", '(', ItemUse.LIGHT, true, minDepth = 1, weight = 5, price = 15),
    ItemKind.SCROLL_TELEPORT to ItemDef("순간이동 두루마리", '?', ItemUse.READ, true, minDepth = 1, weight = 4, price = 60),
    ItemKind.SCROLL_MAP to ItemDef("지도 두루마리", '?', ItemUse.READ, true, minDepth = 2, weight = 3, price = 80),
    ItemKind.SCROLL_FIRE to ItemDef("불꽃 두루마리", '?', ItemUse.READ, true, minDepth = 3, weight = 3, price = 120),
    ItemKind.DAGGER to ItemDef("단검", ')', ItemUse.WIELD, false, atk = 2, minDepth = 1, weight = 3, price = 60),
    ItemKind.LONGSWORD to ItemDef("강철 장검", ')', ItemUse.WIELD, false, atk = 4, minDepth = 3, weight = 2, price = 320),
    ItemKind.AXE to ItemDef("전투 도끼", ')', ItemUse.WIELD, false, atk = 6, minDepth = 6, weight = 1, price = 600),
    ItemKind.LEATHER to ItemDef("가죽 갑옷", '[', ItemUse.WEAR, false, def = 1, minDepth = 1, weight = 3, price = 180),
    ItemKind.CHAIN to ItemDef("사슬 갑옷", '[', ItemUse.WEAR, false, def = 3, minDepth = 4, weight = 2, price = 450),
    ItemKind.PLATE to ItemDef("판금 갑옷", '[', ItemUse.WEAR, false, def = 5, minDepth = 8, weight = 1, price = 900),
)

/** 읽기 전에는 진짜 이름 대신 보이는 가짜 이름 */
val SCROLL_FAKE_NAMES = listOf("흐린 글씨 두루마리", "붉은 인장 두루마리", "찢어진 두루마리", "별무늬 두루마리", "젖은 두루마리")
val SCROLLS = listOf(ItemKind.SCROLL_TELEPORT, ItemKind.SCROLL_MAP, ItemKind.SCROLL_FIRE)

class SkillDef(
    val name: String,
    val icon: String,
    val mp: Int,
    /** 다시 쓰기까지 기다리는 턴 */
    val cd: Int,
    /** 배우는 레벨 */
    val learn: Int,
    val desc: String,
)

val SKILLS: Map<SkillId, SkillDef> = mapOf(
    SkillId.DASH to SkillDef("돌진", "dash", 6, 0, 1, "3칸 안의 대상에게 달려가 1.5배로 벤다"),
    SkillId.SPIN to SkillDef("회전 베기", "spin", 10, 0, 1, "둘러싼 적을 모두 벤다"),
    SkillId.SHIELD to SkillDef("방패 막기", "shield", 4, 6, 1, "5턴 동안 받는 피해가 절반"),
    SkillId.SHOUT to SkillDef("전투 함성", "shout", 12, 15, 2, "보이는 적을 2턴 동안 얼어붙게 한다"),
    SkillId.FIRST_AID to SkillDef("응급 처치", "heal", 8, 10, 1, "최대 체력의 30%를 회복"),
    SkillId.EXECUTE to SkillDef("처형", "spin", 8, 4, 5, "체력 30% 이하의 옆 적을 단번에 쓰러뜨린다"),
)

val SKILL_ORDER = listOf(SkillId.DASH, SkillId.SPIN, SkillId.SHIELD, SkillId.SHOUT, SkillId.FIRST_AID, SkillId.EXECUTE)

fun xpForLevel(level: Int): Int = (20 * level.toDouble().pow(1.5)).roundToInt()
