package top.yogiczy.mytv.core.data.repositories.git.parser

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import top.yogiczy.mytv.core.data.entities.git.GitRelease

/**
 * github发行版解析（同时支持 `/releases/latest` 单对象与 `/releases?per_page=10` 列表）
 */
class GithubGitReleaseParser : GitReleaseParser {
    private val jsonParser = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    override fun isSupport(url: String): Boolean {
        return url.contains("github.com")
    }

    override suspend fun parse(data: String): GitRelease {
        val root = jsonParser.parseToJsonElement(data)
        val releaseObj = when (root) {
            is JsonObject -> root
            is JsonArray -> {
                val releases = root.mapNotNull { it as? JsonObject }
                    .filterNot { it["draft"]?.jsonPrimitive?.booleanOrNull == true }
                releases.firstOrNull { rel ->
                    rel["assets"]?.jsonArray.orEmpty().any { asset ->
                        (asset as? JsonObject)?.get("name")?.jsonPrimitive?.contentOrNull
                            ?.endsWith(".apk", ignoreCase = true) == true
                    }
                } ?: releases.firstOrNull()
                    ?: throw IllegalStateException("当前仓库暂无已发布的在线更新版本")
            }
            else -> throw IllegalStateException("发行版数据格式无效")
        }

        val rawTag = releaseObj["tag_name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val version = rawTag.replace(Regex("^[^0-9]+"), "")
        if (version.isEmpty()) {
            throw IllegalStateException("发行版版本号无效：$rawTag")
        }

        val assets = releaseObj["assets"]?.jsonArray.orEmpty().mapNotNull { it as? JsonObject }
        val apkAssets = assets.filter {
            it["name"]?.jsonPrimitive?.contentOrNull?.endsWith(".apk", ignoreCase = true) == true
        }
        val selectedAsset = apkAssets.firstOrNull {
            val name = it["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
            name.contains("all", ignoreCase = true) || name.contains("universal", ignoreCase = true)
        } ?: apkAssets.firstOrNull()
            ?: throw IllegalStateException("发行版暂无 APK 安装包")

        val downloadUrl = selectedAsset["browser_download_url"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        if (downloadUrl.isEmpty()) {
            throw IllegalStateException("发行版暂无有效 APK 下载地址")
        }

        return GitRelease(
            version = version,
            downloadUrl = downloadUrl,
            description = releaseObj["body"]?.jsonPrimitive?.contentOrNull.orEmpty(),
        )
    }
}