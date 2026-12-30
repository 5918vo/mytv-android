package top.yogiczy.mytv.tv.ui.screens.vod

import android.net.Uri
import android.view.SurfaceView
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.SingleSampleMediaSource
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yogiczy.mytv.core.data.entities.vod.VodConfig
import top.yogiczy.mytv.core.data.entities.vod.VodEpisode
import top.yogiczy.mytv.core.data.entities.vod.VodHistoryItem
import top.yogiczy.mytv.core.data.entities.vod.VodPlayLine
import top.yogiczy.mytv.core.data.entities.vod.VodSubtitle
import top.yogiczy.mytv.core.data.repositories.vod.VodRepository
import top.yogiczy.mytv.tv.dlna.BilibiliCastResolver
import top.yogiczy.mytv.tv.dlna.DlnaBridge
import top.yogiczy.mytv.tv.dlna.DlnaControlEvent
import top.yogiczy.mytv.tv.dlna.DlnaPlaybackState
import top.yogiczy.mytv.tv.ui.material.CircularProgressIndicator
import top.yogiczy.mytv.tv.ui.material.Drawer
import top.yogiczy.mytv.tv.ui.material.DrawerPosition
import top.yogiczy.mytv.tv.ui.screens.videoplayer.player.Media3VideoPlayer
import top.yogiczy.mytv.tv.ui.utils.Configs
import top.yogiczy.mytv.tv.ui.utils.LiquidGlass
import top.yogiczy.mytv.tv.ui.utils.captureBackKey
import top.yogiczy.mytv.tv.ui.utils.focusOnLaunched
import top.yogiczy.mytv.tv.ui.utils.saveRequestFocus
import top.yogiczy.mytv.tv.utlis.WebViewSniffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class VodTrackOption(
    val label: String,
    val groupIndex: Int,
    val trackIndex: Int,
    val isSelected: Boolean,
)

@OptIn(UnstableApi::class)
@Composable
internal fun VodPlayerOverlay(
    playback: ActiveVodPlayback,
    vodConfig: VodConfig?,
    onHistoryUpdated: () -> Unit,
    onLineChanged: (Int) -> Unit = {},
    onSearchOtherSources: () -> Unit = {},
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val lines = playback.detail.playLines
    val initialLineIdx = remember(playback) {
        lines.indexOfFirst { it.name == playback.line.name }.takeIf { it >= 0 } ?: 0
    }
    var currentLineIdx by remember { mutableIntStateOf(initialLineIdx) }
    var currentIdx by remember {
        val initEps = (lines.getOrNull(initialLineIdx) ?: playback.line).episodes
        mutableIntStateOf(playback.initialEpisodeIdx.coerceIn(0, initEps.lastIndex.coerceAtLeast(0)))
    }
    var pendingSeekMs by remember { mutableLongStateOf(playback.initialPositionMs) }
    var currentPosMs by remember { mutableLongStateOf(playback.initialPositionMs) }
    var bufferedPosMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var aspectMode by remember { mutableStateOf(VodAspectMode.ORIGINAL) }
    var videoAspectRatio by remember { mutableFloatStateOf(16f / 9f) }
    var skipIntroSec by remember { mutableIntStateOf(Configs.vodSkipIntroSec) }
    var skipOutroSec by remember { mutableIntStateOf(Configs.vodSkipOutroSec) }
    var showControlsDrawer by remember { mutableStateOf(false) }
    var playerError by remember { mutableStateOf<String?>(null) }
    var isResolving by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(false) }
    var resolvingText by remember { mutableStateOf("正在解析播放地址…") }
    var isPlaying by remember { mutableStateOf(false) }
    var hasPlaybackStarted by remember { mutableStateOf(false) }
    var osdVisible by remember { mutableStateOf(true) }
    var osdResetToken by remember { mutableIntStateOf(0) }
    var retryNonce by remember { mutableIntStateOf(0) }

    // 交互式进度快进预览（450ms 合并提交）
    var scrubPreviewMs by remember { mutableStateOf<Long?>(null) }
    var scrubDeltaSec by remember { mutableIntStateOf(0) }
    var scrubCommitJob by remember { mutableStateOf<Job?>(null) }

    // 下一集 5 秒倒计时与预加载
    var nextEpCountdownSec by remember { mutableIntStateOf(-1) }
    var nextEpDismissedForIdx by remember { mutableIntStateOf(-1) }
    var prefetchedNextForIdx by remember { mutableIntStateOf(-1) }

    // 实时时钟
    var clockText by remember {
        mutableStateOf(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()))
    }

    // 音轨 / 字幕轨 + 实时字幕渲染
    var audioTracks by remember { mutableStateOf<List<VodTrackOption>>(emptyList()) }
    var subtitleTracks by remember { mutableStateOf<List<VodTrackOption>>(emptyList()) }
    var subtitlesDisabled by remember { mutableStateOf(false) }
    var activeCueTexts by remember { mutableStateOf<List<String>>(emptyList()) }
    var activeExternalSubs by remember { mutableStateOf<List<VodSubtitle>>(emptyList()) }

    var lastPlayUrl by remember { mutableStateOf("") }
    var lastPlayParse by remember { mutableIntStateOf(0) }
    var activePlayUrl by remember { mutableStateOf("") }
    var activePlayHeaders by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var activeAudioUrl by remember { mutableStateOf("") }
    var forcedHlsAttempted by remember { mutableStateOf(false) }
    var availableQualities by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var extraUrlHeadersMap by remember { mutableStateOf<Map<String, Map<String, String>>>(emptyMap()) }
    var activeQualityIdx by remember { mutableIntStateOf(0) }
    var triedQualityIndices by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var drawerEpChunkIdx by remember(currentLineIdx) {
        mutableIntStateOf((playback.initialEpisodeIdx / 24).coerceAtLeast(0))
    }

    val playerFocusRequester = remember { FocusRequester() }
    val currentLine: VodPlayLine = lines.getOrNull(currentLineIdx) ?: playback.line
    val safeEpisodeIdx = currentIdx.coerceIn(0, currentLine.episodes.lastIndex.coerceAtLeast(0))
    val episode: VodEpisode? = currentLine.episodes.getOrNull(safeEpisodeIdx)
    val nextEpisode: VodEpisode? = currentLine.episodes.getOrNull(safeEpisodeIdx + 1)
    val allLineNames = remember(playback.detail.playLines) {
        playback.detail.playLines.map { it.name }
    }

    fun activeLine(): VodPlayLine = lines.getOrNull(currentLineIdx) ?: playback.line

    val httpFactory = remember {
        DefaultHttpDataSource.Factory()
            .setConnectTimeoutMs(8_000)
            .setReadTimeoutMs(15_000)
            .setAllowCrossProtocolRedirects(true)
    }

    val exoPlayer = remember {
        val mediaSourceFactory = DefaultMediaSourceFactory(
            DefaultDataSource.Factory(context, httpFactory)
        )
        val renderersFactory = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)

        ExoPlayer.Builder(context)
            .setRenderersFactory(renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(Media3VideoPlayer.buildVodLoadControl())
            .build()
            .apply { playWhenReady = true }
    }

    fun publishDlnaState(overrideState: String? = null) {
        val state = overrideState ?: when {
            isResolving || exoPlayer.playbackState == Player.STATE_BUFFERING -> "TRANSITIONING"
            exoPlayer.playbackState == Player.STATE_ENDED || exoPlayer.playbackState == Player.STATE_IDLE -> "STOPPED"
            exoPlayer.isPlaying || exoPlayer.playWhenReady -> "PLAYING"
            else -> "PAUSED_PLAYBACK"
        }
        val epName = episode?.name?.takeIf { it.isNotBlank() && it != playback.detail.name }
        val displayTitle = if (epName != null) "${playback.detail.name} · $epName" else playback.detail.name
        DlnaBridge.playbackState = DlnaPlaybackState(
            state = state,
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L),
            durationMs = exoPlayer.duration.coerceAtLeast(0L),
            uri = activePlayUrl.ifBlank { episode?.url.orEmpty() },
            title = displayTitle,
        )
    }

    fun inferSubtitleMimeType(sub: VodSubtitle): String {
        val fmt = sub.format.trim().lowercase()
        if (fmt.startsWith("text/") || fmt.startsWith("application/")) return fmt
        val clean = sub.url.substringBefore('?').substringBefore('#').lowercase()
        return when {
            fmt == "vtt" || clean.endsWith(".vtt") -> MimeTypes.TEXT_VTT
            fmt == "ass" || fmt == "ssa" || clean.endsWith(".ass") || clean.endsWith(".ssa") -> MimeTypes.TEXT_SSA
            fmt == "ttml" || clean.endsWith(".ttml") || clean.endsWith(".xml") -> MimeTypes.APPLICATION_TTML
            else -> MimeTypes.APPLICATION_SUBRIP
        }
    }

    fun buildSubtitleConfigs(subs: List<VodSubtitle>): List<MediaItem.SubtitleConfiguration> {
        return subs.mapIndexedNotNull { idx, sub ->
            val cleanUrl = VodRepository.parseHeaderUrl(sub.url).first.trim()
            if (!cleanUrl.startsWith("http", ignoreCase = true)) return@mapIndexedNotNull null
            MediaItem.SubtitleConfiguration.Builder(Uri.parse(cleanUrl))
                .setMimeType(inferSubtitleMimeType(sub))
                .setLanguage(sub.lang.ifBlank { "zh" })
                .setLabel(sub.name.ifBlank { "外挂字幕 ${idx + 1}" })
                .setSelectionFlags(if (idx == 0) C.SELECTION_FLAG_DEFAULT else 0)
                .build()
        }
    }

    fun startExoPlayer(
        url: String,
        headers: Map<String, String>,
        subs: List<VodSubtitle> = activeExternalSubs,
        forceHls: Boolean = false,
        audioUrl: String = activeAudioUrl,
    ) {
        val cleanAudioUrl = audioUrl.trim().takeIf { it.startsWith("http", ignoreCase = true) }.orEmpty()
        activePlayUrl = url
        activePlayHeaders = headers
        activeExternalSubs = subs
        activeAudioUrl = cleanAudioUrl
        lastPlayUrl = url
        activeCueTexts = emptyList()
        val ua = headers.entries
            .firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }?.value
        val otherHeaders = headers
            .filterKeys { !it.equals("User-Agent", ignoreCase = true) }
        httpFactory.setUserAgent(ua ?: "okhttp/3.12.11")
        httpFactory.setDefaultRequestProperties(otherHeaders)

        val subConfigs = buildSubtitleConfigs(subs)
        val mediaItem = MediaItem.Builder()
            .setUri(url)
            .setSubtitleConfigurations(subConfigs)
            .build()

        if (forceHls) {
            val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)
            val hlsSource = HlsMediaSource.Factory(dataSourceFactory)
                .setAllowChunklessPreparation(true)
                .createMediaSource(mediaItem)
            val extraSources = buildList {
                if (cleanAudioUrl.isNotBlank()) {
                    add(
                        DefaultMediaSourceFactory(dataSourceFactory)
                            .createMediaSource(MediaItem.fromUri(cleanAudioUrl))
                    )
                }
                subConfigs.forEach { cfg ->
                    add(
                        SingleSampleMediaSource.Factory(dataSourceFactory)
                            .createMediaSource(cfg, C.TIME_UNSET)
                    )
                }
            }
            if (extraSources.isNotEmpty()) {
                exoPlayer.setMediaSource(MergingMediaSource(hlsSource, *extraSources.toTypedArray()))
            } else {
                exoPlayer.setMediaSource(hlsSource)
            }
        } else if (cleanAudioUrl.isNotBlank()) {
            // 音视频分离直推（如 B 站 DASH 高清视频流 + 独立音轨流），通过 MergingMediaSource 同步混流播放
            val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)
            val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)
            val videoSource = mediaSourceFactory.createMediaSource(mediaItem)
            val audioSource = mediaSourceFactory.createMediaSource(MediaItem.fromUri(cleanAudioUrl))
            exoPlayer.setMediaSource(MergingMediaSource(videoSource, audioSource))
        } else {
            exoPlayer.setMediaItem(mediaItem)
        }
        exoPlayer.setPlaybackSpeed(playbackSpeed)
        exoPlayer.prepare()
    }

    fun isExtensionlessHttpUrl(url: String): Boolean {
        if (!url.startsWith("http", ignoreCase = true)) return false
        val path = url.substringBefore('?').substringBefore('#')
        val lastSeg = path.substringAfterLast('/', "")
        return !lastSeg.contains('.')
    }

    fun parseBiliEpisodeUrl(url: String): Pair<String, Long>? {
        if (!url.startsWith("bili://", ignoreCase = true)) return null
        val rest = url.substringAfter("://")
        val bvid = rest.substringBefore('/').trim()
        val cid = rest.substringAfter('/', "").substringBefore('?').toLongOrNull() ?: return null
        if (bvid.isBlank() || cid <= 0L) return null
        return bvid to cid
    }

    fun saveProgress(idx: Int = currentIdx) {
        if (playback.isDirectCast) return
        if (!hasPlaybackStarted) return
        if (playback.detail.name.isBlank()) return
        val line = activeLine()
        if (line.episodes.isEmpty()) return
        val safeIdx = idx.coerceIn(0, line.episodes.lastIndex)
        val epName = line.episodes[safeIdx].name
        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
        val dur = exoPlayer.duration.coerceAtLeast(0L)
        Configs.upsertVodHistory(
            VodHistoryItem(
                siteKey = playback.site.key,
                siteName = playback.site.name,
                siteApi = playback.site.api,
                siteType = playback.site.type,
                siteExt = playback.site.ext,
                siteJar = playback.site.jar,
                vodId = playback.detail.id,
                vodName = playback.detail.name,
                vodPic = playback.detail.pic,
                lineName = line.name,
                episodeIdx = safeIdx,
                episodeName = epName,
                positionMs = pos,
                durationMs = dur,
            )
        )
        onHistoryUpdated()
    }

    fun triggerScrub(deltaSec: Int) {
        val dur = exoPlayer.duration.coerceAtLeast(0L)
        val base = scrubPreviewMs ?: exoPlayer.currentPosition.coerceAtLeast(0L)
        val rawTarget = (base + deltaSec * 1000L).coerceAtLeast(0L)
        val clamped = if (dur > 0L) rawTarget.coerceAtMost(dur) else rawTarget
        scrubPreviewMs = clamped
        scrubDeltaSec += deltaSec
        osdResetToken++
        scrubCommitJob?.cancel()
        scrubCommitJob = coroutineScope.launch {
            delay(450L)
            val commitTarget = scrubPreviewMs ?: return@launch
            exoPlayer.seekTo(commitTarget)
            currentPosMs = commitTarget
            scrubPreviewMs = null
            scrubDeltaSec = 0
        }
    }

    fun commitPendingScrubIfAny() {
        val target = scrubPreviewMs ?: return
        scrubCommitJob?.cancel()
        exoPlayer.seekTo(target)
        currentPosMs = target
        scrubPreviewMs = null
        scrubDeltaSec = 0
    }

    fun selectAudioTrack(option: VodTrackOption) {
        val group = exoPlayer.currentTracks.groups.getOrNull(option.groupIndex) ?: return
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
            .build()
    }

    fun selectSubtitleTrack(option: VodTrackOption?) {
        val builder = exoPlayer.trackSelectionParameters.buildUpon()
        if (option == null) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            subtitlesDisabled = true
            activeCueTexts = emptyList()
        } else {
            val group = exoPlayer.currentTracks.groups.getOrNull(option.groupIndex) ?: return
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
            subtitlesDisabled = false
        }
        exoPlayer.trackSelectionParameters = builder.build()
    }

    fun advanceToNextEpisode() {
        val line = activeLine()
        if (currentIdx < line.episodes.lastIndex) {
            nextEpCountdownSec = -1
            nextEpDismissedForIdx = -1
            pendingSeekMs = 0L
            currentIdx++
        }
    }

    // 实时时钟每 15 秒更新
    LaunchedEffect(Unit) {
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        while (true) {
            clockText = fmt.format(Date())
            delay(15_000L)
        }
    }

    // OSD 4 秒无操作自动隐藏（暂停 / 解析中 / 报错 / 抽屉 / 拖动预览时常显）
    val shouldKeepOsdVisible = !isPlaying || isResolving || playerError != null ||
        showControlsDrawer || scrubPreviewMs != null
    LaunchedEffect(osdResetToken, shouldKeepOsdVisible) {
        osdVisible = true
        if (!shouldKeepOsdVisible) {
            delay(4_000L)
            osdVisible = false
        }
    }

    // 下一集 5 秒倒计时协程
    LaunchedEffect(nextEpCountdownSec) {
        if (nextEpCountdownSec > 0) {
            delay(1_000L)
            if (nextEpCountdownSec == 1) {
                advanceToNextEpisode()
            } else if (nextEpCountdownSec > 1) {
                nextEpCountdownSec--
            }
        }
    }

    // 关闭控制抽屉 / 错误卡 / 倒计时后焦点回到播放器根容器
    val hasInteractiveOverlay = showControlsDrawer || playerError != null || nextEpCountdownSec > 0
    LaunchedEffect(hasInteractiveOverlay) {
        if (!hasInteractiveOverlay) {
            delay(30)
            playerFocusRequester.saveRequestFocus()
        }
    }

    DisposableEffect(Unit) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                publishDlnaState(
                    when {
                        playing -> "PLAYING"
                        exoPlayer.playbackState == Player.STATE_READY -> "PAUSED_PLAYBACK"
                        else -> null
                    }
                )
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    val ratio = (videoSize.width.toFloat() * videoSize.pixelWidthHeightRatio) / videoSize.height.toFloat()
                    if (ratio in 0.25f..4.0f) {
                        videoAspectRatio = ratio
                    }
                }
            }

            override fun onCues(cueGroup: CueGroup) {
                activeCueTexts = cueGroup.cues
                    .mapNotNull { it.text?.toString()?.trim()?.takeIf(String::isNotEmpty) }
            }

            override fun onTracksChanged(tracks: Tracks) {
                val parsedAudio = mutableListOf<VodTrackOption>()
                val parsedSubs = mutableListOf<VodTrackOption>()
                tracks.groups.forEachIndexed { gIdx, group ->
                    when (group.type) {
                        C.TRACK_TYPE_AUDIO -> {
                            for (tIdx in 0 until group.length) {
                                if (!group.isTrackSupported(tIdx)) continue
                                val fmt = group.getTrackFormat(tIdx)
                                val label = buildString {
                                    val base = fmt.label?.takeIf { it.isNotBlank() }
                                        ?: fmt.language?.takeIf { it.isNotBlank() && it != "und" }?.uppercase()
                                        ?: "音轨 ${parsedAudio.size + 1}"
                                    append(base)
                                    val codec = fmt.sampleMimeType?.substringAfter('/')?.uppercase()
                                    val ch = if (fmt.channelCount > 0) "${fmt.channelCount}ch" else ""
                                    val extra = listOfNotNull(codec?.takeIf { it.isNotBlank() }, ch.takeIf { it.isNotBlank() })
                                        .joinToString(" ")
                                    if (extra.isNotBlank() && !base.contains(extra, ignoreCase = true)) {
                                        append(" ($extra)")
                                    }
                                }
                                parsedAudio.add(
                                    VodTrackOption(
                                        label = label,
                                        groupIndex = gIdx,
                                        trackIndex = tIdx,
                                        isSelected = group.isTrackSelected(tIdx),
                                    )
                                )
                            }
                        }

                        C.TRACK_TYPE_TEXT -> {
                            for (tIdx in 0 until group.length) {
                                val fmt = group.getTrackFormat(tIdx)
                                val label = fmt.label?.takeIf { it.isNotBlank() }
                                    ?: fmt.language?.takeIf { it.isNotBlank() && it != "und" }?.uppercase()
                                    ?: "字幕 ${parsedSubs.size + 1}"
                                parsedSubs.add(
                                    VodTrackOption(
                                        label = label,
                                        groupIndex = gIdx,
                                        trackIndex = tIdx,
                                        isSelected = group.isTrackSelected(tIdx),
                                    )
                                )
                            }
                        }
                    }
                }
                audioTracks = parsedAudio
                subtitleTracks = parsedSubs
                subtitlesDisabled = exoPlayer.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    playerError = null
                    val wasStarted = hasPlaybackStarted
                    hasPlaybackStarted = true
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                    bufferedPosMs = exoPlayer.bufferedPosition.coerceAtLeast(0L)
                    val target = if (pendingSeekMs > 0L) {
                        pendingSeekMs
                    } else if (skipIntroSec > 0) {
                        skipIntroSec * 1000L
                    } else 0L
                    if (target > 0L) {
                        exoPlayer.seekTo(target)
                        pendingSeekMs = 0L
                    }
                    if (!wasStarted) {
                        saveProgress()
                    }
                } else if (playbackState == Player.STATE_ENDED) {
                    val line = activeLine()
                    if (Configs.vodAutoPlayNext && currentIdx < line.episodes.lastIndex &&
                        nextEpDismissedForIdx != currentIdx
                    ) {
                        nextEpCountdownSec = 5
                    }
                }
                publishDlnaState()
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                // 1) 无后缀或容器无法识别时，自动强制以 HLS (chunkless) 重试一次
                val shouldRetryAsHls = !forcedHlsAttempted &&
                    activePlayUrl.startsWith("http", ignoreCase = true) &&
                    (
                        error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
                            error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ||
                            (error.errorCode == PlaybackException.ERROR_CODE_IO_UNSPECIFIED &&
                                isExtensionlessHttpUrl(activePlayUrl))
                        )
                if (shouldRetryAsHls) {
                    forcedHlsAttempted = true
                    playerError = null
                    startExoPlayer(activePlayUrl, activePlayHeaders, activeExternalSubs, forceHls = true)
                    return
                }

                // 2) 若返回多清晰度/多线路 extraUrls，自动依次回退到下一个未尝试的地址
                if (availableQualities.size > 1) {
                    val nextIdx = availableQualities.indices.firstOrNull { it !in triedQualityIndices }
                    if (nextIdx != null) {
                        val nextUrl = availableQualities[nextIdx].second
                        if (nextUrl.isNotBlank()) {
                            activeQualityIdx = nextIdx
                            triedQualityIndices = triedQualityIndices + nextIdx
                            forcedHlsAttempted = false
                            playerError = null
                            val qHeaders = extraUrlHeadersMap[nextUrl]?.takeIf { it.isNotEmpty() } ?: activePlayHeaders
                            startExoPlayer(nextUrl, qHeaders, activeExternalSubs, forceHls = false)
                            return
                        }
                    }
                }

                val httpCode = (error.cause as? HttpDataSource.InvalidResponseCodeException)?.responseCode
                val causeMsg = error.cause?.message?.take(60)
                val shortUrl = lastPlayUrl.take(64)
                val details = buildList {
                    add(error.errorCodeName)
                    if (httpCode != null) add("HTTP $httpCode")
                    if (lastPlayParse == 1) add("parse=1")
                    if (lastPlayUrl.contains("127.0.0.1:9978")) add("本地代理")
                    if (!causeMsg.isNullOrBlank()) add(causeMsg)
                }.joinToString(" · ")
                playerError = if (shortUrl.isNotBlank()) "$details\n$shortUrl" else details
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            scrubCommitJob?.cancel()
            saveProgress()
            DlnaBridge.playbackState = DlnaPlaybackState()
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(currentLineIdx, safeEpisodeIdx, episode?.url, retryNonce) {
        val ep = episode ?: return@LaunchedEffect
        playerError = null
        hasPlaybackStarted = false
        isBuffering = false
        nextEpCountdownSec = -1
        nextEpDismissedForIdx = -1
        prefetchedNextForIdx = -1
        currentPosMs = pendingSeekMs
        bufferedPosMs = 0L
        durationMs = 0L
        availableQualities = emptyList()
        extraUrlHeadersMap = emptyMap()
        activeQualityIdx = 0
        triedQualityIndices = emptySet()
        forcedHlsAttempted = false
        audioTracks = emptyList()
        subtitleTracks = emptyList()
        activeCueTexts = emptyList()
        activeExternalSubs = emptyList()
        activeAudioUrl = ""

        // 手机直推 / B站分P合集投屏播放：支持初始预解析直播 + 切集/自动连播懒解析真 1080P+ DASH
        if (playback.isDirectCast) {
            val biliEp = parseBiliEpisodeUrl(ep.url)
            if (biliEp != null) {
                if (safeEpisodeIdx == playback.initialEpisodeIdx &&
                    retryNonce == 0 &&
                    playback.directPlayUrl.startsWith("http", ignoreCase = true)
                ) {
                    isResolving = false
                    startExoPlayer(
                        url = playback.directPlayUrl,
                        headers = playback.directPlayHeaders,
                        subs = emptyList(),
                        forceHls = false,
                        audioUrl = playback.directAudioUrl,
                    )
                    return@LaunchedEffect
                }
                isResolving = true
                resolvingText = "正在解析 B站高清流（${ep.name}）…"
                val resolvedBili = runCatching {
                    BilibiliCastResolver.resolveEpisode(biliEp.first, biliEp.second, ep.name)
                }
                resolvedBili.onSuccess { req ->
                    isResolving = false
                    startExoPlayer(
                        url = req.url,
                        headers = req.headers,
                        subs = emptyList(),
                        forceHls = false,
                        audioUrl = req.audioUrl,
                    )
                }.onFailure { ex ->
                    isResolving = false
                    playerError = "解析 B站分集失败：${ex.message}"
                }
                return@LaunchedEffect
            }
            isResolving = false
            startExoPlayer(
                url = ep.url,
                headers = playback.directPlayHeaders,
                subs = emptyList(),
                forceHls = false,
                audioUrl = playback.directAudioUrl,
            )
            return@LaunchedEffect
        }

        isResolving = true
        resolvingText = "正在解析播放地址…"
        val resolved = VodRepository.resolvePlayUrl(
            site = playback.site,
            flag = currentLine.name,
            episodeUrl = ep.url,
            allFlags = allLineNames,
            config = vodConfig,
        )
        resolved.onSuccess { playRes ->
            lastPlayUrl = playRes.url
            lastPlayParse = playRes.parse
            if (playRes.url.isBlank()) {
                isResolving = false
                playerError = "未获取到有效播放地址"
                return@onSuccess
            }
            val isDirectStream = playRes.url.contains(".m3u8", ignoreCase = true) ||
                playRes.url.contains(".mp4", ignoreCase = true) ||
                playRes.url.contains(".flv", ignoreCase = true) ||
                playRes.url.contains(".mkv", ignoreCase = true) ||
                playRes.url.contains("127.0.0.1:9978")

            val finalResult = if (playRes.parse == 1 && !isDirectStream) {
                resolvingText = "正在嗅探真实视频地址…"
                val sniffed = WebViewSniffer.sniff(
                    context = context,
                    pageUrl = playRes.url,
                    initialHeaders = playRes.headers,
                    ads = vodConfig?.ads.orEmpty(),
                    clickJs = playRes.click,
                    rules = vodConfig?.rules.orEmpty(),
                )
                if (sniffed == null) {
                    isResolving = false
                    playerError = "网页嗅探超时（parse=1），未抓到视频流\n${playRes.url.take(64)}"
                    return@onSuccess
                }
                lastPlayUrl = sniffed.url
                lastPlayParse = 0
                sniffed.copy(subs = playRes.subs)
            } else {
                availableQualities = playRes.extraUrls
                extraUrlHeadersMap = playRes.extraUrlHeaders
                activeQualityIdx = 0
                triedQualityIndices = setOf(0)
                playRes
            }

            isResolving = false
            val initialHeaders = finalResult.extraUrlHeaders[finalResult.url]?.takeIf { it.isNotEmpty() }
                ?: finalResult.headers
            startExoPlayer(finalResult.url, initialHeaders, finalResult.subs, forceHls = false)
        }.onFailure { ex ->
            isResolving = false
            playerError = "解析播放地址失败：${ex.message}"
        }
    }

    LaunchedEffect(playbackSpeed) {
        exoPlayer.setPlaybackSpeed(playbackSpeed)
    }

    // 监听 DLNA 投屏远程播控指令（播放 / 暂停 / 拖动进度 / 停止）
    LaunchedEffect(Unit) {
        DlnaBridge.controlFlow.collect { ev ->
            when (ev) {
                DlnaControlEvent.Play -> {
                    exoPlayer.play()
                    osdResetToken++
                    publishDlnaState("PLAYING")
                }
                DlnaControlEvent.Pause -> {
                    exoPlayer.pause()
                    osdResetToken++
                    publishDlnaState("PAUSED_PLAYBACK")
                }
                is DlnaControlEvent.Seek -> {
                    val clamped = if (durationMs > 0L) {
                        ev.positionMs.coerceIn(0L, durationMs)
                    } else {
                        ev.positionMs.coerceAtLeast(0L)
                    }
                    exoPlayer.seekTo(clamped)
                    currentPosMs = clamped
                    osdResetToken++
                    publishDlnaState()
                }
                DlnaControlEvent.Stop -> {
                    saveProgress()
                    DlnaBridge.playbackState = DlnaPlaybackState()
                    onClose()
                }
            }
        }
    }

    // 每 1 秒刷新进度与缓冲条，提前 45 秒静默预加载下一集，每 6 秒保存断点，支持片尾倒计时连播
    LaunchedEffect(currentLineIdx, currentIdx, skipOutroSec) {
        var tick = 0
        while (true) {
            delay(1_000L)
            tick++
            currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            bufferedPosMs = exoPlayer.bufferedPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.coerceAtLeast(0L)
            publishDlnaState()

            val line = activeLine()
            val remainingMs = if (durationMs > 0L) (durationMs - currentPosMs).coerceAtLeast(0L) else 0L

            // 距离本集结束 <= 45 秒时静默预热下一集播放地址（同时支持 B站分P/合集投屏与普通点播）
            if (hasPlaybackStarted && durationMs > 0L &&
                currentIdx < line.episodes.lastIndex &&
                prefetchedNextForIdx != currentIdx &&
                remainingMs in 1..45_000L
            ) {
                val nextEp = line.episodes[currentIdx + 1]
                val nextBili = parseBiliEpisodeUrl(nextEp.url)
                if (nextBili != null) {
                    prefetchedNextForIdx = currentIdx
                    coroutineScope.launch {
                        runCatching {
                            BilibiliCastResolver.resolveEpisode(nextBili.first, nextBili.second, nextEp.name)
                        }
                    }
                } else if (!playback.isDirectCast) {
                    prefetchedNextForIdx = currentIdx
                    coroutineScope.launch {
                        VodRepository.prefetchPlayUrl(
                            site = playback.site,
                            flag = line.name,
                            episodeUrl = nextEp.url,
                            allFlags = allLineNames,
                            config = vodConfig,
                        )
                    }
                }
            }

            // 触发跳过片尾 5 秒倒计时
            if (Configs.vodAutoPlayNext && skipOutroSec > 0 && durationMs > 0L &&
                currentIdx < line.episodes.lastIndex &&
                nextEpCountdownSec < 0 &&
                nextEpDismissedForIdx != currentIdx &&
                remainingMs in 1..(skipOutroSec * 1000L)
            ) {
                nextEpCountdownSec = 5
            }

            if (tick % 6 == 0 && currentPosMs > 1_000L) {
                saveProgress()
            }
        }
    }

    fun handleBackAction() {
        when {
            showControlsDrawer -> showControlsDrawer = false
            nextEpCountdownSec > 0 -> {
                nextEpDismissedForIdx = safeEpisodeIdx
                nextEpCountdownSec = -1
            }
            else -> {
                saveProgress()
                onClose()
            }
        }
    }

    BackHandler { handleBackAction() }

    val surfaceModifier = when (aspectMode) {
        VodAspectMode.ORIGINAL -> Modifier.aspectRatio(videoAspectRatio)
        VodAspectMode.FILL -> Modifier.fillMaxSize()
        VodAspectMode.RATIO_16_9 -> Modifier.aspectRatio(16f / 9f)
        VodAspectMode.RATIO_4_3 -> Modifier.aspectRatio(4f / 3f)
    }

    val subtitleBottomPadding by animateDpAsState(
        targetValue = if (osdVisible && durationMs > 0L) 96.dp else 44.dp,
        animationSpec = tween(durationMillis = 160),
        label = "subtitleOffset",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .captureBackKey { handleBackAction() }
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                osdResetToken++
                if (hasInteractiveOverlay) return@onPreviewKeyEvent false
                when (ev.key) {
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                        if (scrubPreviewMs != null) {
                            commitPendingScrubIfAny()
                        } else if (exoPlayer.isPlaying) {
                            exoPlayer.pause()
                        } else {
                            exoPlayer.play()
                        }
                        true
                    }
                    Key.DirectionUp, Key.Menu -> {
                        showControlsDrawer = true
                        true
                    }
                    Key.DirectionDown -> true
                    Key.DirectionLeft -> {
                        triggerScrub(-15)
                        true
                    }
                    Key.DirectionRight -> {
                        triggerScrub(+15)
                        true
                    }
                    else -> false
                }
            }
            .focusRequester(playerFocusRequester)
            .focusable(),
    ) {
        AndroidView(
            modifier = Modifier
                .align(Alignment.Center)
                .then(surfaceModifier),
            factory = { ctx ->
                SurfaceView(ctx).also { sv ->
                    exoPlayer.setVideoSurfaceView(sv)
                }
            },
        )

        // 原生 Compose 字幕浮层（自动随底部进度条上下避让）
        if (!subtitlesDisabled && activeCueTexts.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 48.dp, end = 48.dp, bottom = subtitleBottomPadding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                activeCueTexts.forEach { cueLine ->
                    Text(
                        text = cueLine,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        lineHeight = 26.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = 0.72f))
                            .padding(horizontal = 14.dp, vertical = 5.dp),
                    )
                }
            }
        }

        // 解析地址 / 嗅探状态提示（下三分之一居中，绝不遮挡居中网盘扫码弹窗）
        if (isResolving) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 108.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF0E1624).copy(alpha = 0.9f))
                    .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(50))
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.22f),
                    strokeWidth = 3.dp,
                )
                Text(resolvingText, style = MaterialTheme.typography.bodyMedium, color = Color.White)
            }
        } else if (isBuffering && playerError == null) {
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF0E1624).copy(alpha = 0.84f))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(50))
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.22f),
                    strokeWidth = 2.5.dp,
                )
                Text("正在缓冲…", style = MaterialTheme.typography.bodyMedium, color = Color.White)
            }
        }

        // 交互式播放失败恢复卡（重试 / 切换线路 / 换源搜索）
        if (playerError != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .widthIn(min = 360.dp, max = 560.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.linearGradient(
                            0.0f to Color(0xFF131D31),
                            1.0f to Color(0xFF090F1D),
                        )
                    )
                    .border(LiquidGlass.borderStroke(width = 1.dp), RoundedCornerShape(18.dp))
                    .padding(horizontal = 26.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "播放失败",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                )
                Text(
                    text = playerError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.78f),
                    textAlign = TextAlign.Center,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassActionButton(
                        modifier = Modifier.focusOnLaunched(),
                        icon = Icons.Default.Refresh,
                        label = "重试",
                        onClick = {
                            playerError = null
                            retryNonce++
                        },
                    )
                    if (lines.size > 1) {
                        GlassActionButton(
                            icon = Icons.Default.Tune,
                            label = "切换线路",
                            onClick = { showControlsDrawer = true },
                        )
                    }
                    if (!playback.isDirectCast && playback.detail.name.isNotBlank()) {
                        GlassActionButton(
                            icon = Icons.Default.Search,
                            label = "换源搜索",
                            onClick = {
                                saveProgress()
                                onSearchOtherSources()
                            },
                        )
                    }
                }
            }
        }

        // 顶部标题栏（单行省略 + 实时时钟，4 秒无操作自动隐藏；打开 ▲ 抽屉时隐藏避免遮挡右上角时钟）
        AnimatedVisibility(
            visible = osdVisible && !showControlsDrawer,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(150)),
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.76f),
                            1.0f to Color.Transparent,
                        )
                    )
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = Color.White)
                    Text(
                        text = "${playback.detail.name} · ${episode?.name.orEmpty()}",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (lines.size > 1) {
                        Text(
                            text = currentLine.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.65f),
                            maxLines = 1,
                        )
                    }
                    val currentQualityLabel = availableQualities.getOrNull(activeQualityIdx)?.first
                    if (availableQualities.size > 1 && !currentQualityLabel.isNullOrBlank()) {
                        Text(
                            text = currentQualityLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF93C5FD),
                            maxLines = 1,
                        )
                    }
                    if (playbackSpeed != 1.0f) {
                        Text(
                            text = "${playbackSpeed}x",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF60A5FA),
                            maxLines = 1,
                        )
                    }
                }
                Text(
                    text = "▲ 设置/音轨/选集 · OK 暂停 · ◀▶ ±15s",
                    style = MaterialTheme.typography.labelSmall,
                    color = LocalContentColor.current.copy(alpha = 0.72f),
                    maxLines = 1,
                )
                Text(
                    text = clockText,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.9f),
                    maxLines = 1,
                )
            }
        }

        // 底部交互式播放进度条（含缓冲条、快进预览气泡、播放/暂停状态徽标、剩余时间）
        AnimatedVisibility(
            visible = osdVisible && durationMs > 0L,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(150)),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(),
        ) {
            val displayPosMs = scrubPreviewMs ?: currentPosMs
            val ratio = if (durationMs > 0L) (displayPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
            val bufferedRatio = if (durationMs > 0L) (bufferedPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
            val remainingMs = (durationMs - displayPosMs).coerceAtLeast(0L)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            1.0f to Color.Black.copy(alpha = 0.84f),
                        )
                    )
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // 快进/快退实时预览胶囊
                if (scrubPreviewMs != null && scrubDeltaSec != 0) {
                    val deltaLabel = if (scrubDeltaSec > 0) "+${scrubDeltaSec}s" else "${scrubDeltaSec}s"
                    Row(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFF131D31).copy(alpha = 0.94f))
                            .border(1.dp, Color(0xFF60A5FA).copy(alpha = 0.65f), RoundedCornerShape(50))
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = deltaLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF60A5FA),
                        )
                        Text(
                            text = "${formatTime(displayPosMs)} / ${formatTime(durationMs)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = if (isPlaying) "播放中" else "已暂停",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                )
                            }
                        }
                        Text(
                            text = formatTime(displayPosMs),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "剩余 -${formatTime(remainingMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.68f),
                        )
                        Text(
                            text = formatTime(durationMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.82f),
                        )
                    }
                }

                // 双层进度条（缓冲条 + 播放进度 + 高亮圆点）
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    val trackWidth = maxWidth
                    val thumbSize = if (scrubPreviewMs != null) 12.dp else 9.dp
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color.White.copy(alpha = 0.2f)),
                    ) {
                        if (bufferedRatio > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(bufferedRatio)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(Color.White.copy(alpha = 0.36f)),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(ratio)
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        0.0f to Color(0xFF3B82F6),
                                        1.0f to Color.White,
                                    )
                                ),
                        )
                    }
                    val thumbOffset = ((trackWidth - thumbSize) * ratio).coerceAtLeast(0.dp)
                    Box(
                        modifier = Modifier
                            .offset(x = thumbOffset)
                            .size(thumbSize)
                            .clip(CircleShape)
                            .background(Color.White),
                    )
                }
            }
        }

        // Netflix / Apple TV 风格「下一集即将播放 (5s)」右下角浮卡
        if (nextEpCountdownSec > 0 && nextEpisode != null && !showControlsDrawer && playerError == null) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 28.dp, bottom = 92.dp)
                    .widthIn(min = 270.dp, max = 360.dp)
                    .zIndex(12f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            0.0f to Color(0xFF131D31),
                            1.0f to Color(0xFF090F1D),
                        )
                    )
                    .border(LiquidGlass.borderStroke(width = 1.dp, selected = true), RoundedCornerShape(16.dp))
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "下一集即将播放（${nextEpCountdownSec}s）",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF93C5FD),
                )
                Text(
                    text = nextEpisode.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        modifier = Modifier.focusOnLaunched(),
                        onClick = { advanceToNextEpisode() },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        shape = ButtonDefaults.shape(shape = RoundedCornerShape(50)),
                        colors = ButtonDefaults.colors(
                            containerColor = Color(0xFF2563EB),
                            contentColor = Color.White,
                            focusedContainerColor = Color.White,
                            focusedContentColor = Color.Black,
                        ),
                    ) {
                        Text("立即播放", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    }
                    GlassPillTab(
                        title = "取消",
                        isSelected = false,
                        compact = true,
                        onClick = {
                            nextEpDismissedForIdx = safeEpisodeIdx
                            nextEpCountdownSec = -1
                        },
                    )
                }
            }
        }

        // 播中控制抽屉（线路 / 清晰度 / 音轨 / 字幕 / 画面比例 / 倍速 / 片头尾 / 选集）
        if (showControlsDrawer) {
            val hasLinesSection = lines.size > 1
            val hasQualitySection = availableQualities.size > 1
            val hasAudioSection = audioTracks.size > 1
            val hasSubtitleSection = subtitleTracks.isNotEmpty()
            var firstFocusAssigned = false
            fun consumeFirstFocus(): Modifier {
                return if (!firstFocusAssigned) {
                    firstFocusAssigned = true
                    Modifier.focusOnLaunched()
                } else Modifier
            }

            Drawer(
                position = DrawerPosition.End,
                onDismissRequest = { showControlsDrawer = false },
                header = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = null)
                        Text("播放设置与选集")
                    }
                },
            ) {
                Column(
                    modifier = Modifier
                        .width(400.dp)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (hasLinesSection) {
                        Text("播放线路", style = MaterialTheme.typography.labelLarge)
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            itemsIndexed(lines) { lIdx, line ->
                                GlassPillTab(
                                    modifier = if (lIdx == currentLineIdx) consumeFirstFocus() else Modifier,
                                    title = line.name,
                                    isSelected = lIdx == currentLineIdx,
                                    onClick = {
                                        if (lIdx != currentLineIdx) {
                                            pendingSeekMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                                            currentLineIdx = lIdx
                                            currentIdx = safeEpisodeIdx.coerceIn(0, line.episodes.lastIndex.coerceAtLeast(0))
                                            onLineChanged(lIdx)
                                        }
                                        showControlsDrawer = false
                                    },
                                )
                            }
                        }
                    }

                    if (hasQualitySection) {
                        Text("清晰度 / 多路地址", style = MaterialTheme.typography.labelLarge)
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            itemsIndexed(availableQualities) { qIdx, (label, qUrl) ->
                                GlassPillTab(
                                    modifier = if (qIdx == activeQualityIdx) consumeFirstFocus() else Modifier,
                                    title = label,
                                    isSelected = qIdx == activeQualityIdx,
                                    onClick = {
                                        if (qIdx != activeQualityIdx && qUrl.isNotBlank()) {
                                            pendingSeekMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                                            activeQualityIdx = qIdx
                                            triedQualityIndices = setOf(qIdx)
                                            forcedHlsAttempted = false
                                            playerError = null
                                            val qHeaders = extraUrlHeadersMap[qUrl]?.takeIf { it.isNotEmpty() } ?: activePlayHeaders
                                            startExoPlayer(qUrl, qHeaders, activeExternalSubs, forceHls = false)
                                        }
                                        showControlsDrawer = false
                                    },
                                )
                            }
                        }
                    }

                    if (hasAudioSection) {
                        Text("音轨切换", style = MaterialTheme.typography.labelLarge)
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            itemsIndexed(audioTracks) { _, track ->
                                GlassPillTab(
                                    modifier = if (track.isSelected) consumeFirstFocus() else Modifier,
                                    title = track.label,
                                    isSelected = track.isSelected,
                                    compact = true,
                                    onClick = { selectAudioTrack(track) },
                                )
                            }
                        }
                    }

                    if (hasSubtitleSection) {
                        Text("字幕轨道", style = MaterialTheme.typography.labelLarge)
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            item(key = "sub_off") {
                                GlassPillTab(
                                    modifier = if (subtitlesDisabled) consumeFirstFocus() else Modifier,
                                    title = "关闭",
                                    isSelected = subtitlesDisabled,
                                    compact = true,
                                    onClick = { selectSubtitleTrack(null) },
                                )
                            }
                            itemsIndexed(subtitleTracks) { _, track ->
                                GlassPillTab(
                                    modifier = if (!subtitlesDisabled && track.isSelected) consumeFirstFocus() else Modifier,
                                    title = track.label,
                                    isSelected = !subtitlesDisabled && track.isSelected,
                                    compact = true,
                                    onClick = { selectSubtitleTrack(track) },
                                )
                            }
                        }
                    }

                    Text("画面比例", style = MaterialTheme.typography.labelLarge)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(VodAspectMode.entries) { _, mode ->
                            GlassPillTab(
                                modifier = if (mode == aspectMode) consumeFirstFocus() else Modifier,
                                title = mode.label,
                                isSelected = aspectMode == mode,
                                onClick = { aspectMode = mode },
                            )
                        }
                    }

                    Text("播放倍速", style = MaterialTheme.typography.labelLarge)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(SPEED_OPTIONS) { _, speed ->
                            GlassPillTab(
                                title = "${speed}x",
                                isSelected = playbackSpeed == speed,
                                onClick = { playbackSpeed = speed },
                            )
                        }
                    }

                    Text("跳过片头", style = MaterialTheme.typography.labelLarge)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(SKIP_OPTIONS) { _, sec ->
                            GlassPillTab(
                                title = if (sec == 0) "关" else "${sec}s",
                                isSelected = skipIntroSec == sec,
                                onClick = {
                                    skipIntroSec = sec
                                    Configs.vodSkipIntroSec = sec
                                },
                            )
                        }
                    }

                    Text("跳过片尾", style = MaterialTheme.typography.labelLarge)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(SKIP_OPTIONS) { _, sec ->
                            GlassPillTab(
                                title = if (sec == 0) "关" else "${sec}s",
                                isSelected = skipOutroSec == sec,
                                onClick = {
                                    skipOutroSec = sec
                                    Configs.vodSkipOutroSec = sec
                                },
                            )
                        }
                    }

                    if ((!playback.isDirectCast && currentLine.episodes.isNotEmpty()) || currentLine.episodes.size > 1) {
                        val totalEps = currentLine.episodes.size
                        val epChunkSize = 24
                        val useChunks = totalEps > 30
                        val chunkCount = if (useChunks) (totalEps + epChunkSize - 1) / epChunkSize else 1
                        val safeChunk = drawerEpChunkIdx.coerceIn(0, (chunkCount - 1).coerceAtLeast(0))
                        val epStart = if (useChunks) safeChunk * epChunkSize else 0
                        val epEnd = if (useChunks) (epStart + epChunkSize).coerceAtMost(totalEps) else totalEps
                        val visibleDrawerEps = currentLine.episodes.subList(epStart, epEnd)

                        Text("切换剧集（$totalEps 集）", style = MaterialTheme.typography.labelLarge)
                        if (useChunks) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                itemsIndexed(List(chunkCount) { it }) { cIdx, _ ->
                                    val s = cIdx * epChunkSize + 1
                                    val e = ((cIdx + 1) * epChunkSize).coerceAtMost(totalEps)
                                    GlassPillTab(
                                        title = "$s-$e",
                                        isSelected = cIdx == safeChunk,
                                        compact = true,
                                        onClick = { drawerEpChunkIdx = cIdx },
                                    )
                                }
                            }
                        }

                        visibleDrawerEps.chunked(4).forEachIndexed { rowIdx, rowEps ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                rowEps.forEachIndexed { colIdx, ep ->
                                    val epIdx = epStart + rowIdx * 4 + colIdx
                                    val isCur = epIdx == safeEpisodeIdx
                                    Surface(
                                        onClick = {
                                            if (epIdx != safeEpisodeIdx) {
                                                pendingSeekMs = 0L
                                                currentIdx = epIdx
                                            }
                                            showControlsDrawer = false
                                        },
                                        modifier = Modifier.weight(1f),
                                        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(8.dp)),
                                        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
                                        colors = ClickableSurfaceDefaults.colors(
                                            containerColor = if (isCur) Color(0xFF2563EB).copy(alpha = 0.5f) else Color.White.copy(alpha = 0.12f),
                                            contentColor = Color.White,
                                            focusedContainerColor = Color.White.copy(alpha = 0.94f),
                                            focusedContentColor = Color.Black,
                                        ),
                                    ) {
                                        Text(
                                            text = ep.name,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                        )
                                    }
                                }
                                repeat(4 - rowEps.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    if (!playback.isDirectCast && playback.detail.name.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        GlassActionButton(
                            icon = Icons.Default.SwapHoriz,
                            label = "换源搜索「${playback.detail.name}」",
                            onClick = {
                                showControlsDrawer = false
                                saveProgress()
                                onSearchOtherSources()
                            },
                        )
                    }
                }
            }
        }
    }
}
