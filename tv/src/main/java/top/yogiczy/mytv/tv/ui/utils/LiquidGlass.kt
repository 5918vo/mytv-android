package top.yogiczy.mytv.tv.ui.utils

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 零开销「拟态液态玻璃」样式（全 Android 版本兼容，适合 TV SurfaceView 叠加层）。
 * 所有渐变 Brush 和常用 BorderStroke 均已静态缓存，避免遥控器高频导航时重复分配对象。
 */
object LiquidGlass {
    private val borderFocused: Brush = Brush.linearGradient(
        0.0f to Color.White.copy(alpha = 0.98f),
        0.5f to Color.White.copy(alpha = 0.72f),
        1.0f to Color.White.copy(alpha = 0.92f),
    )

    private val borderSelected: Brush = Brush.linearGradient(
        0.0f to Color.White.copy(alpha = 0.72f),
        0.45f to Color.White.copy(alpha = 0.24f),
        1.0f to Color.White.copy(alpha = 0.42f),
    )

    private val borderDefault: Brush = Brush.linearGradient(
        0.0f to Color.White.copy(alpha = 0.42f),
        0.45f to Color.White.copy(alpha = 0.10f),
        1.0f to Color.White.copy(alpha = 0.22f),
    )

    private val fillSelected: Brush = Brush.linearGradient(
        0.0f to Color.White.copy(alpha = 0.34f),
        0.55f to Color.White.copy(alpha = 0.18f),
        1.0f to Color.Black.copy(alpha = 0.24f),
    )

    private val fillDefault: Brush = Brush.linearGradient(
        0.0f to Color.White.copy(alpha = 0.14f),
        0.35f to Color.Black.copy(alpha = 0.38f),
        1.0f to Color.Black.copy(alpha = 0.54f),
    )

    private val strokeFocused15 = BorderStroke(1.5.dp, borderFocused)
    private val strokeSelected1 = BorderStroke(1.dp, borderSelected)
    private val strokeDefault1 = BorderStroke(1.dp, borderDefault)

    fun borderBrush(
        focused: Boolean = false,
        selected: Boolean = false,
    ): Brush = when {
        focused -> borderFocused
        selected -> borderSelected
        else -> borderDefault
    }

    fun fillBrush(
        selected: Boolean = false,
    ): Brush = if (selected) fillSelected else fillDefault

    fun borderStroke(
        width: Dp = 1.dp,
        focused: Boolean = false,
        selected: Boolean = false,
    ): BorderStroke = when {
        focused && width == 1.5.dp -> strokeFocused15
        selected && width == 1.dp -> strokeSelected1
        !focused && !selected && width == 1.dp -> strokeDefault1
        else -> BorderStroke(width, borderBrush(focused = focused, selected = selected))
    }
}

fun Modifier.liquidGlassSurface(
    shape: Shape,
    selected: Boolean = false,
    focused: Boolean = false,
    borderWidth: Dp = 1.dp,
): Modifier = this
    .clip(shape)
    .background(brush = LiquidGlass.fillBrush(selected = selected), shape = shape)
    .let { mod ->
        if (borderWidth > 0.dp) {
            mod.border(
                border = LiquidGlass.borderStroke(
                    width = borderWidth,
                    focused = focused,
                    selected = selected,
                ),
                shape = shape,
            )
        } else {
            mod
        }
    }
