package top.yogiczy.mytv.core.data.repositories.git.parser

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import top.yogiczy.mytv.core.data.entities.git.GitRelease

/**
 * github发行版解析
 */
class GithubGitReleaseParser : GitReleaseParser {
    override fun isSupport(url: String): Boolean {
        return url.contains("github.com")
    }

    override suspend fun parse(data: String): GitRelease {
        val json = Json.parseToJsonElement(data).jsonObject
        val rawTag = json["tag_name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val version = rawTag.replace(Regex("^[^0-9]+"), "")
        if (version.isEmpty()) {
            throw IllegalStateException("发行版版本号无效：$rawTag")
        }

        val assets = json["assets"]?.jsonArray.orEmpty().mapNotNull { it as? JsonObject }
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
            description = json["body"]?.jsonPrimitive?.contentOrNull.orEmpty(),
        )
    }
}