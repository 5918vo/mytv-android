package top.yogiczy.mytv.tv.ui.screens.settings.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yogiczy.mytv.core.data.entities.channel.ChannelGroupList
import top.yogiczy.mytv.core.data.utils.Constants
import top.yogiczy.mytv.tv.dlna.BiliQrCode
import top.yogiczy.mytv.tv.dlna.BilibiliCastResolver
import top.yogiczy.mytv.tv.dlna.DlnaBridge
import top.yogiczy.mytv.tv.dlna.DlnaReceiverServer
import top.yogiczy.mytv.tv.ui.material.LocalPopupManager
import top.yogiczy.mytv.tv.ui.material.SimplePopup
import top.yogiczy.mytv.tv.ui.material.Snackbar
import top.yogiczy.mytv.tv.ui.screens.components.Qrcode
import top.yogiczy.mytv.tv.ui.screens.components.SelectDialog
import top.yogiczy.mytv.tv.ui.screens.settings.SettingsViewModel
import top.yogiczy.mytv.tv.ui.utils.LiquidGlass
import top.yogiczy.mytv.tv.ui.utils.captureBackKey
import top.yogiczy.mytv.tv.ui.utils.focusOnLaunched
import top.yogiczy.mytv.tv.ui.utils.handleKeyEvents
import top.yogiczy.mytv.tv.utlis.HttpServer

private val PRESET_DLNA_DEVICE_NAMES = listOf(
    "我的电视",
    "客厅电视",
    "卧室电视",
    "书房电视",
    "家庭影院",
)

@Composable
fun SettingsCategoryPush(
    modifier: Modifier = Modifier,
    channelGroupListProvider: () -> ChannelGroupList = { ChannelGroupList() },
    settingsViewModel: SettingsViewModel = viewModel(),
    showDlnaControls: Boolean = true,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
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

    val dlnaEnabled = settingsViewModel.dlnaCastEnable
    var dlnaRunning by remember { mutableStateOf(DlnaBridge.isRunning) }
    val dlnaDeviceName = settingsViewModel.dlnaDeviceName.ifBlank { "我的电视" }

    LaunchedEffect(dlnaEnabled, dlnaDeviceName) {
        dlnaRunning = DlnaBridge.isRunning
        repeat(6) {
            delay(250)
            val current = DlnaBridge.isRunning
            if (current != dlnaRunning) dlnaRunning = current
        }
    }

    if (!showDlnaControls) {
        Box(modifier = modifier.fillMaxSize()) {
            CompanionQrCard(
                modifier = Modifier.align(Alignment.CenterStart),
                serverUrl = serverUrl,
                allIps = allIps,
                vodDisplay = vodDisplay,
                iptvDisplay = "${settingsViewModel.iptvSourceCurrent.name.ifBlank { "默认" }}（$totalChannels 个频道）",
                epgName = epgName,
                dlnaEnabled = dlnaEnabled,
                dlnaRunning = dlnaRunning,
                dlnaDeviceName = dlnaDeviceName,
                compact = true,
            )
        }
        return
    }

    SettingsContentList(modifier = modifier) {
        item {
            CompanionQrCard(
                serverUrl = serverUrl,
                allIps = allIps,
                vodDisplay = vodDisplay,
                iptvDisplay = "${settingsViewModel.iptvSourceCurrent.name.ifBlank { "默认" }}（$totalChannels 个频道）",
                epgName = epgName,
                dlnaEnabled = dlnaEnabled,
                dlnaRunning = dlnaRunning,
                dlnaDeviceName = dlnaDeviceName,
                compact = false,
            )
        }

        item {
            SettingsListItem(
                modifier = Modifier.focusRequester(it),
                headlineContent = "允许 DLNA 投屏接收",
                supportingContent = if (dlnaEnabled) {
                    "支持 B站 / 爱优腾 / 芒果 / 相册 等直接投屏"
                } else {
                    "已关闭，局域网内视频 App 将无法发现本电视"
                },
                trailingContent = {
                    SettingsSwitch(dlnaEnabled)
                },
                onSelected = {
                    val next = !settingsViewModel.dlnaCastEnable
                    settingsViewModel.dlnaCastEnable = next
                    if (next) {
                        DlnaReceiverServer.start(context.applicationContext)
                        coroutineScope.launch {
                            Snackbar.show("已开启 DLNA 投屏接收（$dlnaDeviceName）")
                        }
                    } else {
                        DlnaReceiverServer.stop()
                        coroutineScope.launch {
                            Snackbar.show("已关闭 DLNA 投屏接收")
                        }
                    }
                },
            )
        }

        item {
            val popupManager = LocalPopupManager.current
            val focusRequester = remember { FocusRequester() }
            var showNameDialog by remember { mutableStateOf(false) }
            val nameCandidates = remember(dlnaDeviceName) {
                (PRESET_DLNA_DEVICE_NAMES + dlnaDeviceName).distinct()
            }

            SettingsListItem(
                modifier = Modifier.focusRequester(focusRequester),
                headlineContent = "投屏设备名称",
                supportingContent = "手机投屏列表中显示的名称（可在 :10481 网页自定义）",
                trailingContent = dlnaDeviceName,
                onSelected = {
                    popupManager.push(focusRequester, true)
                    showNameDialog = true
                },
                remoteConfig = true,
            )

            SelectDialog(
                visibleProvider = { showNameDialog },
                onDismissRequest = { showNameDialog = false },
                title = "选择投屏设备名称",
                columns = 5,
                currentDataProvider = { dlnaDeviceName },
                dataListProvider = { nameCandidates },
                dataText = { name -> name },
                onDataSelected = { selectedName ->
                    showNameDialog = false
                    if (selectedName != settingsViewModel.dlnaDeviceName) {
                        settingsViewModel.dlnaDeviceName = selectedName
                        if (settingsViewModel.dlnaCastEnable) {
                            DlnaReceiverServer.restart(context.applicationContext)
                        }
                        coroutineScope.launch {
                            Snackbar.show("投屏设备名称已更新为：$selectedName")
                        }
                    }
                },
            )
        }

        item {
            val popupManager = LocalPopupManager.current
            val focusRequester = remember { FocusRequester() }
            var showBiliLoginDialog by remember { mutableStateOf(false) }
            val isBiliLoggedIn = settingsViewModel.bilibiliCookie.isNotBlank()
            val biliName = settingsViewModel.bilibiliUserName.ifBlank { "B站用户" }

            SettingsListItem(
                modifier = Modifier.focusRequester(focusRequester),
                headlineContent = "B站扫码登录（解锁真 1080P）",
                supportingContent = if (isBiliLoggedIn) {
                    "已登录：$biliName · 推片已解锁真 1080P / 1080P60 / 4K"
                } else {
                    "哔哩哔哩 App 扫码登录，解锁真 1080P / 4K 投播画质"
                },
                trailingContent = if (isBiliLoggedIn) "已登录" else "去扫码",
                onSelected = {
                    popupManager.push(focusRequester, true)
                    showBiliLoginDialog = true
                },
                remoteConfig = true,
            )

            SimplePopup(
                visibleProvider = { showBiliLoginDialog },
                onDismissRequest = { showBiliLoginDialog = false },
            ) {
                BilibiliQrLoginDialog(
                    isLoggedIn = isBiliLoggedIn,
                    loggedInUserName = biliName,
                    onLoginSuccess = { cookie, userName ->
                        settingsViewModel.bilibiliCookie = cookie
                        settingsViewModel.bilibiliUserName = userName
                        showBiliLoginDialog = false
                        coroutineScope.launch {
                            Snackbar.show("B站登录成功：$userName（已解锁真 1080P）")
                        }
                    },
                    onLogout = {
                        settingsViewModel.bilibiliCookie = ""
                        settingsViewModel.bilibiliUserName = ""
                        coroutineScope.launch {
                            Snackbar.show("已退出 B站账号")
                        }
                    },
                    onDismiss = { showBiliLoginDialog = false },
                )
            }
        }
    }
}

@Composable
private fun BilibiliQrLoginDialog(
    isLoggedIn: Boolean,
    loggedInUserName: String,
    onLoginSuccess: (cookie: String, userName: String) -> Unit,
    onLogout: () -> Unit,
    onDismiss: () -> Unit,
) {
    var refreshToken by remember { mutableIntStateOf(0) }
    var qrCode by remember { mutableStateOf<BiliQrCode?>(null) }
    var statusText by remember { mutableStateOf("正在获取 B站登录二维码…") }
    var statusTone by remember { mutableStateOf("info") } // info | scanned | error

    LaunchedEffect(refreshToken) {
        qrCode = null
        statusText = "正在获取 B站登录二维码…"
        statusTone = "info"
        val fetched = runCatching { BilibiliCastResolver.requestQrCode() }
        fetched.onSuccess { code ->
            qrCode = code
            statusText = "请打开手机「哔哩哔哩」App 扫一扫登录"
            statusTone = "info"
        }.onFailure { ex ->
            statusText = ex.message?.takeIf { it.isNotBlank() } ?: "获取二维码失败，请点击刷新重试"
            statusTone = "error"
        }
    }

    LaunchedEffect(qrCode) {
        val currentQr = qrCode ?: return@LaunchedEffect
        while (true) {
            delay(2000L)
            val result = runCatching { BilibiliCastResolver.pollQrCode(currentQr.qrcodeKey) }
                .getOrNull() ?: continue
            when (result.status) {
                "waiting" -> {
                    statusText = "请打开手机「哔哩哔哩」App 扫一扫登录"
                    statusTone = "info"
                }

                "scanned" -> {
                    statusText = result.message.ifBlank { "已扫码，请在 B站 App 点击确认登录" }
                    statusTone = "scanned"
                }

                "confirmed" -> {
                    onLoginSuccess(result.cookie, result.userName.ifBlank { "B站用户" })
                    break
                }

                "expired" -> {
                    statusText = "二维码已失效，请点击「刷新二维码」"
                    statusTone = "error"
                    break
                }

                else -> {
                    statusText = result.message.ifBlank { "登录轮询异常，请刷新重试" }
                    statusTone = "error"
                    break
                }
            }
        }
    }

    val cardShape = remember { RoundedCornerShape(24.dp) }
    val qrFrameShape = remember { RoundedCornerShape(18.dp) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f))
            .captureBackKey { onDismiss() }
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 480.dp, max = 560.dp)
                .clip(cardShape)
                .background(
                    brush = Brush.linearGradient(
                        0.0f to Color(0xFF152238),
                        0.45f to Color(0xFF0E1728),
                        1.0f to Color(0xFF080E1B),
                    ),
                    shape = cardShape,
                )
                .border(
                    border = LiquidGlass.borderStroke(width = 1.dp),
                    shape = cardShape,
                )
                .padding(horizontal = 32.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Default.QrCodeScanner,
                    contentDescription = null,
                    tint = Color(0xFFFB7299),
                    modifier = Modifier.size(24.dp),
                )
                Text(
                    text = "B站扫码登录 · 解锁真 1080P / 4K",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                )
            }

            if (isLoggedIn) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xFF10B981).copy(alpha = 0.20f))
                        .border(
                            border = LiquidGlass.borderStroke(width = 1.dp, selected = true),
                            shape = CircleShape,
                        )
                        .padding(horizontal = 14.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = "当前已登录：$loggedInUserName（扫码可切换账号）",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFA7F3D0),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(196.dp)
                    .clip(qrFrameShape)
                    .background(Color.White)
                    .border(
                        width = 2.dp,
                        color = Color.White.copy(alpha = 0.94f),
                        shape = qrFrameShape,
                    )
                    .padding(8.dp),
                contentAlignment = Alignment.Center,
            ) {
                val activeUrl = qrCode?.url
                if (!activeUrl.isNullOrBlank()) {
                    Qrcode(
                        modifier = Modifier.fillMaxSize(),
                        textProvider = { activeUrl },
                    )
                } else {
                    Text(
                        text = if (statusTone == "error") "加载失败" else "加载中…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF0F172A),
                        textAlign = TextAlign.Center,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        when (statusTone) {
                            "scanned" -> Color(0xFFF59E0B).copy(alpha = 0.22f)
                            "error" -> Color(0xFFEF4444).copy(alpha = 0.22f)
                            else -> Color.White.copy(alpha = 0.10f)
                        }
                    )
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = when (statusTone) {
                        "scanned" -> Color(0xFFFDE68A)
                        "error" -> Color(0xFFFECACA)
                        else -> Color.White.copy(alpha = 0.90f)
                    },
                    textAlign = TextAlign.Center,
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BiliDialogPillButton(
                    modifier = Modifier.focusOnLaunched(),
                    label = "刷新二维码",
                    primary = true,
                    onSelect = { refreshToken++ },
                )

                if (isLoggedIn) {
                    BiliDialogPillButton(
                        label = "退出登录",
                        primary = false,
                        onSelect = onLogout,
                    )
                }

                BiliDialogPillButton(
                    label = "关闭",
                    primary = false,
                    onSelect = onDismiss,
                )
            }
        }
    }
}

@Composable
private fun BiliDialogPillButton(
    modifier: Modifier = Modifier,
    label: String,
    primary: Boolean,
    onSelect: () -> Unit,
) {
    Button(
        modifier = modifier.handleKeyEvents(onSelect = onSelect),
        onClick = {},
        shape = ButtonDefaults.shape(shape = CircleShape),
        colors = ButtonDefaults.colors(
            containerColor = if (primary) Color(0xFF0A84FF).copy(alpha = 0.85f) else Color.White.copy(alpha = 0.10f),
            contentColor = Color.White,
            focusedContainerColor = Color.White.copy(alpha = 0.94f),
            focusedContentColor = Color.Black,
        ),
        border = ButtonDefaults.border(
            border = Border(
                border = LiquidGlass.borderStroke(width = 1.dp, selected = primary),
                shape = CircleShape,
            ),
            focusedBorder = Border(
                border = LiquidGlass.borderStroke(width = 1.5.dp, focused = true),
                shape = CircleShape,
            ),
        ),
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp),
    ) {
        Text(
            text = label,
            fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
private fun CompanionQrCard(
    modifier: Modifier = Modifier,
    serverUrl: String,
    allIps: List<String>,
    vodDisplay: String,
    iptvDisplay: String,
    epgName: String,
    dlnaEnabled: Boolean,
    dlnaRunning: Boolean,
    dlnaDeviceName: String,
    compact: Boolean,
) {
    val cardShape = remember { RoundedCornerShape(20.dp) }
    val qrFrameShape = remember { RoundedCornerShape(16.dp) }
    val pillShape = remember { RoundedCornerShape(50) }
    val qrSize = if (compact) 138.dp else 148.dp

    Row(
        modifier = modifier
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
            .padding(horizontal = 22.dp, vertical = if (compact) 14.dp else 18.dp),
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
                        .width(qrSize)
                        .height(qrSize),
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
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 9.dp),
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
                    text = "手机扫码伴侣遥控与投屏",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                )
            }

            Text(
                text = "手机扫码可遥控电视、推片搜片、推送直播/点播源；支持 B站 / 爱优腾 / 芒果 / 相册 等直接投屏",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.80f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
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
                val dlnaStatusText = when {
                    dlnaEnabled && dlnaRunning -> "已开启（$dlnaDeviceName）"
                    dlnaEnabled -> "启动中（$dlnaDeviceName）"
                    else -> "已关闭"
                }
                PushStatusRow(
                    label = "DLNA 投屏",
                    value = dlnaStatusText,
                    accentDotColor = when {
                        dlnaEnabled && dlnaRunning -> Color(0xFF34D399)
                        dlnaEnabled -> Color(0xFFFBBF24)
                        else -> Color.White.copy(alpha = 0.35f)
                    },
                )
                PushStatusRow(label = "点播源", value = vodDisplay)
                PushStatusRow(label = "直播源", value = iptvDisplay)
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

@Composable
private fun PushStatusRow(
    label: String,
    value: String,
    accentDotColor: Color? = null,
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
        if (accentDotColor != null) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accentDotColor),
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.88f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}


