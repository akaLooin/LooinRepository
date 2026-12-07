package com.looin.memo.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer

/*
 * 움직임 모음. 삼성 노트처럼 짧고 부드럽게: 누르면 살짝 눌리고, 놓으면 탄력 있게 돌아온다.
 */

/** 눌린 동안 살짝 작아진다. [interaction]은 같은 요소의 clickable/Surface에 넘긴 것과 같아야 한다. */
fun Modifier.pressScale(interaction: InteractionSource, pressed: Float = 0.96f): Modifier = composed {
    val isPressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressed else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "press",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** 화면 전환 시간(ms). */
const val SCREEN_IN_MS = 260
const val SCREEN_OUT_MS = 180

/** 처음 그려질 때 [fresh]이면 위에서부터 펼쳐지며 나타난다. 이미 있던 것은 그대로 보인다. */
@Composable
fun AppearOnInsert(fresh: Boolean, content: @Composable () -> Unit) {
    val state = remember { MutableTransitionState(!fresh).apply { targetState = true } }
    AnimatedVisibility(
        visibleState = state,
        enter = expandVertically(tween(SCREEN_IN_MS)) + fadeIn(tween(SCREEN_IN_MS)),
    ) { content() }
}
