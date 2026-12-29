package top.yogiczy.mytv.tv.ui.screens.channel.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import top.yogiczy.mytv.core.data.entities.channel.Channel
import top.yogiczy.mytv.core.data.entities.epg.EpgProgramme.Companion.progress
import top.yogiczy.mytv.core.data.entities.epg.EpgProgrammeRecent
import top.yogiczy.mytv.tv.ui.theme.MyTVTheme
import top.yogiczy.mytv.tv.ui.utils.LiquidGlass
import top.yogiczy.mytv.tv.ui.utils.handleKeyEvents
import top.yogiczy.mytv.tv.ui.utils.ifElse
import top.yogiczy.mytv.tv.ui.utils.saveRequestFocus

@Composable
fun ChannelItem(
    modifier: Modifier = Modifier,
    channelProvider: () -> Channel = { Channel() },
    channelNumberProvider: () -> String = { "" },
    isPlayingProvider: () -> Boolean = { false },
    isFavoriteProvider: () -> Boolean = { false },
    showChannelLogoProvider: () -> Boolean = { false },
    onChannelSelected: () -> Unit = {},
    onChannelFavoriteToggle: () -> Unit = {},
    recentEpgProgrammeProvider: () -> EpgProgrammeRecent? = { null },
    showEpgProgrammeProgressProvider: () -> Boolean = { false },
    initialFocusedProvider: () -> Boolean = { false },
    onInitialFocused: () -> Unit = {},
) {
    val initialFocused = initialFocusedProvider()

    var isFocused by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        if (initialFocused) {
            onInitialFocused()
            focusRequester.saveRequestFocus()
        }
    }

    Card(
        onClick = {},
        modifier = modifier
            .width(124.dp)
            .focusRequester(focusRequester)
            .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
            .handleKeyEvents(
                onSelect = onChannelSelected,
                onLongSelect = onChannelFavoriteToggle,
            ),
        colors = CardDefaults.colors(
            containerColor = Color.Transparent,
            contentColor = Color.White,
            focusedContainerColor = Color.White.copy(alpha = 0.94f),
            focusedContentColor = Color.Black,
        ),
        border = CardDefaults.border(
            border = Border(LiquidGlass.borderStroke(width = 1.dp)),
            focusedBorder = Border(LiquidGlass.borderStroke(width = 1.5.dp, focused = true)),
        ),
    ) {
        Column(
            modifier = if (isFocused) Modifier
            else Modifier.background(brush = LiquidGlass.fillBrush()),
        ) {
            if (showChannelLogoProvider()) {
                Box(
                    modifier = Modifier
                        .background(
                            if (isFocused) MaterialTheme.colorScheme.surface.copy(0.9f)
                            else MaterialTheme.colorScheme.surface.copy(0.5f)
                        )
                        .height(50.dp)
                        .fillMaxWidth()
                        .padding(8.dp),
                ) {
                    ChannelItemLogo(
                        modifier = Modifier.align(Alignment.Center),
                        logoProvider = { channelProvider().logo },
                    )
                }
            }

            Box(
                modifier = Modifier
                    .height(54.dp)
                    .fillMaxWidth(),
            ) {
                ChannelItemContent(
                    channelProvider = channelProvider,
                    channelNumberProvider = channelNumberProvider,
                    isPlayingProvider = isPlayingProvider,
                    isFavoriteProvider = isFavoriteProvider,
                    recentEpgProgrammeProvider = recentEpgProgrammeProvider,
                    isFocusedProvider = { isFocused },
                )

                ChannelItemProgress(
                    recentEpgProgrammeProvider = recentEpgProgrammeProvider,
                    showEpgProgrammeProgressProvider = showEpgProgrammeProgressProvider,
                    isFocusedProvider = { isFocused },
                    modifier = Modifier.align(Alignment.BottomStart),
                )
            }
        }
    }
}

@Composable
private fun ChannelItemContent(
    modifier: Modifier = Modifier,
    channelProvider: () -> Channel = { Channel() },
    channelNumberProvider: () -> String = { "" },
    isPlayingProvider: () -> Boolean = { false },
    isFavoriteProvider: () -> Boolean = { false },
    recentEpgProgrammeProvider: () -> EpgProgrammeRecent? = { null },
    isFocusedProvider: () -> Boolean = { false },
) {
    val channel = channelProvider()
    val channelNumber = channelNumberProvider()
    val isPlaying = isPlayingProvider()
    val isFavorite = isFavoriteProvider()
    val recentEpgProgramme = recentEpgProgrammeProvider()
    val isFocused = isFocusedProvider()
    val programmeTitle = recentEpgProgramme?.now?.title?.trim().orEmpty()

    val primaryColor = if (isFocused) Color.Black else Color.White
    val secondaryColor = if (isFocused) Color.Black.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.78f)
    val badgeColor = if (isFocused) Color.Black.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.38f)
    val playingDotColor = if (isFocused) Color(0xFF16A34A) else Color(0xFF4ADE80)
    val starColor = if (isFocused) Color(0xFFD97706) else Color(0xFFFBBF24)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = if (programmeTitle.isBlank()) {
            Arrangement.Center
        } else {
            Arrangement.SpaceAround
        },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isPlaying) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(playingDotColor),
                )
                Spacer(modifier = Modifier.width(5.dp))
            }

            Text(
                channel.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isFocused || isPlaying) FontWeight.SemiBold else FontWeight.Normal,
                color = primaryColor,
                maxLines = 1,
                modifier = Modifier
                    .weight(1f)
                    .ifElse(isFocused, Modifier.basicMarquee()),
            )

            if (isFavorite) {
                Spacer(modifier = Modifier.width(3.dp))
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = null,
                    tint = starColor,
                    modifier = Modifier.size(12.dp),
                )
            }

            if (channelNumber.isNotBlank()) {
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = channelNumber,
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor,
                    maxLines = 1,
                )
            }
        }

        if (programmeTitle.isNotBlank()) {
            Text(
                programmeTitle,
                style = MaterialTheme.typography.labelSmall,
                color = secondaryColor,
                maxLines = 1,
                modifier = Modifier.ifElse(isFocused, Modifier.basicMarquee()),
            )
        }
    }
}

@Composable
private fun ChannelItemProgress(
    modifier: Modifier = Modifier,
    recentEpgProgrammeProvider: () -> EpgProgrammeRecent? = { null },
    showEpgProgrammeProgressProvider: () -> Boolean = { false },
    isFocusedProvider: () -> Boolean = { false },
) {
    val recentEpgProgramme = recentEpgProgrammeProvider()
    val showEpgProgrammeProgress = showEpgProgrammeProgressProvider()
    val isFocused = isFocusedProvider()

    recentEpgProgramme?.now?.let { nowProgramme ->
        if (showEpgProgrammeProgress) {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(
                        if (isFocused) MaterialTheme.colorScheme.surface.copy(alpha = 0.2f)
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)
                    ),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(nowProgramme.progress().coerceIn(0f, 1f))
                        .height(3.dp)
                        .background(
                            color = if (isFocused) Color(0xFF0284C7)
                            else Color(0xFF38BDF8),
                            shape = RoundedCornerShape(topEnd = 2.dp, bottomEnd = 2.dp),
                        ),
                )
            }
        }
    }
}

@Preview
@Composable
private fun ChannelItemPreview() {
    MyTVTheme {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ChannelItem(
                channelProvider = { Channel.EXAMPLE },
                recentEpgProgrammeProvider = { EpgProgrammeRecent.EXAMPLE },
                showEpgProgrammeProgressProvider = { true },
            )

            ChannelItem(
                channelProvider = { Channel.EXAMPLE },
                recentEpgProgrammeProvider = { EpgProgrammeRecent.EXAMPLE },
                showEpgProgrammeProgressProvider = { true },
                initialFocusedProvider = { true },
            )

            ChannelItem(
                channelProvider = { Channel.EXAMPLE },
                showChannelLogoProvider = { true },
                recentEpgProgrammeProvider = { EpgProgrammeRecent.EXAMPLE },
                showEpgProgrammeProgressProvider = { true },
            )

            ChannelItem(
                channelProvider = { Channel.EXAMPLE },
                showChannelLogoProvider = { true },
                recentEpgProgrammeProvider = { EpgProgrammeRecent.EXAMPLE },
                showEpgProgrammeProgressProvider = { true },
                initialFocusedProvider = { true },
            )
        }
    }
}