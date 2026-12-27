package com.notrch.app.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterIsInstance

@Composable
fun Modifier.pressBounce(source: InteractionSource, pressedScale: Float = 0.79f): Modifier {
    val scale = remember(source) { Animatable(1f) }
    LaunchedEffect(source, pressedScale) {
        source.interactions.filterIsInstance<PressInteraction>().collectLatest { event ->
            when (event) {
                is PressInteraction.Press -> scale.animateTo(pressedScale, tween(60))
                is PressInteraction.Release -> {
                    // Scrollable containers can deliver press and release in the same frame.
                    if (scale.value > pressedScale + 0.01f) {
                        scale.animateTo(pressedScale, tween(40))
                    }
                    scale.animateTo(1f, spring(dampingRatio = 0.32f, stiffness = 780f))
                }
                is PressInteraction.Cancel -> scale.animateTo(1f, tween(90))
            }
        }
    }
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}
