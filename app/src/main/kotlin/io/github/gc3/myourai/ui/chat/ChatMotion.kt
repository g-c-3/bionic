package io.github.gc3.myourai.ui.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.gc3.myourai.R
import io.github.gc3.myourai.ui.design.Motion
import io.github.gc3.myourai.ui.design.Spacing
import kotlinx.coroutines.launch

/**
 * Glides to a new message. A growing answer is followed only until its first line reaches the top, so it can be read
 * from the start, and not at all once the user has dragged the list.
 */
@Composable
internal fun FollowChat(list: LazyListState, count: Int, keyboard: Int) {
    var shown by remember { mutableIntStateOf(0) }
    LaunchedEffect(count, keyboard) {
        if (count == 0) return@LaunchedEffect
        val arrived = shown != 0 && count != shown
        shown = count
        var dragged = false
        launch { list.interactionSource.interactions.collect { if (it is DragInteraction.Start) dragged = true } }
        // A new message is glided to. Opening the screen or the keyboard goes straight to the end.
        if (arrived) list.animateScrollToItem(count - 1) else list.scrollToItem(count - 1, Int.MAX_VALUE)
        snapshotFlow {
            val info = list.layoutInfo
            info.visibleItemsInfo.lastOrNull { it.index == count - 1 }
                ?.let { minOf(it.offset + it.size - info.viewportEndOffset, it.offset - info.viewportStartOffset) } ?: 0
        }.collect { hidden -> if (hidden > 0 && !dragged) list.dispatchRawDelta(hidden.toFloat()) }
    }
}

/** Three dots that take turns while an answer is on its way. */
@Composable
internal fun Thinking(modifier: Modifier = Modifier) {
    val label = stringResource(R.string.chat_thinking)
    val dots = rememberInfiniteTransition(label)
    Row(
        modifier.semantics { contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(Spacing.small),
    ) {
        repeat(3) { i ->
            val alpha by dots.animateFloat(
                0.25f,
                1f,
                infiniteRepeatable(tween(Motion.dot), RepeatMode.Reverse, StartOffset(i * Motion.dotGap)),
                label,
            )
            val colour = LocalContentColor.current
            Box(Modifier.size(Spacing.small).graphicsLayer { this.alpha = alpha }.background(colour, CircleShape))
        }
    }
}

/** Shown while there is more below. */
@Composable
internal fun Newest(list: LazyListState, count: Int, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    AnimatedVisibility(list.canScrollForward, modifier, fadeIn() + scaleIn(), fadeOut() + scaleOut()) {
        FilledTonalButton(onClick = { scope.launch { list.animateScrollToItem(count - 1, Int.MAX_VALUE) } }) {
            Text(stringResource(R.string.chat_newest))
        }
    }
}
