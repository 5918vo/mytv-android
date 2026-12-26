package top.yogiczy.mytv.tv.ui.screens.vod

import android.view.SurfaceView
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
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
import androidx.compose.ui.zIndex
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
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
import coil.request.ImageRequest
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yogiczy.mytv.core.data.entities.vod.VodCategory
import top.yogiczy.mytv.core.data.entities.vod.VodConfig
import top.yogiczy.mytv.core.data.entities.vod.VodDetail
import top.yogiczy.mytv.core.data.entities.vod.VodEpisode
import top.yogiczy.mytv.core.data.entities.vod.VodFavoriteItem
import top.yogiczy.mytv.core.data.entities.vod.VodHistoryItem
import top.yogiczy.mytv.core.data.entities.vod.VodItem
import top.yogiczy.mytv.core.data.entities.vod.VodPlayLine
import top.yogiczy.mytv.core.data.entities.vod.VodRepoEntry
import top.yogiczy.mytv.core.data.entities.vod.VodSearchResult
import top.yogiczy.mytv.core.data.entities.vod.VodSite
import top.yogiczy.mytv.core.data.repositories.vod.VodRepository
import top.yogiczy.mytv.core.data.utils.Constants
import top.yogiczy.mytv.tv.ui.material.CircularProgressIndicator
import top.yogiczy.mytv.tv.ui.material.Drawer
import top.yogiczy.mytv.tv.ui.material.DrawerPosition
import top.yogiczy.mytv.tv.ui.material.Snackbar
import top.yogiczy.mytv.tv.ui.material.SnackbarType
import top.yogiczy.mytv.tv.ui.rememberChildPadding
import top.yogiczy.mytv.tv.ui.screens.videoplayer.player.Media3VideoPlayer
import top.yogiczy.mytv.tv.ui.utils.Configs
import top.yogiczy.mytv.tv.ui.utils.LiquidGlass
import top.yogiczy.mytv.tv.ui.utils.captureBackKey
import top.yogiczy.mytv.tv.ui.utils.focusOnLaunched
import top.yogiczy.mytv.tv.ui.utils.handleKeyEvents
import top.yogiczy.mytv.tv.ui.utils.saveRequestFocus
import top.yogiczy.mytv.tv.utlis.HttpServer
import top.yogiczy.mytv.tv.utlis.WebViewSniffer

private data class ActiveVodPlayback(
    val site: VodSite,
    val detail: VodDetail,
    val line: VodPlayLine,
    val initialEpisodeIdx: Int,
    val initialPositionMs: Long = 0L,
)

private val SPEED_OPTIONS = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
private val SKIP_OPTIONS = listOf(0, 60, 90, 120, 150, 180)

@Composable
fun VodScreen(
    modifier: Modifier = Modifier,
    onSwitchToLive: () -> Unit = {},
) {
    val childPadding = rememberChildPadding()
    val coroutineScope = rememberCoroutineScope()

    var sourceUrl by remember { mutableStateOf(Configs.vodSourceUrl) }
    var isLoading by remember { mutableStateOf(true) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var vodConfig by remember { mutableStateOf<VodConfig?>(null) }

    var selectedSiteIdx by remember { mutableIntStateOf(0) }
    var categories by remember { mutableStateOf<List<VodCategory>>(emptyList()) }
    var selectedCategoryId by remember { mutableStateOf("") }
    var items by remember { mutableStateOf<List<VodItem>>(emptyList()) }
    var currentPage by remember { mutableIntStateOf(1) }
    var pageCount by remember { mutableIntStateOf(1) }

    var detailLoading by remember { mutableStateOf(false) }
    var activeDetail by remember { mutableStateOf<Pair<VodSite, VodDetail>?>(null) }
    var activeLineIdx by remember { mutableIntStateOf(0) }
    var activePlayback by remember { mutableStateOf<ActiveVodPlayback?>(null) }

    var showSearchDrawer by remember { mutableStateOf(false) }
    var showHistoryDrawer by remember { mutableStateOf(false) }
    var showFavoriteDrawer by remember { mutableStateOf(false) }
    var showSourceDrawer by remember { mutableStateOf(false) }
    var repoEntries by remember { mutableStateOf<List<VodRepoEntry>>(emptyList()) }

    var historyList by remember { mutableStateOf(Configs.vodHistoryList) }
    var favoriteList by remember { mutableStateOf(Configs.vodFavoriteList) }
    var sourceList by remember { mutableStateOf(Configs.vodSourceList) }
    var emptySiteKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var emptyCategoryIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var loadJob by remember { mutableStateOf<Job?>(null) }
    var listJob by remember { mutableStateOf<Job?>(null) }

    suspend fun loadCategoryItems(site: VodSite, typeId: String, page: Int = 1, append: Boolean = false) {
        if (append) isLoadingMore = true else isLoading = true
        errorMessage = null
        val res = VodRepository.fetchCategory(site, typeId, page = page)
        res.onSuccess { pageRes ->
            items = if (append) (items + pageRes.items).distinctBy { it.id } else pageRes.items
            currentPage = pageRes.page
            pageCount = pageRes.pageCount
            if (items.isEmpty()) {
                errorMessage = "该分类暂无影片"
            }
        }.onFailure { ex ->
            if (!append) {
                errorMessage = "加载分类失败：${ex.message}"
            }
        }
        isLoading = false
        isLoadingMore = false
    }

    suspend fun loadSiteHome(site: VodSite) {
        isLoading = true
        errorMessage = null
        categories = emptyList()
        items = emptyList()
        selectedCategoryId = ""
        emptyCategoryIds = emptySet()
        currentPage = 1
        pageCount = 1
        val res = VodRepository.fetchHome(site)
        res.onSuccess { home ->
            categories = home.categories
            items = home.items
            if (items.isNotEmpty()) {
                // 同时拉一下首页 pageCount（兼容部分 CMS 首页未带总数）
                pageCount = if (home.items.size >= 18) 99 else 1
            } else if (categories.isNotEmpty()) {
                val firstCat = categories.first()
                selectedCategoryId = firstCat.id
                loadCategoryItems(site, firstCat.id, page = 1, append = false)
                return@onSuccess
            } else {
                errorMessage = "「${site.name}」暂无影片"
            }
        }.onFailure { ex ->
            errorMessage = "「${site.name}」加载失败：${ex.message}"
        }
        isLoading = false
    }

    fun reloadAll(targetUrl: String = Configs.vodSourceUrl, keepSubRepos: Boolean = false) {
        sourceUrl = targetUrl
        Configs.vodSourceUrl = targetUrl
        sourceList = (listOf(targetUrl) + Configs.vodSourceList).distinct().take(20)
        Configs.vodSourceList = sourceList

        loadJob?.cancel()
        listJob?.cancel()
        loadJob = coroutineScope.launch {
            isLoading = true
            errorMessage = null
            vodConfig = null
            categories = emptyList()
            items = emptyList()
            selectedSiteIdx = 0
            emptySiteKeys = emptySet()
            emptyCategoryIds = emptySet()
            if (!keepSubRepos) repoEntries = emptyList()

            val configRes = VodRepository.fetchConfig(targetUrl)
            configRes.onSuccess { cfg ->
                vodConfig = cfg
                if (cfg.repoEntries.isNotEmpty()) {
                    // TVBox 多仓：弹出仓库选择或默认加载第一个仓库
                    repoEntries = cfg.repoEntries
                    showSourceDrawer = true
                    isLoading = false
                } else if (cfg.sites.isEmpty()) {
                    val hint = if (cfg.skippedSpiderCount > 0) {
                        "当前订阅含 ${cfg.skippedSpiderCount} 个暂不支持的爬虫源（非标准 JAR/csp_ 插件），请通过 ${HttpServer.serverUrl} 切换其他 TVBox 或苹果 CMS JSON 源。"
                    } else {
                        "未在订阅中解析到可用点播源，请通过 ${HttpServer.serverUrl} 修改点播地址。"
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
                val msg = "获取详情失败：${ex.message}"
                errorMessage = msg
                Snackbar.show(msg, type = SnackbarType.ERROR)
            }
        }
    }

    fun resumeFromHistory(history: VodHistoryItem) {
        val site = VodSite(
            key = history.siteKey,
            name = history.siteName,
            api = history.siteApi,
            type = history.siteType,
            ext = history.siteExt,
            jar = history.siteJar,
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

    val allSites = vodConfig?.sites.orEmpty()
    val sites = remember(allSites, emptySiteKeys) {
        val filtered = allSites.filterNot { it.key in emptySiteKeys }
        if (filtered.isNotEmpty()) filtered else allSites
    }
    val safeSiteIdx = selectedSiteIdx.coerceIn(0, (sites.size - 1).coerceAtLeast(0))
    val currentSite = sites.getOrNull(safeSiteIdx)
    val visibleCategories = remember(categories, emptyCategoryIds) {
        categories.filterNot { it.id.isNotBlank() && it.id in emptyCategoryIds }
    }
    val siteListState = rememberLazyListState()
    val categoryListState = rememberLazyListState()
    val searchBtnRequester = remember { FocusRequester() }
    val firstPosterRequester = remember { FocusRequester() }
    val siteRequesters = remember(sites.size) { List(sites.size) { FocusRequester() } }
    val catRequesters = remember(visibleCategories.size) { List(visibleCategories.size) { FocusRequester() } }
    var lastFocusedSiteIdx by remember { mutableIntStateOf(0) }
    var lastFocusedCatIdx by remember { mutableIntStateOf(0) }

    fun focusLazyItem(
        state: LazyListState,
        requesters: List<FocusRequester>,
        targetIdx: Int,
    ) {
        if (requesters.isEmpty()) return
        val safeIdx = targetIdx.coerceIn(0, requesters.lastIndex)
        coroutineScope.launch {
            val layoutInfo = state.layoutInfo
            val visibleItem = layoutInfo.visibleItemsInfo.firstOrNull { it.index == safeIdx }
            val isFullyVisible = visibleItem != null &&
                visibleItem.offset >= layoutInfo.viewportStartOffset &&
                visibleItem.offset + visibleItem.size <= layoutInfo.viewportEndOffset
            if (!isFullyVisible) {
                state.animateScrollToItem(safeIdx)
                delay(25)
            }
            requesters.getOrNull(safeIdx)?.saveRequestFocus()
        }
    }

    fun focusSitesBand() {
        val target = safeSiteIdx.takeIf { it in siteRequesters.indices } ?: lastFocusedSiteIdx
        focusLazyItem(siteListState, siteRequesters, target)
    }

    fun focusCategoriesBand() {
        val catSelectedIdx = visibleCategories.indexOfFirst { it.id == selectedCategoryId }
        val target = catSelectedIdx.takeIf { it in catRequesters.indices } ?: lastFocusedCatIdx
        focusLazyItem(categoryListState, catRequesters, target)
    }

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

    // 全屏影片详情页（替代右侧窄抽屉，彻底避免叠层与焦点穿透）
    val detailState = activeDetail
    if (detailState != null) {
        val (site, detail) = detailState
        val saved = historyList.firstOrNull {
            it.siteApi == site.api && it.vodId == detail.id
        }
        val isFavorited = favoriteList.any {
            it.siteApi == site.api && it.vodId == detail.id
        }
        VodDetailPage(
            modifier = modifier,
            siteName = site.name,
            detail = detail,
            savedHistory = saved,
            isFavorited = isFavorited,
            onBack = { activeDetail = null },
            onToggleFavorite = {
                Configs.toggleVodFavorite(
                    VodFavoriteItem(
                        siteKey = site.key,
                        siteName = site.name,
                        siteApi = site.api,
                        siteType = site.type,
                        siteExt = site.ext,
                        siteJar = site.jar,
                        vodId = detail.id,
                        vodName = detail.name,
                        vodPic = detail.pic,
                        remarks = detail.remarks,
                        typeName = detail.typeName,
                    )
                )
                favoriteList = Configs.vodFavoriteList
            },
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
        return
    }

    val anyDrawerOpen = showSearchDrawer || showHistoryDrawer || showFavoriteDrawer || showSourceDrawer

    BackHandler {
        when {
            showSearchDrawer -> showSearchDrawer = false
            showHistoryDrawer -> showHistoryDrawer = false
            showFavoriteDrawer -> showFavoriteDrawer = false
            showSourceDrawer -> showSourceDrawer = false
            activeDetail != null -> activeDetail = null
            else -> onSwitchToLive()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .captureBackKey {
                when {
                    showSearchDrawer -> showSearchDrawer = false
                    showHistoryDrawer -> showHistoryDrawer = false
                    showFavoriteDrawer -> showFavoriteDrawer = false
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
                start = 24.dp,
                end = 24.dp,
                top = 16.dp,
                bottom = 12.dp,
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (anyDrawerOpen) Modifier.focusProperties { canFocus = false } else Modifier),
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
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

                Row(
                    modifier = Modifier.onPreviewKeyEvent { ev ->
                        if (ev.type == KeyEventType.KeyDown && ev.key == Key.DirectionDown) {
                            when {
                                sites.size > 1 -> focusSitesBand()
                                visibleCategories.isNotEmpty() -> focusCategoriesBand()
                                items.isNotEmpty() -> firstPosterRequester.saveRequestFocus()
                            }
                            true
                        } else false
                    },
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    GlassActionButton(
                        modifier = Modifier
                            .focusRequester(searchBtnRequester)
                            .then(if (sites.size <= 1) Modifier.focusOnLaunched() else Modifier),
                        icon = Icons.Default.Search,
                        label = "搜索",
                        onClick = { showSearchDrawer = true },
                    )
                    GlassActionButton(
                        icon = Icons.Default.Favorite,
                        label = "收藏",
                        onClick = {
                            favoriteList = Configs.vodFavoriteList
                            showFavoriteDrawer = true
                        },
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
                        icon = Icons.Default.LiveTv,
                        label = "直播",
                        onClick = onSwitchToLive,
                    )
                }
            }

            // 多站点切换（显式方向键交接，避免 Compose 1.7-beta07 LazyRow 焦点丢失）
            if (sites.size > 1) {
                LazyRow(
                    state = siteListState,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(sites, key = { idx, s -> "${idx}_${s.key}" }) { idx, site ->
                        GlassPillTab(
                            modifier = Modifier
                                .focusRequester(siteRequesters[idx])
                                .then(if (idx == 0 && selectedSiteIdx == 0) Modifier.focusOnLaunched() else Modifier)
                                .onFocusChanged { if (it.isFocused) lastFocusedSiteIdx = idx }
                                .onPreviewKeyEvent { ev ->
                                    if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                    when (ev.key) {
                                        Key.DirectionLeft -> {
                                            if (idx > 0) focusLazyItem(siteListState, siteRequesters, idx - 1)
                                            true
                                        }
                                        Key.DirectionRight -> {
                                            if (idx < sites.lastIndex) focusLazyItem(siteListState, siteRequesters, idx + 1)
                                            true
                                        }
                                        Key.DirectionUp -> {
                                            searchBtnRequester.saveRequestFocus()
                                            true
                                        }
                                        Key.DirectionDown -> {
                                            when {
                                                visibleCategories.isNotEmpty() -> focusCategoriesBand()
                                                items.isNotEmpty() -> firstPosterRequester.saveRequestFocus()
                                            }
                                            true
                                        }
                                        else -> false
                                    }
                                },
                            title = site.name,
                            isSelected = idx == selectedSiteIdx,
                            onClick = {
                                if (selectedSiteIdx != idx) {
                                    selectedSiteIdx = idx
                                    listJob?.cancel()
                                    listJob = coroutineScope.launch { loadSiteHome(site) }
                                }
                            },
                        )
                    }
                }
            }

            // 横向分类胶囊 Tab（显式方向键交接）
            if (visibleCategories.isNotEmpty() && currentSite != null) {
                LazyRow(
                    state = categoryListState,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(visibleCategories, key = { idx, c -> "${idx}_${c.id}" }) { idx, cat ->
                        GlassPillTab(
                            modifier = Modifier
                                .focusRequester(catRequesters[idx])
                                .onFocusChanged { if (it.isFocused) lastFocusedCatIdx = idx }
                                .onPreviewKeyEvent { ev ->
                                    if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                    when (ev.key) {
                                        Key.DirectionLeft -> {
                                            if (idx > 0) focusLazyItem(categoryListState, catRequesters, idx - 1)
                                            true
                                        }
                                        Key.DirectionRight -> {
                                            if (idx < visibleCategories.lastIndex) focusLazyItem(categoryListState, catRequesters, idx + 1)
                                            true
                                        }
                                        Key.DirectionUp -> {
                                            if (sites.size > 1) focusSitesBand() else searchBtnRequester.saveRequestFocus()
                                            true
                                        }
                                        Key.DirectionDown -> {
                                            if (items.isNotEmpty()) firstPosterRequester.saveRequestFocus()
                                            true
                                        }
                                        else -> false
                                    }
                                },
                            title = cat.name,
                            isSelected = cat.id == selectedCategoryId,
                            onClick = {
                                if (selectedCategoryId != cat.id) {
                                    selectedCategoryId = cat.id
                                    listJob?.cancel()
                                    listJob = coroutineScope.launch {
                                        loadCategoryItems(currentSite, cat.id, page = 1, append = false)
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
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                color = Color.White,
                                trackColor = Color.White.copy(alpha = 0.2f),
                                strokeWidth = 3.dp,
                            )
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
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            itemsIndexed(items, key = { idx, item -> "${idx}_${item.id}" }) { idx, item ->
                                VodPosterCard(
                                    modifier = Modifier
                                        .then(if (idx == 0) Modifier.focusRequester(firstPosterRequester) else Modifier)
                                        .onPreviewKeyEvent { ev ->
                                            if (ev.type == KeyEventType.KeyDown && ev.key == Key.DirectionUp && idx < 5) {
                                                when {
                                                    visibleCategories.isNotEmpty() -> focusCategoriesBand()
                                                    sites.size > 1 -> focusSitesBand()
                                                    else -> searchBtnRequester.saveRequestFocus()
                                                }
                                                true
                                            } else false
                                        },
                                    item = item,
                                    onClick = {
                                        val site = currentSite ?: return@VodPosterCard
                                        openDetail(site, item.id)
                                    },
                                )
                            }

                            if (currentSite != null && currentPage < pageCount) {
                                item(span = { GridItemSpan(5) }) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        GlassActionButton(
                                            icon = Icons.Default.Refresh,
                                            label = if (isLoadingMore) "正在加载第 ${currentPage + 1} 页…" else "加载更多（第 $currentPage 页）",
                                            onClick = {
                                                if (!isLoadingMore) {
                                                    listJob?.cancel()
                                                    listJob = coroutineScope.launch {
                                                        loadCategoryItems(
                                                            currentSite,
                                                            selectedCategoryId,
                                                            page = currentPage + 1,
                                                            append = true,
                                                        )
                                                    }
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (detailLoading) {
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF0E1624).copy(alpha = 0.88f))
                    .border(
                        border = LiquidGlass.borderStroke(width = 1.dp),
                        shape = RoundedCornerShape(14.dp),
                    )
                    .padding(horizontal = 22.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.22f),
                    strokeWidth = 3.dp,
                )
                Text(
                    text = "正在加载影片详情…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                )
            }
        }

        // 跨站点聚合搜索抽屉
        if (showSearchDrawer) {
            Drawer(
                position = DrawerPosition.End,
                onDismissRequest = { showSearchDrawer = false },
                header = { Text("聚合搜索") },
            ) {
                VodSearchDrawerContent(
                    sites = sites,
                    onItemSelected = { site, vodId ->
                        showSearchDrawer = false
                        openDetail(site, vodId)
                    },
                )
            }
        }

        // 收藏抽屉
        if (showFavoriteDrawer) {
            Drawer(
                position = DrawerPosition.End,
                onDismissRequest = { showFavoriteDrawer = false },
                header = { Text("点播收藏") },
            ) {
                VodFavoriteDrawerContent(
                    favoriteList = favoriteList,
                    onOpen = { fav ->
                        showFavoriteDrawer = false
                        openDetail(
                            VodSite(
                                key = fav.siteKey,
                                name = fav.siteName,
                                api = fav.siteApi,
                                type = fav.siteType,
                                ext = fav.siteExt,
                                jar = fav.siteJar,
                            ),
                            fav.vodId,
                        )
                    },
                    onRemove = { fav ->
                        favoriteList = Configs.vodFavoriteList.filterNot {
                            it.siteApi == fav.siteApi && it.vodId == fav.vodId
                        }
                        Configs.vodFavoriteList = favoriteList
                    },
                )
            }
        }

        // 观看历史 & 断点续播（带可视化进度条）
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

        // 多仓 / 多点播源切换抽屉
        if (showSourceDrawer) {
            Drawer(
                position = DrawerPosition.End,
                onDismissRequest = { showSourceDrawer = false },
                header = { Text(if (repoEntries.isNotEmpty()) "切换仓库与子线路" else "切换点播源 / 多仓") },
            ) {
                VodSourceDrawerContent(
                    currentUrl = sourceUrl,
                    sourceList = sourceList,
                    repoEntries = repoEntries,
                    hiddenEmptyCount = emptySiteKeys.size,
                    onResetEmptySites = {
                        emptySiteKeys = emptySet()
                        emptyCategoryIds = emptySet()
                    },
                    onSelectSubRepo = { selected ->
                        showSourceDrawer = false
                        reloadAll(selected, keepSubRepos = true)
                    },
                    onSelectSource = { selected ->
                        showSourceDrawer = false
                        reloadAll(selected, keepSubRepos = false)
                    },
                )
            }
        }
    }
}

@Composable
private fun VodSearchDrawerContent(
    sites: List<VodSite>,
    onItemSelected: (VodSite, String) -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()
    var keyword by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var tip by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<List<VodSearchResult>>(emptyList()) }

    fun doSearch() {
        val q = keyword.trim()
        if (sites.isEmpty()) {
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
            val found = VodRepository.searchAll(sites, q, maxSites = 8)
            results = found
            if (found.isEmpty()) tip = "未找到相关影片"
            searching = false
        }
    }

    Column(
        modifier = Modifier
            .width(440.dp)
            .fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "并发搜索最多 8 个可用站点",
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.6f),
        )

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
                modifier = Modifier.focusOnLaunched(),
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
                Text("正在跨站聚合搜索…", color = Color.White.copy(alpha = 0.8f))
            }
        } else if (tip != null) {
            Text(tip.orEmpty(), color = Color.White.copy(alpha = 0.7f))
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(
                results,
                key = { idx, res -> "${idx}_${res.site.api}_${res.item.id}" },
            ) { _, res ->
                val item = res.item
                Surface(
                    onClick = { onItemSelected(res.site, item.id) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .handleKeyEvents(onSelect = { onItemSelected(res.site, item.id) }),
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
                            Text(
                                text = listOf(res.site.name, item.typeName, item.remarks)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = LocalContentColor.current.copy(alpha = 0.65f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VodFavoriteDrawerContent(
    favoriteList: List<VodFavoriteItem>,
    onOpen: (VodFavoriteItem) -> Unit,
    onRemove: (VodFavoriteItem) -> Unit,
) {
    Column(
        modifier = Modifier
            .width(420.dp)
            .fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (favoriteList.isEmpty()) {
            Text("暂无收藏影片，在详情页点击「收藏」即可添加", color = Color.White.copy(alpha = 0.65f))
            return@Column
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(
                favoriteList,
                key = { idx, f -> "${idx}_${f.siteApi}_${f.vodId}" },
            ) { idx, fav ->
                Surface(
                    onClick = { onOpen(fav) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (idx == 0) Modifier.focusOnLaunched() else Modifier)
                        .handleKeyEvents(
                            onSelect = { onOpen(fav) },
                            onLongSelect = { onRemove(fav) },
                        ),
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
                        Text(fav.vodName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = listOf(fav.siteName, fav.typeName, fav.remarks, "长按取消收藏")
                                .filter { it.isNotBlank() }
                                .joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = LocalContentColor.current.copy(alpha = 0.65f),
                        )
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
            itemsIndexed(historyList, key = { idx, h -> "${idx}_${h.siteApi}_${h.vodId}" }) { idx, h ->
                val ratio = if (h.durationMs > 0L) {
                    (h.positionMs.toFloat() / h.durationMs.toFloat()).coerceIn(0f, 1f)
                } else 0f

                Surface(
                    onClick = { onResume(h) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (idx == 0) Modifier.focusOnLaunched() else Modifier)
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
                        verticalArrangement = Arrangement.spacedBy(5.dp),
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
                        if (ratio > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(LocalContentColor.current.copy(alpha = 0.18f)),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(ratio)
                                        .height(3.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(Color(0xFF60A5FA)),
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
private fun VodSourceDrawerContent(
    currentUrl: String,
    sourceList: List<String>,
    repoEntries: List<VodRepoEntry>,
    hiddenEmptyCount: Int = 0,
    onResetEmptySites: () -> Unit = {},
    onSelectSubRepo: (String) -> Unit,
    onSelectSource: (String) -> Unit,
) {
    val repoNameMap = remember { Constants.DEFAULT_VOD_REPOS.associate { it.url to it.name } }

    Column(
        modifier = Modifier
            .width(440.dp)
            .fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "扫码访问 ${HttpServer.serverUrl} 可推送新单仓/多仓；点击多仓自动展开子线路",
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.65f),
        )

        if (hiddenEmptyCount > 0) {
            GlassPillTab(
                title = "重置已隐藏空站点（$hiddenEmptyCount）",
                isSelected = false,
                onClick = onResetEmptySites,
            )
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (repoEntries.isNotEmpty()) {
                item(key = "header_sub") {
                    Text(
                        text = "当前多仓子线路（${repoEntries.size}）",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFF93C5FD),
                        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
                    )
                }
                itemsIndexed(repoEntries, key = { idx, r -> "repo_${idx}_${r.url}" }) { idx, entry ->
                    val isSelected = entry.url == currentUrl
                    Surface(
                        onClick = { onSelectSubRepo(entry.url) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (idx == 0) Modifier.focusOnLaunched() else Modifier),
                        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                        colors = ClickableSurfaceDefaults.colors(
                            containerColor = if (isSelected) Color(0xFF2563EB).copy(alpha = 0.45f) else Color.White.copy(alpha = 0.1f),
                            contentColor = Color.White,
                            focusedContainerColor = Color.White,
                            focusedContentColor = Color.Black,
                        ),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Text(
                                text = if (isSelected) "● ${entry.name}" else entry.name,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                entry.url,
                                style = MaterialTheme.typography.labelSmall,
                                color = LocalContentColor.current.copy(alpha = 0.65f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                item(key = "header_all") {
                    Text(
                        text = "全部仓库 / 订阅源",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
                    )
                }
            }

            itemsIndexed(sourceList, key = { idx, u -> "src_${idx}_$u" }) { idx, url ->
                val isSelected = url == currentUrl
                val displayName = repoNameMap[url] ?: "自定义订阅源"
                Surface(
                    onClick = { onSelectSource(url) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (repoEntries.isEmpty() && idx == 0) Modifier.focusOnLaunched() else Modifier),
                    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = if (isSelected) Color(0xFF2563EB).copy(alpha = 0.45f) else Color.White.copy(alpha = 0.08f),
                        contentColor = Color.White,
                        focusedContainerColor = Color.White,
                        focusedContentColor = Color.Black,
                    ),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Text(
                            text = if (isSelected) "● $displayName" else displayName,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = url,
                            style = MaterialTheme.typography.labelSmall,
                            color = LocalContentColor.current.copy(alpha = 0.65f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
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
        modifier = modifier,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp),
        shape = ButtonDefaults.shape(shape = RoundedCornerShape(50)),
        colors = ButtonDefaults.colors(
            containerColor = Color.White.copy(alpha = 0.14f),
            contentColor = Color.White,
            focusedContainerColor = Color.White,
            focusedContentColor = Color.Black,
        ),
        border = ButtonDefaults.border(
            border = Border(LiquidGlass.borderStroke(width = 1.dp)),
            focusedBorder = Border(LiquidGlass.borderStroke(width = 1.5.dp, focused = true)),
        ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

@Composable
private fun GlassPillTab(
    title: String,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val pillShape = remember { RoundedCornerShape(50) }
    var isFocused by remember { mutableStateOf(false) }

    Surface(
        onClick = onClick,
        modifier = modifier
            .zIndex(if (isFocused) 1f else 0f)
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(pillShape),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (isSelected) Color(0xFF2563EB).copy(alpha = 0.55f) else Color.Black.copy(alpha = 0.42f),
            contentColor = Color.White.copy(alpha = if (isSelected) 1f else 0.85f),
            focusedContainerColor = Color.White,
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
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }

    Card(
        onClick = onClick,
        modifier = modifier
            .zIndex(if (isFocused) 1f else 0f)
            .onFocusChanged { isFocused = it.isFocused },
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
        scale = CardDefaults.scale(focusedScale = 1.03f),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.72f)
                    .background(Color.Black.copy(alpha = 0.4f)),
            ) {
                if (item.pic.isNotBlank()) {
                    val context = LocalContext.current
                    val imageModel = remember(item.pic) {
                        val builder = ImageRequest.Builder(context)
                            .data(item.pic)
                            .crossfade(true)
                        if (item.pic.contains("doubanio.com", ignoreCase = true)) {
                            builder.addHeader("Referer", "https://movie.douban.com/")
                                .addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36")
                        }
                        builder.build()
                    }
                    AsyncImage(
                        model = imageModel,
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
private fun VodDetailPage(
    modifier: Modifier = Modifier,
    siteName: String,
    detail: VodDetail,
    savedHistory: VodHistoryItem?,
    isFavorited: Boolean,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    selectedLineIdx: Int,
    onLineSelected: (Int) -> Unit,
    onEpisodeSelected: (VodPlayLine, Int, Long) -> Unit,
) {
    val childPadding = rememberChildPadding()
    val lines = detail.playLines
    val safeLineIdx = selectedLineIdx.coerceIn(0, (lines.size - 1).coerceAtLeast(0))
    val currentLine = lines.getOrNull(safeLineIdx)
    val chunkSize = 20
    var selectedChunkIdx by remember(safeLineIdx) { mutableIntStateOf(0) }

    val matchedHistoryLine = savedHistory?.let { h ->
        lines.firstOrNull { it.name == h.lineName } ?: lines.firstOrNull()
    }
    val canResume = savedHistory != null && savedHistory.positionMs > 0L &&
        matchedHistoryLine != null && savedHistory.episodeIdx in matchedHistoryLine.episodes.indices

    BackHandler { onBack() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .captureBackKey { onBack() }
            .background(Color(0xFF070B12)),
    ) {
        // 全屏暗化海报背景 + 液态暗角渐变
        if (detail.pic.isNotBlank()) {
            AsyncImage(
                model = detail.pic,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.28f,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0xCC070B12),
                        0.45f to Color(0xE0090E18),
                        1.0f to Color(0xF506090F),
                    )
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color(0xE6070B12),
                        0.55f to Color(0x66070B12),
                        1.0f to Color(0xCC070B12),
                    )
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 28.dp,
                    end = 28.dp,
                    top = 20.dp,
                    bottom = 24.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // 顶部导航
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlassActionButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    label = "返回",
                    onClick = onBack,
                )
                if (siteName.isNotBlank()) {
                    Text(
                        text = siteName,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.7f),
                    )
                }
            }

            // 上半屏：海报 + 影片信息 + 核心操作
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.Top,
            ) {
                if (detail.pic.isNotBlank()) {
                    AsyncImage(
                        model = detail.pic,
                        contentDescription = detail.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(172.dp)
                            .aspectRatio(0.72f)
                            .clip(RoundedCornerShape(14.dp))
                            .border(
                                border = LiquidGlass.borderStroke(width = 1.dp),
                                shape = RoundedCornerShape(14.dp),
                            ),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = detail.name,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    val chips = listOf(detail.year, detail.area, detail.typeName, detail.remarks)
                        .filter { it.isNotBlank() }
                    if (chips.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            chips.forEach { label ->
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.88f),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(Color.White.copy(alpha = 0.14f))
                                        .border(
                                            1.dp,
                                            Color.White.copy(alpha = 0.18f),
                                            RoundedCornerShape(50),
                                        )
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }

                    if (detail.director.isNotBlank()) {
                        Text(
                            text = "导演：${detail.director}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (detail.actor.isNotBlank()) {
                        Text(
                            text = "主演：${detail.actor}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (detail.content.isNotBlank()) {
                        Text(
                            text = detail.content,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.82f),
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 22.sp,
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (canResume && matchedHistoryLine != null && savedHistory != null) {
                            Button(
                                modifier = Modifier
                                    .focusOnLaunched()
                                    .handleKeyEvents(
                                        onSelect = {
                                            onEpisodeSelected(
                                                matchedHistoryLine,
                                                savedHistory.episodeIdx,
                                                savedHistory.positionMs,
                                            )
                                        }
                                    ),
                                onClick = {
                                    onEpisodeSelected(
                                        matchedHistoryLine,
                                        savedHistory.episodeIdx,
                                        savedHistory.positionMs,
                                    )
                                },
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                                shape = ButtonDefaults.shape(shape = RoundedCornerShape(50)),
                                colors = ButtonDefaults.colors(
                                    containerColor = Color.White.copy(alpha = 0.9f),
                                    contentColor = Color.Black,
                                    focusedContainerColor = Color.White,
                                    focusedContentColor = Color.Black,
                                ),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "继续观看 ${savedHistory.episodeName}（${formatTime(savedHistory.positionMs)}）",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        } else if (currentLine != null && currentLine.episodes.isNotEmpty()) {
                            Button(
                                modifier = Modifier
                                    .focusOnLaunched()
                                    .handleKeyEvents(
                                        onSelect = { onEpisodeSelected(currentLine, 0, 0L) }
                                    ),
                                onClick = { onEpisodeSelected(currentLine, 0, 0L) },
                                contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp),
                                shape = ButtonDefaults.shape(shape = RoundedCornerShape(50)),
                                colors = ButtonDefaults.colors(
                                    containerColor = Color.White.copy(alpha = 0.9f),
                                    contentColor = Color.Black,
                                    focusedContainerColor = Color.White,
                                    focusedContentColor = Color.Black,
                                ),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "立即播放",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }

                        GlassActionButton(
                            modifier = if (!canResume && (currentLine == null || currentLine.episodes.isEmpty())) {
                                Modifier.focusOnLaunched()
                            } else Modifier,
                            icon = if (isFavorited) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            label = if (isFavorited) "已收藏" else "收藏",
                            onClick = onToggleFavorite,
                        )
                    }
                }
            }

            // 下半屏：线路切换 + 分段选集网格
            if (lines.isEmpty()) {
                Text("暂无可播放剧集", color = Color.White.copy(alpha = 0.6f))
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (lines.size > 1) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "播放线路",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White.copy(alpha = 0.78f),
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                itemsIndexed(lines) { idx, line ->
                                    GlassPillTab(
                                        title = line.name,
                                        isSelected = idx == safeLineIdx,
                                        onClick = { onLineSelected(idx) },
                                    )
                                }
                            }
                        }
                    }

                    currentLine?.let { line ->
                        val total = line.episodes.size
                        val chunkCount = (total + chunkSize - 1) / chunkSize
                        val safeChunkIdx = selectedChunkIdx.coerceIn(0, (chunkCount - 1).coerceAtLeast(0))
                        val startIdx = safeChunkIdx * chunkSize
                        val endIdx = (startIdx + chunkSize).coerceAtMost(total)
                        val visibleEpisodes = line.episodes.subList(startIdx, endIdx)

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = "选集（共 $total 集）",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White.copy(alpha = 0.9f),
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (chunkCount > 1) {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    itemsIndexed(List(chunkCount) { it }) { cIdx, _ ->
                                        val s = cIdx * chunkSize + 1
                                        val e = ((cIdx + 1) * chunkSize).coerceAtMost(total)
                                        GlassPillTab(
                                            title = "$s-$e",
                                            isSelected = cIdx == safeChunkIdx,
                                            onClick = { selectedChunkIdx = cIdx },
                                        )
                                    }
                                }
                            }
                        }

                        val columns = 8
                        visibleEpisodes.chunked(columns).forEachIndexed { rowIdx, rowEpisodes ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                rowEpisodes.forEachIndexed { colIdx, ep ->
                                    val epIdx = startIdx + rowIdx * columns + colIdx
                                    val isLastWatched = savedHistory?.lineName == line.name &&
                                        savedHistory.episodeIdx == epIdx
                                    Surface(
                                        onClick = { onEpisodeSelected(line, epIdx, 0L) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .handleKeyEvents(onSelect = { onEpisodeSelected(line, epIdx, 0L) }),
                                        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                                        colors = ClickableSurfaceDefaults.colors(
                                            containerColor = if (isLastWatched) Color(0x4060A5FA) else Color.White.copy(alpha = 0.12f),
                                            contentColor = Color.White,
                                            focusedContainerColor = Color.White.copy(alpha = 0.95f),
                                            focusedContentColor = Color.Black,
                                        ),
                                        border = ClickableSurfaceDefaults.border(
                                            border = Border(
                                                BorderStroke(
                                                    1.dp,
                                                    if (isLastWatched) Color(0xFF60A5FA) else Color.White.copy(alpha = 0.16f),
                                                )
                                            ),
                                            focusedBorder = Border(LiquidGlass.borderStroke(width = 1.5.dp, focused = true)),
                                        ),
                                    ) {
                                        Text(
                                            text = ep.name,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                        )
                                    }
                                }
                                repeat(columns - rowEpisodes.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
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
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var skipIntroSec by remember { mutableIntStateOf(Configs.vodSkipIntroSec) }
    var skipOutroSec by remember { mutableIntStateOf(Configs.vodSkipOutroSec) }
    var showControlsDrawer by remember { mutableStateOf(false) }
    var playerError by remember { mutableStateOf<String?>(null) }
    var isResolving by remember { mutableStateOf(false) }
    var resolvingText by remember { mutableStateOf("正在解析播放地址…") }
    var lastPlayUrl by remember { mutableStateOf("") }
    var lastPlayParse by remember { mutableIntStateOf(0) }

    val episode: VodEpisode = playback.line.episodes[currentIdx]
    val allLineNames = remember(playback.detail.playLines) {
        playback.detail.playLines.map { it.name }
    }

    val httpFactory = remember {
        DefaultHttpDataSource.Factory()
            .setConnectTimeoutMs(8_000)
            .setReadTimeoutMs(15_000)
            .setAllowCrossProtocolRedirects(true)
    }

    val exoPlayer = remember {
        val mediaSourceFactory = DefaultMediaSourceFactory(
            DefaultDataSource.Factory(context, httpFactory)
        )
        val renderersFactory = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)

        ExoPlayer.Builder(context)
            .setRenderersFactory(renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(Media3VideoPlayer.buildVodLoadControl())
            .build()
            .apply { playWhenReady = true }
    }

    fun saveProgress(idx: Int = currentIdx) {
        val safeIdx = idx.coerceIn(0, playback.line.episodes.lastIndex)
        val epName = playback.line.episodes[safeIdx].name
        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
        val dur = exoPlayer.duration.coerceAtLeast(0L)
        Configs.upsertVodHistory(
            VodHistoryItem(
                siteKey = playback.site.key,
                siteName = playback.site.name,
                siteApi = playback.site.api,
                siteType = playback.site.type,
                siteExt = playback.site.ext,
                siteJar = playback.site.jar,
                vodId = playback.detail.id,
                vodName = playback.detail.name,
                vodPic = playback.detail.pic,
                lineName = playback.line.name,
                episodeIdx = safeIdx,
                episodeName = epName,
                positionMs = pos,
                durationMs = dur,
            )
        )
        onHistoryUpdated()
    }

    DisposableEffect(Unit) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    playerError = null
                    val target = if (pendingSeekMs > 0L) {
                        pendingSeekMs
                    } else if (skipIntroSec > 0) {
                        skipIntroSec * 1000L
                    } else 0L
                    if (target > 0L) {
                        exoPlayer.seekTo(target)
                        pendingSeekMs = 0L
                    }
                } else if (playbackState == Player.STATE_ENDED && currentIdx < playback.line.episodes.lastIndex) {
                    pendingSeekMs = 0L
                    currentIdx++
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val httpCode = (error.cause as? HttpDataSource.InvalidResponseCodeException)?.responseCode
                val causeMsg = error.cause?.message?.take(60)
                val shortUrl = lastPlayUrl.take(64)
                val details = buildList {
                    add(error.errorCodeName)
                    if (httpCode != null) add("HTTP $httpCode")
                    if (lastPlayParse == 1) add("parse=1")
                    if (lastPlayUrl.contains("127.0.0.1:9978")) add("本地代理")
                    if (!causeMsg.isNullOrBlank()) add(causeMsg)
                }.joinToString(" · ")
                playerError = if (shortUrl.isNotBlank()) "$details\n$shortUrl" else details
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
        playerError = null
        currentPosMs = pendingSeekMs
        durationMs = 0L
        if (playback.site.type == 3) {
            isResolving = true
            resolvingText = "正在解析播放地址…"
            val resolved = VodRepository.resolvePlayUrl(
                site = playback.site,
                flag = playback.line.name,
                episodeUrl = episode.url,
                allFlags = allLineNames,
            )
            resolved.onSuccess { playRes ->
                lastPlayUrl = playRes.url
                lastPlayParse = playRes.parse
                if (playRes.url.isBlank()) {
                    isResolving = false
                    playerError = "爬虫未返回有效播放地址"
                    return@onSuccess
                }
                val isDirectStream = playRes.url.contains(".m3u8", ignoreCase = true) ||
                    playRes.url.contains(".mp4", ignoreCase = true) ||
                    playRes.url.contains(".flv", ignoreCase = true) ||
                    playRes.url.contains(".mkv", ignoreCase = true) ||
                    playRes.url.contains("127.0.0.1:9978")

                val finalResult = if (playRes.parse == 1 && !isDirectStream) {
                    resolvingText = "正在嗅探真实视频地址…"
                    val sniffed = WebViewSniffer.sniff(
                        context = context,
                        pageUrl = playRes.url,
                        initialHeaders = playRes.headers,
                    )
                    if (sniffed == null) {
                        isResolving = false
                        playerError = "网页嗅探超时（parse=1），未抓到视频流\n${playRes.url.take(64)}"
                        return@onSuccess
                    }
                    lastPlayUrl = sniffed.url
                    lastPlayParse = 0
                    sniffed
                } else {
                    playRes
                }

                isResolving = false
                val ua = finalResult.headers.entries
                    .firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }?.value
                val otherHeaders = finalResult.headers
                    .filterKeys { !it.equals("User-Agent", ignoreCase = true) }
                httpFactory.setUserAgent(ua ?: "okhttp/3.12.11")
                httpFactory.setDefaultRequestProperties(otherHeaders)
                exoPlayer.setMediaItem(MediaItem.fromUri(finalResult.url))
                exoPlayer.setPlaybackSpeed(playbackSpeed)
                exoPlayer.prepare()
            }.onFailure { ex ->
                isResolving = false
                playerError = "解析播放地址失败：${ex.message}"
            }
        } else {
            lastPlayUrl = episode.url
            lastPlayParse = 0
            httpFactory.setUserAgent("okhttp/3.12.11")
            httpFactory.setDefaultRequestProperties(emptyMap())
            exoPlayer.setMediaItem(MediaItem.fromUri(episode.url))
            exoPlayer.setPlaybackSpeed(playbackSpeed)
            exoPlayer.prepare()
        }
    }

    LaunchedEffect(playbackSpeed) {
        exoPlayer.setPlaybackSpeed(playbackSpeed)
    }

    // 每 2 秒刷新底部进度条，每 6 秒保存断点，并自动跳过片尾
    LaunchedEffect(currentIdx, skipOutroSec) {
        var tick = 0
        while (true) {
            delay(2_000L)
            tick++
            currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.coerceAtLeast(0L)

            if (skipOutroSec > 0 && durationMs > 0L &&
                currentIdx < playback.line.episodes.lastIndex &&
                durationMs - currentPosMs in 1..(skipOutroSec * 1000L)
            ) {
                pendingSeekMs = 0L
                currentIdx++
                break
            }

            if (tick % 3 == 0 && currentPosMs > 1_000L) {
                saveProgress()
            }
        }
    }

    BackHandler {
        if (showControlsDrawer) {
            showControlsDrawer = false
        } else {
            saveProgress()
            onClose()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusable()
            .focusOnLaunched()
            .captureBackKey {
                if (showControlsDrawer) {
                    showControlsDrawer = false
                } else {
                    saveProgress()
                    onClose()
                }
            }
            .handleKeyEvents(
                onSelect = {
                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                },
                onUp = {
                    showControlsDrawer = true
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

        if (isResolving) {
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.22f),
                    strokeWidth = 3.dp,
                )
                Text(resolvingText, color = Color.White)
            }
        }

        if (playerError != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black.copy(alpha = 0.78f))
                    .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "播放失败",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                )
                Text(
                    text = playerError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.75f),
                )
                Text(
                    text = "可按 ▲ 切换剧集，或按 返回 退出",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.55f),
                )
            }
        }

        // 顶部标题栏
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
            if (playbackSpeed != 1.0f) {
                Text(
                    text = "${playbackSpeed}x",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF60A5FA),
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "▲ 选集/倍速/片头尾 · OK 暂停 · ◀▶ ±15s · 返回 退出",
                style = MaterialTheme.typography.labelSmall,
                color = LocalContentColor.current.copy(alpha = 0.72f),
            )
        }

        // 底部可视化播放进度条
        if (durationMs > 0L) {
            val ratio = (currentPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            1.0f to Color.Black.copy(alpha = 0.78f),
                        )
                    )
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(formatTime(currentPosMs), style = MaterialTheme.typography.labelSmall, color = Color.White)
                    Text(formatTime(durationMs), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(0.75f))
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White.copy(alpha = 0.22f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(ratio)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color.White),
                    )
                }
            }
        }

        // 播中控制抽屉（倍速 / 跳过片头 / 跳过片尾 / 切集）
        if (showControlsDrawer) {
            Drawer(
                position = DrawerPosition.End,
                onDismissRequest = { showControlsDrawer = false },
                header = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = null)
                        Text("播放设置与选集")
                    }
                },
            ) {
                Column(
                    modifier = Modifier
                        .width(380.dp)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text("播放倍速", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(SPEED_OPTIONS) { _, speed ->
                            GlassPillTab(
                                title = "${speed}x",
                                isSelected = playbackSpeed == speed,
                                onClick = { playbackSpeed = speed },
                            )
                        }
                    }

                    Text("跳过片头", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(SKIP_OPTIONS) { _, sec ->
                            GlassPillTab(
                                title = if (sec == 0) "关" else "${sec}s",
                                isSelected = skipIntroSec == sec,
                                onClick = {
                                    skipIntroSec = sec
                                    Configs.vodSkipIntroSec = sec
                                },
                            )
                        }
                    }

                    Text("跳过片尾", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(SKIP_OPTIONS) { _, sec ->
                            GlassPillTab(
                                title = if (sec == 0) "关" else "${sec}s",
                                isSelected = skipOutroSec == sec,
                                onClick = {
                                    skipOutroSec = sec
                                    Configs.vodSkipOutroSec = sec
                                },
                            )
                        }
                    }

                    Text("切换剧集（${playback.line.episodes.size} 集）", style = MaterialTheme.typography.labelLarge)
                    playback.line.episodes.chunked(4).forEachIndexed { rowIdx, rowEps ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowEps.forEachIndexed { colIdx, ep ->
                                val epIdx = rowIdx * 4 + colIdx
                                val isCur = epIdx == currentIdx
                                Surface(
                                    onClick = {
                                        if (epIdx != currentIdx) {
                                            pendingSeekMs = 0L
                                            currentIdx = epIdx
                                        }
                                        showControlsDrawer = false
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .handleKeyEvents(onSelect = {
                                            if (epIdx != currentIdx) {
                                                pendingSeekMs = 0L
                                                currentIdx = epIdx
                                            }
                                            showControlsDrawer = false
                                        }),
                                    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(8.dp)),
                                    colors = ClickableSurfaceDefaults.colors(
                                        containerColor = if (isCur) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.12f),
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
                            repeat(4 - rowEps.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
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
