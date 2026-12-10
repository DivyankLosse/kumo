package com.ascend.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import com.ascend.app.ui.theme.LocalReduceMotion

/**
 * Digits roll to their new value (like iOS numericText): up when the number grows, down when it shrinks.
 * Critically damped spring, ~0.35s response. Reduced motion swaps instantly.
 */
@Composable
fun RollingText(text: String, value: Long, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    val reduce = LocalReduceMotion.current
    var previous by androidx.compose.runtime.remember { androidx.compose.runtime.mutableLongStateOf(value) }
    val up = value >= previous
    androidx.compose.runtime.SideEffect { previous = value }
    // One spoken value for TalkBack. Only the number rolls, keyed from its right end, so "₹999" -> "₹1,000"
    // rolls just the digits that changed while the "₹" prefix and " left" suffix stay put.
    val first = text.indexOfFirst { it.isDigit() }
    val last = text.indexOfLast { it.isDigit() }
    val prefix = if (first < 0) text else text.substring(0, first)
    val number = if (first < 0) "" else text.substring(first, last + 1)
    val suffix = if (first < 0) "" else text.substring(last + 1)
    Row(modifier.clearAndSetSemantics { contentDescription = text }) {
        if (prefix.isNotEmpty()) Text(prefix, style = style, color = color, maxLines = 1)
        number.forEachIndexed { i, ch ->
            key(number.length - i) {
                AnimatedContent(
                    targetState = ch,
                    transitionSpec = {
                        if (reduce) fadeIn(spring(stiffness = 10_000f)) togetherWith fadeOut(spring(stiffness = 10_000f))
                        else {
                            val dir = if (up) 1 else -1
                            (slideInVertically(spring(dampingRatio = 1f, stiffness = 320f)) { h -> dir * h } + fadeIn()) togetherWith
                                (slideOutVertically(spring(dampingRatio = 1f, stiffness = 320f)) { h -> -dir * h } + fadeOut())
                        }
                    },
                    label = "digit",
                ) { c -> Text(c.toString(), style = style, color = color, maxLines = 1) }
            }
        }
        if (suffix.isNotEmpty()) Text(suffix, style = style, color = color, maxLines = 1)
    }
}
