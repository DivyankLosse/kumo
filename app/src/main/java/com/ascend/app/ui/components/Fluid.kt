package com.ascend.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.rectangle
import androidx.graphics.shapes.toPath
import com.ascend.app.ui.theme.LocalReduceMotion

/**
 * Shrinks the element while pressed, the way iOS rows and buttons respond on touch-down.
 * Critically damped both ways: ~0.1s response going in, ~0.3s coming back (stiffness = (2π/response)²).
 */
@Composable
fun Modifier.pressScale(source: InteractionSource, pressed: Float = 0.97f): Modifier {
    val reduce = LocalReduceMotion.current
    val isPressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (isPressed && !reduce) pressed else 1f,
        spring(dampingRatio = 1f, stiffness = if (isPressed) 3000f else 450f),
        label = "pressScale",
    )
    return graphicsLayer { scaleX = scale; scaleY = scale }
}

/** Continuous ("squircle") corners: the curve eases into the straight edge instead of meeting it at a tangent break. */
class SquircleShape(private val radius: Dp, private val smoothing: Float = 0.6f) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = with(density) { radius.toPx() }.coerceAtMost(size.minDimension / 2)
        val polygon = RoundedPolygon.rectangle(
            width = size.width, height = size.height,
            rounding = CornerRounding(r, smoothing),
            centerX = size.width / 2, centerY = size.height / 2,
        )
        return Outline.Generic(polygon.toPath().asComposePath())
    }
}
