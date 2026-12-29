package top.yogiczy.mytv.tv.ui.screens.settings.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yogiczy.mytv.core.data.repositories.vod.VodRepository
import top.yogiczy.mytv.core.data.utils.Constants
import top.yogiczy.mytv.tv.ui.material.LocalPopupManager
import top.yogiczy.mytv.tv.ui.material.Snackbar
import top.yogiczy.mytv.tv.ui.screens.components.SelectDialog
import top.yogiczy.mytv.tv.ui.screens.settings.SettingsViewModel
import top.yogiczy.mytv.tv.ui.utils.Configs

@Composable
fun SettingsCategoryVod(
    modifier: Modifier = Modifier,
    settingsViewModel: SettingsViewModel = viewModel(),
) {
    val coroutineScope = rememberCoroutineScope()
    val repoNameMap = remember {
        Constants.DEFAULT_VOD_REPOS.associate { it.url to it.name }
    }
    val skipOptions = remember { listOf(0, 30, 60, 90, 120, 150) }

    var confirmClearHistory by remember { mutableStateOf(false) }
    var confirmClearFavorite by remember { mutableStateOf(false) }

    LaunchedEffect(confirmClearHistory) {
        if (confirmClearHistory) {
            delay(4000)
            confirmClearHistory = false
        }
    }

    LaunchedEffect(confirmClearFavorite) {
        if (confirmClearFavorite) {
            delay(4000)
            confirmClearFavorite = false
        }
    }

    SettingsContentList(modifier) {
        item {
            SettingsListItem(
                modifier = Modifier.focusRequester(it),
                headlineContent = "启动默认模式",
                supportingContent = when (settingsViewModel.appStartupMode) {
                    Configs.AppStartupMode.LIVE -> "启动应用后默认进入直播播放"
                    Configs.AppStartupMode.VOD -> "启动应用后默认进入点播大厅"
                    Configs.AppStartupMode.REMEMBER_LAST -> "启动应用后自动恢复上次退出时的模式"
                },
                trailingContent = settingsViewModel.appStartupMode.label,
                onSelected = {
                    val modes = Configs.AppStartupMode.entries
                    settingsViewModel.appStartupMode =
                        modes[(modes.indexOf(settingsViewModel.appStartupMode) + 1) % modes.size]
                },
            )
        }

        item {
            val popupManager = LocalPopupManager.current
            val focusRequester = remember { FocusRequester() }
            var showSourceDialog by remember { mutableStateOf(false) }

            val currentUrl = settingsViewModel.vodSourceUrl
            val currentName = repoNameMap[currentUrl] ?: "自定义源"
            val repoCandidates = remember(settingsViewModel.vodSourceList, currentUrl) {
                (listOf(currentUrl) + settingsViewModel.vodSourceList + Constants.DEFAULT_VOD_REPOS.map { it.url })
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
            }

            SettingsListItem(
                modifier = Modifier.focusRequester(focusRequester),
                headlineContent = "默认点播源 / 多仓",
                supportingContent = currentUrl,
                trailingContent = currentName,
                onSelected = {
                    popupManager.push(focusRequester, true)
                    showSourceDialog = true
                },
                remoteConfig = true,
            )

            SelectDialog(
                visibleProvider = { showSourceDialog },
                onDismissRequest = { showSourceDialog = false },
                title = "选择默认点播源 / 多仓",
                columns = 3,
                currentDataProvider = { currentUrl },
                dataListProvider = { repoCandidates },
                dataText = { url ->
                    repoNameMap[url] ?: url
                        .removePrefix("https://")
                        .removePrefix("http://")
                        .take(28)
                },
                onDataSelected = { selectedUrl ->
                    showSourceDialog = false
                    if (selectedUrl != settingsViewModel.vodSourceUrl) {
                        settingsViewModel.vodSourceUrl = selectedUrl
                        VodRepository.clearCache()
                        val label = repoNameMap[selectedUrl] ?: selectedUrl
                        coroutineScope.launch {
                            Snackbar.show("已切换默认点播源：$label")
                        }
                    }
                },
            )
        }

        item {
            SettingsListItem(
                headlineContent = "自动连播下一集",
                supportingContent = "当前剧集播完后自动续播下一集",
                trailingContent = {
                    SettingsSwitch(settingsViewModel.vodAutoPlayNext)
                },
                onSelected = {
                    settingsViewModel.vodAutoPlayNext = !settingsViewModel.vodAutoPlayNext
                },
            )
        }

        item {
            SettingsListItem(
                headlineContent = "首页「继续观看」栏",
                supportingContent = "在点播首页顶部显示最近观看记录卡片",
                trailingContent = {
                    SettingsSwitch(settingsViewModel.vodContinueWatchingShow)
                },
                onSelected = {
                    settingsViewModel.vodContinueWatchingShow =
                        !settingsViewModel.vodContinueWatchingShow
                },
            )
        }

        item {
            val popupManager = LocalPopupManager.current
            val focusRequester = remember { FocusRequester() }
            var showIntroDialog by remember { mutableStateOf(false) }

            SettingsListItem(
                modifier = Modifier.focusRequester(focusRequester),
                headlineContent = "跳过片头",
                supportingContent = "播放点播正片时自动跳过片头时长",
                trailingContent = if (settingsViewModel.vodSkipIntroSec <= 0) "关闭"
                else "${settingsViewModel.vodSkipIntroSec}秒",
                onSelected = {
                    popupManager.push(focusRequester, true)
                    showIntroDialog = true
                },
            )

            SelectDialog(
                visibleProvider = { showIntroDialog },
                onDismissRequest = { showIntroDialog = false },
                title = "跳过片头时长",
                columns = 6,
                currentDataProvider = { settingsViewModel.vodSkipIntroSec },
                dataListProvider = { skipOptions },
                dataText = { sec -> if (sec <= 0) "关闭" else "${sec}秒" },
                onDataSelected = { sec ->
                    settingsViewModel.vodSkipIntroSec = sec
                    showIntroDialog = false
                },
            )
        }

        item {
            val popupManager = LocalPopupManager.current
            val focusRequester = remember { FocusRequester() }
            var showOutroDialog by remember { mutableStateOf(false) }

            SettingsListItem(
                modifier = Modifier.focusRequester(focusRequester),
                headlineContent = "跳过片尾",
                supportingContent = "临近片尾时提前切集或结束播放",
                trailingContent = if (settingsViewModel.vodSkipOutroSec <= 0) "关闭"
                else "${settingsViewModel.vodSkipOutroSec}秒",
                onSelected = {
                    popupManager.push(focusRequester, true)
                    showOutroDialog = true
                },
            )

            SelectDialog(
                visibleProvider = { showOutroDialog },
                onDismissRequest = { showOutroDialog = false },
                title = "跳过片尾时长",
                columns = 6,
                currentDataProvider = { settingsViewModel.vodSkipOutroSec },
                dataListProvider = { skipOptions },
                dataText = { sec -> if (sec <= 0) "关闭" else "${sec}秒" },
                onDataSelected = { sec ->
                    settingsViewModel.vodSkipOutroSec = sec
                    showOutroDialog = false
                },
            )
        }

        item {
            SettingsListItem(
                headlineContent = "清理点播缓存",
                supportingContent = "清除源配置、分类列表、详情及解析地址缓存",
                trailingContent = "立即清理",
                onSelected = {
                    VodRepository.clearCache()
                    coroutineScope.launch {
                        Snackbar.show("已清理点播缓存")
                    }
                },
            )
        }

        item {
            SettingsListItem(
                headlineContent = "清空搜索历史",
                supportingContent = "删除本地保存的点播搜索关键词记录",
                trailingContent = "${settingsViewModel.vodSearchHistory.size}条",
                onSelected = {
                    settingsViewModel.clearVodSearchHistory()
                    coroutineScope.launch {
                        Snackbar.show("已清空搜索历史")
                    }
                },
            )
        }

        item {
            val historyCount = settingsViewModel.vodHistoryList.size
            SettingsListItem(
                headlineContent = "清空点播观看历史",
                supportingContent = if (confirmClearHistory) {
                    "请再次点击确认清空全部观看记录与续播进度"
                } else {
                    "清除断点续播与历史观看记录"
                },
                trailingContent = if (confirmClearHistory) "再次点击确认" else "${historyCount}条",
                onSelected = {
                    if (historyCount == 0) {
                        coroutineScope.launch { Snackbar.show("点播观看历史已为空") }
                    } else if (!confirmClearHistory) {
                        confirmClearHistory = true
                        coroutineScope.launch { Snackbar.show("请再次点击确认清空点播观看历史") }
                    } else {
                        confirmClearHistory = false
                        settingsViewModel.vodHistoryList = emptyList()
                        coroutineScope.launch { Snackbar.show("已清空点播观看历史") }
                    }
                },
            )
        }

        item {
            val favoriteCount = settingsViewModel.vodFavoriteList.size
            SettingsListItem(
                headlineContent = "清空点播收藏",
                supportingContent = if (confirmClearFavorite) {
                    "请再次点击确认清空全部点播收藏影片"
                } else {
                    "删除已收藏的电影、剧集与综艺"
                },
                trailingContent = if (confirmClearFavorite) "再次点击确认" else "${favoriteCount}部",
                onSelected = {
                    if (favoriteCount == 0) {
                        coroutineScope.launch { Snackbar.show("点播收藏已为空") }
                    } else if (!confirmClearFavorite) {
                        confirmClearFavorite = true
                        coroutineScope.launch { Snackbar.show("请再次点击确认清空点播收藏") }
                    } else {
                        confirmClearFavorite = false
                        settingsViewModel.vodFavoriteList = emptyList()
                        coroutineScope.launch { Snackbar.show("已清空点播收藏") }
                    }
                },
            )
        }
    }
}
