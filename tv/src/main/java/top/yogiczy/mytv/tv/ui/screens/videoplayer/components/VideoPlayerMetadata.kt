package top.yogiczy.mytv.tv.ui.screens.videoplayer.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.LocalTextStyle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import top.yogiczy.mytv.tv.ui.screens.videoplayer.player.VideoPlayer
import top.yogiczy.mytv.tv.ui.theme.MyTVTheme
import top.yogiczy.mytv.tv.ui.utils.LiquidGlass

private val MetadataHudBrush = Brush.verticalGradient(
    colors = listOf(
        Color(0xCC131D31),
        Color(0xD80A1120),
    )
)

@Composable
fun VideoPlayerMetadata(
    modifier: Modifier = Modifier,
    metadataProvider: () -> VideoPlayer.Metadata = { VideoPlayer.Metadata() },
) {
    val metadata = metadataProvider()
    val shape = remember { RoundedCornerShape(16.dp) }

    CompositionLocalProvider(
        LocalTextStyle provides MaterialTheme.typography.bodySmall,
        LocalContentColor provides Color.White.copy(alpha = 0.88f),
    ) {
        Column(
            modifier = modifier
                .widthIn(min = 210.dp, max = 320.dp)
                .clip(shape)
                .background(brush = MetadataHudBrush, shape = shape)
                .border(border = LiquidGlass.borderStroke(width = 1.dp), shape = shape)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "视频",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                )
                Column(
                    modifier = Modifier.padding(start = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text("编码: ${metadata.videoMimeType.ifBlank { "-" }}")
                    Text("解码器: ${metadata.videoDecoder.ifBlank { "-" }}")
                    Text("分辨率: ${metadata.videoWidth}x${metadata.videoHeight}")
                    Text("色彩: ${metadata.videoColor.ifBlank { "-" }}")
                    Text("帧率: ${if (metadata.videoFrameRate > 0) "${metadata.videoFrameRate}" else "-"}")
                    Text("比特率: ${if (metadata.videoBitrate > 0) "${metadata.videoBitrate / 1024} kbps" else "-"}")
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.14f)),
            )

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "音频",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                )
                Column(
                    modifier = Modifier.padding(start = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text("编码: ${metadata.audioMimeType.ifBlank { "-" }}")
                    Text("解码器: ${metadata.audioDecoder.ifBlank { "-" }}")
                    Text("声道数: ${metadata.audioChannels}")
                    Text("采样率: ${metadata.audioSampleRate} Hz")
                }
            }
        }
    }
}

@Preview
@Composable
private fun VideoMetadataPreview() {
    MyTVTheme {
        VideoPlayerMetadata(
            metadataProvider = {
                VideoPlayer.Metadata(
                    videoWidth = 1920,
                    videoHeight = 1080,
                    videoMimeType = "video/hevc",
                    videoColor = "BT2020/Limited range/HLG/8/8",
                    videoFrameRate = 25.0f,
                    videoBitrate = 10605096,
                    videoDecoder = "c2.goldfish.h264.decoder",

                    audioMimeType = "audio/mp4a-latm",
                    audioChannels = 2,
                    audioSampleRate = 32000,
                    audioDecoder = "c2.android.aac.decoder",
                )
            }
        )
    }
}
