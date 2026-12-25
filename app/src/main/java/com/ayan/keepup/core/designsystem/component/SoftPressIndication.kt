package com.ayan.keepup.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import kotlinx.coroutines.launch

/**
 * Press feedback used instead of Material's grey ripple: while a finger is down,
 * the element is gently shaded with [color]. Because it's drawn after `clip(shape)`
 * in our modifiers, the shade follows the pill/circle shape.
 *
 * StoicTheme installs the dark-UI version (a light shade) as the app-wide default
 * (LocalIndication), so every `clickable` uses it automatically. Things drawn on sage or
 * on the pale card pass [OnLight] explicitly.
 */
data class SoftPressIndication(val color: Color = Color.Black, val pressedAlpha: Float = 0.07f) :
    IndicationNodeFactory {

    override fun create(interactionSource: InteractionSource): DelegatableNode =
        SoftPressNode(interactionSource, color, pressedAlpha)

    companion object {
        val OnLight = SoftPressIndication(Color.Black, 0.07f)
        val OnDark = SoftPressIndication(Color.White, 0.10f)
    }
}

private class SoftPressNode(
    private val interactionSource: InteractionSource,
    private val color: Color,
    private val pressedAlpha: Float,
) : Modifier.Node(), DrawModifierNode {

    private val alpha = Animatable(0f)

    override fun onAttach() {
        coroutineScope.launch {
            var pressesInProgress = 0
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> pressesInProgress++
                    is PressInteraction.Release, is PressInteraction.Cancel -> pressesInProgress--
                    else -> return@collect
                }
                val target = if (pressesInProgress > 0) pressedAlpha else 0f
                // Fade in quickly, fade out a little slower so short taps are still visible.
                launch { alpha.animateTo(target, tween(if (target > 0f) 60 else 180)) }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        // Reading alpha.value here makes Compose redraw this node as the animation runs.
        val a = alpha.value
        if (a > 0f) drawRect(color.copy(alpha = a))
    }
}
