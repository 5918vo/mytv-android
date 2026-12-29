package top.yogiczy.mytv.tv.ui.screens.guide

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import top.yogiczy.mytv.tv.ui.screens.guide.components.GuideTvRemote
import top.yogiczy.mytv.tv.ui.screens.guide.components.GuideTvRemoteKeys
import top.yogiczy.mytv.tv.ui.screens.guide.components.LocalGuideTvRemoteActiveKeys
import top.yogiczy.mytv.tv.ui.theme.MyTVTheme
import top.yogiczy.mytv.tv.ui.tooling.PreviewWithLayoutGrids
import top.yogiczy.mytv.tv.ui.utils.LiquidGlass
import top.yogiczy.mytv.tv.ui.utils.captureBackKey
import top.yogiczy.mytv.tv.ui.utils.customBackground
import top.yogiczy.mytv.tv.ui.utils.focusOnLaunched
import top.yogiczy.mytv.tv.ui.utils.handleKeyEvents

@Composable
fun GuideScreen(
    modifier: Modifier = Modifier,
    onClose: () -> Unit = {},
) {
    var activeKey by remember { mutableStateOf(GuideTvRemoteKeys.OK) }
    val cardShape = remember { RoundedCornerShape(24.dp) }
    val innerShape = remember { RoundedCornerShape(16.dp) }
    val stepIndex = GuideTvRemoteKeys.entries.indexOf(activeKey) + 1
    val totalSteps = GuideTvRemoteKeys.entries.size

    Box(
        modifier = modifier
            .fillMaxSize()
            .customBackground()
            .captureBackKey { onClose() }
            .pointerInput(Unit) { detectTapGestures { } }
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .widthIn(min = 660.dp, max = 760.dp)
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
            horizontalArrangement = Arrangement.spacedBy(28.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(140.dp)
                    .clip(innerShape)
                    .background(Color.White.copy(alpha = 0.05f))
                    .border(
                        border = LiquidGlass.borderStroke(width = 1.dp),
                        shape = innerShape,
                    )
                    .padding(12.dp),
                contentAlignment = Alignment.Center,
            ) {
                GuideScreenTvRemote(activeKeyProvider = { activeKey })
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "遥控器操作说明",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )

                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xFF0A84FF).copy(alpha = 0.22f))
                            .border(
                                border = LiquidGlass.borderStroke(width = 1.dp, selected = true),
                                shape = CircleShape,
                            )
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "$stepIndex / $totalSteps",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFBAE6FD),
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(innerShape)
                        .background(Color.White.copy(alpha = 0.06f))
                        .border(
                            border = LiquidGlass.borderStroke(width = 1.dp),
                            shape = innerShape,
                        )
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    GuideScreenTvRemoteKeyInfo(activeKeyProvider = { activeKey })
                }

                GuideScreenActions(
                    activeKeyProvider = { activeKey },
                    onChangeActiveKey = { activeKey = it },
                    onClose = onClose,
                )
            }
        }
    }
}

@Composable
private fun GuideScreenTvRemote(
    modifier: Modifier = Modifier,
    activeKeyProvider: () -> GuideTvRemoteKeys = { GuideTvRemoteKeys.entries.first() },
) {
    CompositionLocalProvider(
        LocalGuideTvRemoteActiveKeys provides listOf(activeKeyProvider())
    ) { GuideTvRemote(modifier) }
}

@Composable
private fun GuideScreenTvRemoteKeyInfo(
    modifier: Modifier = Modifier,
    activeKeyProvider: () -> GuideTvRemoteKeys = { GuideTvRemoteKeys.entries.first() },
) {
    val activeKey = activeKeyProvider()

    Text(
        text = activeKey.label,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold,
        color = Color.White,
    )

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (!activeKey.onTap.isNullOrBlank()) {
            GuideKeyRow(tag = "短按", detail = activeKey.onTap)
        }
        if (!activeKey.onLongPress.isNullOrBlank()) {
            GuideKeyRow(tag = "长按", detail = activeKey.onLongPress)
        }
        if (!activeKey.onDoubleTap.isNullOrBlank()) {
            GuideKeyRow(tag = "双击", detail = activeKey.onDoubleTap)
        }
    }
}

@Composable
private fun GuideKeyRow(
    tag: String,
    detail: String,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(Color.White.copy(alpha = 0.14f))
                .padding(horizontal = 8.dp, vertical = 2.dp),
        ) {
            Text(
                text = tag,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
            )
        }
        Text(
            text = detail,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.85f),
        )
    }
}

@Composable
private fun GuideScreenActions(
    modifier: Modifier = Modifier,
    activeKeyProvider: () -> GuideTvRemoteKeys = { GuideTvRemoteKeys.entries.first() },
    onChangeActiveKey: (GuideTvRemoteKeys) -> Unit = {},
    onClose: () -> Unit = {},
) {
    val isLastKey by remember {
        derivedStateOf { activeKeyProvider() == GuideTvRemoteKeys.entries.last() }
    }

    val isFirstKey by remember {
        derivedStateOf { activeKeyProvider() == GuideTvRemoteKeys.entries.first() }
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!isFirstKey) {
            GuidePillButton(
                label = "上一步",
                primary = false,
                onSelect = {
                    val activeKey = activeKeyProvider()
                    onChangeActiveKey(
                        GuideTvRemoteKeys.entries[GuideTvRemoteKeys.entries.indexOf(activeKey) - 1]
                    )
                },
            )
        }

        if (!isLastKey) {
            GuidePillButton(
                label = "跳过",
                primary = false,
                onSelect = onClose,
            )
        }

        if (isLastKey) {
            GuidePillButton(
                modifier = Modifier.focusOnLaunched(),
                label = "完成",
                primary = true,
                onSelect = onClose,
            )
        } else {
            GuidePillButton(
                modifier = Modifier.focusOnLaunched(isFirstKey),
                label = "下一步",
                primary = true,
                onSelect = {
                    val activeKey = activeKeyProvider()
                    onChangeActiveKey(
                        GuideTvRemoteKeys.entries[GuideTvRemoteKeys.entries.indexOf(activeKey) + 1]
                    )
                },
            )
        }
    }
}

@Composable
private fun GuidePillButton(
    modifier: Modifier = Modifier,
    label: String,
    primary: Boolean,
    onSelect: () -> Unit,
) {
    Button(
        modifier = modifier.handleKeyEvents(onSelect = onSelect),
        onClick = {},
        shape = ButtonDefaults.shape(shape = CircleShape),
        colors = ButtonDefaults.colors(
            containerColor = if (primary) Color(0xFF0A84FF).copy(alpha = 0.85f) else Color.White.copy(alpha = 0.10f),
            contentColor = Color.White,
            focusedContainerColor = Color.White.copy(alpha = 0.94f),
            focusedContentColor = Color.Black,
        ),
        border = ButtonDefaults.border(
            border = Border(
                border = LiquidGlass.borderStroke(width = 1.dp, selected = primary),
                shape = CircleShape,
            ),
            focusedBorder = Border(
                border = LiquidGlass.borderStroke(width = 1.5.dp, focused = true),
                shape = CircleShape,
            ),
        ),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
    ) {
        Text(
            text = label,
            fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Preview(device = "id:Android TV (720p)")
@Composable
private fun GuideScreenPreview() {
    MyTVTheme {
        PreviewWithLayoutGrids {
            GuideScreen()
        }
    }
}