package top.yogiczy.mytv.core.data.repositories.git

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import top.yogiczy.mytv.core.data.entities.git.GitRelease
import top.yogiczy.mytv.core.data.network.await
import top.yogiczy.mytv.core.data.repositories.git.parser.GitReleaseParser
import top.yogiczy.mytv.core.data.utils.Loggable
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * git数据获取
 */
class GitRepository : Loggable() {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    /**
     * 获取最新发行版
     */
    suspend fun latestRelease(url: String): GitRelease {
        log.d("获取最新发行版: $url")

        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "mytv-android")
            .build()

        val response = try {
            client.newCall(request).await()
        } catch (ex: Exception) {
            log.e("获取最新发行版失败", ex)
            throw IOException("检查更新失败，请检查网络连接", ex)
        }

        response.use { res ->
            if (!res.isSuccessful) {
                val msg = when (res.code) {
                    404 -> "当前仓库暂无已发布的在线更新版本"
                    403 -> "GitHub 接口请求受限，请稍后再试"
                    else -> "检查更新失败（HTTP ${res.code}）"
                }
                log.e("获取最新发行版失败: HTTP ${res.code} ${res.message}")
                throw IOException(msg)
            }

            val body = res.body?.string().orEmpty()
            val parser = GitReleaseParser.instances.first { it.isSupport(url) }
            return withContext(Dispatchers.IO) {
                parser.parse(body)
            }
        }
    }
}