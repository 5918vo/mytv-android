package top.yogiczy.mytv.tv.ui.screens.update

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import top.yogiczy.mytv.core.data.entities.git.GitRelease
import top.yogiczy.mytv.core.data.repositories.git.GitRepository
import top.yogiczy.mytv.core.data.utils.Constants
import top.yogiczy.mytv.core.data.utils.Logger
import top.yogiczy.mytv.core.util.utils.Downloader
import top.yogiczy.mytv.core.util.utils.compareVersion
import top.yogiczy.mytv.tv.ui.material.Snackbar
import top.yogiczy.mytv.tv.ui.material.SnackbarType
import java.io.File
import java.io.IOException

class UpdateViewModel : ViewModel() {
    private val log = Logger.create(javaClass.simpleName)

    private var _isChecking by mutableStateOf(false)
    val isChecking get() = _isChecking

    private var _isUpdating = false

    private var _isUpdateAvailable by mutableStateOf(false)
    val isUpdateAvailable get() = _isUpdateAvailable

    private var _updateDownloaded by mutableStateOf(false)
    val updateDownloaded get() = _updateDownloaded

    private var _latestRelease by mutableStateOf(GitRelease())
    val latestRelease get() = _latestRelease

    var visible by mutableStateOf(false)

    suspend fun checkUpdate(
        currentVersion: String,
        channel: String,
        manual: Boolean = false,
    ) {
        if (_isChecking) {
            if (manual) Snackbar.show("正在检查更新，请稍候…", id = "checkUpdate")
            return
        }
        if (!manual && _isUpdateAvailable) return

        try {
            val releaseUrl = Constants.GIT_RELEASE_LATEST_URL[channel] ?: return

            _isChecking = true
            if (manual) {
                Snackbar.show(
                    "正在检查更新…",
                    leadingLoading = true,
                    duration = 10_000,
                    id = "checkUpdate",
                )
            }

            _latestRelease = GitRepository().latestRelease(releaseUrl)
            log.d("线上版本: ${_latestRelease.version}")
            _isUpdateAvailable = _latestRelease.version.compareVersion(currentVersion) > 0

            if (manual) {
                if (_isUpdateAvailable) {
                    visible = true
                    Snackbar.show("发现新版本: v${_latestRelease.version}", id = "checkUpdate")
                } else {
                    Snackbar.show("当前已是最新版本 v$currentVersion", id = "checkUpdate")
                }
            }
        } catch (ex: Exception) {
            log.e("检查更新失败", ex)
            val msg = ex.message?.takeIf { it.isNotBlank() } ?: "检查更新失败"
            _latestRelease = _latestRelease.copy(description = msg)
            if (manual) {
                Snackbar.show(msg, type = SnackbarType.ERROR, id = "checkUpdate")
            }
        } finally {
            _isChecking = false
        }
    }

    suspend fun downloadAndUpdate(latestFile: File) {
        if (!_isUpdateAvailable) return
        if (_isUpdating) return

        val rawUrl = _latestRelease.downloadUrl.trim()
        if (rawUrl.isEmpty()) {
            Snackbar.show("下载更新失败：下载地址为空", type = SnackbarType.ERROR, id = "downloadProcess")
            return
        }

        val candidates = buildList {
            if (rawUrl.startsWith("https://github.com/", ignoreCase = true)) {
                Constants.GITHUB_PROXIES
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .forEach { proxy ->
                        val normalized = if (proxy.endsWith("/")) proxy else "$proxy/"
                        add(normalized + rawUrl)
                    }
            }
            add(rawUrl)
        }.distinct()

        _isUpdating = true
        _updateDownloaded = false
        Snackbar.show(
            "开始下载更新",
            leadingLoading = true,
            duration = 10_000,
            id = "downloadProcess",
        )

        var lastError: Exception? = null
        try {
            for ((idx, url) in candidates.withIndex()) {
                try {
                    if (latestFile.exists()) latestFile.delete()
                    Downloader.downloadTo(url, latestFile.path) {
                        Snackbar.show(
                            "正在下载更新: $it%",
                            leadingLoading = true,
                            duration = 10_000,
                            id = "downloadProcess",
                        )
                    }
                    if (!latestFile.exists() || latestFile.length() <= 1024L) {
                        throw IOException("下载的安装包不完整")
                    }
                    _updateDownloaded = true
                    Snackbar.show("下载更新成功", id = "downloadProcess")
                    return
                } catch (ex: Exception) {
                    log.e("下载更新失败 ($url)", ex)
                    lastError = ex
                    if (idx < candidates.lastIndex) {
                        val nextMsg = if (idx == candidates.lastIndex - 1) {
                            "镜像通道失败，正在直连下载…"
                        } else {
                            "镜像通道 ${idx + 1} 失败，正在切换备用镜像…"
                        }
                        Snackbar.show(
                            nextMsg,
                            leadingLoading = true,
                            duration = 10_000,
                            id = "downloadProcess",
                        )
                    }
                }
            }
            Snackbar.show(
                lastError?.message?.takeIf { it.isNotBlank() } ?: "下载更新失败",
                type = SnackbarType.ERROR,
                id = "downloadProcess",
            )
        } finally {
            _isUpdating = false
        }
    }
}