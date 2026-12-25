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
 * 通过左上角微弱高光 + 半透明深色渐变底 + 镜面渐变细边框模拟玻璃厚度与反光。
 */
object LiquidGlass {
    fun borderBrush(
        focused: Boolean = false,
        selected: Boolean = false,
    ): Brush = when {
        focused -> Brush.linearGradient(
            0.0f to Color.White.copy(alpha = 0.98f),
            0.5f to Color.White.copy(alpha = 0.72f),
            1.0f to Color.White.copy(alpha = 0.92f),
        )

        selected -> Brush.linearGradient(
            0.0f to Color.White.copy(alpha = 0.72f),
            0.45f to Color.White.copy(alpha = 0.24f),
            1.0f to Color.White.copy(alpha = 0.42f),
        )

        else -> Brush.linearGradient(
            0.0f to Color.White.copy(alpha = 0.42f),
            0.45f to Color.White.copy(alpha = 0.10f),
            1.0f to Color.White.copy(alpha = 0.22f),
        )
    }

    fun fillBrush(
        selected: Boolean = false,
    ): Brush = if (selected) {
        Brush.linearGradient(
            0.0f to Color.White.copy(alpha = 0.34f),
            0.55f to Color.White.copy(alpha = 0.18f),
            1.0f to Color.Black.copy(alpha = 0.24f),
        )
    } else {
        Brush.linearGradient(
            0.0f to Color.White.copy(alpha = 0.14f),
            0.35f to Color.Black.copy(alpha = 0.38f),
            1.0f to Color.Black.copy(alpha = 0.54f),
        )
    }

    fun borderStroke(
        width: Dp = 1.dp,
        focused: Boolean = false,
        selected: Boolean = false,
    ): BorderStroke = BorderStroke(width, borderBrush(focused = focused, selected = selected))
}

fun Modifier.liquidGlassSurface(
    shape: Shape,
    selected: Boolean = false,
    focused: Boolean = false,
    borderWidth: Dp = 1.dp,
): Modifier = this
    .clip(shape)
    .background(brush = LiquidGlass.fillBrush(selected = selected), shape = shape)
    .border(
        border = LiquidGlass.borderStroke(width = borderWidth, focused = focused, selected = selected),
        shape = shape,
    )
