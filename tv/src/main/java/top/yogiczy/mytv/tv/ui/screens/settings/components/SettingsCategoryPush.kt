package top.yogiczy.mytv.tv.ui.screens.settings.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import top.yogiczy.mytv.core.data.entities.channel.ChannelGroupList
import top.yogiczy.mytv.tv.ui.screens.components.Qrcode
import top.yogiczy.mytv.tv.ui.screens.settings.SettingsViewModel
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

    Box(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(32.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Qrcode(
                    modifier = Modifier
                        .width(180.dp)
                        .height(180.dp),
                    textProvider = { serverUrl },
                )

                Text(
                    text = serverUrl,
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "手机扫码或在浏览器输入左侧地址，支持解析测速、过滤死链并按延迟排序推送。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "当前直播源：${settingsViewModel.iptvSourceCurrent.name.ifBlank { "默认" }}（$totalChannels 个频道）",
                    style = MaterialTheme.typography.bodyMedium,
                )

                val epgName = if (settingsViewModel.epgEnable) {
                    settingsViewModel.epgSourceCurrent.name.ifBlank { "默认" }
                } else {
                    "未启用"
                }
                Text(
                    text = "当前节目单：$epgName",
                    style = MaterialTheme.typography.bodyMedium,
                )

                if (allIps.size > 1) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "其他可选地址：${allIps.joinToString("  /  ") { "http://$it:10481" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                    )
                }
            }
        }
    }
}
