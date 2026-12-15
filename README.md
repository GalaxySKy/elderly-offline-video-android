# ABplayer

Android 8.0 及以上的本地播放器。家属先将视频放入手机的 Movies 文件夹。首次打开点「允许读取视频」，在系统授权框允许读取，再点卡片播放。以后打开通常只需点一次。返回键先退出全屏，再回到列表，在首页退出需要确认。

默认横屏，可随设备左右翻转。点封面或用方向键选中后按确认即可播放。点画面可切换全屏，宽屏设置采用双栏布局。

## 1.2 版使用方法

- 首页顶部可点选文件夹，左右滑动分类栏可查看更多。点「全部」恢复分组浏览。同名目录显示路径。顶部切换只影响本次浏览，设置中的默认目录决定下次启动时的选择。
- 每部视频分别记录进度，封面显示「看到」的时间。首页优先显示当前分类最近未看完的视频。播放期间约每 5 秒保存一次，暂停、跳转、切集或离开时也会保存。突然中断可能丢失最后几秒。播放完毕后再次打开从头开始。
- 在画面上右滑快进，左滑快退，松手时跳到提示的时间。全屏同样可用。滑过整屏最多调整 2 分钟。要跳到更远的位置，可直接点按或拖动时间条。暂停时调整进度会保持暂停。视频时长未知或无法定位时，拖动功能不可用。

## 页面与实现

- 首页 MainActivity 用 MediaStore 异步读取系统已索引的视频，按目录和文件名排序，显示封面、大小、时长、日期和进度。刷新会重新查媒体库。新文件尚未入库时需等待系统索引。系统、隐藏、缓存等目录被过滤，空目录不显示。支持识别 MP4、MKV、AVI、MOV、WebM 等扩展名，能否解码取决于容器、编码与设备。
- 播放页 WatchActivity 通过 Media3 ExoPlayer 读取本地内容 URI。可暂停、重播、快进或快退 10 秒、全屏和同目录切集。暂停、切集或离开页面保存进度，播放到末尾后从头开始。文件损坏时可重试或切集。
- 设置页 SettingsActivity 可调字体、速度、播放亮度和播放器音量，选择已有视频目录或全部目录，确认后清空记录。亮度滑到最左即跟随系统，音量受手机媒体音量限制。清空记录不会删除视频。
- Kotlin 与原生 Android 控件。Screen 统一大字和按钮，正文至少 18sp，标题至少 22sp，主要按钮至少高 56dp。使用系统字体缩放、标准按钮、带说明的滑块和滚动布局。Media 负责读取，Library 负责过滤、排序和进度计算。AndroidX RecyclerView 按需创建封面卡片，Covers 在后台加载缩略图并限制内存缓存大小。

## 安装与构建

使用 JDK 17、Android SDK Platform 35、Build Tools 35.0.0，设置 ANDROID_HOME 或用 Android Studio 打开项目。Gradle 8.9、Android Gradle Plugin 8.7.3、Kotlin 2.0.21。首次构建需要下载依赖，应用运行全程离线。

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

macOS 或 Linux 可运行 `./gradlew testDebugUnitTest assembleDebug`。也可把生成的 app-debug.apk 复制到手机，使用文件管理器打开安装。Debug 包仅用于测试，签名密钥由本机构建工具生成。详见 [验收记录](TESTING.md)。

## 权限与隐私

Android 8–12 使用系统共享存储读取权限，Android 13 起申请视频读取权限，Android 14 起支持仅选择部分视频。仅查询视频集合，不申请写入或管理全部文件。没有网络权限、账号、广告、统计、推送或 Google Play 服务。设置、默认目录及进度保存在本机应用私有 SharedPreferences 中，已关闭应用备份。进度键由媒体编号、文件大小与修改时间组成。不会上传文件名、视频或记录。

## 开源调研与许可

2026-12-15 核对 GitHub 仓库元数据和 Gradle 配置。维护日期指仓库推送日期，最低 API 仅说明安装基线。

|项目|许可|匹配和维护|Android 8|风险|
|---|---|---|---|---|
|[AndroidX Media](https://github.com/androidx/media)|Apache-2.0|播放匹配高，2026-12-15 有推送|[1.5.1 最低 21](https://github.com/androidx/media/blob/1.5.1/constants.gradle)|须实现媒体库、续播和适老控件|
|[Just Player](https://github.com/moneytoo/Player)|Unlicense|本地播放匹配高，2026-11-29 有推送|[最低 24](https://github.com/moneytoo/Player/blob/master/app/build.gradle)|交互重做成本高，附加解码组件须单独审查许可|
|[旧版 ExoPlayer](https://github.com/google/ExoPlayer)|Apache-2.0|播放匹配高，官方已迁移到 Media3|[最低 16](https://github.com/google/ExoPlayer/blob/release-v2/constants.gradle)|旧接口维护和迁移风险|

从零实现应用，直接依赖 AndroidX Media3 的 exoplayer、ui 1.5.1，以便控制功能范围和授权流程。未复制候选应用源码或素材。未引入 GPL 或 AGPL 项目代码。若以后改编此类项目，分发衍生作品通常需要满足同许可证及对应源码提供义务，AGPL 对修改版的网络交互还有源码提供要求。

原创代码采用 [Apache License 2.0](LICENSE)。AndroidX Media3 与其他 AndroidX 库由 The Android Open Source Project 等贡献者提供，遵循 [Apache-2.0](https://github.com/androidx/media/blob/1.5.1/LICENSE)。Kotlin 标准库由 JetBrains 和贡献者提供，采用 Apache-2.0。Gradle Wrapper 保留原始脚本中的版权及 Apache-2.0 声明。JUnit 4.13.2 仅用于单元测试，采用 EPL-1.0。各组件版权归原作者所有。
