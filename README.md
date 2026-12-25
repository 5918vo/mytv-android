<div align="center">
    <h1>我的电视</h1>
<div align="center">


![GitHub Repo stars](https://img.shields.io/github/stars/yaoxieyoulei/mytv-android)
![GitHub all releases](https://img.shields.io/github/downloads/yaoxieyoulei/mytv-android/total)
[![Android Sdk Require](https://img.shields.io/badge/Android-5.0%2B-informational?logo=android)](https://apilevels.com/#:~:text=Jetpack%20Compose%20requires%20a%20minSdk%20of%2021%20or%20higher)
[![GitHub](https://img.shields.io/github/license/yaoxieyoulei/mytv-android)](https://github.com/yaoxieyoulei/mytv-android)

</div>
    <p>使用Android原生开发的视频播放软件</p>
</div>

## 使用

### 操作方式

> 遥控器操作方式与主流视频播放软件类似；

- 频道切换：使用上下方向键，或者数字键切换频道；屏幕上下滑动；
- 频道选择：OK键；单击屏幕；
- 设置页面：按下菜单、帮助键，长按OK键；双击、长按屏幕；

### 触摸键位对应

- 方向键：屏幕上下左右滑动
- OK键：点击屏幕
- 长按OK键：长按屏幕
- 菜单、帮助键：双击屏幕

### 自定义设置

- 打开应用设置界面，**第一项即为「推送」**（左右分栏显示二维码、当前直播源/频道数、节目单状态与可选本机 IP）
- 手机扫码或浏览器访问：`http://<设备IP>:10481`
- 支持自定义订阅源（含 **解析测速、死链过滤、按延迟排序推送**）、自定义节目单、播放器 UA 及日志查看

## 本 Fork 增强（`next` 分支）

基于 [yaoxieyoulei/mytv-android](https://github.com/yaoxieyoulei/mytv-android) 的 `next` 分支（`tv2.2.7`）进行二次开发：

### 1. `:10481` 网页端解析测速与死链过滤
- 新增 TV 本机接口 `POST /api/iptv-source/check`，直接复用 `:core:data` 的 `IptvParser` 在电视真实网络环境（含 IPv6 / 内网）下 10 并发探测，无浏览器 CORS 限制
- 非 HTTP/HTTPS 线路（如 `rtsp://`、`udp://`）自动跳过，避免误删有效源
- 网页端新增 **「解析测速」** 按钮、分组/频道可用数与延迟统计、按分组展开预览，以及 **「过滤死链并推送（按延迟排序）」** 一键生成 `#EXTM3U` 推送至电视

### 2. 拟态液态玻璃 UI 重构（全 Android 版本兼容）
- **零开销拟态液态玻璃**：使用 Compose 渐变填充与镜面高光细边框（`LiquidGlass.kt`），无需 AGSL/实时模糊即可在 `SurfaceView` 视频层上丝滑运行（已在 `tcl_mt5879_cn` / Android 11 / Mali-G52 实机验证）
- **选台界面（`ChannelScreen`）**：重构为顶部横向分组胶囊 Tab（含收藏与频道计数，选中加粗）+ 下方单组大卡片横滑流，彻底消除上下滚动裁切残影
- **频道卡片（`ChannelItem`）**：统一文字垂直居中、新增正在播放状态小圆点、右侧淡色频道号、带底轨圆角 EPG 进度条、修复聚焦白底白字对比度
- **播放快捷层（`QuickOpScreen`）**：清空左上角台标区域，底部改用纵向渐变黑遮罩（Scrim），快捷按钮增加图标与玻璃圆角，技术标签改为柔和半透明深底白字
- **共用抽屉（`Drawer.kt`）**：升级为统一拟态液态玻璃风格，自动应用于多线路、节目单、订阅源切换、播放控制、显示模式等全部 9 个弹窗
- **设置页（`SettingsScreen`）**：将高频项（「推送」「直播源」「节目单」「播放器」）前置，收窄侧栏宽度，移除每秒无条件轮询，改为进入页面或切换分类时刷新

### 3. Bug 修复
- 修复 `IptvSourceScreen` / `EpgSourceScreen` 中点击「添加自定义直播源 / 节目单」时二维码弹窗裸露叠层且无法按返回键关闭的上游问题
- 修复 `EpgSourceScreen` 焦点保存 key 误传 `iptvSourceList` 的笔误及 `ListItem` 误用外层 `modifier`
- 修复 `HttpServer.kt` 中 8 处不安全的 `body.get()` 调用（改用 `optString` 防止缺字段抛异常）
- 修复 `SettingsViewModel.kt` 中 4 项播放器设置初始化写死默认值与 `refresh()` 漏刷新问题
- 修复 `Media3VideoPlayer.kt` 在标准 Maven Media3 `1.4.0` 下引用上游私有补丁字段 `skipMultipleFramesOnSameVsync` 导致的编译失败

### 本地编译与安装

需要 **JDK 17** 与 **Android SDK**：

```powershell
.\gradlew.bat :tv:assembleDebug --no-daemon
adb connect <电视IP>:5555
adb -s <电视IP>:5555 install -r tv\build\outputs\apk\debug\mytv-android-tv-2.2.7-all-sdk21.apk
```

### 自定义订阅源

- 设置入口：自定义设置网址
- 格式支持：m3u格式、tvbox格式

### 多订阅源

- 设置入口：打开应用设置界面，选中`自定义订阅源`项，点击后将弹出历史订阅源列表
- 历史订阅源列表：短按可切换当前订阅源（需重启），长按将清除历史记录；该功能类似于`多仓`，主要用于简化订阅源切换流程
- 须知：
    1. 当订阅源数据获取成功时，会将该订阅源保存到历史订阅源列表中
    2. 当订阅源数据获取失败时，会将该订阅源移出历史订阅源列表

### 多线路

- 功能描述：同一频道拥有多个播放地址，相关标识位于频道名称后面
- 切换线路：左右方向键；屏幕左右滑动
- 自动切换：当当前线路播放失败后，将自动播放下一个线路，直至最后
- 须知：
    1. 当某一线路播放成功后，会将该线路的`域名`保存到`可播放域名列表`中
    2. 当某一线路播放失败后，会将该线路的`域名`移出`可播放域名列表`
    3. 当播放某一频道时，将优先选择匹配`可播放域名列表`的线路

### 自定义节目单

- 设置入口：自定义设置网址
- 格式支持：.xml、.xml.gz格式

### 多节目单

- 设置入口：打开应用设置界面，选中`自定义节目单`项，点击后将弹出历史节目单列表
- 具体功能请参照`多订阅源`

### 当天节目单

- 功能入口：打开应用选台界面，选中某一频道，按下菜单、帮助键、双击屏幕，将打开当天节目单
- 须知：由于该应用不支持回放功能，所以更早的节目单没必要展示

### 频道收藏

- 功能入口：打开应用选台界面，选中某一频道，长按OK键、长按屏幕，将收藏/取消收藏该频道
- 切换显示收藏列表：首先移动到频道列表顶部，然后再次按下方向键上，将切换显示收藏列表；手机长按频道信息切换

## 下载

可以通过右侧release进行下载或拉取代码到本地进行编译

## 说明

- 主要解决 [my_tv](https://github.com/yaoxieyoulei/my_tv)（flutter）在低端设备上播放（4k）视频卡顿掉帧
- 仅支持Android5及以上
- 网络环境必须支持IPV6（默认订阅源）
- 只在自家电视上测过，其他电视稳定性未知

## 功能

- [x] 换台反转
- [x] 数字选台
- [x] 节目单
- [x] 开机自启
- [x] 自动更新
- [x] 多订阅源
- [x] 多线路
- [x] 自定义订阅源
- [x] 多节目单
- [x] 自定义节目单
- [x] 频道收藏
- [x] 应用自定义设置
- [x] TV端适配
- [ ] 手机端适配
- [ ] 平板端适配
- [ ] 性能优化

## 更新日志

[更新日志](./CHANGELOG.md)

## 声明

此项目（我的电视）是个人为了兴趣而开发, 仅用于学习和测试。 所用API皆从官方网站收集, 不提供任何破解内容。

## 技术交流

Telegram: https://t.me/mytv_android

## 赞赏

<img src="./screenshots/mm_reward_qrcode.png" width="48%"/>

## 致谢

- [my-tv](https://github.com/lizongying/my-tv)
- [参考设计稿](https://github.com/lizongying/my-tv/issues/594)
- [IPV6订阅源](https://github.com/zhumeng11/IPTV)
- [live](https://github.com/fanmingming/live)
- 等等
