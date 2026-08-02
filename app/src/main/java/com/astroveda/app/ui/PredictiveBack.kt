package com.astroveda.app.ui

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.coroutines.cancellation.CancellationException

/**
 * Wraps a "forward" screen (an overlay, a detail) so the Android predictive-back
 * gesture visually peels it away as the user swipes — the screen scales down,
 * shifts from the swipe edge, and rounds its corners, tracking the finger. On
 * commit it invokes [onBack]; on cancel it springs back to rest.
 *
 * Falls back to a plain back action (instant [onBack]) where predictive back is
 * unavailable — the flow simply completes without intermediate progress.
 */
@Composable
fun PredictiveBackContainer(
    enabled: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val progress = remember { Animatable(0f) }
    var fromLeftEdge by remember { mutableStateOf(true) }

    PredictiveBackHandler(enabled = enabled) { events ->
        try {
            events.collect { event ->
                fromLeftEdge = event.swipeEdge == BackEventCompat.EDGE_LEFT
                progress.snapTo(event.progress)
            }
            // Gesture committed — pop, then reset for the next time this shows.
            onBack()
            progress.snapTo(0f)
        } catch (_: CancellationException) {
            // Gesture cancelled — settle back to rest.
            progress.animateTo(0f)
        }
    }

    val p = progress.value
    Box(
        modifier = modifier.graphicsLayer {
            val scale = 1f - 0.10f * p
            scaleX = scale
            scaleY = scale
            translationX = (if (fromLeftEdge) 1f else -1f) * p * 32.dp.toPx()
            alpha = 1f - 0.15f * p
            shape = RoundedCornerShape(28.dp.toPx() * p)
            clip = p > 0f
        },
    ) { content() }
}
