package top.yogiczy.mytv.tv.ui.screens.vod

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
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
import top.yogiczy.mytv.tv.ui.material.CircularProgressIndicator
import top.yogiczy.mytv.tv.ui.material.Drawer
import top.yogiczy.mytv.tv.ui.material.DrawerPosition
import top.yogiczy.mytv.tv.ui.utils.Configs
import top.yogiczy.mytv.tv.ui.utils.LiquidGlass
import top.yogiczy.mytv.tv.ui.utils.captureBackKey
import top.yogiczy.mytv.tv.ui.utils.focusOnLaunched
import top.yogiczy.mytv.tv.ui.utils.saveRequestFocus
import top.yogiczy.mytv.tv.utlis.HttpServer

@Composable
fun VodScreen(
    modifier: Modifier = Modifier,
    onSwitchToLive: () -> Unit = {},
) {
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
    var searchHistoryList by remember { mutableStateOf(Configs.vodSearchHistory) }
    val searchResultListState = rememberLazyListState()

    var showHistoryDrawer by remember { mutableStateOf(false) }
    var lastSelectedHistoryIdx by remember { mutableIntStateOf(-1) }
    val historyListState = rememberLazyListState()

    var showFavoriteDrawer by remember { mutableStateOf(false) }
    var lastSelectedFavoriteIdx by remember { mutableIntStateOf(-1) }
    val favoriteListState = rememberLazyListState()

    var returnDrawerAfterDetail by remember { mutableStateOf<String?>(null) }
    var openedFromContinueWatching by remember { mutableStateOf(false) }
    var pendingFocusContinueWatching by remember { mutableStateOf(false) }
    var initialTopBarFocused by remember { mutableStateOf(false) }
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
        Configs.addVodSearchHistory(q)
        searchHistoryList = Configs.vodSearchHistory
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
        searchHistoryList = Configs.vodSearchHistory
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
            "search" -> {
                searchHistoryList = Configs.vodSearchHistory
                showSearchDrawer = true
            }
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
                    vodToastMessage = "获取详情失败：${ex.message}"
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
                openedFromContinueWatching = false
                vodToastMessage = "恢复播放失败：${ex.message}"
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
                    openedFrom = "search",
                )
            }
        }
    }

    // 监听手机网页端直推视频链接（投屏直播）
    LaunchedEffect(Unit) {
        HttpServer.vodDirectPlayFlow.collect { req ->
            val url = req.url.trim()
            if (url.startsWith("http", ignoreCase = true)) {
                val hasMultiBiliEpisodes = req.bilibiliEpisodes.size > 1 && req.bilibiliBvid.isNotBlank()
                val initialEpIdx = if (hasMultiBiliEpisodes) {
                    req.initialEpisodeIdx.coerceIn(0, req.bilibiliEpisodes.lastIndex)
                } else {
                    0
                }
                val initialEpName = if (hasMultiBiliEpisodes) {
                    req.bilibiliEpisodes[initialEpIdx].name
                } else {
                    ""
                }
                val rawTitle = req.title.ifBlank { "手机推送视频" }
                val cleanTitle = if (hasMultiBiliEpisodes) {
                    rawTitle
                        .replace(Regex("\\s*\\[[^\\]]+\\]\\s*$"), "")
                        .let { t ->
                            if (initialEpName.isNotBlank() && t.endsWith(" · $initialEpName")) {
                                t.removeSuffix(" · $initialEpName")
                            } else {
                                t
                            }
                        }
                        .ifBlank { rawTitle }
                } else {
                    rawTitle
                }
                val castLine = if (hasMultiBiliEpisodes) {
                    VodPlayLine(
                        name = "B站选集",
                        episodes = req.bilibiliEpisodes.map { ep ->
                            val epBvid = ep.bvid.ifBlank { req.bilibiliBvid }
                            VodEpisode(
                                name = ep.name,
                                url = "bili://$epBvid/${ep.cid}",
                            )
                        },
                    )
                } else {
                    VodPlayLine(
                        name = "手机推流",
                        episodes = listOf(VodEpisode(name = "直连播放", url = url)),
                    )
                }
                val castDetail = VodDetail(
                    id = "cast_${System.currentTimeMillis()}",
                    name = cleanTitle,
                    playLines = listOf(castLine),
                )
                val castSite = VodSite(key = "direct_cast", name = "手机推送", api = url, type = 1)
                showSiteMenuDrawer = false
                showFilterDrawer = false
                showSearchDrawer = false
                showHistoryDrawer = false
                showFavoriteDrawer = false
                showSourceDrawer = false
                activeDetail = null
                returnDrawerAfterDetail = null
                activePlayback = ActiveVodPlayback(
                    site = castSite,
                    detail = castDetail,
                    line = castLine,
                    initialEpisodeIdx = initialEpIdx,
                    initialPositionMs = 0L,
                    directPlayUrl = url,
                    directPlayHeaders = req.headers,
                    directAudioUrl = req.audioUrl.trim(),
                    isDirectCast = true,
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
    val continueWatchingItems = remember(historyList, activeFilterCount) {
        if (Configs.vodContinueWatchingShow && activeFilterCount == 0) {
            historyList.filter { it.positionMs > 0L }.take(8)
        } else {
            emptyList()
        }
    }

    val categoryListState = rememberLazyListState()
    val continueListState = rememberLazyListState()
    val siteSelectorRequester = remember { FocusRequester() }
    val searchBtnRequester = remember { FocusRequester() }
    val favoriteBtnRequester = remember { FocusRequester() }
    val historyBtnRequester = remember { FocusRequester() }
    val sourceBtnRequester = remember { FocusRequester() }
    val firstPosterRequester = remember { FocusRequester() }
    val catRequesters = remember(visibleCategories.size) { List(visibleCategories.size) { FocusRequester() } }
    val continueRequesters = remember(continueWatchingItems.size) { List(continueWatchingItems.size) { FocusRequester() } }
    var lastFocusedCatIdx by remember { mutableIntStateOf(0) }
    var lastFocusedContinueIdx by remember { mutableIntStateOf(0) }

    // 仅在网格已挂载且非加载态时将滚动位置重置到顶部，避免在 isLoading==true 时挂起死锁
    LaunchedEffect(resetPosterScrollNonce, isLoading) {
        if (!isLoading && items.isNotEmpty() && posterGridState.firstVisibleItemIndex > 0) {
            posterGridState.scrollToItem(0)
        }
    }

    // 滚动接近底部时自动加载下一页
    val gridHeaderCount = if (continueWatchingItems.isNotEmpty()) 1 else 0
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
        gridHeaderCount,
    ) {
        val site = currentSite ?: return@LaunchedEffect
        if (isLoading || isLoadingMore || currentPage >= pageCount || items.isEmpty()) return@LaunchedEffect
        if (autoLoadFailedPage == currentPage + 1) return@LaunchedEffect
        snapshotFlow {
            posterGridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
        }
            .distinctUntilChanged()
            .collect { lastVisible ->
                if (lastVisible >= 0 && lastVisible >= gridHeaderCount + items.size - 5 &&
                    !isLoading && !isLoadingMore &&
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

    fun focusContinueWatchingBand() {
        if (continueRequesters.isEmpty()) return
        val target = lastFocusedContinueIdx.coerceIn(0, continueRequesters.lastIndex)
        focusLazyItem(continueListState, continueRequesters, target)
    }

    fun focusPosterGrid() {
        if (items.isEmpty() || isLoading) return
        coroutineScope.launch {
            if (posterGridState.firstVisibleItemIndex > gridHeaderCount &&
                posterGridState.layoutInfo.totalItemsCount > 0
            ) {
                posterGridState.scrollToItem(gridHeaderCount)
                delay(25)
            }
            firstPosterRequester.saveRequestFocus()
        }
    }

    fun focusContentStart() {
        if (isLoading) return
        if (continueWatchingItems.isNotEmpty()) {
            coroutineScope.launch {
                if (posterGridState.firstVisibleItemIndex > 0 &&
                    posterGridState.layoutInfo.totalItemsCount > 0
                ) {
                    posterGridState.scrollToItem(0)
                    delay(25)
                }
                focusContinueWatchingBand()
            }
        } else {
            focusPosterGrid()
        }
    }

    // 正在播放点播视频时全屏接管（key 保证连续 DLNA/网页投屏新视频时干净重建播放器状态）
    val playback = activePlayback
    if (playback != null) {
        key(playback.detail.id, playback.site.key) {
            VodPlayerOverlay(
                playback = playback,
                vodConfig = vodConfig,
                onHistoryUpdated = { refreshValidHistory() },
                onLineChanged = { activeLineIdx = it },
                onSearchOtherSources = {
                    val targetName = playback.detail.name
                    val excludeKey = playback.site.key
                    activePlayback = null
                    activeDetail = null
                    openedFromContinueWatching = false
                    refreshValidHistory()
                    openSearch(
                        keyword = targetName,
                        excludeSiteKey = excludeKey,
                        autoSearch = true,
                        openedFrom = "search",
                    )
                },
                onClose = {
                    activePlayback = null
                    refreshValidHistory()
                    if (activeDetail == null && returnDrawerAfterDetail != null) {
                        val target = returnDrawerAfterDetail
                        returnDrawerAfterDetail = null
                        openedFromContinueWatching = false
                        restoreDrawer(target)
                    } else if (activeDetail == null && openedFromContinueWatching) {
                        openedFromContinueWatching = false
                        lastFocusedContinueIdx = 0
                        pendingFocusContinueWatching = true
                    } else if (activeDetail == null) {
                        initialTopBarFocused = false
                    }
                },
            )
        }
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
            openedFromContinueWatching = false
            restoreDrawer(target)
        } else if (openedFromContinueWatching) {
            openedFromContinueWatching = false
            pendingFocusContinueWatching = true
        }
    }

    // 首次进入点播聚焦顶部站点选择；从「继续观看」返回时等待 LazyVerticalGrid 挂载完成再精准聚焦到对应卡片
    LaunchedEffect(
        currentSite != null,
        pendingFocusContinueWatching,
        isDetailVisible,
        anyDrawerOpen,
        isLoading,
        continueWatchingItems.size,
    ) {
        if (isDetailVisible || anyDrawerOpen) return@LaunchedEffect
        if (pendingFocusContinueWatching) {
            if (isLoading) return@LaunchedEffect
            withFrameNanos { }
            withFrameNanos { }
            if (continueWatchingItems.isNotEmpty()) {
                if (posterGridState.firstVisibleItemIndex > 0 &&
                    posterGridState.layoutInfo.totalItemsCount > 0
                ) {
                    posterGridState.scrollToItem(0)
                    withFrameNanos { }
                }
                val target = lastFocusedContinueIdx.coerceIn(0, continueRequesters.lastIndex)
                var focused = false
                repeat(6) {
                    if (!focused) {
                        val req = continueRequesters.getOrNull(target)
                        if (req != null) {
                            try {
                                req.requestFocus()
                                focused = true
                            } catch (_: Throwable) {
                                withFrameNanos { }
                            }
                        } else {
                            withFrameNanos { }
                        }
                    }
                }
                if (!focused) focusContinueWatchingBand()
            } else if (items.isNotEmpty()) {
                focusPosterGrid()
            } else {
                focusTopBar()
            }
            pendingFocusContinueWatching = false
            initialTopBarFocused = true
        } else if (!initialTopBarFocused && currentSite != null) {
            initialTopBarFocused = true
            withFrameNanos { }
            siteSelectorRequester.saveRequestFocus()
        }
    }

    LaunchedEffect(isDetailVisible) {
        if (wasDetailVisible && !isDetailVisible && !anyDrawerOpen && !pendingFocusContinueWatching) {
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
            // 第一行：顶部无边框导航栏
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
                                                else -> focusContentStart()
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
                                else -> focusContentStart()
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
                                            focusContentStart()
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
                            // 首页「继续观看」快速续播横栏
                            if (continueWatchingItems.isNotEmpty()) {
                                item(key = "continue_watching_strip", span = { GridItemSpan(5) }) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = "继续观看",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White.copy(alpha = 0.88f),
                                        )
                                        LazyRow(
                                            state = continueListState,
                                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                                        ) {
                                            itemsIndexed(
                                                continueWatchingItems,
                                                key = { idx, h -> "cw_${idx}_${h.siteApi}_${h.vodId}" },
                                            ) { idx, h ->
                                                VodContinueWatchingCard(
                                                    history = h,
                                                    modifier = Modifier
                                                        .focusRequester(continueRequesters[idx])
                                                        .onFocusChanged { if (it.isFocused) lastFocusedContinueIdx = idx }
                                                        .onPreviewKeyEvent { ev ->
                                                            if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                                            when (ev.key) {
                                                                Key.DirectionLeft -> {
                                                                    if (idx > 0) focusLazyItem(continueListState, continueRequesters, idx - 1)
                                                                    true
                                                                }
                                                                Key.DirectionRight -> {
                                                                    if (idx < continueWatchingItems.lastIndex) {
                                                                        focusLazyItem(continueListState, continueRequesters, idx + 1)
                                                                    }
                                                                    true
                                                                }
                                                                Key.DirectionUp -> {
                                                                    if (visibleCategories.isNotEmpty()) focusCategoriesBand() else focusTopBar()
                                                                    true
                                                                }
                                                                Key.DirectionDown -> {
                                                                    if (items.isNotEmpty()) firstPosterRequester.saveRequestFocus()
                                                                    true
                                                                }
                                                                else -> false
                                                            }
                                                        },
                                                    onClick = {
                                                        lastFocusedContinueIdx = idx
                                                        openedFromContinueWatching = true
                                                        resumeFromHistory(h, fromDrawer = null)
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            itemsIndexed(items, key = { idx, item -> "${idx}_${item.id}" }) { idx, item ->
                                VodPosterCard(
                                    modifier = Modifier
                                        .then(if (idx == 0) Modifier.focusRequester(firstPosterRequester) else Modifier)
                                        .onPreviewKeyEvent { ev ->
                                            if (ev.type == KeyEventType.KeyDown && ev.key == Key.DirectionUp && idx < 5) {
                                                when {
                                                    continueWatchingItems.isNotEmpty() -> {
                                                        coroutineScope.launch {
                                                            if (posterGridState.firstVisibleItemIndex > 0) {
                                                                posterGridState.scrollToItem(0)
                                                                delay(25)
                                                            }
                                                            focusContinueWatchingBand()
                                                        }
                                                    }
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
                    searchHistory = searchHistoryList,
                    listState = searchResultListState,
                    initialFocusIdx = lastSelectedSearchIdx,
                    onSearch = { runSearch(searchQuery, excludeKey = null) },
                    onHistoryClick = { term ->
                        searchQuery = term
                        runSearch(term, excludeKey = null)
                    },
                    onClearHistory = {
                        Configs.clearVodSearchHistory()
                        searchHistoryList = emptyList()
                    },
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
                            openedFrom = "search",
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
