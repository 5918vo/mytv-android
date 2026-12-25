package top.yogiczy.mytv.tv.ui.screens.vod

import android.view.SurfaceView
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import kotlinx.coroutines.launch
import top.yogiczy.mytv.core.data.entities.vod.VodCategory
import top.yogiczy.mytv.core.data.entities.vod.VodConfig
import top.yogiczy.mytv.core.data.entities.vod.VodDetail
import top.yogiczy.mytv.core.data.entities.vod.VodEpisode
import top.yogiczy.mytv.core.data.entities.vod.VodItem
import top.yogiczy.mytv.core.data.entities.vod.VodPlayLine
import top.yogiczy.mytv.core.data.entities.vod.VodSite
import top.yogiczy.mytv.core.data.repositories.vod.VodRepository
import top.yogiczy.mytv.tv.ui.material.CircularProgressIndicator
import top.yogiczy.mytv.tv.ui.material.Drawer
import top.yogiczy.mytv.tv.ui.material.DrawerPosition
import top.yogiczy.mytv.tv.ui.rememberChildPadding
import top.yogiczy.mytv.tv.utlis.HttpServer
import top.yogiczy.mytv.tv.ui.utils.Configs
import top.yogiczy.mytv.tv.ui.utils.LiquidGlass
import top.yogiczy.mytv.tv.ui.utils.captureBackKey
import top.yogiczy.mytv.tv.ui.utils.focusOnLaunched
import top.yogiczy.mytv.tv.ui.utils.handleKeyEvents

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
    var activeDetail by remember { mutableStateOf<VodDetail?>(null) }
    var activeLineIdx by remember { mutableIntStateOf(0) }

    var playingLine by remember { mutableStateOf<VodPlayLine?>(null) }
    var playingEpisodeIdx by remember { mutableIntStateOf(0) }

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

    fun reloadAll() {
        sourceUrl = Configs.vodSourceUrl
        coroutineScope.launch {
            isLoading = true
            errorMessage = null
            vodConfig = null
            categories = emptyList()
            items = emptyList()
            selectedSiteIdx = 0

            val configRes = VodRepository.fetchConfig(sourceUrl)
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

    LaunchedEffect(Unit) {
        reloadAll()
    }

    val sites = vodConfig?.sites.orEmpty()
    val currentSite = sites.getOrNull(selectedSiteIdx)

    // 正在播放点播视频时全屏接管
    val line = playingLine
    if (line != null && line.episodes.isNotEmpty()) {
        VodPlayerOverlay(
            title = activeDetail?.name ?: "点播",
            line = line,
            initialEpisodeIdx = playingEpisodeIdx,
            onClose = { playingLine = null },
        )
        return
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .captureBackKey {
                if (activeDetail != null) {
                    activeDetail = null
                } else {
                    onSwitchToLive()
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
            // 顶部导航栏：标题 + 切换直播 + 刷新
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
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassActionButton(
                        icon = Icons.Default.Refresh,
                        label = "刷新",
                        onClick = { reloadAll() },
                    )
                    GlassActionButton(
                        modifier = Modifier.focusOnLaunched(),
                        icon = Icons.Default.LiveTv,
                        label = "切回直播",
                        onClick = onSwitchToLive,
                    )
                }
            }

            // 多站点切换（超过 1 个直连点播站时显示）
            if (sites.size > 1) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(sites, key = { idx, s -> "${idx}_${s.key}" }) { idx, site ->
                        val isSelected = idx == selectedSiteIdx
                        GlassPillTab(
                            title = site.name,
                            isSelected = isSelected,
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
                        val isSelected = cat.id == selectedCategoryId
                        GlassPillTab(
                            title = cat.name,
                            isSelected = isSelected,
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

            // 主内容区：加载 / 错误提示 / 海报墙网格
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
                                        detailLoading = true
                                        coroutineScope.launch {
                                            val res = VodRepository.fetchDetail(site, item.id)
                                            detailLoading = false
                                            res.onSuccess { detail ->
                                                activeLineIdx = 0
                                                activeDetail = detail
                                            }.onFailure { ex ->
                                                errorMessage = "获取详情失败：${ex.message}"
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

        // 详情与选集液态玻璃抽屉
        activeDetail?.let { detail ->
            Drawer(
                position = DrawerPosition.End,
                onDismissRequest = { activeDetail = null },
                header = { Text(detail.name) },
            ) {
                VodDetailDrawerContent(
                    detail = detail,
                    selectedLineIdx = activeLineIdx,
                    onLineSelected = { activeLineIdx = it },
                    onEpisodeSelected = { playLine, epIdx ->
                        playingLine = playLine
                        playingEpisodeIdx = epIdx
                    },
                )
            }
        }
    }
}

@Composable
private fun GlassActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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
            horizontalArrangement = Arrangement.spacedBy(6.dp),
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
    selectedLineIdx: Int,
    onLineSelected: (Int) -> Unit,
    onEpisodeSelected: (VodPlayLine, Int) -> Unit,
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
                        Surface(
                            onClick = { onEpisodeSelected(line, epIdx) },
                            modifier = Modifier
                                .weight(1f)
                                .handleKeyEvents(onSelect = { onEpisodeSelected(line, epIdx) }),
                            shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(8.dp)),
                            colors = ClickableSurfaceDefaults.colors(
                                containerColor = Color.White.copy(alpha = 0.12f),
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
    title: String,
    line: VodPlayLine,
    initialEpisodeIdx: Int,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    var currentIdx by remember { mutableIntStateOf(initialEpisodeIdx.coerceIn(0, line.episodes.lastIndex)) }
    val episode: VodEpisode = line.episodes[currentIdx]

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            playWhenReady = true
        }
    }

    DisposableEffect(Unit) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED && currentIdx < line.episodes.lastIndex) {
                    currentIdx++
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(episode.url) {
        exoPlayer.setMediaItem(MediaItem.fromUri(episode.url))
        exoPlayer.prepare()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusOnLaunched()
            .captureBackKey { onClose() }
            .handleKeyEvents(
                onSelect = {
                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                },
                onLeft = {
                    exoPlayer.seekTo((exoPlayer.currentPosition - 15_000L).coerceAtLeast(0L))
                },
                onRight = {
                    val dur = exoPlayer.duration
                    val target = exoPlayer.currentPosition + 15_000L
                    exoPlayer.seekTo(if (dur > 0) target.coerceAtMost(dur) else target)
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
                        0.0f to Color.Black.copy(alpha = 0.7f),
                        1.0f to Color.Transparent,
                    )
                )
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = Color.White)
            Text(
                text = "$title · ${episode.name}",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "OK 暂停/继续 · ◀▶ 快退/快进15s · 返回 退出",
                style = MaterialTheme.typography.labelSmall,
                color = LocalContentColor.current.copy(alpha = 0.7f),
            )
        }
    }
}
