package top.yogiczy.mytv.core.data.repositories.git

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import top.yogiczy.mytv.core.data.entities.git.GitRelease
import top.yogiczy.mytv.core.data.network.DohDns
import top.yogiczy.mytv.core.data.network.await
import top.yogiczy.mytv.core.data.repositories.git.parser.GitReleaseParser
import top.yogiczy.mytv.core.data.utils.Constants
import top.yogiczy.mytv.core.data.utils.Loggable
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * git数据获取（支持 DoH 与多镜像代理回退）
 */
class GitRepository : Loggable() {
    private val client = OkHttpClient.Builder()
        .dns(DohDns)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    /**
     * 获取最新发行版
     */
    suspend fun latestRelease(url: String): GitRelease {
        log.d("获取最新发行版: $url")
        val parser = GitReleaseParser.instances.first { it.isSupport(url) }

        val candidates = buildList {
            add(url)
            if (url.startsWith("https://", ignoreCase = true)) {
                Constants.GITHUB_PROXIES.forEach { proxy ->
                    add(proxy + url)
                }
            }
        }

        var lastError: Exception? = null
        for ((index, candidateUrl) in candidates.withIndex()) {
            val request = Request.Builder()
                .url(candidateUrl)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "mytv-android")
                .build()

            val response = try {
                client.newCall(request).await()
            } catch (ex: Exception) {
                log.w("获取最新发行版网络失败 ($candidateUrl): ${ex.message}")
                lastError = IOException("检查更新失败，请检查网络连接", ex)
                continue
            }

            response.use { res ->
                if (!res.isSuccessful) {
                    val msg = when (res.code) {
                        404 -> "当前仓库暂无已发布的在线更新版本"
                        403 -> "GitHub 接口请求受限，请稍后再试"
                        else -> "检查更新失败（HTTP ${res.code}）"
                    }
                    log.e("获取最新发行版失败 ($candidateUrl): HTTP ${res.code} ${res.message}")
                    if (index == 0 && res.code == 404) {
                        throw IOException(msg)
                    }
                    lastError = IOException(msg)
                    return@use
                }

                val body = res.body?.string().orEmpty()
                val parsed = runCatching {
                    withContext(Dispatchers.IO) { parser.parse(body) }
                }.getOrElse { ex ->
                    lastError = if (ex is Exception) ex else IOException(ex.message, ex)
                    null
                }
                if (parsed != null) return parsed
            }
        }

        throw lastError ?: IOException("检查更新失败，请检查网络连接")
    }
}