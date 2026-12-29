package top.yogiczy.mytv.tv.ui.screens.update.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import top.yogiczy.mytv.core.data.entities.git.GitRelease
import top.yogiczy.mytv.tv.ui.theme.MyTVTheme
import top.yogiczy.mytv.tv.ui.tooling.PreviewWithLayoutGrids
import top.yogiczy.mytv.tv.ui.utils.LiquidGlass
import top.yogiczy.mytv.tv.ui.utils.focusOnLaunched
import top.yogiczy.mytv.tv.ui.utils.handleKeyEvents

@Composable
fun UpdateContent(
    modifier: Modifier = Modifier,
    onDismissRequest: () -> Unit = {},
    currentVersion: String = "",
    releaseProvider: () -> GitRelease = { GitRelease() },
    isUpdateAvailableProvider: () -> Boolean = { false },
    onUpdateAndInstall: () -> Unit = {},
) {
    val release = releaseProvider()
    val isUpdateAvailable = isUpdateAvailableProvider()
    val cardShape = remember { RoundedCornerShape(24.dp) }
    val notesShape = remember { RoundedCornerShape(16.dp) }
    val badgeShape = remember { RoundedCornerShape(50) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.58f))
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 520.dp, max = 600.dp)
                .clip(cardShape)
                .background(
                    brush = Brush.linearGradient(
                        0.0f to Color(0xFF152238),
                        0.45f to Color(0xFF0E1728),
                        1.0f to Color(0xFF080E1B),
                    ),
                    shape = cardShape,
                )
                .border(
                    border = LiquidGlass.borderStroke(width = 1.dp),
                    shape = cardShape,
                )
                .padding(horizontal = 32.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (isUpdateAvailable) Color(0xFF0A84FF).copy(alpha = 0.22f)
                                else Color(0xFF30D158).copy(alpha = 0.20f)
                            )
                            .border(
                                border = LiquidGlass.borderStroke(width = 1.dp, selected = true),
                                shape = RoundedCornerShape(14.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isUpdateAvailable) Icons.Default.SystemUpdate else Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = if (isUpdateAvailable) Color(0xFF38BDF8) else Color(0xFF34D399),
                            modifier = Modifier.size(24.dp),
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (isUpdateAvailable) "发现新版本" else "当前已是最新版本",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                        Text(
                            text = if (isUpdateAvailable) "建议更新以获得最新功能与稳定性优化" else "无需更新，继续畅享视听体验",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.65f),
                        )
                    }
                }

                val versionBadgeText = when {
                    isUpdateAvailable && currentVersion.isNotBlank() && release.version.isNotBlank() ->
                        "v$currentVersion  →  v${release.version}"
                    release.version.isNotBlank() -> "v${release.version}"
                    currentVersion.isNotBlank() -> "v$currentVersion"
                    else -> "最新版本"
                }

                Box(
                    modifier = Modifier
                        .clip(badgeShape)
                        .background(
                            if (isUpdateAvailable) Color(0xFF0A84FF).copy(alpha = 0.24f)
                            else Color.White.copy(alpha = 0.12f)
                        )
                        .border(
                            border = LiquidGlass.borderStroke(width = 1.dp, selected = isUpdateAvailable),
                            shape = badgeShape,
                        )
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = versionBadgeText,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isUpdateAvailable) Color(0xFFBAE6FD) else Color.White.copy(alpha = 0.90f),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 128.dp, max = 230.dp)
                    .clip(notesShape)
                    .background(Color.White.copy(alpha = 0.06f))
                    .border(
                        border = LiquidGlass.borderStroke(width = 1.dp),
                        shape = notesShape,
                    )
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "更新日志",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.72f),
                )

                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 4.dp),
                ) {
                    item {
                        Text(
                            text = release.description.ifBlank { "本次更新包含多项界面体验提升与问题修复。" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.90f),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isUpdateAvailable) {
                    Button(
                        modifier = Modifier
                            .focusOnLaunched()
                            .handleKeyEvents(onSelect = onUpdateAndInstall),
                        onClick = {},
                        shape = ButtonDefaults.shape(shape = CircleShape),
                        colors = ButtonDefaults.colors(
                            containerColor = Color(0xFF0A84FF).copy(alpha = 0.85f),
                            contentColor = Color.White,
                            focusedContainerColor = Color.White.copy(alpha = 0.94f),
                            focusedContentColor = Color.Black,
                        ),
                        border = ButtonDefaults.border(
                            border = Border(
                                border = LiquidGlass.borderStroke(width = 1.dp, selected = true),
                                shape = CircleShape,
                            ),
                            focusedBorder = Border(
                                border = LiquidGlass.borderStroke(width = 1.5.dp, focused = true),
                                shape = CircleShape,
                            ),
                        ),
                        contentPadding = PaddingValues(horizontal = 28.dp, vertical = 12.dp),
                    ) {
                        Text("立即更新", fontWeight = FontWeight.SemiBold)
                    }

                    Button(
                        modifier = Modifier.handleKeyEvents(onSelect = onDismissRequest),
                        onClick = {},
                        shape = ButtonDefaults.shape(shape = CircleShape),
                        colors = ButtonDefaults.colors(
                            containerColor = Color.White.copy(alpha = 0.10f),
                            contentColor = Color.White.copy(alpha = 0.90f),
                            focusedContainerColor = Color.White.copy(alpha = 0.94f),
                            focusedContentColor = Color.Black,
                        ),
                        border = ButtonDefaults.border(
                            border = Border(
                                border = LiquidGlass.borderStroke(width = 1.dp),
                                shape = CircleShape,
                            ),
                            focusedBorder = Border(
                                border = LiquidGlass.borderStroke(width = 1.5.dp, focused = true),
                                shape = CircleShape,
                            ),
                        ),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                    ) {
                        Text("暂不更新")
                    }
                } else {
                    Button(
                        modifier = Modifier
                            .focusOnLaunched()
                            .handleKeyEvents(onSelect = onDismissRequest),
                        onClick = {},
                        shape = ButtonDefaults.shape(shape = CircleShape),
                        colors = ButtonDefaults.colors(
                            containerColor = Color.White.copy(alpha = 0.12f),
                            contentColor = Color.White,
                            focusedContainerColor = Color.White.copy(alpha = 0.94f),
                            focusedContentColor = Color.Black,
                        ),
                        border = ButtonDefaults.border(
                            border = Border(
                                border = LiquidGlass.borderStroke(width = 1.dp, selected = true),
                                shape = CircleShape,
                            ),
                            focusedBorder = Border(
                                border = LiquidGlass.borderStroke(width = 1.5.dp, focused = true),
                                shape = CircleShape,
                            ),
                        ),
                        contentPadding = PaddingValues(horizontal = 28.dp, vertical = 12.dp),
                    ) {
                        Text("当前为最新版本", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Preview(device = "id:Android TV (720p)")
@Composable
private fun UpdateDialogPreview() {
    MyTVTheme {
        PreviewWithLayoutGrids {
            UpdateContent(
                currentVersion = "2.2.8",
                isUpdateAvailableProvider = { true },
                releaseProvider = {
                    GitRelease(
                        version = "2.3.0",
                        downloadUrl = "",
                        description = "1. 全新 Apple TV 液态玻璃视觉升级\n2. 新增点播设置与多仓切换\n3. 新增多镜像自动回退更新通道",
                    )
                },
            )
        }
    }
}