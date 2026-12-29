package top.yogiczy.mytv.tv.ui.screens.vod

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import top.yogiczy.mytv.core.data.entities.vod.VodDetail
import top.yogiczy.mytv.core.data.entities.vod.VodHistoryItem
import top.yogiczy.mytv.core.data.entities.vod.VodPlayLine
import top.yogiczy.mytv.tv.ui.utils.LiquidGlass
import top.yogiczy.mytv.tv.ui.utils.captureBackKey
import top.yogiczy.mytv.tv.ui.utils.focusOnLaunched

@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VodDetailPage(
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
    var isReversed by remember(detail.id, safeLineIdx) { mutableStateOf(false) }

    val matchedHistoryLine = savedHistory?.let { h ->
        lines.firstOrNull { it.name == h.lineName } ?: lines.firstOrNull()
    }
    val canResume = savedHistory != null && savedHistory.positionMs > 0L &&
        matchedHistoryLine != null && savedHistory.episodeIdx in matchedHistoryLine.episodes.indices

    val indexedEpisodes = remember(currentLine, isReversed) {
        val list = currentLine?.episodes?.mapIndexed { idx, ep -> idx to ep }.orEmpty()
        if (isReversed) list.reversed() else list
    }

    val initialChunkIdx = remember(detail.id, safeLineIdx, isReversed, savedHistory?.episodeIdx, savedHistory?.lineName) {
        if (currentLine != null && savedHistory != null && savedHistory.lineName == currentLine.name) {
            val pos = indexedEpisodes.indexOfFirst { (realIdx, _) -> realIdx == savedHistory.episodeIdx }
            if (pos >= 0) pos / chunkSize else 0
        } else 0
    }
    var selectedChunkIdx by remember(detail.id, safeLineIdx, isReversed, initialChunkIdx) {
        mutableIntStateOf(initialChunkIdx)
    }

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
                .padding(
                    start = 28.dp,
                    end = 28.dp,
                    top = 20.dp,
                    bottom = 24.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 顶部固定导航栏（固定在滚动容器外，避免自动聚焦「继续观看/立即播放」时被顶出屏幕）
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

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {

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
                                modifier = Modifier.focusOnLaunched(),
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
                                modifier = Modifier.focusOnLaunched(),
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

            // 下半屏：线路切换 + 正/倒序 + 分段选集网格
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
                        val total = indexedEpisodes.size
                        val chunkCount = (total + chunkSize - 1) / chunkSize
                        val safeChunkIdx = selectedChunkIdx.coerceIn(0, (chunkCount - 1).coerceAtLeast(0))
                        val startPos = safeChunkIdx * chunkSize
                        val endPos = (startPos + chunkSize).coerceAtMost(total)
                        val visibleEpisodes = indexedEpisodes.subList(startPos, endPos)

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "选集（共 $total 集）",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White.copy(alpha = 0.9f),
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (total > 1) {
                                GlassPillTab(
                                    title = if (isReversed) "倒序" else "正序",
                                    isSelected = isReversed,
                                    compact = true,
                                    onClick = { isReversed = !isReversed },
                                )
                            }
                            if (chunkCount > 1) {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    itemsIndexed(List(chunkCount) { it }) { cIdx, _ ->
                                        val sPos = cIdx * chunkSize
                                        val ePos = ((cIdx + 1) * chunkSize - 1).coerceAtMost(total - 1)
                                        val firstEpNo = indexedEpisodes[sPos].first + 1
                                        val lastEpNo = indexedEpisodes[ePos].first + 1
                                        GlassPillTab(
                                            title = "$firstEpNo-$lastEpNo",
                                            isSelected = cIdx == safeChunkIdx,
                                            onClick = { selectedChunkIdx = cIdx },
                                        )
                                    }
                                }
                            }
                        }

                        val hasLongEpisodeNames = visibleEpisodes.any { (_, ep) -> ep.name.length > 10 }
                        if (hasLongEpisodeNames) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                visibleEpisodes.forEach { (realEpIdx, ep) ->
                                    val isLastWatched = savedHistory?.lineName == line.name &&
                                        savedHistory.episodeIdx == realEpIdx
                                    val watchedRatio = if (isLastWatched && savedHistory != null && savedHistory.durationMs > 0L) {
                                        (savedHistory.positionMs.toFloat() / savedHistory.durationMs.toFloat()).coerceIn(0f, 1f)
                                    } else 0f
                                    Surface(
                                        onClick = { onEpisodeSelected(line, realEpIdx, 0L) },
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
                                        Column {
                                            Text(
                                                text = if (isLastWatched) "▶ ${ep.name}" else ep.name,
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            )
                                            if (watchedRatio > 0f) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(3.dp)
                                                        .background(Color.White.copy(alpha = 0.16f)),
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth(watchedRatio)
                                                            .height(3.dp)
                                                            .background(Color(0xFF60A5FA)),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            val columns = 8
                            visibleEpisodes.chunked(columns).forEach { rowEpisodes ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    rowEpisodes.forEach { (realEpIdx, ep) ->
                                        val isLastWatched = savedHistory?.lineName == line.name &&
                                            savedHistory.episodeIdx == realEpIdx
                                        val watchedRatio = if (isLastWatched && savedHistory != null && savedHistory.durationMs > 0L) {
                                            (savedHistory.positionMs.toFloat() / savedHistory.durationMs.toFloat()).coerceIn(0f, 1f)
                                        } else 0f
                                        Surface(
                                            onClick = { onEpisodeSelected(line, realEpIdx, 0L) },
                                            modifier = Modifier.weight(1f),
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
                                            Column {
                                                Text(
                                                    text = if (isLastWatched) "▶ ${ep.name}" else ep.name,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                                )
                                                if (watchedRatio > 0f) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(3.dp)
                                                            .background(Color.White.copy(alpha = 0.16f)),
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxWidth(watchedRatio)
                                                                .height(3.dp)
                                                                .background(Color(0xFF60A5FA)),
                                                        )
                                                    }
                                                }
                                            }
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
}
