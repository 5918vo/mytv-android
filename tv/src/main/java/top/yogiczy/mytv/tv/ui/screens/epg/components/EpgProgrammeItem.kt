package top.yogiczy.mytv.tv.ui.screens.epg.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.DenseListItem
import androidx.tv.material3.ListItemDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import top.yogiczy.mytv.core.data.entities.epg.EpgProgramme
import top.yogiczy.mytv.core.data.entities.epg.EpgProgramme.Companion.isLive
import top.yogiczy.mytv.core.data.entities.epg.EpgProgramme.Companion.progress
import top.yogiczy.mytv.tv.ui.theme.MyTVTheme
import top.yogiczy.mytv.tv.ui.utils.LiquidGlass
import top.yogiczy.mytv.tv.ui.utils.focusOnLaunchedSaveable
import top.yogiczy.mytv.tv.ui.utils.handleKeyEvents
import top.yogiczy.mytv.tv.ui.utils.ifElse
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun EpgProgrammeItem(
    modifier: Modifier = Modifier,
    epgProgrammeProvider: () -> EpgProgramme = { EpgProgramme() },
    supportPlaybackProvider: () -> Boolean = { false },
    isPlaybackProvider: () -> Boolean = { false },
    hasReservedProvider: () -> Boolean = { false },
    onPlayback: () -> Unit = {},
    onReserve: () -> Unit = {},
    focusOnLive: Boolean = true,
) {
    val programme = epgProgrammeProvider()
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val isLiveNow = programme.isLive()
    val isPlayback = isPlaybackProvider()
    val supportPlayback = supportPlaybackProvider()
    val hasReserved = hasReservedProvider()
    val now = System.currentTimeMillis()
    val liveProgress = if (isLiveNow && programme.endAt > programme.startAt) {
        programme.progress(now).coerceIn(0f, 1f)
    } else {
        0f
    }

    var isFocused by remember { mutableStateOf(false) }
    val itemShape = remember { RoundedCornerShape(14.dp) }

    DenseListItem(
        modifier = modifier
            .ifElse(isLiveNow && focusOnLive, Modifier.focusOnLaunchedSaveable())
            .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
            .handleKeyEvents(
                onSelect = {
                    if (programme.endAt < System.currentTimeMillis() && supportPlayback) onPlayback()
                    else if (programme.startAt > System.currentTimeMillis()) onReserve()
                }
            ),
        shape = ListItemDefaults.shape(shape = itemShape),
        colors = ListItemDefaults.colors(
            containerColor = Color.White.copy(alpha = 0.06f),
            contentColor = Color.White.copy(alpha = 0.88f),
            selectedContainerColor = Color.White.copy(alpha = 0.14f),
            selectedContentColor = Color.White,
            focusedContainerColor = Color.White.copy(alpha = 0.94f),
            focusedContentColor = Color.Black,
            focusedSelectedContainerColor = Color.White.copy(alpha = 0.94f),
            focusedSelectedContentColor = Color.Black,
        ),
        border = ListItemDefaults.border(
            border = Border(
                border = LiquidGlass.borderStroke(width = 1.dp, selected = isLiveNow),
                shape = itemShape,
            ),
            selectedBorder = Border(
                border = LiquidGlass.borderStroke(width = 1.dp, selected = true),
                shape = itemShape,
            ),
            focusedBorder = Border(
                border = LiquidGlass.borderStroke(width = 1.5.dp, focused = true),
                shape = itemShape,
            ),
            focusedSelectedBorder = Border(
                border = LiquidGlass.borderStroke(width = 1.5.dp, focused = true),
                shape = itemShape,
            ),
        ),
        selected = isLiveNow,
        onClick = {},
        headlineContent = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = timeFormat.format(programme.startAt),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isLiveNow || isFocused) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isFocused) Color.Black.copy(alpha = 0.68f) else Color.White.copy(alpha = 0.62f),
                    )
                    Text(
                        text = programme.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isLiveNow || isFocused) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = if (isFocused) Int.MAX_VALUE else 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (isLiveNow) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(
                                if (isFocused) Color.Black.copy(alpha = 0.16f)
                                else Color.White.copy(alpha = 0.18f)
                            ),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(liveProgress)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isFocused) Color(0xFF0A84FF)
                                    else Color(0xFF34D399)
                                ),
                        )
                    }
                }
            }
        },
        trailingContent = {
            when {
                isLiveNow -> {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (isFocused) Color(0xFF10B981).copy(alpha = 0.18f)
                                else Color(0xFF10B981).copy(alpha = 0.24f)
                            )
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (isFocused) Color(0xFF059669) else Color(0xFF34D399)),
                        )
                        Text(
                            text = "直播中",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isFocused) Color(0xFF065F46) else Color(0xFFA7F3D0),
                        )
                    }
                }

                isPlayback -> {
                    EpgStatusPill(
                        text = "正在回放",
                        bgColor = if (isFocused) Color(0xFF0A84FF).copy(alpha = 0.16f) else Color(0xFF0A84FF).copy(alpha = 0.26f),
                        textColor = if (isFocused) Color(0xFF0369A1) else Color(0xFFBAE6FD),
                    )
                }

                programme.endAt < now && supportPlayback -> {
                    EpgStatusPill(
                        text = "回放",
                        bgColor = if (isFocused) Color.Black.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.12f),
                        textColor = if (isFocused) Color.Black else Color.White.copy(alpha = 0.85f),
                    )
                }

                programme.startAt > now -> {
                    if (hasReserved) {
                        EpgStatusPill(
                            text = "已预约",
                            bgColor = if (isFocused) Color(0xFFF59E0B).copy(alpha = 0.18f) else Color(0xFFF59E0B).copy(alpha = 0.25f),
                            textColor = if (isFocused) Color(0xFF92400E) else Color(0xFFFDE68A),
                        )
                    } else {
                        EpgStatusPill(
                            text = "预约",
                            bgColor = if (isFocused) Color.Black.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.10f),
                            textColor = if (isFocused) Color.Black.copy(alpha = 0.80f) else Color.White.copy(alpha = 0.72f),
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun EpgStatusPill(
    text: String,
    bgColor: Color,
    textColor: Color,
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(bgColor)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = textColor,
        )
    }
}

@Preview
@Composable
private fun EpgProgrammeItemPreview() {
    MyTVTheme {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            EpgProgrammeItem(
                epgProgrammeProvider = { EpgProgramme.EXAMPLE },
            )
            EpgProgrammeItem(
                epgProgrammeProvider = {
                    EpgProgramme.EXAMPLE.copy(
                        startAt = System.currentTimeMillis() - 200000,
                        endAt = System.currentTimeMillis() - 100000,
                    )
                },
            )
            EpgProgrammeItem(
                epgProgrammeProvider = {
                    EpgProgramme.EXAMPLE.copy(
                        startAt = System.currentTimeMillis() + 100000,
                        endAt = System.currentTimeMillis() + 200000,
                    )
                },
            )
            EpgProgrammeItem(
                epgProgrammeProvider = {
                    EpgProgramme.EXAMPLE.copy(
                        startAt = System.currentTimeMillis() + 100000,
                        endAt = System.currentTimeMillis() + 200000,
                    )
                },
                hasReservedProvider = { true },
            )
        }
    }
}