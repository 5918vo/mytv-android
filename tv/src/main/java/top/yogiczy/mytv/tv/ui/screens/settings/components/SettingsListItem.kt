package top.yogiczy.mytv.tv.ui.screens.settings.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Icon
import androidx.tv.material3.ListItem
import androidx.tv.material3.ListItemDefaults
import androidx.tv.material3.Switch
import androidx.tv.material3.SwitchDefaults
import androidx.tv.material3.Text
import top.yogiczy.mytv.tv.ui.material.Drawer
import top.yogiczy.mytv.tv.ui.material.DrawerPosition
import top.yogiczy.mytv.tv.ui.material.LocalPopupManager
import top.yogiczy.mytv.tv.ui.material.SimplePopup
import top.yogiczy.mytv.tv.ui.theme.MyTVTheme
import top.yogiczy.mytv.tv.ui.utils.LiquidGlass
import top.yogiczy.mytv.tv.ui.utils.captureBackKey
import top.yogiczy.mytv.tv.ui.utils.focusOnLaunched
import top.yogiczy.mytv.tv.ui.utils.handleKeyEvents

val LocalSettingsItemFocused = compositionLocalOf { false }

@Composable
fun SettingsSwitch(
    checked: Boolean,
    modifier: Modifier = Modifier,
    focused: Boolean = LocalSettingsItemFocused.current,
) {
    val colors = if (focused) {
        SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = Color(0xFF0A84FF),
            checkedBorderColor = Color(0xFF0A84FF),
            uncheckedThumbColor = Color(0xFF1C2433),
            uncheckedTrackColor = Color(0xFFCBD5E1),
            uncheckedBorderColor = Color(0xFF64748B),
        )
    } else {
        SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = Color(0xFF0A84FF),
            checkedBorderColor = Color(0xFF38BDF8).copy(alpha = 0.7f),
            uncheckedThumbColor = Color.White.copy(alpha = 0.88f),
            uncheckedTrackColor = Color.White.copy(alpha = 0.16f),
            uncheckedBorderColor = Color.White.copy(alpha = 0.35f),
        )
    }

    Switch(
        checked = checked,
        onCheckedChange = null,
        modifier = modifier,
        colors = colors,
    )
}

@Composable
fun SettingsListItem(
    modifier: Modifier = Modifier,
    headlineContent: String,
    supportingContent: String? = null,
    trailingContent: @Composable () -> Unit = {},
    trailingIcon: ImageVector? = null,
    onSelected: (() -> Unit)? = null,
    onLongSelected: () -> Unit = {},
    locK: Boolean = false,
    remoteConfig: Boolean = false,
) {
    val popupManager = LocalPopupManager.current
    val focusRequester = remember { FocusRequester() }

    var showPush by remember { mutableStateOf(false) }
    var isFocused by remember { mutableStateOf(false) }
    val itemShape = remember { RoundedCornerShape(14.dp) }

    ListItem(
        shape = ListItemDefaults.shape(shape = itemShape),
        colors = ListItemDefaults.colors(
            containerColor = Color.White.copy(alpha = 0.08f),
            contentColor = Color.White,
            focusedContainerColor = Color.White.copy(alpha = 0.94f),
            focusedContentColor = Color.Black,
        ),
        border = ListItemDefaults.border(
            border = Border(
                border = LiquidGlass.borderStroke(width = 1.dp),
                shape = itemShape,
            ),
            focusedBorder = Border(
                border = LiquidGlass.borderStroke(width = 1.5.dp, focused = true),
                shape = itemShape,
            ),
        ),
        selected = false,
        onClick = {},
        headlineContent = {
            CompositionLocalProvider(LocalSettingsItemFocused provides isFocused) {
                Text(text = headlineContent)
            }
        },
        trailingContent = {
            CompositionLocalProvider(LocalSettingsItemFocused provides isFocused) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    trailingContent()
                    trailingIcon?.let {
                        Icon(it, contentDescription = null, modifier = Modifier.size(16.dp))
                    }

                    if (locK) {
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    }

                    if (remoteConfig) {
                        Icon(
                            Icons.AutoMirrored.Default.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        },
        supportingContent = {
            supportingContent?.let {
                Text(
                    text = it,
                    color = if (isFocused) {
                        Color.Black.copy(alpha = 0.72f)
                    } else {
                        Color.White.copy(alpha = 0.68f)
                    },
                )
            }
        },
        modifier = modifier
            .focusRequester(focusRequester)
            .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
            .handleKeyEvents(
                onSelect = {
                    if (onSelected != null) onSelected()
                    else if (remoteConfig) {
                        popupManager.push(focusRequester, true)
                        showPush = true
                    }
                },
                onLongSelect = { onLongSelected() },
            ),
    )

    SimplePopup(
        visibleProvider = { showPush },
        onDismissRequest = { showPush = false },
    ) {
        Box(
            modifier = Modifier
                .captureBackKey { showPush = false }
                .focusOnLaunched(),
        ) {
            Drawer(
                position = DrawerPosition.Bottom,
                onDismissRequest = { showPush = false },
                header = { Text("扫码配置") },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .padding(horizontal = 16.dp),
                ) {
                    SettingsCategoryPush(showDlnaControls = false)
                }
            }
        }
    }
}

@Composable
fun SettingsListItem(
    modifier: Modifier = Modifier,
    headlineContent: String,
    supportingContent: String? = null,
    trailingContent: String,
    trailingIcon: ImageVector? = null,
    onSelected: () -> Unit = {},
    onLongSelected: () -> Unit = {},
    locK: Boolean = false,
    remoteConfig: Boolean = false,
) {
    SettingsListItem(
        modifier = modifier,
        headlineContent = headlineContent,
        supportingContent = supportingContent,
        trailingContent = { Text(trailingContent) },
        trailingIcon = trailingIcon,
        onSelected = onSelected,
        onLongSelected = onLongSelected,
        locK = locK,
        remoteConfig = remoteConfig,
    )
}

@Preview
@Composable
private fun SettingsListItemPreview() {
    MyTVTheme {
        SettingsListItem(
            headlineContent = "关于",
            supportingContent = "版本号",
            trailingContent = "1.0.0",
            trailingIcon = Icons.Default.Circle,
            remoteConfig = true,
            locK = true,
        )
    }
}