package top.yogiczy.mytv.tv.ui.screens.epgreverse

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import kotlinx.coroutines.delay
import top.yogiczy.mytv.core.data.entities.epg.EpgProgrammeReserve
import top.yogiczy.mytv.core.data.entities.epg.EpgProgrammeReserveList
import top.yogiczy.mytv.tv.ui.material.Drawer
import top.yogiczy.mytv.tv.ui.material.DrawerPosition
import top.yogiczy.mytv.tv.ui.material.PopupContent
import top.yogiczy.mytv.tv.ui.screens.components.rememberScreenAutoCloseState
import top.yogiczy.mytv.tv.ui.theme.MyTVTheme
import top.yogiczy.mytv.tv.ui.tooling.PreviewWithLayoutGrids
import top.yogiczy.mytv.tv.ui.utils.LiquidGlass
import top.yogiczy.mytv.tv.ui.utils.focusOnLaunched
import top.yogiczy.mytv.tv.ui.utils.handleKeyEvents

@Composable
fun EpgReverseScreen(
    modifier: Modifier = Modifier,
    epgProgrammeReserveListProvider: () -> EpgProgrammeReserveList = { EpgProgrammeReserveList() },
    onDeleteReserve: (EpgProgrammeReserve) -> Unit = {},
    onConfirmReserve: (EpgProgrammeReserve) -> Unit = {},
) {
    var activeProgrammeReserve by remember { mutableStateOf<EpgProgrammeReserve?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            val epgProgrammeReserveList = epgProgrammeReserveListProvider()

            epgProgrammeReserveList.forEach {
                if (System.currentTimeMillis() > it.startAt) {
                    onDeleteReserve(it)
                    activeProgrammeReserve = it
                }
            }

            delay(60 * 1000)
        }
    }

    PopupContent(
        visibleProvider = { activeProgrammeReserve != null },
        onDismissRequest = { activeProgrammeReserve = null },
    ) {
        EpgReverseScreenContent(
            modifier = modifier,
            activeProgrammeReserveProvider = { activeProgrammeReserve!! },
            onIgnoreReserve = { activeProgrammeReserve = null },
            onConfirmReserve = {
                onConfirmReserve(activeProgrammeReserve!!)
                activeProgrammeReserve = null
            },
        )
    }
}

@Composable
private fun EpgReverseScreenContent(
    modifier: Modifier = Modifier,
    activeProgrammeReserveProvider: () -> EpgProgrammeReserve = { EpgProgrammeReserve() },
    onIgnoreReserve: () -> Unit = {},
    onConfirmReserve: () -> Unit = {},
) {
    rememberScreenAutoCloseState(onTimeout = onIgnoreReserve)
    val activeProgrammeReserve = activeProgrammeReserveProvider()

    Drawer(
        onDismissRequest = onIgnoreReserve,
        position = DrawerPosition.Bottom,
    ) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.sizeIn(maxWidth = 560.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFF0A84FF).copy(alpha = 0.22f))
                            .border(
                                border = LiquidGlass.borderStroke(width = 1.dp, selected = true),
                                shape = RoundedCornerShape(50),
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Default.NotificationsActive,
                                contentDescription = null,
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "预约提醒",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFBAE6FD),
                            )
                        }
                    }

                    Text(
                        text = activeProgrammeReserve.channel,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                }

                Text(
                    text = "您所预约的节目即将开始",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                )
                Text(
                    text = activeProgrammeReserve.programme,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.80f),
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    modifier = Modifier
                        .focusOnLaunched()
                        .handleKeyEvents(onSelect = onConfirmReserve),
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
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                ) {
                    Text("立即前往", fontWeight = FontWeight.SemiBold)
                }

                Button(
                    modifier = Modifier.handleKeyEvents(onSelect = onIgnoreReserve),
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
                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 12.dp),
                ) {
                    Text("忽略")
                }
            }
        }
    }
}

@Preview(device = "id:Android TV (720p)")
@Composable
private fun EpgReverseScreenContentPreview() {
    MyTVTheme {
        PreviewWithLayoutGrids {
            EpgReverseScreenContent(
                activeProgrammeReserveProvider = {
                    EpgProgrammeReserve(
                        channel = "测试频道",
                        programme = "测试节目".repeat(10),
                        startAt = System.currentTimeMillis() + 100000,
                        endAt = System.currentTimeMillis() + 200000,
                    )
                },
            )
        }
    }
}