package top.yogiczy.mytv.tv.ui.screens.vod

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import coil.request.ImageRequest
import top.yogiczy.mytv.core.data.entities.vod.VodDetail
import top.yogiczy.mytv.core.data.entities.vod.VodHistoryItem
import top.yogiczy.mytv.core.data.entities.vod.VodItem
import top.yogiczy.mytv.core.data.entities.vod.VodPlayLine
import top.yogiczy.mytv.core.data.entities.vod.VodSite
import top.yogiczy.mytv.core.data.repositories.vod.VodRepository
import top.yogiczy.mytv.tv.ui.utils.LiquidGlass

internal data class ActiveVodPlayback(
    val site: VodSite,
    val detail: VodDetail,
    val line: VodPlayLine,
    val initialEpisodeIdx: Int,
    val initialPositionMs: Long = 0L,
    val directPlayUrl: String = "",
    val directPlayHeaders: Map<String, String> = emptyMap(),
    val directAudioUrl: String = "",
    val isDirectCast: Boolean = false,
)

internal enum class VodAspectMode(val label: String) {
    ORIGINAL("原始"),
    FILL("填充"),
    RATIO_16_9("16:9"),
    RATIO_4_3("4:3"),
}

internal const val DEFAULT_BROWSER_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"

internal val SPEED_OPTIONS = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
internal val SKIP_OPTIONS = listOf(0, 60, 90, 120, 150, 180)

@Composable
internal fun rememberVodImageModel(context: Context, rawUrl: String): ImageRequest {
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
internal fun VodSiteSelectorPill(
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
internal fun GlassActionButton(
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
internal fun GlassPillTab(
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
internal fun VodPosterCard(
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

@Composable
internal fun VodContinueWatchingCard(
    history: VodHistoryItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }
    val cardShape = remember { RoundedCornerShape(12.dp) }
    val ratio = if (history.durationMs > 0L) {
        (history.positionMs.toFloat() / history.durationMs.toFloat()).coerceIn(0.02f, 1f)
    } else 0.12f

    Card(
        onClick = onClick,
        modifier = modifier
            .width(236.dp)
            .height(124.dp)
            .zIndex(if (isFocused) 1f else 0f)
            .onFocusChanged { isFocused = it.isFocused },
        shape = CardDefaults.shape(shape = cardShape),
        colors = CardDefaults.colors(
            containerColor = Color(0xFF162033),
            contentColor = Color.White,
            focusedContainerColor = Color(0xFF1E293B),
            focusedContentColor = Color.White,
        ),
        border = CardDefaults.border(
            border = Border(BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))),
            focusedBorder = Border(LiquidGlass.borderStroke(width = 2.dp, focused = true)),
        ),
        scale = CardDefaults.scale(focusedScale = 1.04f),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (history.vodPic.isNotBlank()) {
                val imageModel = rememberVodImageModel(LocalContext.current, history.vodPic)
                AsyncImage(
                    model = imageModel,
                    contentDescription = history.vodName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.22f),
                            0.45f to Color.Black.copy(alpha = 0.48f),
                            1.0f to Color(0xFF070B12).copy(alpha = 0.94f),
                        )
                    ),
            )

            // 右上角集数胶囊
            if (history.episodeName.isNotBlank()) {
                Text(
                    text = history.episodeName,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .widthIn(max = 128.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                )
            }

            // 底部标题 + 观看进度 + 蓝色进度条
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = if (isFocused) Color(0xFF60A5FA) else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = history.vodName,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val timeText = buildString {
                    append("看到 ${formatTime(history.positionMs)}")
                    if (history.durationMs > 0L) append(" / ${formatTime(history.durationMs)}")
                }
                Text(
                    text = timeText,
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.72f),
                    maxLines = 1,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White.copy(alpha = 0.24f)),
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

internal fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
