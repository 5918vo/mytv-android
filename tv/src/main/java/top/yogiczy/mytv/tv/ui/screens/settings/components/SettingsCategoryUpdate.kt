package top.yogiczy.mytv.tv.ui.screens.settings.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.tv.material3.Switch
import kotlinx.coroutines.launch
import top.yogiczy.mytv.tv.ui.screens.settings.SettingsViewModel
import top.yogiczy.mytv.tv.ui.screens.update.UpdateViewModel

@Composable
fun SettingsCategoryUpdate(
    modifier: Modifier = Modifier,
    settingsViewModel: SettingsViewModel = viewModel(),
    updateViewModel: UpdateViewModel = viewModel(),
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val versionName = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull().orEmpty().ifBlank { "0.0.0" }
    }

    SettingsContentList(modifier) {
        item {
            SettingsListItem(
                modifier = Modifier.focusRequester(it),
                headlineContent = "立即检查更新",
                supportingContent = if (updateViewModel.isChecking) "正在检查线上最新版本…" else "当前版本 v$versionName",
                trailingContent = if (updateViewModel.isChecking) "检查中…" else "检查",
                onSelected = {
                    if (!updateViewModel.isChecking) {
                        coroutineScope.launch {
                            updateViewModel.checkUpdate(
                                currentVersion = versionName,
                                channel = settingsViewModel.updateChannel,
                                manual = true,
                            )
                        }
                    }
                },
            )
        }

        item {
            val list = mapOf(
                "stable" to "稳定版",
                "beta" to "测试版",
            )

            SettingsListItem(
                headlineContent = "更新通道",
                trailingContent = list[settingsViewModel.updateChannel] ?: "",
                onSelected = {
                    settingsViewModel.updateChannel =
                        list.keys.first { it != settingsViewModel.updateChannel }
                },
            )
        }

        item {
            SettingsListItem(
                headlineContent = "更新强提醒",
                supportingContent = if (settingsViewModel.updateForceRemind) "检测到新版本时会全屏提醒"
                else "检测到新版本时仅消息提示",
                trailingContent = {
                    Switch(settingsViewModel.updateForceRemind, null)
                },
                onSelected = {
                    settingsViewModel.updateForceRemind = !settingsViewModel.updateForceRemind
                },
            )
        }
    }
}