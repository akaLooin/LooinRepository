package com.looin.dungeon.core

// 한국어 조사: 마지막 글자에 받침이 있으면 앞의 것, 없으면 뒤의 것.
private fun hasBatchim(word: String): Boolean {
    val ch = word.trim().lastOrNull() ?: return false
    if (ch < '가' || ch > '힣') return false
    return (ch - '가') % 28 != 0
}

/** 을/를 */
fun eul(w: String) = w + if (hasBatchim(w)) "을" else "를"

/** 이/가 */
fun iga(w: String) = w + if (hasBatchim(w)) "이" else "가"
