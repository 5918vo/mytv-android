package top.yogiczy.mytv.tv.ui.screens.main

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yogiczy.mytv.core.data.entities.channel.ChannelGroupList
import top.yogiczy.mytv.core.data.repositories.epg.EpgRepository
import top.yogiczy.mytv.core.data.repositories.iptv.IptvRepository
import top.yogiczy.mytv.core.data.repositories.vod.VodRepository
import top.yogiczy.mytv.core.data.utils.Constants
import top.yogiczy.mytv.tv.ui.material.CircularProgressIndicator
import top.yogiczy.mytv.tv.ui.material.Snackbar
import top.yogiczy.mytv.tv.ui.material.Visible
import top.yogiczy.mytv.tv.ui.screens.main.components.MainContent
import top.yogiczy.mytv.tv.ui.screens.settings.SettingsScreen
import top.yogiczy.mytv.tv.ui.screens.settings.SettingsViewModel
import top.yogiczy.mytv.tv.ui.screens.vod.VodScreen
import top.yogiczy.mytv.tv.ui.theme.MyTVTheme
import top.yogiczy.mytv.tv.ui.tooling.PreviewWithLayoutGrids
import top.yogiczy.mytv.tv.ui.utils.Configs
import top.yogiczy.mytv.tv.ui.utils.LiquidGlass
import top.yogiczy.mytv.tv.ui.utils.captureBackKey
import top.yogiczy.mytv.tv.ui.utils.customBackground
import top.yogiczy.mytv.tv.ui.utils.focusOnLaunched
import top.yogiczy.mytv.tv.ui.utils.handleKeyEvents
import top.yogiczy.mytv.tv.utlis.HttpServer

private val MainGlassCardBrush = Brush.verticalGradient(
    colors = listOf(
        Color(0xF0152036),
        Color(0xF20E1627),
        Color(0xF5090F1D),
    )
)

@Composable
fun MainScreen(
    modifier: Modifier = Modifier,
    onBackPressed: () -> Unit = {},
    mainViewModel: MainViewModel = viewModel(),
    settingsViewModel: SettingsViewModel = viewModel(),
) {
    val uiState by mainViewModel.uiState.collectAsState()
    var isVodMode by remember {
        mutableStateOf(
            when (Configs.appStartupMode) {
                Configs.AppStartupMode.VOD -> true
                Configs.AppStartupMode.LIVE -> false
                Configs.AppStartupMode.REMEMBER_LAST -> Configs.appLastMode == "vod"
            }
        )
    }

    LaunchedEffect(isVodMode) {
        Configs.appLastMode = if (isVodMode) "vod" else "live"
    }

    LaunchedEffect(Unit) {
        launch {
            HttpServer.appModeFlow.collect { mode ->
                when (mode.lowercase()) {
                    "vod" -> isVodMode = true
                    "live" -> isVodMode = false
                }
            }
        }
        launch {
            HttpServer.remoteActionFlow.collect { action ->
                when (action.lowercase()) {
                    "vod" -> isVodMode = true
                    "live" -> isVodMode = false
                    "cache_clear" -> {
                        withContext(Dispatchers.IO) {
                            runCatching { VodRepository.clearCache() }
                            runCatching { IptvRepository(settingsViewModel.iptvSourceCurrent).clearCache() }
                            runCatching { EpgRepository(settingsViewModel.epgSourceCurrent).clearCache() }
                        }
                        Snackbar.show("已清理应用缓存")
                    }
                }
            }
        }
        launch {
            HttpServer.vodDirectPlayFlow.collect { req ->
                if (!isVodMode) {
                    isVodMode = true
                    delay(350)
                    HttpServer.vodDirectPlayFlow.tryEmit(req)
                }
            }
        }
        launch {
            HttpServer.vodSearchFlow.collect { keyword ->
                if (!isVodMode) {
                    isVodMode = true
                    delay(350)
                    HttpServer.vodSearchFlow.tryEmit(keyword)
                }
            }
        }
    }

    if (isVodMode) {
        VodScreen(
            modifier = modifier,
            onSwitchToLive = { isVodMode = false },
        )
        return
    }

    when (val s = uiState) {
        is MainUiState.Ready -> MainContent(
            modifier = modifier,
            channelGroupListProvider = { s.channelGroupList },
            filteredChannelGroupListProvider = {
                ChannelGroupList(s.channelGroupList.filter { it.name !in settingsViewModel.iptvChannelGroupHiddenList })
            },
            epgListProvider = { s.epgList },
            onShowVod = { isVodMode = true },
            onBackPressed = onBackPressed,
        )

        is MainUiState.Loading -> MainScreenSettingsWrapper(onBackPressed = onBackPressed) { onOpenSettings ->
            MainScreenLoading(
                messageProvider = { s.message },
                onShowVod = { isVodMode = true },
                onOpenSettings = onOpenSettings,
            )
        }

        is MainUiState.Error -> MainScreenSettingsWrapper(onBackPressed = onBackPressed) { onOpenSettings ->
            MainScreenError(
                messageProvider = { s.message },
                onRetry = { mainViewModel.init() },
                onShowVod = { isVodMode = true },
                onOpenSettings = onOpenSettings,
            )
        }
    }
}

@Composable
private fun MainStatusGlassAction(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    primary: Boolean = false,
    onClick: () -> Unit,
) {
    Button(
        modifier = modifier.handleKeyEvents(onSelect = onClick),
        onClick = {},
        shape = ButtonDefaults.shape(shape = RoundedCornerShape(50)),
        colors = ButtonDefaults.colors(
            containerColor = if (primary) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.10f),
            contentColor = Color.White,
            focusedContainerColor = Color.White.copy(alpha = 0.95f),
            focusedContentColor = Color.Black,
        ),
        scale = ButtonDefaults.scale(focusedScale = 1.05f),
        border = ButtonDefaults.border(
            border = Border(LiquidGlass.borderStroke(width = 1.dp, selected = primary)),
            focusedBorder = Border(LiquidGlass.borderStroke(width = 1.5.dp, focused = true)),
        ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun MainScreenStatusCard(
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    title: String,
    subtitle: String? = null,
    badge: @Composable () -> Unit,
    actions: @Composable () -> Unit,
) {
    val cardShape = remember { RoundedCornerShape(24.dp) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .customBackground(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 420.dp, max = 620.dp)
                .clip(cardShape)
                .background(brush = MainGlassCardBrush, shape = cardShape)
                .border(
                    border = LiquidGlass.borderStroke(width = 1.dp, selected = !isError),
                    shape = cardShape,
                )
                .padding(horizontal = 36.dp, vertical = 30.dp),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                badge()

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = Constants.APP_TITLE,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.62f),
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isError) Color(0xFFFCA5A5) else Color.White,
                    )
                }
            }

            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.78f),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                actions()
            }
        }
    }
}

@Composable
private fun MainScreenLoading(
    modifier: Modifier = Modifier,
    messageProvider: () -> String? = { null },
    onShowVod: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
) {
    MainScreenStatusCard(
        modifier = modifier,
        isError = false,
        title = "正在连接直播频道",
        subtitle = messageProvider() ?: "正在加载直播源与节目单，请稍候…",
        badge = {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.18f),
                    strokeWidth = 3.dp,
                )
            }
        },
        actions = {
            MainStatusGlassAction(
                modifier = Modifier.focusOnLaunched(),
                icon = Icons.Default.Movie,
                label = "进入点播",
                primary = true,
                onClick = onShowVod,
            )
            MainStatusGlassAction(
                icon = Icons.Default.Settings,
                label = "设置",
                onClick = onOpenSettings,
            )
        },
    )
}

@Preview(device = "id:Android TV (720p)")
@Composable
private fun MainScreenLoadingPreview() {
    MyTVTheme {
        PreviewWithLayoutGrids {
            MainScreenLoading(
                messageProvider = { "获取远程直播源(4/10)..." }
            )
        }
    }
}

@Composable
private fun MainScreenError(
    modifier: Modifier = Modifier,
    messageProvider: () -> String? = { null },
    onRetry: () -> Unit = {},
    onShowVod: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
) {
    MainScreenStatusCard(
        modifier = modifier,
        isError = true,
        title = "直播源加载失败",
        subtitle = messageProvider() ?: "请检查网络连接，或切换至点播 / 在设置中更换直播源。",
        badge = {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(Color(0x33EF4444)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.ErrorOutline,
                    contentDescription = null,
                    tint = Color(0xFFF87171),
                    modifier = Modifier.size(26.dp),
                )
            }
        },
        actions = {
            MainStatusGlassAction(
                modifier = Modifier.focusOnLaunched(),
                icon = Icons.Default.Refresh,
                label = "重试",
                primary = true,
                onClick = onRetry,
            )
            MainStatusGlassAction(
                icon = Icons.Default.Movie,
                label = "进入点播",
                onClick = onShowVod,
            )
            MainStatusGlassAction(
                icon = Icons.Default.Settings,
                label = "设置",
                onClick = onOpenSettings,
            )
        },
    )
}

@Preview(device = "id:Android TV (720p)")
@Composable
private fun MainScreenErrorPreview() {
    MyTVTheme {
        PreviewWithLayoutGrids {
            MainScreenError(
                messageProvider = {
                    "Caused by: androidx.media3.datasource.HttpDataSource\$HttpDataSourceException: unexpected end of stream"
                }
            )
        }
    }
}

@Composable
private fun MainScreenSettingsWrapper(
    modifier: Modifier = Modifier,
    onBackPressed: () -> Unit = {},
    content: @Composable (onOpenSettings: () -> Unit) -> Unit,
) {
    var showSettings by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .focusable()
            .captureBackKey {
                if (showSettings) showSettings = false else onBackPressed()
            }
            .handleKeyEvents(
                onSettings = { showSettings = true },
            ),
    ) {
        content { showSettings = true }

        Visible({ showSettings }) {
            SettingsScreen(onClose = { showSettings = false })
        }
    }
}
