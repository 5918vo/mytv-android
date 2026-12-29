package top.yogiczy.mytv.tv.ui.screens.channelurl.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Icon
import androidx.tv.material3.ListItem
import androidx.tv.material3.ListItemDefaults
import androidx.tv.material3.Text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import top.yogiczy.mytv.core.data.utils.ChannelUtil
import top.yogiczy.mytv.core.util.utils.isIPv6
import top.yogiczy.mytv.tv.ui.material.Tag
import top.yogiczy.mytv.tv.ui.material.TagDefaults
import top.yogiczy.mytv.tv.ui.theme.MyTVTheme
import top.yogiczy.mytv.tv.ui.utils.LiquidGlass
import top.yogiczy.mytv.tv.ui.utils.focusOnLaunchedSaveable
import top.yogiczy.mytv.tv.ui.utils.handleKeyEvents
import top.yogiczy.mytv.tv.ui.utils.ifElse
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.system.measureTimeMillis

private val probeHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(3, TimeUnit.SECONDS)
        .build()
}

@Composable
fun ChannelUrlItem(
    modifier: Modifier = Modifier,
    urlProvider: () -> String = { "" },
    urlIdxProvider: () -> Int = { 0 },
    isSelectedProvider: () -> Boolean = { false },
    onSelected: () -> Unit = {},
) {
    val url = urlProvider()
    val urlIdx = urlIdxProvider()
    val isSelected = isSelectedProvider()
    val urlDelay = rememberUrlDelay(url)
    var isFocused by remember { mutableStateOf(false) }
    val shape = remember { RoundedCornerShape(14.dp) }

    val tagColors = if (isFocused) {
        TagDefaults.colors(
            containerColor = Color.Black.copy(alpha = 0.12f),
            contentColor = Color.Black.copy(alpha = 0.85f),
        )
    } else {
        TagDefaults.colors(
            containerColor = Color.White.copy(alpha = 0.16f),
            contentColor = Color.White.copy(alpha = 0.92f),
        )
    }

    val delayTagColors = when {
        urlDelay <= 0L -> tagColors
        urlDelay < 350L -> if (isFocused) {
            TagDefaults.colors(containerColor = Color(0x2816A34A), contentColor = Color(0xFF15803D))
        } else {
            TagDefaults.colors(containerColor = Color(0x3322C55E), contentColor = Color(0xFF86EFAC))
        }
        urlDelay < 900L -> if (isFocused) {
            TagDefaults.colors(containerColor = Color(0x28D97706), contentColor = Color(0xFFB45309))
        } else {
            TagDefaults.colors(containerColor = Color(0x33F59E0B), contentColor = Color(0xFFFDE68A))
        }
        else -> if (isFocused) {
            TagDefaults.colors(containerColor = Color(0x28DC2626), contentColor = Color(0xFFB91C1C))
        } else {
            TagDefaults.colors(containerColor = Color(0x33EF4444), contentColor = Color(0xFFFCA5A5))
        }
    }

    ListItem(
        modifier = modifier
            .ifElse(isSelected, Modifier.focusOnLaunchedSaveable())
            .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
            .handleKeyEvents(onSelect = onSelected),
        selected = isSelected,
        onClick = {},
        shape = ListItemDefaults.shape(shape = shape),
        colors = ListItemDefaults.colors(
            containerColor = Color.White.copy(alpha = 0.08f),
            contentColor = Color.White,
            selectedContainerColor = Color.White.copy(alpha = 0.16f),
            selectedContentColor = Color.White,
            focusedContainerColor = Color.White.copy(alpha = 0.94f),
            focusedContentColor = Color.Black,
            focusedSelectedContainerColor = Color.White.copy(alpha = 0.94f),
            focusedSelectedContentColor = Color.Black,
        ),
        scale = ListItemDefaults.scale(focusedScale = 1.03f),
        border = ListItemDefaults.border(
            border = Border(LiquidGlass.borderStroke(width = 1.dp, selected = isSelected)),
            selectedBorder = Border(LiquidGlass.borderStroke(width = 1.dp, selected = true)),
            focusedBorder = Border(LiquidGlass.borderStroke(width = 1.5.dp, focused = true)),
            focusedSelectedBorder = Border(LiquidGlass.borderStroke(width = 1.5.dp, focused = true)),
        ),
        headlineContent = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "线路 ${urlIdx + 1}",
                    fontWeight = if (isSelected || isFocused) FontWeight.SemiBold else FontWeight.Medium,
                )

                if (ChannelUtil.isHybridWebViewUrl(url)) {
                    Tag("混合", colors = tagColors)
                    Tag(ChannelUtil.getHybridWebViewUrlProvider(url), colors = tagColors)
                } else {
                    if (ChannelUtil.urlSupportPlayback(url)) Tag("回放", colors = tagColors)
                    Tag(if (url.isIPv6()) "IPv6" else "IPv4", colors = tagColors)
                    if (urlDelay > 0L) Tag("${urlDelay}ms", colors = delayTagColors)
                }
            }
        },
        supportingContent = {
            Text(
                text = url,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (isFocused) Color.Black.copy(alpha = 0.62f) else Color.White.copy(alpha = 0.62f),
            )
        },
        trailingContent = {
            Icon(
                imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = when {
                    isSelected && isFocused -> Color(0xFF0284C7)
                    isSelected -> Color(0xFF38BDF8)
                    isFocused -> Color.Black.copy(alpha = 0.45f)
                    else -> Color.White.copy(alpha = 0.35f)
                },
            )
        },
    )
}

@Composable
private fun rememberUrlDelay(url: String): Long {
    var elapsedTime by remember(url) { mutableLongStateOf(0) }
    var hasError by remember(url) { mutableStateOf(false) }

    LaunchedEffect(url) {
        if (url.isBlank() || ChannelUtil.isHybridWebViewUrl(url)) return@LaunchedEffect
        try {
            withContext(Dispatchers.IO) {
                val request = Request.Builder().url(url).build()

                elapsedTime = measureTimeMillis {
                    try {
                        probeHttpClient.newCall(request).execute().use { response ->
                            if (!response.isSuccessful) throw IOException("Unexpected code $response")
                        }
                    } catch (_: IOException) {
                        hasError = true
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    return if (hasError) 0 else elapsedTime
}

@Preview
@Composable
private fun ChannelUrlItemPreview() {
    MyTVTheme {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ChannelUrlItem(
                urlProvider = { "http://dbiptv.sn.chinamobile.com/PLTV/88888890/224/3221226231/index.m3u8" },
                urlIdxProvider = { 0 },
                isSelectedProvider = { true },
            )

            ChannelUrlItem(
                urlProvider = { "http://[2409:8087:5e01:34::20]:6610/ZTE_CMS/00000001000000060000000000000131/index.m3u8?IAS" },
                urlIdxProvider = { 1 },
            )
        }
    }
}
