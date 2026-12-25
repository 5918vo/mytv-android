package top.yogiczy.mytv.tv.ui.screens.quickop.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import top.yogiczy.mytv.tv.ui.theme.MyTVTheme
import top.yogiczy.mytv.tv.ui.utils.LiquidGlass
import top.yogiczy.mytv.tv.ui.utils.handleKeyEvents

@Composable
fun QuickOpBtn(
    modifier: Modifier = Modifier,
    title: @Composable RowScope.() -> Unit,
    icon: ImageVector? = null,
    onSelect: () -> Unit = {},
    onLongSelect: () -> Unit = {},
) {
    Button(
        modifier = modifier
            .handleKeyEvents(
                onSelect = onSelect,
                onLongSelect = onLongSelect,
            ),
        onClick = {},
        shape = ButtonDefaults.shape(shape = RoundedCornerShape(14.dp)),
        colors = ButtonDefaults.colors(
            containerColor = Color.Black.copy(alpha = 0.42f),
            contentColor = Color.White,
            focusedContainerColor = Color.White.copy(alpha = 0.94f),
            focusedContentColor = Color.Black,
        ),
        scale = ButtonDefaults.scale(focusedScale = 1.06f),
        border = ButtonDefaults.border(
            border = Border(LiquidGlass.borderStroke(width = 1.dp)),
            focusedBorder = Border(LiquidGlass.borderStroke(width = 1.5.dp, focused = true)),
        ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
            title()
        }
    }
}

@Preview
@Composable
private fun QuickOpBtnPreview() {
    MyTVTheme {
        QuickOpBtn(title = { Text("Button") })
    }
}
