package com.looin.memo.ui

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/*
 * 글꼴 설정: 메모 본문의 글자 크기(pt), 줄 간격, 글꼴. 모든 메모에 똑같이 적용된다.
 * 저장된 글(마크다운)은 바뀌지 않고 보이는 모양만 바뀐다.
 */

enum class LineSpacing(val label: String, val factor: Float) {
    Tight("좁게", 1.35f),
    Normal("보통", 1.6f),
    Wide("넓게", 1.9f),
}

enum class NoteFont(val label: String, val family: FontFamily) {
    Default("기본", FontFamily.Default),
    Serif("명조", FontFamily.Serif),
    Mono("고정폭", FontFamily.Monospace),
}

data class TextPrefs(
    val size: Int = DEFAULT_SIZE,
    val spacing: LineSpacing = LineSpacing.Normal,
    val font: NoteFont = NoteFont.Default,
) {
    /** 본문 한 줄의 높이(sp). */
    val lineSp: Float get() = size * spacing.factor

    /** 본문 기준 [scale]배 크기의 글자 모양. 제목·표 칸도 본문 크기를 따라 커지고 작아진다. */
    fun style(scale: Float = 1f, weight: FontWeight? = null): TextStyle {
        val fs = size * scale
        return BaseText.copy(
            color = Ink,
            fontSize = fs.sp,
            lineHeight = (fs * spacing.factor).sp,
            fontFamily = font.family,
            fontWeight = weight,
        )
    }

    companion object {
        const val DEFAULT_SIZE = 16
        /** 고를 수 있는 글자 크기(pt). */
        val SIZES = listOf(10, 12, 14, 15, 16, 18, 20, 24, 28, 32, 40, 48, 64)
        const val MIN = 10
        const val MAX = 32
    }
}

val LocalTextPrefs = staticCompositionLocalOf { TextPrefs() }

/** 휴대폰에 글꼴 설정을 남겨 둔다. */
class TextPrefsStore(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("text", Context.MODE_PRIVATE)

    fun load() = TextPrefs(
        size = prefs.getInt("size", TextPrefs.DEFAULT_SIZE).coerceIn(TextPrefs.MIN, TextPrefs.MAX),
        spacing = LineSpacing.entries.firstOrNull { it.name == prefs.getString("spacing", null) } ?: LineSpacing.Normal,
        font = NoteFont.entries.firstOrNull { it.name == prefs.getString("font", null) } ?: NoteFont.Default,
    )

    fun save(p: TextPrefs) {
        prefs.edit()
            .putInt("size", p.size.coerceIn(TextPrefs.MIN, TextPrefs.MAX))
            .putString("spacing", p.spacing.name)
            .putString("font", p.font.name)
            .apply()
    }
}
