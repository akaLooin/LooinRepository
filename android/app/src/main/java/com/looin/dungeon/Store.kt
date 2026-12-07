package com.looin.dungeon

import android.content.Context
import com.looin.dungeon.core.GameState
import com.looin.dungeon.core.Meta
import com.looin.dungeon.core.SaveJson

/** 기기 안에 캐릭터 정보(meta)와 진행 중인 원정(run)을 저장한다 */
class Store(context: Context) {
    private val prefs = context.getSharedPreferences("looin_dungeon", Context.MODE_PRIVATE)

    fun loadMeta(): Meta = runCatching {
        prefs.getString(KEY_META, null)?.let { SaveJson.decodeFromString(Meta.serializer(), it) }
    }.getOrNull() ?: Meta()

    fun saveMeta(m: Meta) = prefs.edit().putString(KEY_META, SaveJson.encodeToString(Meta.serializer(), m)).apply()

    fun loadRun(): GameState? = runCatching {
        prefs.getString(KEY_RUN, null)?.let { SaveJson.decodeFromString(GameState.serializer(), it) }
    }.getOrNull()?.takeIf { it.dead == null }

    fun saveRun(s: GameState?) {
        if (s == null) prefs.edit().remove(KEY_RUN).apply()
        else prefs.edit().putString(KEY_RUN, SaveJson.encodeToString(GameState.serializer(), s)).apply()
    }

    companion object {
        private const val KEY_META = "meta"
        private const val KEY_RUN = "run"
    }
}
