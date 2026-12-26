package top.yogiczy.mytv.core.data.entities.vod

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
@Immutable
data class VodSite(
    val key: String = "",
    val name: String = "",
    val api: String = "",
    val type: Int = 1,
    val searchable: Boolean = true,
    val ext: String = "",
    val jar: String = "",
)

@Immutable
data class VodRepoEntry(
    val name: String,
    val url: String,
)

@Immutable
data class VodConfig(
    val sourceUrl: String = "",
    val spider: String = "",
    val sites: List<VodSite> = emptyList(),
    val repoEntries: List<VodRepoEntry> = emptyList(),
    val skippedSpiderCount: Int = 0,
    val liveUrlCount: Int = 0,
)

@Immutable
data class VodCategory(
    val id: String,
    val name: String,
)

@Immutable
data class VodItem(
    val id: String,
    val name: String,
    val pic: String = "",
    val remarks: String = "",
    val typeName: String = "",
)

@Immutable
data class VodEpisode(
    val name: String,
    val url: String,
)

@Immutable
data class VodPlayLine(
    val name: String,
    val episodes: List<VodEpisode>,
)

@Immutable
data class VodDetail(
    val id: String,
    val name: String,
    val pic: String = "",
    val remarks: String = "",
    val typeName: String = "",
    val year: String = "",
    val area: String = "",
    val actor: String = "",
    val director: String = "",
    val content: String = "",
    val playLines: List<VodPlayLine> = emptyList(),
)

@Immutable
data class VodHomeResult(
    val categories: List<VodCategory>,
    val items: List<VodItem>,
)

@Immutable
data class VodPageResult(
    val items: List<VodItem>,
    val page: Int,
    val pageCount: Int,
)

@Immutable
data class VodPlayResult(
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val parse: Int = 0,
)

@Serializable
@Immutable
data class VodHistoryItem(
    val siteKey: String = "",
    val siteName: String = "",
    val siteApi: String = "",
    val siteType: Int = 1,
    val siteExt: String = "",
    val siteJar: String = "",
    val vodId: String = "",
    val vodName: String = "",
    val vodPic: String = "",
    val lineName: String = "",
    val episodeIdx: Int = 0,
    val episodeName: String = "",
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Serializable
@Immutable
data class VodFavoriteItem(
    val siteKey: String = "",
    val siteName: String = "",
    val siteApi: String = "",
    val siteType: Int = 1,
    val siteExt: String = "",
    val siteJar: String = "",
    val vodId: String = "",
    val vodName: String = "",
    val vodPic: String = "",
    val remarks: String = "",
    val typeName: String = "",
    val addedAt: Long = System.currentTimeMillis(),
)

@Immutable
data class VodSearchResult(
    val site: VodSite,
    val item: VodItem,
)

