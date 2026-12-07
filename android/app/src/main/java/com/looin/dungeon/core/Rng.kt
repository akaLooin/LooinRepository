package com.looin.dungeon.core

/** 씨앗(seed)으로 재현 가능한 난수(mulberry32). 같은 씨앗이면 같은 던전이 나온다. */
class Rng(seed: Int) {
    var state: Int = if (seed == 0) 1 else seed

    /** 0 이상 1 미만 */
    fun next(): Double {
        state += 0x6D2B79F5
        var t = state
        t = (t xor (t ushr 15)) * (t or 1)
        t = t xor (t + (t xor (t ushr 7)) * (t or 61))
        val r = (t xor (t ushr 14)).toLong() and 0xFFFFFFFFL
        return r / 4294967296.0
    }

    /** lo 이상 hi 이하 정수 */
    fun int(lo: Int, hi: Int): Int = lo + (next() * (hi - lo + 1)).toInt()
    fun chance(p: Double): Boolean = next() < p
    fun <T> pick(list: List<T>): T = list[(next() * list.size).toInt()]
    fun <T> shuffle(list: MutableList<T>): MutableList<T> {
        for (i in list.size - 1 downTo 1) {
            val j = (next() * (i + 1)).toInt()
            val tmp = list[i]; list[i] = list[j]; list[j] = tmp
        }
        return list
    }
}
