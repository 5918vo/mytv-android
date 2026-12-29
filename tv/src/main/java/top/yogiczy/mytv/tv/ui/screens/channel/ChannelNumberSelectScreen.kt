package top.yogiczy.mytv.tv.ui.screens.channel

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.flow.debounce
import top.yogiczy.mytv.tv.ui.rememberChildPadding
import top.yogiczy.mytv.tv.ui.screens.channel.components.ChannelNumber
import top.yogiczy.mytv.tv.ui.theme.MyTVTheme
import top.yogiczy.mytv.tv.ui.utils.liquidGlassSurface

@Composable
fun ChannelNumberSelectScreen(
    modifier: Modifier = Modifier,
    channelNumberProvider: () -> String = { "" },
) {
    val number = channelNumberProvider()
    if (number.isEmpty()) return

    val childPadding = rememberChildPadding()
    val pillShape = remember { RoundedCornerShape(18.dp) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(top = childPadding.top, end = childPadding.end),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .liquidGlassSurface(shape = pillShape, selected = true, borderWidth = 1.dp)
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            ChannelNumber(
                channelNumberProvider = { number },
            )
        }
    }
}

@Preview(device = "id:Android TV (720p)")
@Composable
private fun ChannelNumberSelectScreenPreview() {
    MyTVTheme {
        ChannelNumberSelectScreen(
            channelNumberProvider = { "01" },
        )
    }
}

@Stable
class ChannelNumberSelectState(
    initialChannelNumber: String = "",
    private val onConfirm: (String) -> Unit = {},
) {
    private var _channelNumber by mutableStateOf(initialChannelNumber)
    val channelNumber get() = _channelNumber

    fun input(no: Int) {
        _channelNumber += no.toString()
        channel.trySend(_channelNumber)
    }

    private val channel = Channel<String>(Channel.CONFLATED)

    @OptIn(FlowPreview::class)
    suspend fun observe() {
        channel.consumeAsFlow().debounce { (4 - it.length) * 1000L }.collect {
            onConfirm(it)
            _channelNumber = ""
        }
    }
}

@Composable
fun rememberChannelNumberSelectState(
    initialChannelNumber: String = "",
    onConfirm: (String) -> Unit = {},
) = remember {
    ChannelNumberSelectState(initialChannelNumber, onConfirm)
}.also { LaunchedEffect(it) { it.observe() } }
