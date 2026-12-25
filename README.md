# SonicVault

一款基于 **Kotlin + Jetpack Compose + Material Design 3 + Media3** 打造的现代化 **Subsonic / OpenSubsonic / Navidrome** 音乐客户端，兼顾高颜值视觉、手势跟手交互、全自动离线缓存与车载蓝牙同步歌词体验。

> 当前版本：**v1.1.0**（`versionCode = 2`）

---

## 界面预览

| 曲库与悬浮播控 | 播放界面与三行同步歌词 | 全屏同步歌词 |
| :---: | :---: | :---: |
| <img src="docs/screenshots/library.jpg" width="260" alt="曲库与悬浮播控" /> | <img src="docs/screenshots/now_playing.jpg" width="260" alt="播放界面" /> | <img src="docs/screenshots/lyrics.jpg" width="260" alt="全屏同步歌词" /> |

---

## 核心特性

### 曲库与浏览
- **多服务器支持与演示模式**：完整兼容 Subsonic / OpenSubsonic / Navidrome API，支持多服务器管理、Token/Legacy 鉴权及内置离线示例曲库。
- **灵活排序与网格尺寸**：全部专辑支持按 **名称 / 加入时间 / 收听次数** 排序，并可在 **大（2 列）/ 中（3 列）/ 小（4 列）** 卡片密度间自由切换。
- **一键回顶**：在曲库页面再次点击导航栏「曲库」按钮即可平滑返回顶部。
- **高效本地与云端搜索**：离线本地秒搜 + 云端防抖补全，支持专辑、艺人、单曲分类展示。
- **双向同步**：红心收藏、歌单增删改曲目与播放 Scrobble 均支持双向云端同步，断网时自动记录待回写队列。

### 播放体验与手势交互
- **真悬浮播控条**：覆盖在曲库列表上方，左侧无缝专辑封面，整体动态取色进度填充，支持**左右滑动切歌**、**上滑跟手展开**播放界面。
- **沉浸播放页**：
  - 封面支持**左右滑动切歌动画**与**下滑跟手收起**。
  - 零闪烁封面预加载与内存缓存命中，切歌顺滑自然。
  - 封面下方紧凑三行滚动歌词预览，点击进入**全屏同步歌词**（左上角收起图标流畅旋转为 `<`，全屏歌词默认保持屏幕常亮并可在设置中开关）。
  - 底部播放队列支持**上滑跟手抽屉**、长按拖拽排序与左滑移除。

### 全自动智能离线缓存
- 无需繁琐手动下载：
  - **红心收藏歌曲默认全部自动缓存**，不受容量上限清理影响。
  - **播放过的曲目自动后台缓存**，再次播放优先零流量解码本地文件。
  - 可在设置中自由配置自动缓存容量上限（`500 MB` / `1 GB` / `2 GB` / `5 GB` / `无限制`），超出上限按 LRU 最近播放顺序自动回收非红心曲目。

### 蓝牙车机歌词（AVRCP）
- 通过 Media3 `ForwardingPlayer` 动态注入 `MediaMetadata`，经由系统蓝牙 AVRCP 协议将实时同步歌词推送到车载屏幕（曲名栏显示当前歌词，歌手栏保留 `原歌名 - 歌手`），零音频卡顿、无需额外蓝牙运行时权限。
- 支持 **仅蓝牙设备（默认）/ 始终开启 / 关闭** 三种模式。
- 提供 **±3.0 秒（0.1 秒步进）车机歌词时间补偿**，轻松解决车载蓝牙显示滞后或偏快问题（默认提前 `1.0 秒`）。

### 双主题与自适应布局
- 内置 **Obsidian Dark（黑曜金暗黑）** 与 **Warm Gallery Light（暖雅画廊浅色）** 双主题，支持跟随系统自动切换。
- 全面适配全面屏（Edge-to-Edge）及大屏/平板设备（自动切换侧边 `NavigationRail`）。

---

## 技术栈

| 模块 | 技术选型 |
| :--- | :--- |
| 语言与 UI | Kotlin · Jetpack Compose · Material Design 3 |
| 媒体播放 | AndroidX Media3 (`ExoPlayer` + `MediaSessionService` + `ForwardingPlayer`) |
| 本地持久化 | Room Database（含无损 Schema Migration）· DataStore Preferences |
| 网络与序列化 | Retrofit · OkHttp · Moshi (KSP) |
| 图片加载 | Coil（自定义磁盘/内存缓存与封面主色提取） |
| 异步与架构 | MVVM · Coroutines & StateFlow · Navigation Compose |

---

## 本地构建

环境要求：**JDK 21**、Android SDK（`compileSdk = 37`，`minSdk = 24`）。

```bash
# 克隆仓库
git clone <your-repo-url>
cd SonicVault

# 构建 Debug APK
./gradlew :app:assembleDebug

# 构建 Release APK（需配置下方签名环境变量）
./gradlew :app:assembleRelease
```

---

## GitHub Actions 自动构建与 Release

项目内置 `.github/workflows/release-apk.yml`：

1. 推送任意 Git Tag（例如 `v1.1.0`）即可自动触发构建、生成 SHA-256 校验文件并创建对应的 **GitHub Release**：
   ```bash
   git tag v1.1.0
   git push origin v1.1.0
   ```
2. 默认使用仓库内置签名产出可直接覆盖安装的 APK；如需启用正式 Release 签名，请在 GitHub 仓库的 **Settings → Secrets and variables → Actions** 中添加：
   - `RELEASE_KEYSTORE_BASE64`：包含 `upload` alias 的 `.jks` 证书 Base64 内容
   - `STORE_PASSWORD`：Keystore 密码
   - `KEY_PASSWORD`：Key 密码

---

## 更新日志

### v1.1.0
- 新增 **蓝牙车机同步歌词（AVRCP）** 及 **±3.0 秒车机歌词时间补偿**（提前/延后微调）
- 新增 **全屏歌词界面默认保持屏幕常亮** 及设置开关
- 新增 **全部专辑排序**（名称 / 加入时间 / 收听次数）与 **卡片大小三档切换**
- 新增 **全自动离线缓存策略**（红心歌曲默认全缓存 + 播放曲目自动缓存 + 容量上限 LRU 清理）
- 新增 **导航栏曲库按钮再次点击回到顶部**
- 新增 **GitHub Actions Tag 自动构建并发布 Release APK 流水线**
- 修复播放界面加入歌单后歌单曲目数未及时更新的问题
- 优化悬浮播控条透明悬浮效果、专辑封面防闪烁、搜索框光标与键盘输入体验

### v1.0.0
- 首个版本发布：Subsonic/Navidrome 曲库同步、离线播放、同步歌词与双主题支持
