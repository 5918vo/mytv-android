package top.yogiczy.mytv.tv.ui.screens.datetime

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import kotlinx.coroutines.delay
import top.yogiczy.mytv.core.data.utils.Constants
import top.yogiczy.mytv.tv.ui.rememberChildPadding
import top.yogiczy.mytv.tv.ui.utils.Configs
import top.yogiczy.mytv.tv.ui.utils.liquidGlassSurface
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun DatetimeScreen(
    modifier: Modifier = Modifier,
    showModeProvider: () -> Configs.UiTimeShowMode = { Configs.UiTimeShowMode.HIDDEN },
) {
    val childPadding = rememberChildPadding()
    val pillShape = remember { RoundedCornerShape(50) }

    var timeText by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val shortFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
        val longFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

        while (true) {
            val timestamp = System.currentTimeMillis()
            val mode = showModeProvider()

            visible = when (mode) {
                Configs.UiTimeShowMode.HIDDEN -> false
                Configs.UiTimeShowMode.ALWAYS -> true

                Configs.UiTimeShowMode.EVERY_HOUR -> {
                    timestamp % 3600000 <= (Constants.UI_TIME_SCREEN_SHOW_DURATION + 1000) ||
                        timestamp % 3600000 >= 3600000 - Constants.UI_TIME_SCREEN_SHOW_DURATION
                }

                Configs.UiTimeShowMode.HALF_HOUR -> {
                    timestamp % 1800000 <= (Constants.UI_TIME_SCREEN_SHOW_DURATION + 1000) ||
                        timestamp % 1800000 >= 1800000 - Constants.UI_TIME_SCREEN_SHOW_DURATION
                }
            }

            if (visible) {
                timeText = when (mode) {
                    Configs.UiTimeShowMode.ALWAYS -> shortFormat
                    else -> longFormat
                }.format(timestamp)
            }

            delay(1000)
        }
    }

    if (visible && timeText.isNotEmpty()) {
        Box(modifier = modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = childPadding.top, end = childPadding.end)
                    .liquidGlassSurface(shape = pillShape, borderWidth = 1.dp)
                    .padding(horizontal = 14.dp, vertical = 5.dp),
            ) {
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                )
            }
        }
    }
}
