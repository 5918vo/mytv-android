package top.yogiczy.mytv.tv.ui.screens.vod

import android.content.Context
import android.view.SurfaceView
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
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
import androidx.compose.material.icons.filled.KeyboardArrowDown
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
import androidx.compose.runtime.snapshotFlow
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
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import top.yogiczy.mytv.core.data.entities.vod.VodCategory
import top.yogiczy.mytv.core.data.entities.vod.VodConfig
import top.yogiczy.mytv.core.data.entities.vod.VodDetail
import top.yogiczy.mytv.core.data.entities.vod.VodEpisode
import top.yogiczy.mytv.core.data.entities.vod.VodFavoriteItem
import top.yogiczy.mytv.core.data.entities.vod.VodFilterGroup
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

private enum class VodAspectMode(val label: String) {
    ORIGINAL("原始"),
    FILL("填充"),
    RATIO_16_9("16:9"),
    RATIO_4_3("4:3"),
}

private const val DEFAULT_BROWSER_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"

private val SPEED_OPTIONS = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
private val SKIP_OPTIONS = listOf(0, 60, 90, 120, 150, 180)

@Composable
private fun rememberVodImageModel(context: Context, rawUrl: String): ImageRequest {
    return remember(context, rawUrl) {
        val (parsedUrl, parsedHeaders) = VodRepository.parseHeaderUrl(rawUrl)
        val cleanUrl = if (parsedUrl.startsWith("//")) "https:$parsedUrl" else parsedUrl
        val builder = ImageRequest.Builder(context)
            .data(cleanUrl)
            .crossfade(220)
        parsedHeaders.forEach { (k, v) ->
            builder.addHeader(k, v)
        }
        if (cleanUrl.contains("doubanio.com", ignoreCase = true)) {
            if (parsedHeaders.keys.none { it.equals("Referer", ignoreCase = true) }) {
                builder.addHeader("Referer", "https://movie.douban.com/")
            }
            if (parsedHeaders.keys.none { it.equals("User-Agent", ignoreCase = true) }) {
                builder.addHeader("User-Agent", DEFAULT_BROWSER_UA)
            }
        }
        builder.build()
    }
}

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
    var filtersMap by remember { mutableStateOf<Map<String, List<VodFilterGroup>>>(emptyMap()) }
    var selectedFilters by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var items by remember { mutableStateOf<List<VodItem>>(emptyList()) }
    var currentPage by remember { mutableIntStateOf(1) }
    var pageCount by remember { mutableIntStateOf(1) }
    var autoLoadFailedPage by remember { mutableIntStateOf(-1) }
    var resetPosterScrollNonce by remember { mutableIntStateOf(0) }

    var detailLoading by remember { mutableStateOf(false) }
    var activeDetail by remember { mutableStateOf<Pair<VodSite, VodDetail>?>(null) }
    var lastRenderedDetail by remember { mutableStateOf<Pair<VodSite, VodDetail>?>(null) }
    var activeLineIdx by remember { mutableIntStateOf(0) }
    var activePlayback by remember { mutableStateOf<ActiveVodPlayback?>(null) }

    if (activeDetail != null) {
        lastRenderedDetail = activeDetail
    }

    var showSiteMenuDrawer by remember { mutableStateOf(false) }
    var showFilterDrawer by remember { mutableStateOf(false) }
    var showSearchDrawer by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<VodSearchResult>>(emptyList()) }
    var searchSearching by remember { mutableStateOf(false) }
    var searchTip by remember { mutableStateOf<String?>(null) }
    var searchJob by remember { mutableStateOf<Job?>(null) }
    var pendingAutoSearchExcludeKey by remember { mutableStateOf<String?>(null) }
    var lastSelectedSearchIdx by remember { mutableIntStateOf(-1) }
    val searchResultListState = rememberLazyListState()

    var showHistoryDrawer by remember { mutableStateOf(false) }
    var lastSelectedHistoryIdx by remember { mutableIntStateOf(-1) }
    val historyListState = rememberLazyListState()

    var showFavoriteDrawer by remember { mutableStateOf(false) }
    var lastSelectedFavoriteIdx by remember { mutableIntStateOf(-1) }
    val favoriteListState = rememberLazyListState()

    var returnDrawerAfterDetail by remember { mutableStateOf<String?>(null) }
    var drawerOpenedFrom by remember { mutableStateOf<String?>(null) }
    var vodToastMessage by remember { mutableStateOf<String?>(null) }
    var showSourceDrawer by remember { mutableStateOf(false) }
    var repoEntries by remember { mutableStateOf<List<VodRepoEntry>>(emptyList()) }

    var historyList by remember {
        mutableStateOf(Configs.vodHistoryList.filter { it.vodName.isNotBlank() })
    }
    var favoriteList by remember { mutableStateOf(Configs.vodFavoriteList) }
    var sourceList by remember { mutableStateOf(Configs.vodSourceList) }
    var emptySiteKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var emptyCategoryIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var loadJob by remember { mutableStateOf<Job?>(null) }
    var listJob by remember { mutableStateOf<Job?>(null) }
    val posterGridState = rememberLazyGridState()

    fun refreshValidHistory() {
        val cleaned = Configs.vodHistoryList.filter { it.vodName.isNotBlank() }
        if (cleaned.size != Configs.vodHistoryList.size) {
            Configs.vodHistoryList = cleaned
        }
        historyList = cleaned
    }

    LaunchedEffect(vodToastMessage) {
        if (vodToastMessage != null) {
            delay(3_500L)
            vodToastMessage = null
        }
    }

    fun runSearch(targetKeyword: String = searchQuery, excludeKey: String? = null) {
        val q = targetKeyword.trim()
        val sitesToSearch = vodConfig?.sites.orEmpty()
        if (sitesToSearch.isEmpty()) {
            searchTip = "点播源尚未加载完成，请稍候…"
            pendingAutoSearchExcludeKey = excludeKey
            return
        }
        if (q.isEmpty()) {
            searchTip = "请输入影片关键词"
            return
        }
        pendingAutoSearchExcludeKey = null
        searchJob?.cancel()
        searchSearching = true
        searchTip = null
        searchResults = emptyList()
        lastSelectedSearchIdx = -1
        searchJob = coroutineScope.launch {
            val found = VodRepository.searchAll(
                sites = sitesToSearch,
                keyword = q,
                excludeSiteKey = excludeKey,
            )
            searchResults = found
            if (found.isEmpty()) searchTip = "未找到「$q」相关影片"
            searchSearching = false
        }
    }

    fun openSearch(
        keyword: String = "",
        excludeSiteKey: String? = null,
        autoSearch: Boolean = false,
        openedFrom: String = "search",
    ) {
        val trimmed = keyword.trim()
        returnDrawerAfterDetail = null
        drawerOpenedFrom = openedFrom
        showSiteMenuDrawer = false
        showFilterDrawer = false
        showHistoryDrawer = false
        showFavoriteDrawer = false
        showSourceDrawer = false
        showSearchDrawer = true
        if (autoSearch && trimmed.isNotEmpty()) {
            searchQuery = trimmed
            lastSelectedSearchIdx = -1
            runSearch(trimmed, excludeSiteKey)
        } else if (trimmed.isNotEmpty()) {
            searchQuery = trimmed
            lastSelectedSearchIdx = -1
        } else {
            lastSelectedSearchIdx = -1
        }
    }

    fun restoreDrawer(drawerType: String?) {
        when (drawerType) {
            "search" -> showSearchDrawer = true
            "favorite" -> {
                favoriteList = Configs.vodFavoriteList
                showFavoriteDrawer = true
            }
            "history" -> {
                refreshValidHistory()
                showHistoryDrawer = true
            }
        }
    }

    suspend fun loadCategoryItems(
        site: VodSite,
        typeId: String,
        page: Int = 1,
        append: Boolean = false,
        extend: Map<String, String> = selectedFilters,
    ) {
        if (append) isLoadingMore = true else {
            isLoading = true
            autoLoadFailedPage = -1
        }
        errorMessage = null
        val res = VodRepository.fetchCategory(site, typeId, page = page, extend = extend)
        res.onSuccess { pageRes ->
            val prevSize = items.size
            val merged = if (append) (items + pageRes.items).distinctBy { it.id } else pageRes.items
            items = merged
            currentPage = pageRes.page
            pageCount = if (append && (pageRes.items.isEmpty() || merged.size == prevSize)) {
                currentPage
            } else {
                pageRes.pageCount
            }
            autoLoadFailedPage = -1
            if (!append) {
                resetPosterScrollNonce++
            }
            if (items.isEmpty()) {
                errorMessage = "该分类暂无影片"
            }
        }.onFailure { ex ->
            if (append) {
                autoLoadFailedPage = page
            } else {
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
        filtersMap = emptyMap()
        selectedFilters = emptyMap()
        items = emptyList()
        selectedCategoryId = ""
        emptyCategoryIds = emptySet()
        currentPage = 1
        pageCount = 1
        autoLoadFailedPage = -1
        val res = VodRepository.fetchHome(site)
        res.onSuccess { home ->
            categories = home.categories
            filtersMap = home.filters
            items = home.items
            if (items.isNotEmpty()) {
                // 同时拉一下首页 pageCount（兼容部分 CMS 首页未带总数）
                pageCount = if (site.type != 3 && home.items.size >= 18) 99 else 1
                resetPosterScrollNonce++
            } else if (categories.isNotEmpty()) {
                val firstCat = categories.first()
                selectedCategoryId = firstCat.id
                loadCategoryItems(site, firstCat.id, page = 1, append = false, extend = emptyMap())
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
            filtersMap = emptyMap()
            selectedFilters = emptyMap()
            items = emptyList()
            selectedSiteIdx = 0
            emptySiteKeys = emptySet()
            emptyCategoryIds = emptySet()
            autoLoadFailedPage = -1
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

    fun openDetail(
        site: VodSite,
        vodId: String,
        fallbackName: String = "",
        allowSearchFallback: Boolean = false,
        fromDrawer: String? = null,
    ) {
        if (vodId.startsWith("msearch:", ignoreCase = true) && fallbackName.isNotBlank()) {
            openSearch(
                keyword = fallbackName,
                excludeSiteKey = site.key,
                autoSearch = true,
                openedFrom = "poster",
            )
            return
        }
        detailLoading = true
        coroutineScope.launch {
            val res = VodRepository.fetchDetail(site, vodId)
            detailLoading = false
            res.onSuccess { detail ->
                if (detail.playLines.isEmpty() && allowSearchFallback) {
                    val searchTitle = detail.name.ifBlank { fallbackName }
                    if (searchTitle.isNotBlank()) {
                        openSearch(
                            keyword = searchTitle,
                            excludeSiteKey = site.key,
                            autoSearch = true,
                            openedFrom = "poster",
                        )
                        return@onSuccess
                    }
                }
                returnDrawerAfterDetail = fromDrawer
                activeLineIdx = 0
                activeDetail = site to detail
            }.onFailure { ex ->
                if (allowSearchFallback && fallbackName.isNotBlank()) {
                    openSearch(
                        keyword = fallbackName,
                        excludeSiteKey = site.key,
                        autoSearch = true,
                        openedFrom = "poster",
                    )
                } else {
                    val msg = "获取详情失败：${ex.message}"
                    vodToastMessage = msg
                    if (fromDrawer != null) {
                        restoreDrawer(fromDrawer)
                    }
                }
            }
        }
    }

    fun resumeFromHistory(history: VodHistoryItem, fromDrawer: String? = "history") {
        val site = VodSite(
            key = history.siteKey,
            name = history.siteName,
            api = history.siteApi,
            type = history.siteType,
            ext = history.siteExt,
            jar = history.siteJar,
        )
        detailLoading = true
        showHistoryDrawer = false
        coroutineScope.launch {
            val res = VodRepository.fetchDetail(site, history.vodId)
            detailLoading = false
            res.onSuccess { detail ->
                val matchedLine = detail.playLines.firstOrNull { it.name == history.lineName }
                    ?: detail.playLines.firstOrNull()
                returnDrawerAfterDetail = fromDrawer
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
                val msg = "恢复播放失败：${ex.message}"
                vodToastMessage = msg
                if (fromDrawer != null) {
                    restoreDrawer(fromDrawer)
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        refreshValidHistory()
        reloadAll()
    }

    // 若点播源刚加载完成且搜索抽屉正在等待自动搜索，立即触发一次
    LaunchedEffect(vodConfig?.sites?.size) {
        if (showSearchDrawer && searchQuery.isNotBlank() && searchResults.isEmpty() &&
            !searchSearching && !vodConfig?.sites.isNullOrEmpty() && searchTip != null
        ) {
            runSearch(searchQuery, pendingAutoSearchExcludeKey)
        }
    }

    // 监听手机网页端推送的点播搜索关键词
    LaunchedEffect(Unit) {
        HttpServer.vodSearchFlow.collect { pushedKeyword ->
            val trimmed = pushedKeyword.trim()
            if (trimmed.isNotEmpty()) {
                activePlayback = null
                activeDetail = null
                returnDrawerAfterDetail = null
                openSearch(
                    keyword = trimmed,
                    excludeSiteKey = null,
                    autoSearch = true,
                )
            }
        }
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
    val activeFilterGroups = remember(filtersMap, selectedCategoryId) {
        filtersMap[selectedCategoryId].orEmpty()
    }
    val activeFilterCount = remember(activeFilterGroups, selectedFilters) {
        activeFilterGroups.count { group ->
            val chosen = selectedFilters[group.key]
            if (chosen.isNullOrBlank()) {
                false
            } else {
                val defaultOpt = group.options.firstOrNull { it.value.isBlank() } ?: group.options.firstOrNull()
                chosen != defaultOpt?.value
            }
        }
    }
    val currentCategoryName = remember(visibleCategories, selectedCategoryId) {
        visibleCategories.firstOrNull { it.id == selectedCategoryId }?.name.orEmpty()
    }

    val categoryListState = rememberLazyListState()
    val siteSelectorRequester = remember { FocusRequester() }
    val searchBtnRequester = remember { FocusRequester() }
    val favoriteBtnRequester = remember { FocusRequester() }
    val historyBtnRequester = remember { FocusRequester() }
    val sourceBtnRequester = remember { FocusRequester() }
    val firstPosterRequester = remember { FocusRequester() }
    val catRequesters = remember(visibleCategories.size) { List(visibleCategories.size) { FocusRequester() } }
    var lastFocusedCatIdx by remember { mutableIntStateOf(0) }

    // 仅在网格已挂载且非加载态时将滚动位置重置到顶部，避免在 isLoading==true 时挂起死锁
    LaunchedEffect(resetPosterScrollNonce, isLoading) {
        if (!isLoading && items.isNotEmpty() && posterGridState.firstVisibleItemIndex > 0) {
            posterGridState.scrollToItem(0)
        }
    }

    // 滚动接近底部时自动加载下一页
    LaunchedEffect(
        posterGridState,
        currentSite,
        selectedCategoryId,
        selectedFilters,
        currentPage,
        pageCount,
        isLoading,
        isLoadingMore,
        autoLoadFailedPage,
        items.size,
    ) {
        val site = currentSite ?: return@LaunchedEffect
        if (isLoading || isLoadingMore || currentPage >= pageCount || items.isEmpty()) return@LaunchedEffect
        if (autoLoadFailedPage == currentPage + 1) return@LaunchedEffect
        snapshotFlow {
            posterGridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
        }
            .distinctUntilChanged()
            .collect { lastVisible ->
                if (lastVisible >= 0 && lastVisible >= items.size - 5 && !isLoading && !isLoadingMore &&
                    currentPage < pageCount && autoLoadFailedPage != currentPage + 1
                ) {
                    listJob?.cancel()
                    listJob = coroutineScope.launch {
                        loadCategoryItems(
                            site = site,
                            typeId = selectedCategoryId,
                            page = currentPage + 1,
                            append = true,
                            extend = selectedFilters,
                        )
                    }
                }
            }
    }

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

    fun focusTopBar() {
        if (currentSite != null) {
            siteSelectorRequester.saveRequestFocus()
        } else {
            searchBtnRequester.saveRequestFocus()
        }
    }

    fun focusCategoriesBand() {
        val catSelectedIdx = visibleCategories.indexOfFirst { it.id == selectedCategoryId }
        val target = catSelectedIdx.takeIf { it in catRequesters.indices } ?: lastFocusedCatIdx
        focusLazyItem(categoryListState, catRequesters, target)
    }

    fun focusPosterGrid() {
        if (items.isEmpty() || isLoading) return
        coroutineScope.launch {
            if (posterGridState.firstVisibleItemIndex > 0 &&
                posterGridState.layoutInfo.totalItemsCount > 0
            ) {
                posterGridState.scrollToItem(0)
                delay(25)
            }
            firstPosterRequester.saveRequestFocus()
        }
    }

    // 正在播放点播视频时全屏接管
    val playback = activePlayback
    if (playback != null) {
        VodPlayerOverlay(
            playback = playback,
            vodConfig = vodConfig,
            onHistoryUpdated = { refreshValidHistory() },
            onLineChanged = { activeLineIdx = it },
            onClose = {
                activePlayback = null
                refreshValidHistory()
                if (activeDetail == null && returnDrawerAfterDetail != null) {
                    val target = returnDrawerAfterDetail
                    returnDrawerAfterDetail = null
                    restoreDrawer(target)
                }
            },
        )
        return
    }

    val anyDrawerOpen = showSiteMenuDrawer || showFilterDrawer || showSearchDrawer || showHistoryDrawer || showFavoriteDrawer || showSourceDrawer
    val isDetailVisible = activeDetail != null
    var wasDetailVisible by remember { mutableStateOf(false) }
    var lastDrawerType by remember { mutableStateOf<String?>(null) }

    fun closeDetailPage() {
        activeDetail = null
        val target = returnDrawerAfterDetail
        returnDrawerAfterDetail = null
        if (target != null) {
            restoreDrawer(target)
        }
    }

    LaunchedEffect(isDetailVisible) {
        if (wasDetailVisible && !isDetailVisible && !anyDrawerOpen) {
            delay(30)
            if (items.isNotEmpty() && !isLoading) {
                focusPosterGrid()
            } else {
                focusTopBar()
            }
        }
        wasDetailVisible = isDetailVisible
    }

    LaunchedEffect(
        showSiteMenuDrawer,
        showFilterDrawer,
        showSearchDrawer,
        showHistoryDrawer,
        showFavoriteDrawer,
        showSourceDrawer,
    ) {
        val currentDrawer = when {
            showSiteMenuDrawer -> "site"
            showFilterDrawer -> "category"
            showSearchDrawer -> "search"
            showHistoryDrawer -> "history"
            showFavoriteDrawer -> "favorite"
            showSourceDrawer -> "source"
            else -> null
        }
        if (currentDrawer != null) {
            lastDrawerType = currentDrawer
        } else if (lastDrawerType != null && !detailLoading && !isDetailVisible) {
            val origin = drawerOpenedFrom ?: lastDrawerType
            lastDrawerType = null
            drawerOpenedFrom = null
            delay(30)
            when (origin) {
                "site" -> if (currentSite != null) siteSelectorRequester.saveRequestFocus() else searchBtnRequester.saveRequestFocus()
                "category" -> if (visibleCategories.isNotEmpty()) focusCategoriesBand() else focusTopBar()
                "poster" -> if (items.isNotEmpty() && !isLoading) focusPosterGrid() else focusTopBar()
                "favorite" -> favoriteBtnRequester.saveRequestFocus()
                "history" -> historyBtnRequester.saveRequestFocus()
                "source" -> sourceBtnRequester.saveRequestFocus()
                else -> searchBtnRequester.saveRequestFocus()
            }
        }
    }

    BackHandler(enabled = !isDetailVisible) {
        when {
            showSiteMenuDrawer -> showSiteMenuDrawer = false
            showFilterDrawer -> showFilterDrawer = false
            showSearchDrawer -> showSearchDrawer = false
            showHistoryDrawer -> showHistoryDrawer = false
            showFavoriteDrawer -> showFavoriteDrawer = false
            showSourceDrawer -> showSourceDrawer = false
            else -> onSwitchToLive()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .captureBackKey {
                when {
                    isDetailVisible -> closeDetailPage()
                    showSiteMenuDrawer -> showSiteMenuDrawer = false
                    showFilterDrawer -> showFilterDrawer = false
                    showSearchDrawer -> showSearchDrawer = false
                    showHistoryDrawer -> showHistoryDrawer = false
                    showFavoriteDrawer -> showFavoriteDrawer = false
                    showSourceDrawer -> showSourceDrawer = false
                    else -> onSwitchToLive()
                }
            }
            .background(
                Brush.verticalGradient(
                    0.0f to Color(0xFF0E1624),
                    1.0f to Color(0xFF070B12),
                )
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = 24.dp,
                    end = 24.dp,
                    top = 16.dp,
                    bottom = 12.dp,
                )
                .then(if (anyDrawerOpen || isDetailVisible) Modifier.focusProperties { canFocus = false } else Modifier),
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
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                ) {
                    Icon(Icons.Default.Movie, contentDescription = null, tint = Color.White)
                    Text(
                        text = "点播",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                    )
                    currentSite?.let { site ->
                        Text(
                            text = "·",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White.copy(alpha = 0.42f),
                        )
                        VodSiteSelectorPill(
                            siteName = site.name,
                            siteCount = sites.size,
                            modifier = Modifier
                                .focusRequester(siteSelectorRequester)
                                .focusOnLaunched()
                                .onPreviewKeyEvent { ev ->
                                    if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                    when (ev.key) {
                                        Key.DirectionRight -> {
                                            searchBtnRequester.saveRequestFocus()
                                            true
                                        }
                                        Key.DirectionDown -> {
                                            when {
                                                visibleCategories.isNotEmpty() -> focusCategoriesBand()
                                                items.isNotEmpty() -> focusPosterGrid()
                                            }
                                            true
                                        }
                                        else -> false
                                    }
                                },
                            onClick = {
                                if (sites.isNotEmpty()) {
                                    drawerOpenedFrom = "site"
                                    showSiteMenuDrawer = true
                                }
                            },
                        )
                    }
                }

                Row(
                    modifier = Modifier.onPreviewKeyEvent { ev ->
                        if (ev.type == KeyEventType.KeyDown && ev.key == Key.DirectionDown) {
                            when {
                                visibleCategories.isNotEmpty() -> focusCategoriesBand()
                                items.isNotEmpty() -> focusPosterGrid()
                            }
                            true
                        } else false
                    },
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    GlassActionButton(
                        modifier = Modifier
                            .focusRequester(searchBtnRequester)
                            .then(if (currentSite == null) Modifier.focusOnLaunched() else Modifier)
                            .onPreviewKeyEvent { ev ->
                                if (ev.type == KeyEventType.KeyDown && ev.key == Key.DirectionLeft && currentSite != null) {
                                    siteSelectorRequester.saveRequestFocus()
                                    true
                                } else false
                            },
                        icon = Icons.Default.Search,
                        label = "搜索",
                        borderless = true,
                        onClick = {
                            openSearch(
                                keyword = "",
                                excludeSiteKey = null,
                                autoSearch = false,
                                openedFrom = "search",
                            )
                        },
                    )
                    GlassActionButton(
                        modifier = Modifier.focusRequester(favoriteBtnRequester),
                        icon = Icons.Default.Favorite,
                        label = "收藏",
                        borderless = true,
                        onClick = {
                            favoriteList = Configs.vodFavoriteList
                            lastSelectedFavoriteIdx = -1
                            returnDrawerAfterDetail = null
                            drawerOpenedFrom = "favorite"
                            showFavoriteDrawer = true
                        },
                    )
                    GlassActionButton(
                        modifier = Modifier.focusRequester(historyBtnRequester),
                        icon = Icons.Default.History,
                        label = "历史",
                        borderless = true,
                        onClick = {
                            refreshValidHistory()
                            lastSelectedHistoryIdx = -1
                            returnDrawerAfterDetail = null
                            drawerOpenedFrom = "history"
                            showHistoryDrawer = true
                        },
                    )
                    GlassActionButton(
                        modifier = Modifier.focusRequester(sourceBtnRequester),
                        icon = Icons.Default.SwapHoriz,
                        label = "换源",
                        borderless = true,
                        onClick = {
                            sourceList = Configs.vodSourceList
                            drawerOpenedFrom = "source"
                            showSourceDrawer = true
                        },
                    )
                    GlassActionButton(
                        icon = Icons.Default.Refresh,
                        label = "刷新",
                        borderless = true,
                        onClick = { reloadAll() },
                    )
                    GlassActionButton(
                        icon = Icons.Default.LiveTv,
                        label = "直播",
                        borderless = true,
                        onClick = onSwitchToLive,
                    )
                }
            }

            // 第二行：横向分类胶囊 Tab（当前选中分类含筛选时带 ▾ 徽标，再次点击打开筛选抽屉）
            if (visibleCategories.isNotEmpty() && currentSite != null) {
                LazyRow(
                    state = categoryListState,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(visibleCategories, key = { idx, c -> "${idx}_${c.id}" }) { idx, cat ->
                        val isCatSelected = cat.id == selectedCategoryId
                        val hasCatFilters = isCatSelected && activeFilterGroups.isNotEmpty()
                        val chipTitle = if (hasCatFilters && activeFilterCount > 0) {
                            "${cat.name} ($activeFilterCount)"
                        } else {
                            cat.name
                        }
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
                                            if (idx < visibleCategories.lastIndex) {
                                                focusLazyItem(categoryListState, catRequesters, idx + 1)
                                            }
                                            true
                                        }
                                        Key.DirectionUp -> {
                                            focusTopBar()
                                            true
                                        }
                                        Key.DirectionDown -> {
                                            if (items.isNotEmpty()) focusPosterGrid()
                                            true
                                        }
                                        else -> false
                                    }
                                },
                            title = chipTitle,
                            isSelected = isCatSelected,
                            showDropdownChevron = hasCatFilters,
                            onClick = {
                                if (isCatSelected) {
                                    if (activeFilterGroups.isNotEmpty()) {
                                        drawerOpenedFrom = "category"
                                        showFilterDrawer = true
                                    }
                                } else {
                                    selectedCategoryId = cat.id
                                    selectedFilters = emptyMap()
                                    autoLoadFailedPage = -1
                                    listJob?.cancel()
                                    listJob = coroutineScope.launch {
                                        loadCategoryItems(
                                            currentSite,
                                            cat.id,
                                            page = 1,
                                            append = false,
                                            extend = emptyMap(),
                                        )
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
                            state = posterGridState,
                            columns = GridCells.Fixed(5),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                        ) {
                            itemsIndexed(items, key = { idx, item -> "${idx}_${item.id}" }) { idx, item ->
                                VodPosterCard(
                                    modifier = Modifier
                                        .then(if (idx == 0) Modifier.focusRequester(firstPosterRequester) else Modifier)
                                        .onPreviewKeyEvent { ev ->
                                            if (ev.type == KeyEventType.KeyDown && ev.key == Key.DirectionUp && idx < 5) {
                                                when {
                                                    visibleCategories.isNotEmpty() -> focusCategoriesBand()
                                                    else -> focusTopBar()
                                                }
                                                true
                                            } else false
                                        },
                                    item = item,
                                    onClick = {
                                        val site = currentSite ?: return@VodPosterCard
                                        if (item.id.startsWith("msearch:", ignoreCase = true)) {
                                            openSearch(
                                                keyword = item.name,
                                                excludeSiteKey = site.key,
                                                autoSearch = true,
                                                openedFrom = "poster",
                                            )
                                        } else {
                                            openDetail(
                                                site = site,
                                                vodId = item.id,
                                                fallbackName = item.name,
                                                allowSearchFallback = true,
                                            )
                                        }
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
                                                    autoLoadFailedPage = -1
                                                    listJob?.cancel()
                                                    listJob = coroutineScope.launch {
                                                        loadCategoryItems(
                                                            currentSite,
                                                            selectedCategoryId,
                                                            page = currentPage + 1,
                                                            append = true,
                                                            extend = selectedFilters,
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

        // 顶部站点胶囊选择菜单（左侧液态玻璃抽屉）
        if (showSiteMenuDrawer) {
            Drawer(
                position = DrawerPosition.Start,
                onDismissRequest = { showSiteMenuDrawer = false },
                header = { Text("切换站点（${sites.size}）") },
            ) {
                VodSiteMenuDrawerContent(
                    sites = sites,
                    selectedSiteIdx = safeSiteIdx,
                    onSelectSite = { idx, site ->
                        showSiteMenuDrawer = false
                        if (selectedSiteIdx != idx) {
                            selectedSiteIdx = idx
                            listJob?.cancel()
                            listJob = coroutineScope.launch { loadSiteHome(site) }
                        }
                    },
                )
            }
        }

        // 分类筛选右侧抽屉（草稿状态 + 一键应用 / 重置）
        if (showFilterDrawer && activeFilterGroups.isNotEmpty() && currentSite != null) {
            fun resetFiltersAndClose() {
                showFilterDrawer = false
                if (selectedFilters.isNotEmpty()) {
                    selectedFilters = emptyMap()
                    autoLoadFailedPage = -1
                    listJob?.cancel()
                    listJob = coroutineScope.launch {
                        loadCategoryItems(
                            site = currentSite,
                            typeId = selectedCategoryId,
                            page = 1,
                            append = false,
                            extend = emptyMap(),
                        )
                    }
                }
            }

            Drawer(
                position = DrawerPosition.End,
                onDismissRequest = { showFilterDrawer = false },
                header = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = null)
                        Text(
                            text = if (currentCategoryName.isNotBlank()) "筛选 · $currentCategoryName" else "筛选",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
            ) {
                VodFilterDrawerContent(
                    filterGroups = activeFilterGroups,
                    initialFilters = selectedFilters,
                    onReset = { resetFiltersAndClose() },
                    onApply = { draft ->
                        showFilterDrawer = false
                        if (draft != selectedFilters) {
                            selectedFilters = draft
                            autoLoadFailedPage = -1
                            listJob?.cancel()
                            listJob = coroutineScope.launch {
                                loadCategoryItems(
                                    site = currentSite,
                                    typeId = selectedCategoryId,
                                    page = 1,
                                    append = false,
                                    extend = draft,
                                )
                            }
                        }
                    },
                )
            }
        }

        // 跨站点聚合搜索抽屉（状态提升至 VodScreen，进出详情页自动保留查询、结果与焦点位置）
        if (showSearchDrawer) {
            Drawer(
                position = DrawerPosition.End,
                onDismissRequest = { showSearchDrawer = false },
                header = { Text("聚合搜索") },
            ) {
                VodSearchDrawerContent(
                    keyword = searchQuery,
                    onKeywordChange = { searchQuery = it },
                    searching = searchSearching,
                    tip = searchTip,
                    results = searchResults,
                    listState = searchResultListState,
                    initialFocusIdx = lastSelectedSearchIdx,
                    onSearch = { runSearch(searchQuery, excludeKey = null) },
                    onItemSelected = { idx, site, item ->
                        lastSelectedSearchIdx = idx
                        detailLoading = true
                        showSearchDrawer = false
                        openDetail(
                            site = site,
                            vodId = item.id,
                            fallbackName = item.name,
                            allowSearchFallback = false,
                            fromDrawer = "search",
                        )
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
                    listState = favoriteListState,
                    initialFocusIdx = lastSelectedFavoriteIdx,
                    onOpen = { idx, fav ->
                        lastSelectedFavoriteIdx = idx
                        detailLoading = true
                        showFavoriteDrawer = false
                        openDetail(
                            site = VodSite(
                                key = fav.siteKey,
                                name = fav.siteName,
                                api = fav.siteApi,
                                type = fav.siteType,
                                ext = fav.siteExt,
                                jar = fav.siteJar,
                            ),
                            vodId = fav.vodId,
                            fallbackName = fav.vodName,
                            allowSearchFallback = false,
                            fromDrawer = "favorite",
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
                    listState = historyListState,
                    initialFocusIdx = lastSelectedHistoryIdx,
                    onResume = { idx, item ->
                        lastSelectedHistoryIdx = idx
                        resumeFromHistory(item, fromDrawer = "history")
                    },
                    onClear = {
                        Configs.vodHistoryList = emptyList()
                        historyList = emptyList()
                        lastSelectedHistoryIdx = -1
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

        // 全屏影片详情页（带轻快淡入/淡出过渡，退出时禁止焦点拦截并无损恢复抽屉/网格焦点）
        AnimatedVisibility(
            visible = isDetailVisible,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(140)),
            modifier = Modifier
                .fillMaxSize()
                .zIndex(15f)
                .then(if (!isDetailVisible) Modifier.focusProperties { canFocus = false } else Modifier),
        ) {
            val detailState = activeDetail ?: lastRenderedDetail
            if (detailState != null) {
                val (site, detail) = detailState
                val saved = historyList.firstOrNull {
                    it.siteApi == site.api && it.vodId == detail.id
                }
                val isFavorited = favoriteList.any {
                    it.siteApi == site.api && it.vodId == detail.id
                }
                VodDetailPage(
                    modifier = Modifier.fillMaxSize(),
                    siteName = site.name,
                    detail = detail,
                    savedHistory = saved,
                    isFavorited = isFavorited,
                    backEnabled = isDetailVisible,
                    onBack = { closeDetailPage() },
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
                    onSearchOtherSources = {
                        activeDetail = null
                        openSearch(
                            keyword = detail.name,
                            excludeSiteKey = site.key,
                            autoSearch = true,
                        )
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
            }
        }

        // 顶部居中错误提示横幅（位于所有抽屉之上，不被遮罩压暗或遮挡底部列表）
        AnimatedVisibility(
            visible = vodToastMessage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 72.dp)
                .zIndex(20f),
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF7F1D1D).copy(alpha = 0.96f))
                    .border(1.dp, Color(0xFFFCA5A5).copy(alpha = 0.45f), RoundedCornerShape(50))
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = vodToastMessage.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun VodSiteSelectorPill(
    siteName: String,
    siteCount: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val pillShape = remember { RoundedCornerShape(50) }
    var isFocused by remember { mutableStateOf(false) }

    Surface(
        onClick = onClick,
        modifier = modifier
            .widthIn(max = 260.dp)
            .zIndex(if (isFocused) 1f else 0f)
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(pillShape),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.Transparent,
            contentColor = Color.White.copy(alpha = 0.9f),
            focusedContainerColor = Color.White.copy(alpha = 0.94f),
            focusedContentColor = Color.Black,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border.None,
            focusedBorder = Border.None,
        ),
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = siteName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (siteCount > 1) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = "切换站点",
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun VodSiteMenuDrawerContent(
    sites: List<VodSite>,
    selectedSiteIdx: Int,
    onSelectSite: (Int, VodSite) -> Unit,
) {
    val safeSelectedIdx = selectedSiteIdx.coerceIn(0, (sites.size - 1).coerceAtLeast(0))
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = (safeSelectedIdx - 2).coerceAtLeast(0),
    )
    val pillShape = remember { RoundedCornerShape(50) }

    Column(
        modifier = Modifier
            .width(340.dp)
            .fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "点击胶囊切换点播站点 · 按返回关闭",
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.62f),
        )

        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(vertical = 4.dp, horizontal = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(sites, key = { idx, s -> "${idx}_${s.key}" }) { idx, site ->
                val isSelected = idx == safeSelectedIdx
                var isFocused by remember { mutableStateOf(false) }
                Surface(
                    onClick = { onSelectSite(idx, site) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(if (isFocused) 1f else 0f)
                        .onFocusChanged { isFocused = it.isFocused }
                        .then(if (idx == safeSelectedIdx) Modifier.focusOnLaunched() else Modifier),
                    shape = ClickableSurfaceDefaults.shape(pillShape),
                    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = if (isSelected) Color(0xFF2563EB).copy(alpha = 0.55f) else Color.White.copy(alpha = 0.08f),
                        contentColor = Color.White.copy(alpha = if (isSelected) 1f else 0.88f),
                        focusedContainerColor = Color.White,
                        focusedContentColor = Color.Black,
                    ),
                    border = ClickableSurfaceDefaults.border(
                        border = Border(LiquidGlass.borderStroke(width = 1.dp, selected = isSelected)),
                        focusedBorder = Border(LiquidGlass.borderStroke(width = 1.5.dp, focused = true)),
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (isSelected) "● ${site.name}" else site.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VodFilterDrawerContent(
    filterGroups: List<VodFilterGroup>,
    initialFilters: Map<String, String>,
    onReset: () -> Unit,
    onApply: (Map<String, String>) -> Unit,
) {
    var draftFilters by remember(initialFilters) { mutableStateOf(initialFilters) }

    Column(
        modifier = Modifier
            .width(440.dp)
            .fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            filterGroups.forEachIndexed { gIdx, group ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (group.name.isNotBlank()) {
                        Text(
                            text = group.name,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.78f),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        group.options.forEachIndexed { optIdx, opt ->
                            val currentVal = draftFilters[group.key]
                            val isSelected = if (currentVal == null) {
                                opt.value.isBlank() || (optIdx == 0 && group.options.none { it.value.isBlank() })
                            } else {
                                currentVal == opt.value
                            }
                            GlassPillTab(
                                modifier = if (gIdx == 0 && optIdx == 0) Modifier.focusOnLaunched() else Modifier,
                                title = opt.name,
                                isSelected = isSelected,
                                compact = true,
                                onClick = {
                                    val updated = draftFilters.toMutableMap()
                                    if (opt.value.isBlank()) {
                                        updated.remove(group.key)
                                    } else {
                                        updated[group.key] = opt.value
                                    }
                                    draftFilters = updated
                                },
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassPillTab(
                title = "重置",
                isSelected = false,
                onClick = onReset,
            )
            Spacer(modifier = Modifier.weight(1f))
            Button(
                onClick = { onApply(draftFilters) },
                contentPadding = PaddingValues(horizontal = 22.dp, vertical = 8.dp),
                shape = ButtonDefaults.shape(shape = RoundedCornerShape(50)),
                colors = ButtonDefaults.colors(
                    containerColor = Color(0xFF2563EB).copy(alpha = 0.85f),
                    contentColor = Color.White,
                    focusedContainerColor = Color.White,
                    focusedContentColor = Color.Black,
                ),
            ) {
                Text(
                    text = "应用筛选",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun VodSearchDrawerContent(
    keyword: String,
    onKeywordChange: (String) -> Unit,
    searching: Boolean,
    tip: String?,
    results: List<VodSearchResult>,
    listState: LazyListState,
    initialFocusIdx: Int = -1,
    onSearch: () -> Unit,
    onItemSelected: (Int, VodSite, VodItem) -> Unit,
) {
    val validFocusIdx = initialFocusIdx.takeIf { it in results.indices } ?: -1

    LaunchedEffect(results, validFocusIdx) {
        if (results.isNotEmpty() && listState.layoutInfo.totalItemsCount > 0) {
            if (validFocusIdx in results.indices) {
                val isVisible = listState.layoutInfo.visibleItemsInfo.any { it.index == validFocusIdx }
                if (!isVisible) {
                    listState.scrollToItem((validFocusIdx - 2).coerceAtLeast(0))
                }
            } else if (listState.firstVisibleItemIndex > 0) {
                listState.scrollToItem(0)
            }
        }
    }

    Column(
        modifier = Modifier
            .width(440.dp)
            .fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "跨站并发搜索可用点播源",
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
                    onValueChange = onKeywordChange,
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                    cursorBrush = SolidColor(Color.White),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            GlassActionButton(
                modifier = if (validFocusIdx < 0) Modifier.focusOnLaunched() else Modifier,
                icon = Icons.Default.Search,
                label = "搜索",
                onClick = onSearch,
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
            Text(tip, color = Color.White.copy(alpha = 0.7f))
        }

        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(
                results,
                key = { idx, res -> "${idx}_${res.site.api}_${res.item.id}" },
            ) { idx, res ->
                val item = res.item
                Surface(
                    onClick = { onItemSelected(idx, res.site, item) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (idx == validFocusIdx) Modifier.focusOnLaunched() else Modifier),
                    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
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
    listState: LazyListState,
    initialFocusIdx: Int = -1,
    onOpen: (Int, VodFavoriteItem) -> Unit,
    onRemove: (VodFavoriteItem) -> Unit,
) {
    val focusIdx = initialFocusIdx.takeIf { it in favoriteList.indices } ?: 0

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

        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(
                favoriteList,
                key = { idx, f -> "${idx}_${f.siteApi}_${f.vodId}" },
            ) { idx, fav ->
                Surface(
                    onClick = { onOpen(idx, fav) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (idx == focusIdx) Modifier.focusOnLaunched() else Modifier)
                        .handleKeyEvents(
                            onLongSelect = { onRemove(fav) },
                        ),
                    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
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
    listState: LazyListState,
    initialFocusIdx: Int = -1,
    onResume: (Int, VodHistoryItem) -> Unit,
    onClear: () -> Unit,
) {
    val focusIdx = initialFocusIdx.takeIf { it in historyList.indices } ?: 0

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

        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(historyList, key = { idx, h -> "${idx}_${h.siteApi}_${h.vodId}" }) { idx, h ->
                val ratio = if (h.durationMs > 0L) {
                    (h.positionMs.toFloat() / h.durationMs.toFloat()).coerceIn(0f, 1f)
                } else 0f

                Surface(
                    onClick = { onResume(idx, h) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (idx == focusIdx) Modifier.focusOnLaunched() else Modifier),
                    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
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

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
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
                        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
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
                    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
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
    borderless: Boolean = false,
    onClick: () -> Unit,
) {
    if (borderless) {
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
                containerColor = Color.Transparent,
                contentColor = Color.White.copy(alpha = 0.88f),
                focusedContainerColor = Color.White.copy(alpha = 0.94f),
                focusedContentColor = Color.Black,
            ),
            border = ClickableSurfaceDefaults.border(
                border = Border.None,
                focusedBorder = Border.None,
            ),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp))
                Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
        }
        return
    }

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
    compact: Boolean = false,
    showDropdownChevron: Boolean = false,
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
        if (showDropdownChevron) {
            Row(
                modifier = if (compact) {
                    Modifier.padding(start = 10.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
                } else {
                    Modifier.padding(start = 14.dp, end = 9.dp, top = 6.dp, bottom = 6.dp)
                },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = title,
                    style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                )
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = "打开筛选",
                    modifier = Modifier.size(16.dp),
                )
            }
        } else {
            Text(
                text = title,
                style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                modifier = if (compact) {
                    Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                } else {
                    Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                },
            )
        }
    }
}

@Composable
private fun VodPosterCard(
    item: VodItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }
    val cardShape = remember { RoundedCornerShape(12.dp) }
    val posterTopShape = remember { RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp) }

    Card(
        onClick = onClick,
        modifier = modifier
            .zIndex(if (isFocused) 1f else 0f)
            .onFocusChanged { isFocused = it.isFocused },
        shape = CardDefaults.shape(shape = cardShape),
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
                    .clip(posterTopShape)
                    .background(Color(0xFF162033)),
            ) {
                if (item.pic.isNotBlank()) {
                    val imageModel = rememberVodImageModel(LocalContext.current, item.pic)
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
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = 0.72f))
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }
            }
            Text(
                text = item.name,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = 20.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            )
        }
    }
}

@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VodDetailPage(
    modifier: Modifier = Modifier,
    siteName: String,
    detail: VodDetail,
    savedHistory: VodHistoryItem?,
    isFavorited: Boolean,
    backEnabled: Boolean = true,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSearchOtherSources: () -> Unit,
    selectedLineIdx: Int,
    onLineSelected: (Int) -> Unit,
    onEpisodeSelected: (VodPlayLine, Int, Long) -> Unit,
) {
    val context = LocalContext.current
    val posterModel = if (detail.pic.isNotBlank()) rememberVodImageModel(context, detail.pic) else null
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

    BackHandler(enabled = backEnabled) { onBack() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(if (backEnabled) Modifier.captureBackKey { onBack() } else Modifier)
            .background(Color(0xFF070B12)),
    ) {
        // 全屏暗化海报背景 + 液态暗角渐变
        if (posterModel != null) {
            AsyncImage(
                model = posterModel,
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
                if (posterModel != null) {
                    AsyncImage(
                        model = posterModel,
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

                        GlassActionButton(
                            icon = Icons.Default.SwapHoriz,
                            label = "换源",
                            onClick = onSearchOtherSources,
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

                        val hasLongEpisodeNames = visibleEpisodes.any { it.name.length > 10 }
                        if (hasLongEpisodeNames) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                visibleEpisodes.forEachIndexed { localIdx, ep ->
                                    val epIdx = startIdx + localIdx
                                    val isLastWatched = savedHistory?.lineName == line.name &&
                                        savedHistory.episodeIdx == epIdx
                                    Surface(
                                        onClick = { onEpisodeSelected(line, epIdx, 0L) },
                                        modifier = Modifier.widthIn(min = 96.dp, max = 340.dp),
                                        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                                        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.03f),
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
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        )
                                    }
                                }
                            }
                        } else {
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
}

@OptIn(UnstableApi::class)
@Composable
private fun VodPlayerOverlay(
    playback: ActiveVodPlayback,
    vodConfig: VodConfig?,
    onHistoryUpdated: () -> Unit,
    onLineChanged: (Int) -> Unit = {},
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val lines = playback.detail.playLines
    val initialLineIdx = remember(playback) {
        lines.indexOfFirst { it.name == playback.line.name }.takeIf { it >= 0 } ?: 0
    }
    var currentLineIdx by remember { mutableIntStateOf(initialLineIdx) }
    var currentIdx by remember {
        val initEps = (lines.getOrNull(initialLineIdx) ?: playback.line).episodes
        mutableIntStateOf(playback.initialEpisodeIdx.coerceIn(0, initEps.lastIndex.coerceAtLeast(0)))
    }
    var pendingSeekMs by remember { mutableLongStateOf(playback.initialPositionMs) }
    var currentPosMs by remember { mutableLongStateOf(playback.initialPositionMs) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var aspectMode by remember { mutableStateOf(VodAspectMode.ORIGINAL) }
    var videoAspectRatio by remember { mutableFloatStateOf(16f / 9f) }
    var skipIntroSec by remember { mutableIntStateOf(Configs.vodSkipIntroSec) }
    var skipOutroSec by remember { mutableIntStateOf(Configs.vodSkipOutroSec) }
    var showControlsDrawer by remember { mutableStateOf(false) }
    var playerError by remember { mutableStateOf<String?>(null) }
    var isResolving by remember { mutableStateOf(false) }
    var resolvingText by remember { mutableStateOf("正在解析播放地址…") }
    var isPlaying by remember { mutableStateOf(false) }
    var hasPlaybackStarted by remember { mutableStateOf(false) }
    var osdVisible by remember { mutableStateOf(true) }
    var osdResetToken by remember { mutableIntStateOf(0) }

    var lastPlayUrl by remember { mutableStateOf("") }
    var lastPlayParse by remember { mutableIntStateOf(0) }
    var activePlayUrl by remember { mutableStateOf("") }
    var activePlayHeaders by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var forcedHlsAttempted by remember { mutableStateOf(false) }
    var availableQualities by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var activeQualityIdx by remember { mutableIntStateOf(0) }
    var triedQualityIndices by remember { mutableStateOf<Set<Int>>(emptySet()) }

    val playerFocusRequester = remember { FocusRequester() }
    val currentLine: VodPlayLine = lines.getOrNull(currentLineIdx) ?: playback.line
    val safeEpisodeIdx = currentIdx.coerceIn(0, currentLine.episodes.lastIndex.coerceAtLeast(0))
    val episode: VodEpisode? = currentLine.episodes.getOrNull(safeEpisodeIdx)
    val allLineNames = remember(playback.detail.playLines) {
        playback.detail.playLines.map { it.name }
    }

    fun activeLine(): VodPlayLine = lines.getOrNull(currentLineIdx) ?: playback.line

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

    fun startExoPlayer(
        url: String,
        headers: Map<String, String>,
        forceHls: Boolean = false,
    ) {
        activePlayUrl = url
        activePlayHeaders = headers
        lastPlayUrl = url
        val ua = headers.entries
            .firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }?.value
        val otherHeaders = headers
            .filterKeys { !it.equals("User-Agent", ignoreCase = true) }
        httpFactory.setUserAgent(ua ?: "okhttp/3.12.11")
        httpFactory.setDefaultRequestProperties(otherHeaders)
        val mediaItem = MediaItem.fromUri(url)
        if (forceHls) {
            val hlsSource = HlsMediaSource.Factory(
                DefaultDataSource.Factory(context, httpFactory)
            )
                .setAllowChunklessPreparation(true)
                .createMediaSource(mediaItem)
            exoPlayer.setMediaSource(hlsSource)
        } else {
            exoPlayer.setMediaItem(mediaItem)
        }
        exoPlayer.setPlaybackSpeed(playbackSpeed)
        exoPlayer.prepare()
    }

    fun isExtensionlessHttpUrl(url: String): Boolean {
        if (!url.startsWith("http", ignoreCase = true)) return false
        val path = url.substringBefore('?').substringBefore('#')
        val lastSeg = path.substringAfterLast('/', "")
        return !lastSeg.contains('.')
    }

    fun saveProgress(idx: Int = currentIdx) {
        if (!hasPlaybackStarted) return
        if (playback.detail.name.isBlank()) return
        val line = activeLine()
        if (line.episodes.isEmpty()) return
        val safeIdx = idx.coerceIn(0, line.episodes.lastIndex)
        val epName = line.episodes[safeIdx].name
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
                lineName = line.name,
                episodeIdx = safeIdx,
                episodeName = epName,
                positionMs = pos,
                durationMs = dur,
            )
        )
        onHistoryUpdated()
    }

    // OSD 4 秒无操作自动隐藏（暂停 / 解析中 / 报错 / 抽屉打开时常显）
    val shouldKeepOsdVisible = !isPlaying || isResolving || playerError != null || showControlsDrawer
    LaunchedEffect(osdResetToken, shouldKeepOsdVisible) {
        osdVisible = true
        if (!shouldKeepOsdVisible) {
            delay(4_000L)
            osdVisible = false
        }
    }

    // 关闭控制抽屉后焦点回到播放器根容器
    LaunchedEffect(showControlsDrawer) {
        if (!showControlsDrawer) {
            delay(30)
            playerFocusRequester.saveRequestFocus()
        }
    }

    DisposableEffect(Unit) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    val ratio = (videoSize.width.toFloat() * videoSize.pixelWidthHeightRatio) / videoSize.height.toFloat()
                    if (ratio in 0.25f..4.0f) {
                        videoAspectRatio = ratio
                    }
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    playerError = null
                    val wasStarted = hasPlaybackStarted
                    hasPlaybackStarted = true
                    val target = if (pendingSeekMs > 0L) {
                        pendingSeekMs
                    } else if (skipIntroSec > 0) {
                        skipIntroSec * 1000L
                    } else 0L
                    if (target > 0L) {
                        exoPlayer.seekTo(target)
                        pendingSeekMs = 0L
                    }
                    if (!wasStarted) {
                        saveProgress()
                    }
                } else if (playbackState == Player.STATE_ENDED) {
                    val line = activeLine()
                    if (currentIdx < line.episodes.lastIndex) {
                        pendingSeekMs = 0L
                        currentIdx++
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                // 1) 无后缀或容器无法识别时，自动强制以 HLS (chunkless) 重试一次
                val shouldRetryAsHls = !forcedHlsAttempted &&
                    activePlayUrl.startsWith("http", ignoreCase = true) &&
                    (
                        error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
                            error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ||
                            (error.errorCode == PlaybackException.ERROR_CODE_IO_UNSPECIFIED &&
                                isExtensionlessHttpUrl(activePlayUrl))
                        )
                if (shouldRetryAsHls) {
                    forcedHlsAttempted = true
                    playerError = null
                    startExoPlayer(activePlayUrl, activePlayHeaders, forceHls = true)
                    return
                }

                // 2) 若返回多清晰度/多线路 extraUrls，自动依次回退到下一个未尝试的地址
                if (availableQualities.size > 1) {
                    val nextIdx = availableQualities.indices.firstOrNull { it !in triedQualityIndices }
                    if (nextIdx != null) {
                        val nextUrl = availableQualities[nextIdx].second
                        if (nextUrl.isNotBlank()) {
                            activeQualityIdx = nextIdx
                            triedQualityIndices = triedQualityIndices + nextIdx
                            forcedHlsAttempted = false
                            playerError = null
                            startExoPlayer(nextUrl, activePlayHeaders, forceHls = false)
                            return
                        }
                    }
                }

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

    LaunchedEffect(currentLineIdx, safeEpisodeIdx, episode?.url) {
        val ep = episode ?: return@LaunchedEffect
        playerError = null
        hasPlaybackStarted = false
        currentPosMs = pendingSeekMs
        durationMs = 0L
        availableQualities = emptyList()
        activeQualityIdx = 0
        triedQualityIndices = emptySet()
        forcedHlsAttempted = false

        isResolving = true
        resolvingText = "正在解析播放地址…"
        val resolved = VodRepository.resolvePlayUrl(
            site = playback.site,
            flag = currentLine.name,
            episodeUrl = ep.url,
            allFlags = allLineNames,
            config = vodConfig,
        )
        resolved.onSuccess { playRes ->
            lastPlayUrl = playRes.url
            lastPlayParse = playRes.parse
            if (playRes.url.isBlank()) {
                isResolving = false
                playerError = "未获取到有效播放地址"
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
                    ads = vodConfig?.ads.orEmpty(),
                    clickJs = playRes.click,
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
                availableQualities = playRes.extraUrls
                activeQualityIdx = 0
                triedQualityIndices = setOf(0)
                playRes
            }

            isResolving = false
            startExoPlayer(finalResult.url, finalResult.headers, forceHls = false)
        }.onFailure { ex ->
            isResolving = false
            playerError = "解析播放地址失败：${ex.message}"
        }
    }

    LaunchedEffect(playbackSpeed) {
        exoPlayer.setPlaybackSpeed(playbackSpeed)
    }

    // 每 2 秒刷新底部进度条，每 6 秒保存断点，并自动跳过片尾
    LaunchedEffect(currentLineIdx, currentIdx, skipOutroSec) {
        var tick = 0
        while (true) {
            delay(2_000L)
            tick++
            currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.coerceAtLeast(0L)

            val line = activeLine()
            if (skipOutroSec > 0 && durationMs > 0L &&
                currentIdx < line.episodes.lastIndex &&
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

    val surfaceModifier = when (aspectMode) {
        VodAspectMode.ORIGINAL -> Modifier.aspectRatio(videoAspectRatio)
        VodAspectMode.FILL -> Modifier.fillMaxSize()
        VodAspectMode.RATIO_16_9 -> Modifier.aspectRatio(16f / 9f)
        VodAspectMode.RATIO_4_3 -> Modifier.aspectRatio(4f / 3f)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .captureBackKey {
                if (showControlsDrawer) {
                    showControlsDrawer = false
                } else {
                    saveProgress()
                    onClose()
                }
            }
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                osdResetToken++
                if (showControlsDrawer) return@onPreviewKeyEvent false
                when (ev.key) {
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                        true
                    }
                    Key.DirectionUp, Key.Menu -> {
                        showControlsDrawer = true
                        true
                    }
                    Key.DirectionDown -> true
                    Key.DirectionLeft -> {
                        val target = (exoPlayer.currentPosition - 15_000L).coerceAtLeast(0L)
                        exoPlayer.seekTo(target)
                        currentPosMs = target
                        true
                    }
                    Key.DirectionRight -> {
                        val dur = exoPlayer.duration
                        val target = exoPlayer.currentPosition + 15_000L
                        val clamped = if (dur > 0) target.coerceAtMost(dur) else target
                        exoPlayer.seekTo(clamped)
                        currentPosMs = clamped
                        true
                    }
                    else -> false
                }
            }
            .focusRequester(playerFocusRequester)
            .focusable(),
    ) {
        AndroidView(
            modifier = Modifier
                .align(Alignment.Center)
                .then(surfaceModifier),
            factory = { ctx ->
                SurfaceView(ctx).also { sv ->
                    exoPlayer.setVideoSurfaceView(sv)
                }
            },
        )

        if (isResolving) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 108.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF0E1624).copy(alpha = 0.88f))
                    .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(50))
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.22f),
                    strokeWidth = 3.dp,
                )
                Text(resolvingText, style = MaterialTheme.typography.bodyMedium, color = Color.White)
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
                    text = "可按 ▲ 切换线路或剧集，或按 返回 退出",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.55f),
                )
            }
        }

        // 顶部标题栏（4 秒无操作自动隐藏）
        AnimatedVisibility(
            visible = osdVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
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
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = Color.White)
                    Text(
                        text = "${playback.detail.name} · ${episode?.name.orEmpty()}",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (lines.size > 1) {
                        Text(
                            text = currentLine.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.65f),
                            maxLines = 1,
                        )
                    }
                    val currentQualityLabel = availableQualities.getOrNull(activeQualityIdx)?.first
                    if (availableQualities.size > 1 && !currentQualityLabel.isNullOrBlank()) {
                        Text(
                            text = currentQualityLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF93C5FD),
                            maxLines = 1,
                        )
                    }
                    if (playbackSpeed != 1.0f) {
                        Text(
                            text = "${playbackSpeed}x",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF60A5FA),
                            maxLines = 1,
                        )
                    }
                }
                Text(
                    text = "▲ 设置/线路/选集 · OK 暂停 · ◀▶ ±15s · 返回 退出",
                    style = MaterialTheme.typography.labelSmall,
                    color = LocalContentColor.current.copy(alpha = 0.72f),
                    maxLines = 1,
                )
            }
        }

        // 底部可视化播放进度条（4 秒无操作自动隐藏）
        AnimatedVisibility(
            visible = osdVisible && durationMs > 0L,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(),
        ) {
            val ratio = if (durationMs > 0L) (currentPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
            Column(
                modifier = Modifier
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

        // 播中控制抽屉（线路 / 画质 / 画面比例 / 倍速 / 跳过片头尾 / 切集）
        if (showControlsDrawer) {
            val hasLinesSection = lines.size > 1
            val hasQualitySection = availableQualities.size > 1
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
                    if (hasLinesSection) {
                        Text("播放线路", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(lines) { lIdx, line ->
                                GlassPillTab(
                                    modifier = if (lIdx == currentLineIdx) Modifier.focusOnLaunched() else Modifier,
                                    title = line.name,
                                    isSelected = lIdx == currentLineIdx,
                                    onClick = {
                                        if (lIdx != currentLineIdx) {
                                            pendingSeekMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                                            currentLineIdx = lIdx
                                            currentIdx = safeEpisodeIdx.coerceIn(0, line.episodes.lastIndex.coerceAtLeast(0))
                                            onLineChanged(lIdx)
                                        }
                                        showControlsDrawer = false
                                    },
                                )
                            }
                        }
                    }

                    if (hasQualitySection) {
                        Text("清晰度 / 多路地址", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(availableQualities) { qIdx, (label, qUrl) ->
                                GlassPillTab(
                                    modifier = if (!hasLinesSection && qIdx == activeQualityIdx) Modifier.focusOnLaunched() else Modifier,
                                    title = label,
                                    isSelected = qIdx == activeQualityIdx,
                                    onClick = {
                                        if (qIdx != activeQualityIdx && qUrl.isNotBlank()) {
                                            pendingSeekMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                                            activeQualityIdx = qIdx
                                            triedQualityIndices = setOf(qIdx)
                                            forcedHlsAttempted = false
                                            playerError = null
                                            startExoPlayer(qUrl, activePlayHeaders, forceHls = false)
                                        }
                                        showControlsDrawer = false
                                    },
                                )
                            }
                        }
                    }

                    Text("画面比例", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(VodAspectMode.entries) { _, mode ->
                            GlassPillTab(
                                modifier = if (!hasLinesSection && !hasQualitySection && mode == aspectMode) {
                                    Modifier.focusOnLaunched()
                                } else Modifier,
                                title = mode.label,
                                isSelected = aspectMode == mode,
                                onClick = { aspectMode = mode },
                            )
                        }
                    }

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

                    Text("切换剧集（${currentLine.episodes.size} 集）", style = MaterialTheme.typography.labelLarge)
                    currentLine.episodes.chunked(4).forEachIndexed { rowIdx, rowEps ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowEps.forEachIndexed { colIdx, ep ->
                                val epIdx = rowIdx * 4 + colIdx
                                val isCur = epIdx == safeEpisodeIdx
                                Surface(
                                    onClick = {
                                        if (epIdx != safeEpisodeIdx) {
                                            pendingSeekMs = 0L
                                            currentIdx = epIdx
                                        }
                                        showControlsDrawer = false
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .handleKeyEvents(onSelect = {
                                            if (epIdx != safeEpisodeIdx) {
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
