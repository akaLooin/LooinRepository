package com.looin.memo.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.em
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

val Ink = Color(0xFF111111)
val Muted = Color(0xFF5F5F5F)
val Line = Color(0xFFE8E8E4)
val Paper = Color(0xFFF7F7F5)
val Accent = Color(0xFF00FF7F)
val AccentDark = Color(0xFF00A85A)
val AccentSoft = Color(0xFFD6FFE8)
/** 흰 바탕 위 초록 글자용(대비 확보). */
val AccentText = Color(0xFF007A3D)

private val colors = lightColorScheme(
    primary = Ink,
    onPrimary = Color.White,
    secondary = AccentDark,
    background = Color.White,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Paper,
    onSurfaceVariant = Muted,
    surfaceContainerHigh = Color.White,
    surfaceContainerLow = Color.White,
    outline = Line,
    error = Color(0xFFB3261E),
)

/**
 * 모든 글자의 기본 줄 모양. 글꼴(삼성 글꼴, 구글 글꼴 등)마다 위아래 여백 비율이 달라서
 * 기본값이면 버튼 속 글자가 위나 아래로 치우쳐 보인다. 줄 높이를 글자 크기의 배수로 정하고
 * 글자를 줄 한가운데에 두면 어떤 기기에서도 가운데에 맞는다.
 */
val BaseText = TextStyle(
    lineHeight = 1.4.em,
    lineHeightStyle = LineHeightStyle(alignment = LineHeightStyle.Alignment.Center, trim = LineHeightStyle.Trim.None),
    platformStyle = PlatformTextStyle(includeFontPadding = false),
)

private val typography = Typography().let { t ->
    fun TextStyle.fixed() = merge(BaseText)
    Typography(
        displayLarge = t.displayLarge.fixed(), displayMedium = t.displayMedium.fixed(), displaySmall = t.displaySmall.fixed(),
        headlineLarge = t.headlineLarge.fixed(), headlineMedium = t.headlineMedium.fixed(), headlineSmall = t.headlineSmall.fixed(),
        titleLarge = t.titleLarge.fixed(), titleMedium = t.titleMedium.fixed(), titleSmall = t.titleSmall.fixed(),
        bodyLarge = t.bodyLarge.fixed(), bodyMedium = t.bodyMedium.fixed(), bodySmall = t.bodySmall.fixed(),
        labelLarge = t.labelLarge.fixed(), labelMedium = t.labelMedium.fixed(), labelSmall = t.labelSmall.fixed(),
    )
}

@Composable
fun MemoTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = typography, content = content)
}

/** 초록 점과 함께 보여주는 저장 상태. */
@Composable
fun SaveStatus(saved: Boolean, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(8.dp).background(if (saved) AccentDark else Line, CircleShape))
        Text(if (saved) "저장됨" else "저장 중…", color = Muted, fontSize = 12.sp)
    }
}

/** 오늘이면 시각, 아니면 날짜. */
fun formatWhen(millis: Long): String {
    val then = Calendar.getInstance().apply { timeInMillis = millis }
    val now = Calendar.getInstance()
    val sameDay = then.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
        then.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR)
    val pattern = when {
        sameDay -> "a h:mm"
        then.get(Calendar.YEAR) == now.get(Calendar.YEAR) -> "M월 d일"
        else -> "yyyy년 M월 d일"
    }
    return SimpleDateFormat(pattern, Locale.KOREAN).format(Date(millis))
}
