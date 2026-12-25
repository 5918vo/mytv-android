package top.yogiczy.mytv.tv.ui.screens.vod

import android.view.SurfaceView
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yogiczy.mytv.core.data.entities.vod.VodCategory
import top.yogiczy.mytv.core.data.entities.vod.VodConfig
import top.yogiczy.mytv.core.data.entities.vod.VodDetail
import top.yogiczy.mytv.core.data.entities.vod.VodEpisode
import top.yogiczy.mytv.core.data.entities.vod.VodHistoryItem
import top.yogiczy.mytv.core.data.entities.vod.VodItem
import top.yogiczy.mytv.core.data.entities.vod.VodPlayLine
import top.yogiczy.mytv.core.data.entities.vod.VodSite
import top.yogiczy.mytv.core.data.repositories.vod.VodRepository
import top.yogiczy.mytv.tv.ui.material.CircularProgressIndicator
import top.yogiczy.mytv.tv.ui.material.Drawer
import top.yogiczy.mytv.tv.ui.material.DrawerPosition
import top.yogiczy.mytv.tv.ui.rememberChildPadding
import top.yogiczy.mytv.tv.ui.utils.Configs
import top.yogiczy.mytv.tv.ui.utils.LiquidGlass
import top.yogiczy.mytv.tv.ui.utils.captureBackKey
import top.yogiczy.mytv.tv.ui.utils.focusOnLaunched
import top.yogiczy.mytv.tv.ui.utils.handleKeyEvents
import top.yogiczy.mytv.tv.utlis.HttpServer

private data class ActiveVodPlayback(
    val site: VodSite,
    val detail: VodDetail,
    val line: VodPlayLine,
    val initialEpisodeIdx: Int,
    val initialPositionMs: Long = 0L,
)

@Composable
fun VodScreen(
    modifier: Modifier = Modifier,
    onSwitchToLive: () -> Unit = {},
) {
    val childPadding = rememberChildPadding()
    val coroutineScope = rememberCoroutineScope()

    var sourceUrl by remember { mutableStateOf(Configs.vodSourceUrl) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var vodConfig by remember { mutableStateOf<VodConfig?>(null) }

    var selectedSiteIdx by remember { mutableIntStateOf(0) }
    var categories by remember { mutableStateOf<List<VodCategory>>(emptyList()) }
    var selectedCategoryId by remember { mutableStateOf("") }
    var items by remember { mutableStateOf<List<VodItem>>(emptyList()) }

    var detailLoading by remember { mutableStateOf(false) }
    var activeDetail by remember { mutableStateOf<Pair<VodSite, VodDetail>?>(null) }
    var activeLineIdx by remember { mutableIntStateOf(0) }
    var activePlayback by remember { mutableStateOf<ActiveVodPlayback?>(null) }

    var showSearchDrawer by remember { mutableStateOf(false) }
    var showHistoryDrawer by remember { mutableStateOf(false) }
    var showSourceDrawer by remember { mutableStateOf(false) }

    var historyList by remember { mutableStateOf(Configs.vodHistoryList) }
    var sourceList by remember { mutableStateOf(Configs.vodSourceList) }

    suspend fun loadCategoryItems(site: VodSite, typeId: String) {
        isLoading = true
        errorMessage = null
        val res = VodRepository.fetchCategory(site, typeId, page = 1)
        res.onSuccess { page ->
            items = page.items
            if (items.isEmpty()) errorMessage = "该分类暂无影片"
        }.onFailure { ex ->
            errorMessage = "加载分类失败：${ex.message}"
        }
        isLoading = false
    }

    suspend fun loadSiteHome(site: VodSite) {
        isLoading = true
        errorMessage = null
        categories = emptyList()
        items = emptyList()
        selectedCategoryId = ""
        val res = VodRepository.fetchHome(site)
        res.onSuccess { home ->
            categories = listOf(VodCategory(id = "", name = "推荐")) + home.categories
            items = home.items
            if (items.isEmpty()) {
                errorMessage = "该站点暂未返回影片列表"
            }
        }.onFailure { ex ->
            errorMessage = "加载站点失败：${ex.message}"
        }
        isLoading = false
    }

    fun reloadAll(targetUrl: String = Configs.vodSourceUrl) {
        sourceUrl = targetUrl
        Configs.vodSourceUrl = targetUrl
        sourceList = (listOf(targetUrl) + Configs.vodSourceList).distinct().take(10)
        Configs.vodSourceList = sourceList

        coroutineScope.launch {
            isLoading = true
            errorMessage = null
            vodConfig = null
            categories = emptyList()
            items = emptyList()
            selectedSiteIdx = 0

            val configRes = VodRepository.fetchConfig(targetUrl)
            configRes.onSuccess { cfg ->
                vodConfig = cfg
                if (cfg.sites.isEmpty()) {
                    val hint = if (cfg.skippedSpiderCount > 0) {
                        "当前订阅含 ${cfg.skippedSpiderCount} 个 TVBox JAR/爬虫源（暂不支持动态插件），请通过 ${HttpServer.serverUrl} 推送苹果 CMS JSON 点播源。"
                    } else {
                        "未在订阅中解析到直连点播源，请通过 ${HttpServer.serverUrl} 修改点播地址。"
                    }
                    errorMessage = hint
                    isLoading = false
                } else {
                    loadSiteHome(cfg.sites.first())
                }
            }.onFailure { ex ->
                errorMessage = "加载点播订阅失败：${ex.message}\n可扫码访问 ${HttpServer.serverUrl} 修改点播源地址。"
                isLoading = false
            }
        }
    }

    fun openDetail(site: VodSite, vodId: String) {
        detailLoading = true
        coroutineScope.launch {
            val res = VodRepository.fetchDetail(site, vodId)
            detailLoading = false
            res.onSuccess { detail ->
                activeLineIdx = 0
                activeDetail = site to detail
            }.onFailure { ex ->
                errorMessage = "获取详情失败：${ex.message}"
            }
        }
    }

    fun resumeFromHistory(history: VodHistoryItem) {
        val site = VodSite(
            key = history.siteKey,
            name = history.siteName,
            api = history.siteApi,
            type = 1,
        )
        showHistoryDrawer = false
        detailLoading = true
        coroutineScope.launch {
            val res = VodRepository.fetchDetail(site, history.vodId)
            detailLoading = false
            res.onSuccess { detail ->
                val matchedLine = detail.playLines.firstOrNull { it.name == history.lineName }
                    ?: detail.playLines.firstOrNull()
                if (matchedLine != null && matchedLine.episodes.isNotEmpty()) {
                    val epIdx = history.episodeIdx.coerceIn(0, matchedLine.episodes.lastIndex)
                    activePlayback = ActiveVodPlayback(
                        site = site,
                        detail = detail,
                        line = matchedLine,
                        initialEpisodeIdx = epIdx,
                        initialPositionMs = history.positionMs,
                    )
                } else {
                    activeDetail = site to detail
                }
            }.onFailure { ex ->
                errorMessage = "恢复播放失败：${ex.message}"
            }
        }
    }

    LaunchedEffect(Unit) {
        reloadAll()
    }

    val sites = vodConfig?.sites.orEmpty()
    val currentSite = sites.getOrNull(selectedSiteIdx)

    // 正在播放点播视频时全屏接管
    val playback = activePlayback
    if (playback != null) {
        VodPlayerOverlay(
            playback = playback,
            onHistoryUpdated = { historyList = Configs.vodHistoryList },
            onClose = {
                activePlayback = null
                historyList = Configs.vodHistoryList
            },
        )
        return
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .captureBackKey {
                when {
                    showSearchDrawer -> showSearchDrawer = false
                    showHistoryDrawer -> showHistoryDrawer = false
                    showSourceDrawer -> showSourceDrawer = false
                    activeDetail != null -> activeDetail = null
                    else -> onSwitchToLive()
                }
            }
            .background(
                Brush.verticalGradient(
                    0.0f to Color(0xFF0E1624),
                    1.0f to Color(0xFF070B12),
                )
            )
            .padding(
                start = childPadding.start,
                end = childPadding.end,
                top = childPadding.top,
                bottom = 16.dp,
            ),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 顶部导航栏
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Default.Movie, contentDescription = null, tint = Color.White)
                    Text(
                        text = "点播",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                    )
                    currentSite?.let {
                        Text(
                            text = "· ${it.name}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.65f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassActionButton(
                        icon = Icons.Default.Search,
                        label = "搜索",
                        onClick = { showSearchDrawer = true },
                    )
                    GlassActionButton(
                        icon = Icons.Default.History,
                        label = "历史",
                        onClick = {
                            historyList = Configs.vodHistoryList
                            showHistoryDrawer = true
                        },
                    )
                    GlassActionButton(
                        icon = Icons.Default.SwapHoriz,
                        label = "换源",
                        onClick = {
                            sourceList = Configs.vodSourceList
                            showSourceDrawer = true
                        },
                    )
                    GlassActionButton(
                        icon = Icons.Default.Refresh,
                        label = "刷新",
                        onClick = { reloadAll() },
                    )
                    GlassActionButton(
                        modifier = Modifier.focusOnLaunched(),
                        icon = Icons.Default.LiveTv,
                        label = "直播",
                        onClick = onSwitchToLive,
                    )
                }
            }

            // 多站点切换
            if (sites.size > 1) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(sites, key = { idx, s -> "${idx}_${s.key}" }) { idx, site ->
                        GlassPillTab(
                            title = site.name,
                            isSelected = idx == selectedSiteIdx,
                            onClick = {
                                if (selectedSiteIdx != idx) {
                                    selectedSiteIdx = idx
                                    coroutineScope.launch { loadSiteHome(site) }
                                }
                            },
                        )
                    }
                }
            }

            // 横向分类胶囊 Tab
            if (categories.isNotEmpty() && currentSite != null) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(categories, key = { _, c -> c.id }) { _, cat ->
                        GlassPillTab(
                            title = cat.name,
                            isSelected = cat.id == selectedCategoryId,
                            onClick = {
                                if (selectedCategoryId != cat.id) {
                                    selectedCategoryId = cat.id
                                    coroutineScope.launch {
                                        loadCategoryItems(currentSite, cat.id)
                                    }
                                }
                            },
                        )
                    }
                }
            }

            // 主内容区
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    isLoading -> {
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator()
                            Text("正在加载点播内容…", color = Color.White.copy(alpha = 0.85f))
                        }
                    }

                    errorMessage != null && items.isEmpty() -> {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 48.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodyLarge,
                                color = Color.White.copy(alpha = 0.85f),
                            )
                            Text(
                                text = "当前订阅：$sourceUrl",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.5f),
                            )
                        }
                    }

                    else -> {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(5),
                            contentPadding = PaddingValues(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            itemsIndexed(items, key = { idx, item -> "${idx}_${item.id}" }) { _, item ->
                                VodPosterCard(
                                    item = item,
                                    onClick = {
                                        val site = currentSite ?: return@VodPosterCard
                                        openDetail(site, item.id)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        if (detailLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        }

        // 搜索抽屉
        if (showSearchDrawer) {
            Drawer(
                position = DrawerPosition.End,
                onDismissRequest = { showSearchDrawer = false },
                header = { Text("搜索影片") },
            ) {
                VodSearchDrawerContent(
                    currentSite = currentSite,
                    onItemSelected = { site, vodId ->
                        showSearchDrawer = false
                        openDetail(site, vodId)
                    },
                )
            }
        }

        // 观看历史 & 断点续播抽屉
        if (showHistoryDrawer) {
            Drawer(
                position = DrawerPosition.End,
                onDismissRequest = { showHistoryDrawer = false },
                header = { Text("观看历史") },
            ) {
                VodHistoryDrawerContent(
                    historyList = historyList,
                    onResume = { resumeFromHistory(it) },
                    onClear = {
                        Configs.vodHistoryList = emptyList()
                        historyList = emptyList()
                    },
                )
            }
        }

        // 多点播源切换抽屉
        if (showSourceDrawer) {
            Drawer(
                position = DrawerPosition.End,
                onDismissRequest = { showSourceDrawer = false },
                header = { Text("切换点播源") },
            ) {
                VodSourceDrawerContent(
                    currentUrl = sourceUrl,
                    sourceList = sourceList,
                    onSelect = { selected ->
                        showSourceDrawer = false
                        reloadAll(selected)
                    },
                )
            }
        }

        // 详情与选集抽屉
        activeDetail?.let { (site, detail) ->
            val saved = historyList.firstOrNull {
                it.siteApi == site.api && it.vodId == detail.id
            }
            Drawer(
                position = DrawerPosition.End,
                onDismissRequest = { activeDetail = null },
                header = { Text(detail.name) },
            ) {
                VodDetailDrawerContent(
                    detail = detail,
                    savedHistory = saved,
                    selectedLineIdx = activeLineIdx,
                    onLineSelected = { activeLineIdx = it },
                    onEpisodeSelected = { playLine, epIdx, resumeMs ->
                        activePlayback = ActiveVodPlayback(
                            site = site,
                            detail = detail,
                            line = playLine,
                            initialEpisodeIdx = epIdx,
                            initialPositionMs = resumeMs,
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun VodSearchDrawerContent(
    currentSite: VodSite?,
    onItemSelected: (VodSite, String) -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()
    var keyword by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var tip by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<List<VodItem>>(emptyList()) }

    fun doSearch() {
        val site = currentSite
        val q = keyword.trim()
        if (site == null) {
            tip = "当前没有可用的直连点播源"
            return
        }
        if (q.isEmpty()) {
            tip = "请输入影片关键词"
            return
        }
        searching = true
        tip = null
        results = emptyList()
        coroutineScope.launch {
            VodRepository.search(site, q).onSuccess { page ->
                results = page.items
                if (results.isEmpty()) tip = "未找到相关影片"
            }.onFailure { ex ->
                tip = "搜索失败：${ex.message}"
            }
            searching = false
        }
    }

    Column(
        modifier = Modifier
            .width(420.dp)
            .fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.12f))
                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                if (keyword.isEmpty()) {
                    Text(
                        text = "输入片名关键词…",
                        color = Color.White.copy(alpha = 0.45f),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                BasicTextField(
                    value = keyword,
                    onValueChange = { keyword = it },
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                    cursorBrush = SolidColor(Color.White),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            GlassActionButton(
                icon = Icons.Default.Search,
                label = "搜索",
                onClick = { doSearch() },
            )
        }

        if (searching) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircularProgressIndicator()
                Text("搜索中…", color = Color.White.copy(alpha = 0.8f))
            }
        } else if (tip != null) {
            Text(tip.orEmpty(), color = Color.White.copy(alpha = 0.7f))
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(results, key = { idx, item -> "${idx}_${item.id}" }) { _, item ->
                Surface(
                    onClick = { currentSite?.let { onItemSelected(it, item.id) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .handleKeyEvents(onSelect = { currentSite?.let { onItemSelected(it, item.id) } }),
                    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = Color.White.copy(alpha = 0.08f),
                        contentColor = Color.White,
                        focusedContainerColor = Color.White.copy(alpha = 0.94f),
                        focusedContentColor = Color.Black,
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (item.typeName.isNotBlank() || item.remarks.isNotBlank()) {
                                Text(
                                    text = listOf(item.typeName, item.remarks).filter { it.isNotBlank() }.joinToString(" · "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LocalContentColor.current.copy(alpha = 0.65f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VodHistoryDrawerContent(
    historyList: List<VodHistoryItem>,
    onResume: (VodHistoryItem) -> Unit,
    onClear: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(420.dp)
            .fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (historyList.isEmpty()) {
            Text("暂无观看记录", color = Color.White.copy(alpha = 0.65f))
            return@Column
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            GlassPillTab(title = "清空历史", isSelected = false, onClick = onClear)
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(historyList, key = { idx, h -> "${idx}_${h.siteApi}_${h.vodId}" }) { _, h ->
                Surface(
                    onClick = { onResume(h) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .handleKeyEvents(onSelect = { onResume(h) }),
                    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = Color.White.copy(alpha = 0.08f),
                        contentColor = Color.White,
                        focusedContainerColor = Color.White.copy(alpha = 0.94f),
                        focusedContentColor = Color.Black,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = h.vodName,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val progressText = if (h.positionMs > 0L) {
                            " · 看到 ${formatTime(h.positionMs)}" +
                                if (h.durationMs > 0L) " / ${formatTime(h.durationMs)}" else ""
                        } else ""
                        Text(
                            text = "${h.episodeName}$progressText",
                            style = MaterialTheme.typography.labelSmall,
                            color = LocalContentColor.current.copy(alpha = 0.68f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VodSourceDrawerContent(
    currentUrl: String,
    sourceList: List<String>,
    onSelect: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .width(420.dp)
            .fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "可通过手机扫码访问 ${HttpServer.serverUrl} 添加新的点播源",
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.65f),
        )

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(sourceList, key = { idx, u -> "${idx}_$u" }) { _, url ->
                val isSelected = url == currentUrl
                Surface(
                    onClick = { onSelect(url) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .handleKeyEvents(onSelect = { onSelect(url) }),
                    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = if (isSelected) Color.White.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.08f),
                        contentColor = Color.White,
                        focusedContainerColor = Color.White.copy(alpha = 0.94f),
                        focusedContentColor = Color.Black,
                    ),
                ) {
                    Text(
                        text = if (isSelected) "● $url" else url,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun GlassActionButton(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Button(
        modifier = modifier.handleKeyEvents(onSelect = onClick),
        onClick = onClick,
        shape = ButtonDefaults.shape(shape = RoundedCornerShape(50)),
        colors = ButtonDefaults.colors(
            containerColor = Color.White.copy(alpha = 0.14f),
            contentColor = Color.White,
            focusedContainerColor = Color.White.copy(alpha = 0.94f),
            focusedContentColor = Color.Black,
        ),
        border = ButtonDefaults.border(
            border = Border(LiquidGlass.borderStroke(width = 1.dp)),
            focusedBorder = Border(LiquidGlass.borderStroke(width = 1.5.dp, focused = true)),
        ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun GlassPillTab(
    title: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val pillShape = remember { RoundedCornerShape(50) }
    Surface(
        onClick = onClick,
        modifier = Modifier.handleKeyEvents(onSelect = onClick),
        shape = ClickableSurfaceDefaults.shape(pillShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (isSelected) Color.White.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.35f),
            contentColor = Color.White.copy(alpha = if (isSelected) 1f else 0.8f),
            focusedContainerColor = Color.White.copy(alpha = 0.94f),
            focusedContentColor = Color.Black,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(LiquidGlass.borderStroke(width = 1.dp, selected = isSelected)),
            focusedBorder = Border(LiquidGlass.borderStroke(width = 1.5.dp, focused = true)),
        ),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun VodPosterCard(
    item: VodItem,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier.handleKeyEvents(onSelect = onClick),
        colors = CardDefaults.colors(
            containerColor = Color.White.copy(alpha = 0.08f),
            contentColor = Color.White,
            focusedContainerColor = Color.White.copy(alpha = 0.94f),
            focusedContentColor = Color.Black,
        ),
        border = CardDefaults.border(
            border = Border(BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))),
            focusedBorder = Border(LiquidGlass.borderStroke(width = 1.5.dp, focused = true)),
        ),
        scale = CardDefaults.scale(focusedScale = 1.05f),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.72f)
                    .background(Color.Black.copy(alpha = 0.4f)),
            ) {
                if (item.pic.isNotBlank()) {
                    AsyncImage(
                        model = item.pic,
                        contentDescription = item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                if (item.remarks.isNotBlank()) {
                    Text(
                        text = item.remarks,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        maxLines = 1,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.Black.copy(alpha = 0.65f))
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                    )
                }
            }
            Text(
                text = item.name,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun VodDetailDrawerContent(
    detail: VodDetail,
    savedHistory: VodHistoryItem?,
    selectedLineIdx: Int,
    onLineSelected: (Int) -> Unit,
    onEpisodeSelected: (VodPlayLine, Int, Long) -> Unit,
) {
    val lines = detail.playLines
    val safeLineIdx = selectedLineIdx.coerceIn(0, (lines.size - 1).coerceAtLeast(0))
    val currentLine = lines.getOrNull(safeLineIdx)

    Column(
        modifier = Modifier
            .width(420.dp)
            .fillMaxHeight()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (detail.pic.isNotBlank()) {
                AsyncImage(
                    model = detail.pic,
                    contentDescription = detail.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(100.dp)
                        .aspectRatio(0.72f)
                        .clip(RoundedCornerShape(8.dp)),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val meta = listOf(detail.year, detail.area, detail.typeName, detail.remarks)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(meta, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(0.75f))
                }
                if (detail.director.isNotBlank()) {
                    Text("导演：${detail.director}", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (detail.actor.isNotBlank()) {
                    Text("主演：${detail.actor}", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(0.7f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        if (savedHistory != null && savedHistory.positionMs > 0L) {
            val matchedLine = lines.firstOrNull { it.name == savedHistory.lineName } ?: lines.firstOrNull()
            if (matchedLine != null && savedHistory.episodeIdx in matchedLine.episodes.indices) {
                GlassActionButton(
                    icon = Icons.Default.History,
                    label = "继续观看 ${savedHistory.episodeName}（${formatTime(savedHistory.positionMs)}）",
                    onClick = {
                        onEpisodeSelected(matchedLine, savedHistory.episodeIdx, savedHistory.positionMs)
                    },
                )
            }
        }

        if (detail.content.isNotBlank()) {
            Text(
                text = detail.content,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(0.75f),
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (lines.isEmpty()) {
            Text("暂无可播放剧集", color = Color.White.copy(0.6f))
            return@Column
        }

        if (lines.size > 1) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(lines) { idx, line ->
                    GlassPillTab(
                        title = line.name,
                        isSelected = idx == safeLineIdx,
                        onClick = { onLineSelected(idx) },
                    )
                }
            }
        }

        currentLine?.let { line ->
            Text("选集（共 ${line.episodes.size} 集）", style = MaterialTheme.typography.labelLarge)
            val rows = line.episodes.chunked(4)
            rows.forEachIndexed { rowIdx, rowEpisodes ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowEpisodes.forEachIndexed { colIdx, ep ->
                        val epIdx = rowIdx * 4 + colIdx
                        val isLastWatched = savedHistory?.lineName == line.name && savedHistory.episodeIdx == epIdx
                        Surface(
                            onClick = { onEpisodeSelected(line, epIdx, 0L) },
                            modifier = Modifier
                                .weight(1f)
                                .handleKeyEvents(onSelect = { onEpisodeSelected(line, epIdx, 0L) }),
                            shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(8.dp)),
                            colors = ClickableSurfaceDefaults.colors(
                                containerColor = if (isLastWatched) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.12f),
                                contentColor = Color.White,
                                focusedContainerColor = Color.White.copy(alpha = 0.94f),
                                focusedContentColor = Color.Black,
                            ),
                        ) {
                            Text(
                                text = ep.name,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                            )
                        }
                    }
                    repeat(4 - rowEpisodes.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun VodPlayerOverlay(
    playback: ActiveVodPlayback,
    onHistoryUpdated: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    var currentIdx by remember {
        mutableIntStateOf(playback.initialEpisodeIdx.coerceIn(0, playback.line.episodes.lastIndex))
    }
    var pendingSeekMs by remember { mutableLongStateOf(playback.initialPositionMs) }
    var currentPosMs by remember { mutableLongStateOf(playback.initialPositionMs) }
    var durationMs by remember { mutableLongStateOf(0L) }

    val episode: VodEpisode = playback.line.episodes[currentIdx]

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            playWhenReady = true
        }
    }

    fun saveProgress() {
        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
        val dur = exoPlayer.duration.coerceAtLeast(0L)
        Configs.upsertVodHistory(
            VodHistoryItem(
                siteKey = playback.site.key,
                siteName = playback.site.name,
                siteApi = playback.site.api,
                vodId = playback.detail.id,
                vodName = playback.detail.name,
                vodPic = playback.detail.pic,
                lineName = playback.line.name,
                episodeIdx = currentIdx,
                episodeName = episode.name,
                positionMs = pos,
                durationMs = dur,
            )
        )
        onHistoryUpdated()
    }

    DisposableEffect(Unit) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY && pendingSeekMs > 0L) {
                    exoPlayer.seekTo(pendingSeekMs)
                    pendingSeekMs = 0L
                } else if (playbackState == Player.STATE_ENDED && currentIdx < playback.line.episodes.lastIndex) {
                    pendingSeekMs = 0L
                    currentIdx++
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            saveProgress()
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(episode.url) {
        exoPlayer.setMediaItem(MediaItem.fromUri(episode.url))
        exoPlayer.prepare()
    }

    // 每 5 秒刷新显示进度并保存断点
    LaunchedEffect(currentIdx) {
        while (true) {
            delay(5_000L)
            currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.coerceAtLeast(0L)
            if (currentPosMs > 1_000L) {
                saveProgress()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusOnLaunched()
            .captureBackKey {
                saveProgress()
                onClose()
            }
            .handleKeyEvents(
                onSelect = {
                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                },
                onLeft = {
                    val target = (exoPlayer.currentPosition - 15_000L).coerceAtLeast(0L)
                    exoPlayer.seekTo(target)
                    currentPosMs = target
                },
                onRight = {
                    val dur = exoPlayer.duration
                    val target = exoPlayer.currentPosition + 15_000L
                    val clamped = if (dur > 0) target.coerceAtMost(dur) else target
                    exoPlayer.seekTo(clamped)
                    currentPosMs = clamped
                },
            ),
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                SurfaceView(ctx).also { sv ->
                    exoPlayer.setVideoSurfaceView(sv)
                }
            },
        )

        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.72f),
                        1.0f to Color.Transparent,
                    )
                )
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = Color.White)
            Text(
                text = "${playback.detail.name} · ${episode.name}",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
            )
            if (durationMs > 0L) {
                Text(
                    text = "${formatTime(currentPosMs)} / ${formatTime(durationMs)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.75f),
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "OK 暂停/继续 · ◀▶ 快退/快进15s · 返回 退出",
                style = MaterialTheme.typography.labelSmall,
                color = LocalContentColor.current.copy(alpha = 0.7f),
            )
        }
    }
}

private fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
