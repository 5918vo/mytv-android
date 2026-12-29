package top.yogiczy.mytv.tv.ui.screens.quickop.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import kotlinx.coroutines.flow.distinctUntilChanged
import top.yogiczy.mytv.tv.ui.rememberChildPadding
import top.yogiczy.mytv.tv.ui.theme.MyTVTheme
import top.yogiczy.mytv.tv.ui.utils.focusOnLaunched

@Composable
fun QuickOpBtnList(
    modifier: Modifier = Modifier,
    isFavoriteProvider: () -> Boolean = { false },
    channelFavoriteEnabledProvider: () -> Boolean = { true },
    showMetadataProvider: () -> Boolean = { false },
    forceAudioSoftDecodeProvider: () -> Boolean = { false },
    onShowEpg: () -> Unit = {},
    onShowVod: () -> Unit = {},
    onToggleFavorite: () -> Unit = {},
    onReloadChannel: () -> Unit = {},
    onShowChannelUrl: () -> Unit = {},
    onShowVideoPlayerController: () -> Unit = {},
    onShowVideoPlayerDisplayMode: () -> Unit = {},
    onToggleMetadata: () -> Unit = {},
    onToggleForceAudioSoftDecode: () -> Unit = {},
    onShowMoreSettings: () -> Unit = {},
    onClearCache: () -> Unit = {},
    onUserAction: () -> Unit = {},
) {
    val childPadding = rememberChildPadding()
    val listState = rememberLazyListState()
    val isFavorite = isFavoriteProvider()
    val showMetadata = showMetadataProvider()
    val forceAudioSoftDecode = forceAudioSoftDecodeProvider()

    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { _ -> onUserAction() }
    }

    val canScrollForward by remember(listState) {
        derivedStateOf { listState.canScrollForward }
    }

    Box(modifier = modifier.fillMaxWidth()) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            state = listState,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(start = childPadding.start, end = childPadding.end + 24.dp),
        ) {
        item {
            QuickOpBtn(
                modifier = Modifier.focusOnLaunched(),
                icon = Icons.Default.EventNote,
                title = { Text("节目单") },
                onSelect = onShowEpg,
            )
        }

        item {
            QuickOpBtn(
                icon = Icons.Default.Movie,
                highlighted = true,
                title = { Text("点播", fontWeight = FontWeight.SemiBold) },
                onSelect = onShowVod,
            )
        }

        if (channelFavoriteEnabledProvider()) {
            item {
                QuickOpBtn(
                    icon = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                    highlighted = isFavorite,
                    iconTint = if (isFavorite) Color(0xFFFBBF24) else null,
                    title = { Text(if (isFavorite) "已收藏" else "收藏") },
                    onSelect = {
                        onToggleFavorite()
                        onUserAction()
                    },
                )
            }
        }

        item {
            QuickOpBtn(
                icon = Icons.Default.SwapHoriz,
                title = { Text("多线路") },
                onSelect = onShowChannelUrl,
            )
        }

        item {
            QuickOpBtn(
                icon = Icons.Default.Refresh,
                title = { Text("刷新线路") },
                onSelect = onReloadChannel,
            )
        }

        item {
            QuickOpBtn(
                icon = Icons.Default.AspectRatio,
                title = { Text("显示模式") },
                onSelect = onShowVideoPlayerDisplayMode,
            )
        }

        item {
            QuickOpBtn(
                icon = Icons.Default.Tune,
                title = { Text("播放控制") },
                onSelect = onShowVideoPlayerController,
            )
        }

        item {
            QuickOpBtn(
                icon = Icons.Default.Info,
                highlighted = showMetadata,
                title = { Text(if (showMetadata) "视频信息 · 开" else "视频信息") },
                onSelect = {
                    onToggleMetadata()
                    onUserAction()
                },
            )
        }

        item {
            QuickOpBtn(
                icon = Icons.Default.GraphicEq,
                highlighted = forceAudioSoftDecode,
                title = { Text(if (forceAudioSoftDecode) "音频软解 · 开" else "音频软解") },
                onSelect = {
                    onToggleForceAudioSoftDecode()
                    onUserAction()
                },
            )
        }

        item {
            QuickOpBtn(
                icon = Icons.Default.CleaningServices,
                title = { Text("清除缓存") },
                onSelect = onClearCache,
            )
        }

        item {
            QuickOpBtn(
                icon = Icons.Default.Settings,
                title = { Text("更多设置") },
                onSelect = onShowMoreSettings,
            )
        }
        }

        if (canScrollForward) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(44.dp)
                    .height(48.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, Color(0xDD050912))
                        )
                    ),
            )
        }
    }
}

@Preview
@Composable
private fun QuickOpBtnListPreview() {
    MyTVTheme {
        QuickOpBtnList()
    }
}
