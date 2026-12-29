package top.yogiczy.mytv.tv.ui.screens.channel

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.distinctUntilChanged
import top.yogiczy.mytv.core.data.entities.channel.Channel
import top.yogiczy.mytv.core.data.entities.channel.ChannelGroupList
import top.yogiczy.mytv.core.data.entities.channel.ChannelGroupList.Companion.channelGroupIdx
import top.yogiczy.mytv.core.data.entities.channel.ChannelGroupList.Companion.channelIdx
import top.yogiczy.mytv.core.data.entities.channel.ChannelGroupList.Companion.channelList
import top.yogiczy.mytv.core.data.entities.channel.ChannelList
import top.yogiczy.mytv.core.data.entities.epg.EpgList
import top.yogiczy.mytv.core.data.entities.epg.EpgList.Companion.recentProgramme
import top.yogiczy.mytv.core.data.entities.epg.EpgProgramme
import top.yogiczy.mytv.tv.ui.rememberChildPadding
import top.yogiczy.mytv.tv.ui.screens.channel.components.ChannelInfo
import top.yogiczy.mytv.tv.ui.screens.channel.components.ChannelItem
import top.yogiczy.mytv.tv.ui.screens.channel.components.ChannelNumber
import top.yogiczy.mytv.tv.ui.screens.components.rememberScreenAutoCloseState
import top.yogiczy.mytv.tv.ui.screens.datetime.components.DateTimeDetail
import top.yogiczy.mytv.tv.ui.screens.videoplayer.player.VideoPlayer
import top.yogiczy.mytv.tv.ui.theme.MyTVTheme
import top.yogiczy.mytv.tv.ui.tooling.PreviewWithLayoutGrids
import top.yogiczy.mytv.tv.ui.utils.LiquidGlass
import top.yogiczy.mytv.tv.ui.utils.liquidGlassSurface
import kotlin.math.max

@Composable
fun ChannelScreen(
    modifier: Modifier = Modifier,
    channelGroupListProvider: () -> ChannelGroupList = { ChannelGroupList() },
    currentChannelProvider: () -> Channel = { Channel() },
    currentChannelUrlIdxProvider: () -> Int = { 0 },
    showChannelLogoProvider: () -> Boolean = { false },
    onChannelSelected: (Channel) -> Unit = {},
    onChannelFavoriteToggle: (Channel) -> Unit = {},
    epgListProvider: () -> EpgList = { EpgList() },
    showEpgProgrammeProgressProvider: () -> Boolean = { false },
    isInTimeShiftProvider: () -> Boolean = { false },
    currentPlaybackEpgProgrammeProvider: () -> EpgProgramme? = { null },
    videoPlayerMetadataProvider: () -> VideoPlayer.Metadata = { VideoPlayer.Metadata() },
    channelFavoriteEnabledProvider: () -> Boolean = { false },
    channelFavoriteListProvider: () -> ImmutableList<String> = { persistentListOf() },
    channelFavoriteListVisibleProvider: () -> Boolean = { false },
    onChannelFavoriteListVisibleChange: (Boolean) -> Unit = {},
    onClose: () -> Unit = {},
) {
    val screenAutoCloseState = rememberScreenAutoCloseState(onTimeout = onClose)

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { onClose() } }
            .background(
                Brush.verticalGradient(
                    0.0f to Color.Black.copy(alpha = 0.40f),
                    0.22f to Color.Transparent,
                    0.46f to Color.Black.copy(alpha = 0.14f),
                    0.76f to Color.Black.copy(alpha = 0.72f),
                    1.0f to Color.Black.copy(alpha = 0.92f),
                )
            ),
    ) {
        ChannelScreenTopRight(
            channelNumberProvider = {
                (channelGroupListProvider().channelIdx(currentChannelProvider()) + 1)
                    .toString()
                    .padStart(2, '0')
            },
        )

        ChannelScreenBottom(
            channelGroupListProvider = channelGroupListProvider,
            currentChannelProvider = currentChannelProvider,
            currentChannelUrlIdxProvider = currentChannelUrlIdxProvider,
            showChannelLogoProvider = showChannelLogoProvider,
            onChannelSelected = onChannelSelected,
            onChannelFavoriteToggle = onChannelFavoriteToggle,
            epgListProvider = epgListProvider,
            showEpgProgrammeProgressProvider = showEpgProgrammeProgressProvider,
            isInTimeShiftProvider = isInTimeShiftProvider,
            currentPlaybackEpgProgrammeProvider = currentPlaybackEpgProgrammeProvider,
            videoPlayerMetadataProvider = videoPlayerMetadataProvider,
            channelFavoriteEnabledProvider = channelFavoriteEnabledProvider,
            channelFavoriteListProvider = channelFavoriteListProvider,
            channelFavoriteListVisibleProvider = channelFavoriteListVisibleProvider,
            onChannelFavoriteListVisibleChange = onChannelFavoriteListVisibleChange,
            onUserAction = { screenAutoCloseState.active() },
        )
    }
}

@Composable
fun ChannelScreenTopRight(
    modifier: Modifier = Modifier,
    channelNumberProvider: () -> String = { "" },
) {
    val childPadding = rememberChildPadding()
    val pillShape = remember { RoundedCornerShape(18.dp) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(top = childPadding.top, end = childPadding.end),
    ) {
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .liquidGlassSurface(shape = pillShape, borderWidth = 1.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChannelNumber(channelNumberProvider = channelNumberProvider)

            Box(modifier = Modifier.padding(horizontal = 10.dp)) {
                Spacer(
                    modifier = Modifier
                        .background(Color.White.copy(alpha = 0.35f))
                        .width(1.5.dp)
                        .height(30.dp),
                )
            }

            DateTimeDetail()
        }
    }
}

private data class ChannelTabEntry(
    val key: String,
    val title: String,
    val count: Int,
    val isFavorite: Boolean,
    val channels: ChannelList,
)

@Composable
private fun ChannelScreenBottom(
    modifier: Modifier = Modifier,
    channelGroupListProvider: () -> ChannelGroupList = { ChannelGroupList() },
    currentChannelProvider: () -> Channel = { Channel() },
    currentChannelUrlIdxProvider: () -> Int = { 0 },
    showChannelLogoProvider: () -> Boolean = { false },
    onChannelSelected: (Channel) -> Unit = {},
    onChannelFavoriteToggle: (Channel) -> Unit = {},
    epgListProvider: () -> EpgList = { EpgList() },
    showEpgProgrammeProgressProvider: () -> Boolean = { false },
    isInTimeShiftProvider: () -> Boolean = { false },
    currentPlaybackEpgProgrammeProvider: () -> EpgProgramme? = { null },
    videoPlayerMetadataProvider: () -> VideoPlayer.Metadata = { VideoPlayer.Metadata() },
    channelFavoriteEnabledProvider: () -> Boolean = { false },
    channelFavoriteListProvider: () -> ImmutableList<String> = { persistentListOf() },
    channelFavoriteListVisibleProvider: () -> Boolean = { false },
    onChannelFavoriteListVisibleChange: (Boolean) -> Unit = {},
    onUserAction: () -> Unit = {},
) {
    val childPadding = rememberChildPadding()
    val channelGroupList = channelGroupListProvider()
    val currentChannel = currentChannelProvider()
    val favoriteEnabled = channelFavoriteEnabledProvider()
    val favoriteNames = channelFavoriteListProvider()

    val favoriteChannels = remember(channelGroupList, favoriteNames) {
        ChannelList(channelGroupList.channelList.filter { favoriteNames.contains(it.name) })
    }

    // 预计算频道全局编号映射，避免 LazyRow 每个 item 调用 O(N) 的 flatMap + indexOfFirst
    val channelNumberMap = remember(channelGroupList) {
        buildMap {
            var num = 1
            for (group in channelGroupList) {
                for (channel in group.channelList) {
                    if (!containsKey(channel)) {
                        put(channel, num.toString().padStart(2, '0'))
                        num++
                    }
                }
            }
        }
    }

    // 预计算所有 EPG 映射（避免每次重组重复线性查找）
    val epgList = epgListProvider()
    val recentEpgMap = remember(channelGroupList, epgList) {
        buildMap {
            for (group in channelGroupList) {
                for (channel in group.channelList) {
                    if (!containsKey(channel)) {
                        put(channel, epgList.recentProgramme(channel))
                    }
                }
            }
        }
    }

    val tabs = remember(channelGroupList, favoriteEnabled, favoriteChannels) {
        buildList {
            if (favoriteEnabled && favoriteChannels.isNotEmpty()) {
                add(
                    ChannelTabEntry(
                        key = "__favorite__",
                        title = "★ 收藏",
                        count = favoriteChannels.size,
                        isFavorite = true,
                        channels = favoriteChannels,
                    )
                )
            }
            if (channelGroupList.size > 1) {
                channelGroupList.forEachIndexed { idx, group ->
                    add(
                        ChannelTabEntry(
                            key = "group_${idx}_${group.name}",
                            title = group.name.ifBlank { "未分组" },
                            count = group.channelList.size,
                            isFavorite = false,
                            channels = group.channelList,
                        )
                    )
                }
            } else {
                val all = channelGroupList.channelList
                add(
                    ChannelTabEntry(
                        key = "group_all",
                        title = "全部",
                        count = all.size,
                        isFavorite = false,
                        channels = all,
                    )
                )
            }
        }
    }

    val initialTabIndex = remember(tabs.size, currentChannel) {
        if (channelFavoriteListVisibleProvider() && favoriteEnabled && favoriteChannels.isNotEmpty()) {
            0
        } else {
            val offset = if (favoriteEnabled && favoriteChannels.isNotEmpty()) 1 else 0
            val groupIdx = channelGroupList.channelGroupIdx(currentChannel)
            if (channelGroupList.size > 1 && groupIdx >= 0) {
                (groupIdx + offset).coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
            } else {
                offset.coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
            }
        }
    }

    var selectedTabIndex by remember { mutableIntStateOf(initialTabIndex) }
    val safeTabIndex = selectedTabIndex.coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
    val activeTab = tabs.getOrNull(safeTabIndex)

    val tabListState = rememberLazyListState(max(0, safeTabIndex - 1))
    var hasInitializedTabScroll by remember { mutableStateOf(false) }
    LaunchedEffect(safeTabIndex) {
        if (!hasInitializedTabScroll) {
            hasInitializedTabScroll = true
            return@LaunchedEffect
        }
        if (tabs.isNotEmpty()) {
            tabListState.animateScrollToItem(max(0, safeTabIndex - 1))
        }
    }

    var initialChannelFocused by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ChannelInfo(
                modifier = Modifier.padding(start = childPadding.start, end = childPadding.end),
                channelProvider = currentChannelProvider,
                channelUrlIdxProvider = currentChannelUrlIdxProvider,
                recentEpgProgrammeProvider = {
                    epgListProvider().recentProgramme(currentChannelProvider())
                },
                isInTimeShiftProvider = isInTimeShiftProvider,
                currentPlaybackEpgProgrammeProvider = currentPlaybackEpgProgrammeProvider,
                videoPlayerMetadataProvider = videoPlayerMetadataProvider,
                showChannelLogoProvider = showChannelLogoProvider,
                isFavoriteProvider = { favoriteEnabled && favoriteNames.contains(currentChannel.name) },
            )

            // 方向 A：顶部横向分组胶囊 Tab
            if (tabs.isNotEmpty()) {
                LazyRow(
                    state = tabListState,
                    contentPadding = PaddingValues(
                        start = childPadding.start,
                        end = childPadding.end,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    itemsIndexed(tabs, key = { _, item -> item.key }) { idx, tab ->
                        val isSelected = idx == safeTabIndex
                        val pillShape = remember { RoundedCornerShape(50) }
                        Surface(
                            modifier = Modifier
                                .onFocusChanged { focusState ->
                                    if (focusState.isFocused || focusState.hasFocus) {
                                        if (selectedTabIndex != idx) {
                                            selectedTabIndex = idx
                                        }
                                        if (channelFavoriteListVisibleProvider() != tab.isFavorite) {
                                            onChannelFavoriteListVisibleChange(tab.isFavorite)
                                        }
                                        onUserAction()
                                    }
                                },
                            onClick = {
                                if (selectedTabIndex != idx) {
                                    selectedTabIndex = idx
                                }
                                if (channelFavoriteListVisibleProvider() != tab.isFavorite) {
                                    onChannelFavoriteListVisibleChange(tab.isFavorite)
                                }
                                onUserAction()
                            },
                            shape = ClickableSurfaceDefaults.shape(pillShape),
                            colors = ClickableSurfaceDefaults.colors(
                                containerColor = Color.Transparent,
                                contentColor = Color.White.copy(alpha = if (isSelected) 1f else 0.90f),
                                focusedContainerColor = Color.White.copy(alpha = 0.92f),
                                focusedContentColor = Color.Black,
                            ),
                            border = ClickableSurfaceDefaults.border(
                                border = Border(
                                    LiquidGlass.borderStroke(
                                        width = 1.dp,
                                        selected = isSelected,
                                    )
                                ),
                                focusedBorder = Border(
                                    LiquidGlass.borderStroke(
                                        width = 1.5.dp,
                                        focused = true,
                                    )
                                ),
                            ),
                            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
                        ) {
                            Row(
                                modifier = Modifier
                                    .liquidGlassSurface(
                                        shape = pillShape,
                                        selected = isSelected,
                                        borderWidth = 0.dp,
                                    )
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = tab.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                )
                                Text(
                                    text = "${tab.count}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LocalContentColor.current.copy(alpha = 0.7f),
                                )
                            }
                        }
                    }
                }
            }

            // 方向 A：底部单分组横向大卡片流（彻底无上下裁切残影）
            if (activeTab != null) {
                key(activeTab.key) {
                    val channelListState = rememberLazyListState(
                        max(0, activeTab.channels.indexOf(currentChannel) - 2)
                    )
                    LaunchedEffect(channelListState) {
                        snapshotFlow { channelListState.isScrollInProgress }
                            .distinctUntilChanged()
                            .collect { _ -> onUserAction() }
                    }

                    LazyRow(
                        state = channelListState,
                        contentPadding = PaddingValues(
                            start = childPadding.start,
                            end = childPadding.end,
                            top = 4.dp,
                            bottom = 4.dp,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        itemsIndexed(
                            activeTab.channels,
                            key = { idx, ch -> "${idx}_${ch.name}" },
                        ) { _, channel ->
                            val channelNo = channelNumberMap[channel].orEmpty()
                            val recentProgramme = recentEpgMap[channel]
                            ChannelItem(
                                modifier = Modifier.width(148.dp),
                                channelProvider = { channel },
                                channelNumberProvider = { channelNo },
                                isPlayingProvider = { channel == currentChannel },
                                isFavoriteProvider = { favoriteEnabled && favoriteNames.contains(channel.name) },
                                showChannelLogoProvider = showChannelLogoProvider,
                                onChannelSelected = { onChannelSelected(channel) },
                                onChannelFavoriteToggle = { onChannelFavoriteToggle(channel) },
                                recentEpgProgrammeProvider = { recentProgramme },
                                showEpgProgrammeProgressProvider = showEpgProgrammeProgressProvider,
                                initialFocusedProvider = {
                                    channel == currentChannel && !initialChannelFocused
                                },
                                onInitialFocused = { initialChannelFocused = true },
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = childPadding.end),
                horizontalArrangement = Arrangement.End,
            ) {
                Text(
                    text = "▲ 切分组  ·  ◀▶ 选台  ·  OK 确认  ·  长按 收藏  ·  返回 关闭",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.55f),
                )
            }
        }
    }
}

@Preview(device = "id:Android TV (720p)")
@Composable
private fun ChannelScreenTopRightPreview() {
    MyTVTheme {
        PreviewWithLayoutGrids {
            ChannelScreenTopRight(channelNumberProvider = { "01" })
        }
    }
}

@Preview(device = "id:Android TV (720p)")
@Composable
private fun ChannelScreenBottomPreview() {
    MyTVTheme {
        PreviewWithLayoutGrids {
            ChannelScreenBottom(
                channelGroupListProvider = { ChannelGroupList.EXAMPLE },
                currentChannelProvider = { ChannelGroupList.EXAMPLE.first().channelList.first() },
                currentChannelUrlIdxProvider = { 0 },
                epgListProvider = { EpgList.example(ChannelGroupList.EXAMPLE.channelList) },
                showEpgProgrammeProgressProvider = { true },
            )
        }
    }
}
