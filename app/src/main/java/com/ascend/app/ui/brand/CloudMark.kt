package com.ascend.app.ui.brand

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.toPath
import com.ascend.app.ui.theme.LocalReduceMotion
import com.ascend.app.ui.theme.Motion

/**
 * Kumo's brand mark: "kumo" is Japanese for cloud. A round cookie shape that morphs into the full
 * puffy cloud as [progress] goes 0 → 1 (focus sessions, onboarding), or stays a cloud at rest.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CloudMark(
    modifier: Modifier = Modifier,
    progress: Float = 1f,
    color: Color = MaterialTheme.colorScheme.primary,
    description: String? = null,
) {
    val reduce = LocalReduceMotion.current
    val shown by animateFloatAsState(progress.coerceIn(0f, 1f), Motion.gentle(reduce), label = "cloud")
    val morph = remember { Morph(MaterialShapes.Cookie9Sided, MaterialShapes.Puffy) }
    val path = remember { Path() }
    val matrix = remember { Matrix() }
    Canvas(modifier.then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier)) {
        path.rewind()
        morph.toPath(shown).asComposePath().let { path.addPath(it) }
        // Shapes are normalized to a 0..1 box; scale to the canvas and keep the aspect square.
        val side = minOf(size.width, size.height)
        matrix.reset()
        matrix.translate((size.width - side) / 2f, (size.height - side) / 2f)
        matrix.scale(side, side)
        path.transform(matrix)
        drawPath(path, color)
    }
}

/** One-shot celebratory burst shape, scaled by [scale] (0..1+). */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BurstMark(modifier: Modifier, scale: Float, color: Color) {
    val path = remember { MaterialShapes.SoftBurst.toPath().asComposePath() }
    val matrix = remember { Matrix() }
    val drawn = remember { Path() }
    Canvas(modifier) {
        val side = minOf(size.width, size.height) * scale.coerceAtLeast(0f)
        drawn.rewind(); drawn.addPath(path)
        matrix.reset()
        matrix.translate((size.width - side) / 2f, (size.height - side) / 2f)
        matrix.scale(side, side)
        drawn.transform(matrix)
        drawPath(drawn, color)
    }
}
