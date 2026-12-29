package top.yogiczy.mytv.tv.ui.screens.agreement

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import top.yogiczy.mytv.core.data.utils.Constants
import top.yogiczy.mytv.tv.ui.theme.MyTVTheme
import top.yogiczy.mytv.tv.ui.tooling.PreviewWithLayoutGrids
import top.yogiczy.mytv.tv.ui.utils.LiquidGlass
import top.yogiczy.mytv.tv.ui.utils.customBackground
import top.yogiczy.mytv.tv.ui.utils.focusOnLaunched
import top.yogiczy.mytv.tv.ui.utils.handleKeyEvents

@Composable
fun AgreementScreen(
    modifier: Modifier = Modifier,
    onAgree: () -> Unit = {},
    onDisagree: () -> Unit = {},
    onDisableUiFocusOptimize: () -> Unit = {},
) {
    val cardShape = remember { RoundedCornerShape(24.dp) }
    val innerShape = remember { RoundedCornerShape(16.dp) }
    val messages = remember {
        listOf(
            "欢迎使用${Constants.APP_TITLE}，请在使用前仔细阅读以下内容：",
            "1. 本软件为开源软件，仅供学习交流使用，禁止用于任何商业用途。",
            "2. 本软件不提供任何直播内容，所有直播内容均来自网络。",
            "3. 本软件完全基于您个人意愿使用，您应该对自己的使用行为和所有结果承担全部责任。",
            "4. 如果本软件存在侵犯您的合法权益的情况，请及时与作者联系，作者将会及时删除有关内容。",
            "如您继续使用本软件即代表您已完全理解并同意上述内容。",
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .customBackground()
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 560.dp, max = 640.dp)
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
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF0A84FF).copy(alpha = 0.22f))
                        .border(
                            border = LiquidGlass.borderStroke(width = 1.dp, selected = true),
                            shape = RoundedCornerShape(14.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.VerifiedUser,
                        contentDescription = null,
                        tint = Color(0xFF38BDF8),
                        modifier = Modifier.size(24.dp),
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "使用须知",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                    Text(
                        text = Constants.APP_TITLE,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.65f),
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp)
                    .clip(innerShape)
                    .background(Color.White.copy(alpha = 0.06f))
                    .border(
                        border = LiquidGlass.borderStroke(width = 1.dp),
                        shape = innerShape,
                    ),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(messages) { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.90f),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    modifier = Modifier
                        .focusOnLaunched()
                        .handleKeyEvents(onSelect = onAgree)
                        .pointerInput(Unit) {
                            detectTapGestures(onTap = {
                                onDisableUiFocusOptimize()
                                onAgree()
                            })
                        },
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
                    onClick = { },
                ) {
                    Text("已阅读并同意", fontWeight = FontWeight.SemiBold)
                }

                Button(
                    modifier = Modifier.handleKeyEvents(onSelect = onDisagree),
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
                    onClick = { },
                ) {
                    Text("退出应用")
                }
            }
        }
    }
}

@Preview(device = "id:Android TV (720p)")
@Composable
private fun AgreementScreenPreview() {
    MyTVTheme {
        AgreementScreen()
        PreviewWithLayoutGrids { }
    }
}