package top.yogiczy.mytv.tv.ui.screens.settings.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Devices
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import top.yogiczy.mytv.core.data.entities.channel.ChannelGroupList
import top.yogiczy.mytv.core.data.utils.Constants
import top.yogiczy.mytv.tv.ui.screens.components.Qrcode
import top.yogiczy.mytv.tv.ui.screens.settings.SettingsViewModel
import top.yogiczy.mytv.tv.ui.utils.LiquidGlass
import top.yogiczy.mytv.tv.utlis.HttpServer

@Composable
fun SettingsCategoryPush(
    modifier: Modifier = Modifier,
    channelGroupListProvider: () -> ChannelGroupList = { ChannelGroupList() },
    settingsViewModel: SettingsViewModel = viewModel(),
) {
    val serverUrl: String = HttpServer.serverUrl
    val allIps = remember { HttpServer.getAllLocalIpAddresses() }
    val channelGroups = channelGroupListProvider()
    val totalChannels = remember(channelGroups) {
        channelGroups.sumOf { it.channelList.size }
    }
    val vodRepoName = remember(settingsViewModel.vodSourceUrl) {
        Constants.DEFAULT_VOD_REPOS.firstOrNull { it.url == settingsViewModel.vodSourceUrl }?.name
    }
    val vodDisplay = remember(vodRepoName, settingsViewModel.vodSourceUrl) {
        if (!vodRepoName.isNullOrBlank()) {
            "$vodRepoName（${settingsViewModel.vodSourceUrl}）"
        } else {
            settingsViewModel.vodSourceUrl.ifBlank { "未配置" }
        }
    }
    val epgName = if (settingsViewModel.epgEnable) {
        settingsViewModel.epgSourceCurrent.name.ifBlank { "默认" }
    } else {
        "未启用"
    }

    val cardShape = remember { RoundedCornerShape(20.dp) }
    val qrFrameShape = remember { RoundedCornerShape(16.dp) }
    val pillShape = remember { RoundedCornerShape(50) }

    Box(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxWidth()
                .clip(cardShape)
                .background(
                    brush = Brush.linearGradient(
                        0.0f to Color.White.copy(alpha = 0.10f),
                        0.5f to Color(0xFF101A2D).copy(alpha = 0.72f),
                        1.0f to Color(0xFF0A1120).copy(alpha = 0.85f),
                    ),
                    shape = cardShape,
                )
                .border(
                    border = LiquidGlass.borderStroke(width = 1.dp),
                    shape = cardShape,
                )
                .padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .clip(qrFrameShape)
                        .background(Color.White)
                        .border(
                            width = 2.dp,
                            color = Color.White.copy(alpha = 0.92f),
                            shape = qrFrameShape,
                        )
                        .padding(6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Qrcode(
                        modifier = Modifier
                            .width(148.dp)
                            .height(148.dp),
                        textProvider = { serverUrl },
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(pillShape)
                        .background(Color.White.copy(alpha = 0.14f))
                        .border(
                            border = LiquidGlass.borderStroke(width = 1.dp, selected = true),
                            shape = pillShape,
                        )
                        .padding(horizontal = 14.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = serverUrl,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Devices,
                        contentDescription = null,
                        tint = Color(0xFF38BDF8),
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "手机扫码伴侣遥控与推送",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                }

                Text(
                    text = "手机扫码可遥控电视、推片搜片、推送直播/点播源",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.82f),
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .border(
                            border = LiquidGlass.borderStroke(width = 1.dp),
                            shape = RoundedCornerShape(14.dp),
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PushStatusRow(label = "点播源", value = vodDisplay)
                    PushStatusRow(
                        label = "直播源",
                        value = "${settingsViewModel.iptvSourceCurrent.name.ifBlank { "默认" }}（$totalChannels 个频道）",
                    )
                    PushStatusRow(label = "节目单", value = epgName)
                }

                if (allIps.size > 1) {
                    Text(
                        text = "其他局域网地址：${allIps.joinToString("  ·  ") { "http://$it:10481" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.58f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun PushStatusRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(Color.White.copy(alpha = 0.12f))
                .padding(horizontal = 8.dp, vertical = 2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.90f),
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.86f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

