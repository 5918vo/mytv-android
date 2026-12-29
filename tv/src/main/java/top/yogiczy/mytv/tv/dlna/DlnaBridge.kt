package top.yogiczy.mytv.tv.dlna

import kotlinx.coroutines.flow.MutableSharedFlow

sealed class DlnaControlEvent {
    data object Play : DlnaControlEvent()
    data object Pause : DlnaControlEvent()
    data object Stop : DlnaControlEvent()
    data class Seek(val positionMs: Long) : DlnaControlEvent()
}

data class DlnaPlaybackState(
    val state: String = "STOPPED",
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val uri: String = "",
    val title: String = "",
)

object DlnaBridge {
    val controlFlow = MutableSharedFlow<DlnaControlEvent>(extraBufferCapacity = 16)

    @Volatile
    var playbackState: DlnaPlaybackState = DlnaPlaybackState()

    @Volatile
    var isRunning: Boolean = false

    @Volatile
    var listenPort: Int = 0
}
