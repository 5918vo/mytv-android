package top.yogiczy.mytv.tv.ui.screens.vod

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import top.yogiczy.mytv.core.data.entities.vod.VodFavoriteItem
import top.yogiczy.mytv.core.data.entities.vod.VodFilterGroup
import top.yogiczy.mytv.core.data.entities.vod.VodHistoryItem
import top.yogiczy.mytv.core.data.entities.vod.VodItem
import top.yogiczy.mytv.core.data.entities.vod.VodRepoEntry
import top.yogiczy.mytv.core.data.entities.vod.VodSearchResult
import top.yogiczy.mytv.core.data.entities.vod.VodSite
import top.yogiczy.mytv.core.data.utils.Constants
import top.yogiczy.mytv.tv.ui.material.CircularProgressIndicator
import top.yogiczy.mytv.tv.ui.utils.LiquidGlass
import top.yogiczy.mytv.tv.ui.utils.focusOnLaunched
import top.yogiczy.mytv.tv.ui.utils.handleKeyEvents
import top.yogiczy.mytv.tv.utlis.HttpServer

@Composable
internal fun VodSiteMenuDrawerContent(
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
internal fun VodFilterDrawerContent(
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

@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VodSearchDrawerContent(
    keyword: String,
    onKeywordChange: (String) -> Unit,
    searching: Boolean,
    tip: String?,
    results: List<VodSearchResult>,
    searchHistory: List<String>,
    listState: LazyListState,
    initialFocusIdx: Int = -1,
    onSearch: () -> Unit,
    onHistoryClick: (String) -> Unit,
    onClearHistory: () -> Unit,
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
            text = "跨站并发搜索 · 也可在手机访问 ${HttpServer.serverUrl} 一键推送",
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.6f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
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

        // 搜索历史胶囊（无搜索结果且未在搜索中时展示，遥控器一键复搜）
        if (!searching && results.isEmpty() && searchHistory.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "最近搜索",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.72f),
                    )
                    GlassPillTab(
                        title = "清空",
                        isSelected = false,
                        compact = true,
                        onClick = onClearHistory,
                    )
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    searchHistory.forEach { term ->
                        GlassPillTab(
                            title = term,
                            isSelected = false,
                            compact = true,
                            onClick = { onHistoryClick(term) },
                        )
                    }
                }
            }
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
internal fun VodFavoriteDrawerContent(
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
internal fun VodHistoryDrawerContent(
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
internal fun VodSourceDrawerContent(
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
