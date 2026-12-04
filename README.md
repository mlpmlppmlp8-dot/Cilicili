<div align="center">

<img src="docs/screenshots/app_icon.png" width="96" height="96" alt="CiliCili Icon" />

# CiliCili

**轻盈纯净、操作简洁的 Android Bilibili 第三方视频客户端**

基于 Kotlin + Jetpack Compose + Material 3 + Media3 ExoPlayer + Bilibili 开放 Web API 构建

![Platform](https://img.shields.io/badge/Platform-Android%207.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose%20M3-4285F4?logo=jetpackcompose&logoColor=white)
![Media3](https://img.shields.io/badge/Player-Media3%20ExoPlayer%201.6-FB7299)

<img src="docs/screenshots/banner.png" width="100%" alt="CiliCili Banner" />

</div>

---

## ✨ 核心功能

- **🔥 首页发现与分区浏览**
  - 实时接入 Bilibili 热门视频与分区排行榜（热门、全站排行、动画、音乐、游戏、知识、科技、生活、鬼畜、影视）。
  - 自适应响应式网格布局（手机双列 / 平板多列），支持下拉刷新与无限分页加载。
  - 顶部集成快捷搜索栏与一键**夜间护眼模式**切换。

- **🔍 强大搜索与热搜榜**
  - 支持关键词搜索与 **BV 号直达**（输入 `BV...` 自动定位对应稿件）。
  - 实时展示 **B 站热搜榜** 与本地**搜索历史记录**（支持单条删除与一键清空）。
  - 支持多维度结果排序：`综合排序`、`最多播放`、`最新发布`、`最多弹幕`。

- **🎬 专业级视频播放器（Media3 ExoPlayer）**
  - **DASH 音画混流 + MP4 自动兜底**：支持高码率 DASH 音视频分离流 (`MergingMediaSource`) 与 HTML5 MP4 降级播放，自动注入合规 `Referer` / `User-Agent` 请求头。
  - **多档清晰度无缝切换**：动态读取视频可用清晰度（1080P / 720P / 480P / 360P），切换时自动保持当前播放进度。
  - **灵活倍速控制**：支持 `0.5x`、`0.75x`、`1.0x`、`1.25x`、`1.5x`、`2.0x`、`3.0x`，并支持**长按画面临时 2.0x 倍速快进**。
  - **自定义画面比例调节**：支持 `自适应`、`铺满裁切`、`拉伸填充`、`16:9 宽屏`、`4:3 经典` 五种模式。
  - **沉浸式全屏与便捷手势**：横屏全屏播放、隐藏系统状态栏/导航栏、防误触锁屏按钮、双击左右区域快退/快进 10 秒、多 P 分集选集与相关推荐连播。

- **⭐ 个人中心：收藏、历史记录与护眼主题**
  - **我的收藏**：一键收藏/取消收藏精彩视频，持久化保存于本地 Room 数据库。
  - **播放历史 & 断点续播**：自动记录观看过的视频与上次观看进度条，再次打开时自动跳转续播；支持单条移除与一键清空。
  - **夜间护眼模式**：内置低眩光暗色影院主题（支持 `跟随系统` / `日间模式` / `夜间护眼`），保护夜间观影视力。
  - **播放器默认偏好**：通过 Jetpack DataStore 持久化默认倍速、默认画面比例、优先清晰度与断点续播开关。

---

## 📱 界面预览

<div align="center">
<table>
  <tr>
    <td align="center"><b>首页暗夜护眼模式</b></td>
    <td align="center"><b>品牌主题视觉横幅</b></td>
  </tr>
  <tr>
    <td align="center">
      <img src="docs/screenshots/home_dark.jpg" width="280" alt="CiliCili Home Dark Mode" />
    </td>
    <td align="center">
      <img src="docs/screenshots/banner.png" width="420" alt="CiliCili Profile Banner" />
    </td>
  </tr>
</table>
</div>

---

## 🌐 Bilibili API 集成说明

本项目参考社区开源文档（`SocialSisterYi/bilibili-API-collect` 等公开接口规范），使用真实 Bilibili Web 开放接口：

| 功能模块 | 接口路径 | 说明 |
| :--- | :--- | :--- |
| WBI 签名密钥 | `GET /x/web-interface/nav` | 获取 `img_url` / `sub_url` 并按 64 位置换表派生 `mixin_key` |
| 设备指纹 Cookie | `GET /x/frontend/finger/spi` | 初始化 `buvid3` / `buvid4` 以通过风控校验 |
| 热门视频流 | `GET /x/web-interface/popular` | 支持分页 (`pn` / `ps`) |
| 分区排行榜 | `GET /x/web-interface/ranking/v2` | 按分区 `rid` 拉取全站/动画/音乐/游戏/科技等榜单 |
| 热搜榜单 | `GET /x/web-interface/search/square` | 拉取实时热搜关键词 |
| 视频搜索 | `GET /x/web-interface/wbi/search/type` | 自动附加 WBI `wts` 与 `w_rid` 签名，含传统接口兜底 |
| 视频详情与分P | `GET /x/web-interface/view` | 获取视频元数据、UP 主信息与多 P `cid` 列表 |
| 相关推荐 | `GET /x/web-interface/archive/related` | 播放页底部推荐视频列表 |
| 视频播放流 | `GET /x/player/wbi/playurl` | 优先解析 `fnval=16` DASH 多清晰度流，自动兼容 HTML5 MP4 |

---

## 🏗️ 项目架构与技术栈

```text
app/src/main/java/com/example/
├── CiliApplication.kt                 # Application + 手动 DI 容器 + Coil Referer 配置
├── MainActivity.kt                    # Edge-to-Edge 入口
├── domain/model/
│   └── BiliModels.kt                  # 领域模型、播放器/主题枚举与格式化工具
├── data/
│   ├── remote/
│   │   ├── BiliApiService.kt          # Retrofit 接口定义
│   │   ├── BiliDtos.kt                # Moshi 数据传输对象
│   │   ├── BiliNetworkModule.kt       # OkHttp 拦截器、Retrofit 与 Coil 配置
│   │   └── WbiSigner.kt               # Bilibili WBI MD5 签名与 buvid 初始化
│   ├── local/
│   │   ├── CiliEntities.kt            # Room 表实体（收藏/观看历史/搜索历史）
│   │   ├── CiliDatabase.kt            # Room DAO 与数据库单例
│   │   └── UserPreferencesRepository.kt # DataStore 夜间模式与播放器偏好
│   └── repository/
│       └── BiliRepository.kt          # 远程 API 与本地持久化统一仓库层
└── ui/
    ├── CiliApp.kt                     # Navigation Compose 与响应式底部栏/侧边栏
    ├── theme/                         # Material 3 Neo-Sakura 日间与夜间护眼主题
    ├── components/VideoCards.kt       # 视频网格/列表卡片、骨架屏与空/错态组件
    ├── home/                          # 首页发现 (HomeScreen / HomeViewModel)
    ├── search/                        # 搜索与热搜 (SearchScreen / SearchViewModel)
    ├── player/                        # 播放器与全屏控制 (PlayerScreen / CiliVideoPlayerBox)
    └── profile/                       # 个人中心与设置 (ProfileScreen / ProfileViewModel)
```

### 核心依赖
- **UI**: Jetpack Compose, Material 3, Navigation Compose, Coil 2
- **播放器**: Jetpack Media3 (`media3-exoplayer`, `media3-datasource-okhttp`, `media3-ui`)
- **网络层**: Retrofit 2, OkHttp 4, Moshi Kotlin
- **持久化**: Room Database (KSP), Jetpack DataStore Preferences
- **异步编程**: Kotlin Coroutines & StateFlow

---

## 🚀 构建与运行

1. 使用 Android Studio（Ladybug / Narwhal 或更新版本，JDK 11+）打开项目。
2. 等待 Gradle 自动同步依赖。
3. 运行构建命令或在真机/模拟器上启动：

```bash
gradle :app:assembleDebug
```

---

## 📄 免责声明

本项目仅供学习 Jetpack Compose、Media3 视频播放器开发与网络协议实践使用，所有视频数据与流媒体资源均实时来源于 Bilibili 公开 Web 接口，版权归原视频创作者及 Bilibili 平台所有。
