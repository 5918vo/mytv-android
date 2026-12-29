package top.yogiczy.mytv.tv.ui.screens.epg.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.DenseListItem
import androidx.tv.material3.ListItemDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import top.yogiczy.mytv.tv.ui.theme.MyTVTheme
import top.yogiczy.mytv.tv.ui.utils.LiquidGlass
import top.yogiczy.mytv.tv.ui.utils.handleKeyEvents
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun EpgDayItem(
    modifier: Modifier = Modifier,
    dayProvider: () -> String = { "" }, // 格式：E MM-dd
    isSelectedProvider: () -> Boolean = { false },
    onDaySelected: () -> Unit = {},
) {
    val day = dayProvider()
    val isSelected = isSelectedProvider()
    val itemShape = remember { RoundedCornerShape(14.dp) }

    val dateFormat = remember { SimpleDateFormat("E MM-dd", Locale.getDefault()) }
    val today = remember { dateFormat.format(System.currentTimeMillis()) }
    val tomorrow = remember {
        dateFormat.format(System.currentTimeMillis() + 24 * 3600 * 1000)
    }
    val dayAfterTomorrow = remember {
        dateFormat.format(System.currentTimeMillis() + 48 * 3600 * 1000)
    }

    DenseListItem(
        modifier = modifier
            .handleKeyEvents(onSelect = onDaySelected),
        shape = ListItemDefaults.shape(shape = itemShape),
        colors = ListItemDefaults.colors(
            containerColor = Color.White.copy(alpha = 0.06f),
            contentColor = Color.White.copy(alpha = 0.80f),
            selectedContainerColor = Color.White.copy(alpha = 0.16f),
            selectedContentColor = Color.White,
            focusedContainerColor = Color.White.copy(alpha = 0.94f),
            focusedContentColor = Color.Black,
            focusedSelectedContainerColor = Color.White.copy(alpha = 0.94f),
            focusedSelectedContentColor = Color.Black,
        ),
        border = ListItemDefaults.border(
            border = Border(
                border = LiquidGlass.borderStroke(width = 1.dp, selected = isSelected),
                shape = itemShape,
            ),
            selectedBorder = Border(
                border = LiquidGlass.borderStroke(width = 1.dp, selected = true),
                shape = itemShape,
            ),
            focusedBorder = Border(
                border = LiquidGlass.borderStroke(width = 1.5.dp, focused = true),
                shape = itemShape,
            ),
            focusedSelectedBorder = Border(
                border = LiquidGlass.borderStroke(width = 1.5.dp, focused = true),
                shape = itemShape,
            ),
        ),
        selected = isSelected,
        onClick = {},
        headlineContent = {
            val lines = day.trim().split(" ").filter { it.isNotBlank() }
            val primaryLabel = when (day) {
                today -> "今天"
                tomorrow -> "明天"
                dayAfterTomorrow -> "后天"
                else -> lines.getOrNull(0).orEmpty()
            }
            val secondaryLabel = lines.getOrNull(1).orEmpty()

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = primaryLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
                if (secondaryLabel.isNotBlank()) {
                    Text(
                        text = secondaryLabel,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        },
    )
}

@Preview
@Composable
private fun EpgDayItemPreview() {
    MyTVTheme {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            EpgDayItem(
                dayProvider = { "周一 07-09" },
            )

            EpgDayItem(
                dayProvider = { "周一 07-09" },
                isSelectedProvider = { true },
            )
        }
    }
}