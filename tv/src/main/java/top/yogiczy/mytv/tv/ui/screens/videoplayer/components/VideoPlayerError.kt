package top.yogiczy.mytv.tv.ui.screens.videoplayer.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import top.yogiczy.mytv.tv.ui.theme.MyTVTheme
import top.yogiczy.mytv.tv.ui.utils.LiquidGlass
import top.yogiczy.mytv.tv.ui.utils.focusOnLaunched
import top.yogiczy.mytv.tv.ui.utils.handleKeyEvents

private val ErrorCardBrush = Brush.verticalGradient(
    colors = listOf(
        Color(0xF0152036),
        Color(0xF20D1526),
        Color(0xF5090F1D),
    )
)

@Composable
fun VideoPlayerError(
    modifier: Modifier = Modifier,
    errorProvider: () -> String? = { null },
    hasMultipleLinesProvider: () -> Boolean = { false },
    onRetry: () -> Unit = {},
    onSwitchLine: () -> Unit = {},
) {
    val error = errorProvider() ?: return
    val cardShape = remember { RoundedCornerShape(22.dp) }
    val desc = remember(error) { getErrorCodeDesc(error) }

    Column(
        modifier = modifier
            .widthIn(min = 340.dp, max = 520.dp)
            .clip(cardShape)
            .background(brush = ErrorCardBrush, shape = cardShape)
            .border(
                border = LiquidGlass.borderStroke(width = 1.dp, selected = false),
                shape = cardShape,
            )
            .padding(horizontal = 28.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color(0x33EF4444)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.ErrorOutline,
                    contentDescription = null,
                    tint = Color(0xFFF87171),
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                text = "播放失败",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFFFCA5A5),
            )
        }

        if (desc != null) {
            Text(
                text = desc,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.88f),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Text(
            text = error,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.55f),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                modifier = Modifier
                    .focusOnLaunched()
                    .handleKeyEvents(onSelect = onRetry),
                onClick = {},
                shape = ButtonDefaults.shape(shape = RoundedCornerShape(50)),
                colors = ButtonDefaults.colors(
                    containerColor = Color.White.copy(alpha = 0.22f),
                    contentColor = Color.White,
                    focusedContainerColor = Color.White.copy(alpha = 0.95f),
                    focusedContentColor = Color.Black,
                ),
                scale = ButtonDefaults.scale(focusedScale = 1.05f),
                border = ButtonDefaults.border(
                    border = Border(LiquidGlass.borderStroke(width = 1.dp, selected = true)),
                    focusedBorder = Border(LiquidGlass.borderStroke(width = 1.5.dp, focused = true)),
                ),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("重试", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
                }
            }

            if (hasMultipleLinesProvider()) {
                Button(
                    modifier = Modifier.handleKeyEvents(onSelect = onSwitchLine),
                    onClick = {},
                    shape = ButtonDefaults.shape(shape = RoundedCornerShape(50)),
                    colors = ButtonDefaults.colors(
                        containerColor = Color.White.copy(alpha = 0.12f),
                        contentColor = Color.White,
                        focusedContainerColor = Color.White.copy(alpha = 0.95f),
                        focusedContentColor = Color.Black,
                    ),
                    scale = ButtonDefaults.scale(focusedScale = 1.05f),
                    border = ButtonDefaults.border(
                        border = Border(LiquidGlass.borderStroke(width = 1.dp)),
                        focusedBorder = Border(LiquidGlass.borderStroke(width = 1.5.dp, focused = true)),
                    ),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("切换线路", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

private fun getErrorCodeDesc(error: String): String? {
    return when (error.split("(").first()) {
        "UNSUPPORTED_TYPE" -> "不支持的视频类型，请检查视频源。"
        "LOAD_TIMEOUT" -> "加载超时，请检查网络连接或视频源。"
        "ERROR_CODE_UNSPECIFIED" -> "未知错误，请稍后再试。"
        "ERROR_CODE_REMOTE_ERROR" -> "远程错误，请稍后再试。"
        "ERROR_CODE_BEHIND_LIVE_WINDOW" -> "实时窗口错误，请稍后再试。"
        "ERROR_CODE_TIMEOUT" -> "超时错误，请稍后再试。"
        "ERROR_CODE_IO_UNSPECIFIED" -> "IO错误，请稍后再试。"
        "ERROR_CODE_IO_NETWORK_CONNECTION_FAILED" -> "网络连接异常或不支持IPv6，请检查网络设置。"
        "ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT" -> "网络连接超时，请检查网络设置。"
        "ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE" -> "HTTP请求返回错误类型，请检查视频源。"
        "ERROR_CODE_IO_BAD_HTTP_STATUS" -> "HTTP请求返回错误状态，请检查视频源。"
        "ERROR_CODE_IO_FILE_NOT_FOUND" -> "视频文件未找到，请检查视频源。"
        "ERROR_CODE_IO_NO_PERMISSION" -> "没有权限访问视频文件，请检查权限设置。"
        "ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED" -> "不允许使用明文访问视频文件，请检查权限设置。"
        "ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE" -> "视频文件读取位置超出范围，请检查视频源。"
        "ERROR_CODE_PARSING_CONTAINER_MALFORMED" -> "视频容器格式错误，请检查视频源。"
        "ERROR_CODE_PARSING_MANIFEST_MALFORMED" -> "视频流清单格式错误，请检查视频源。"
        "ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED" -> "不支持的视频容器类型，请检查视频源。"
        "ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED" -> "不支持的视频流清单类型，请检查视频源。"
        "ERROR_CODE_DECODER_INIT_FAILED" -> "视频解码器初始化失败，请检查视频源。"
        "ERROR_CODE_DECODER_QUERY_FAILED" -> "视频解码器查询失败，请检查视频源。"
        "ERROR_CODE_DECODING_FAILED" -> "视频解码失败，请检查视频源。"
        "ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES" -> "视频解码格式超出能力范围，请检查视频源。"
        "ERROR_CODE_DECODING_FORMAT_UNSUPPORTED" -> "不支持的视频解码格式，请检查视频源。"
        "ERROR_CODE_DECODING_RESOURCES_RECLAIMED" -> "视频解码资源被回收，请检查视频源。"
        "ERROR_CODE_AUDIO_TRACK_INIT_FAILED" -> "音频轨道初始化失败，请检查视频源。"
        "ERROR_CODE_AUDIO_TRACK_WRITE_FAILED" -> "音频轨道写入失败，请检查视频源。"
        "ERROR_CODE_AUDIO_TRACK_OFFLOAD_WRITE_FAILED" -> "音频轨道离线写入失败，请检查视频源。"
        "ERROR_CODE_AUDIO_TRACK_OFFLOAD_INIT_FAILED" -> "音频轨道离线初始化失败，请检查视频源。"
        "ERROR_CODE_VIDEO_FRAME_PROCESSOR_INIT_FAILED" -> "视频帧处理器初始化失败，请检查视频源。"
        "ERROR_CODE_VIDEO_FRAME_PROCESSING_FAILED" -> "视频帧处理失败，请检查视频源。"
        "ERROR_CODE_FAILED_RUNTIME_CHECK" -> "运行时检查失败，请检查视频源。"
        else -> null
    }
}

@Preview(device = "id:Android TV (720p)")
@Composable
private fun VideoPlayerErrorPreview() {
    MyTVTheme {
        VideoPlayerError(
            errorProvider = { "ERROR_CODE_IO_NETWORK_CONNECTION_FAILED(2001)" },
            hasMultipleLinesProvider = { true },
        )
    }
}
