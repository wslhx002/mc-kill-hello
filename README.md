# MineBox 启动器

移动端 Minecraft Java 版启动器（Android，Kotlin + Jetpack Compose）。界面参考 Zalith Launcher 2 / FCL 的设计语言，下载、安装与模组管理为独立实现。

## 功能

- 版本管理：原版、Fabric、Forge、NeoForge 安装与删除
- 下载源：BMCLAPI 镜像（可切换 Mojang 官方），自动回退
- 加载器源：
  - Fabric: `https://meta.fabricmc.net/v2`
  - Forge: `https://maven.minecraftforge.net/net/minecraftforge/forge`
  - NeoForge: `https://maven.neoforged.net/releases/net/neoforged/neoforge`
- 模组：Modrinth（免 Key）、CurseForge（需 API Key）搜索、文件列表与下载
- 启动参数：解析版本继承、libraries、natives、assets、离线账户 UUID，生成完整 Java 启动命令并导出/复制
- 游戏内控件：Zalith Launcher 2 风格触屏布局预览（虚拟摇杆、跳跃/潜行、攻击/使用、快捷栏、聊天/背包、状态栏），支持大小与透明度调节
- 下载管理：进度、速度、断点续传（`.part`）、SHA1 校验

## 游戏目录

与 FCL 类似，固定在公共存储：

```
/storage/emulated/0/mc-hello-qdq/.minecraft/
├── assets/
├── libraries/
├── versions/
│   └── <版本 id>/
│       ├── <id>.json
│       ├── <id>.jar
│       ├── minebox.json     # 加载器元数据
│       ├── natives/
│       └── mods/
└── installers/
```

Android 11+ 需要「所有文件访问权限」（`MANAGE_EXTERNAL_STORAGE`），应用启动时会引导授权。该权限在 Google Play 上架时需额外申报。

## 构建

环境：JDK 17、Android SDK 35、Gradle 8.11+。

```bash
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk
gradle :app:assembleDebug
```

APK 输出：`app/build/outputs/apk/debug/app-debug.apk`。

## 运行时接入（重要）

本仓库实现了版本/依赖/资源/模组管理与启动命令生成，但未内置运行 Minecraft 所需的 Android 版 JRE、LWJGL/GL4ES 原生库。

若需真正启动游戏，请接入 [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher)（GPL-3.0）的运行时组件：

- 将 Android JRE 放到 `files/runtime/`，保证存在 `runtime/bin/java`
- 接入 PojavLauncher 的 LWJGL / OpenGL 渲染原生库与触屏映射
- 启动逻辑入口：`GameRepository.buildLaunchPlan()`、`GameRepository.startGame()`、`ForgeInstaller.ProcessJavaRunner`

Forge / NeoForge 的现代安装器需要执行 processors，也必须依赖上述 JRE；没有 JRE 时安装会在处理器阶段给出明确错误。

## 目录结构

```
app/src/main/java/com/minebox/launcher/
├── data/
│   ├── download/      下载队列、进度、续传、SHA1
│   ├── install/       Forge / NeoForge 安装器与 processors
│   ├── model/         版本、资源、模组、加载器模型
│   ├── remote/        BMCLAPI、Fabric、Forge、Modrinth、CurseForge
│   ├── repo/          版本安装、启动参数、模组仓库
│   └── store/         DataStore 设置
├── ui/                Compose 界面、ViewModel、主题
└── util/              存储权限、Maven 路径、规则匹配
```

## 开源项目与许可

- 界面仅参考以下项目的设计语言，未复制源码：
  - [Zalith Launcher 2](https://github.com/ZalithLauncher/ZalithLauncher2)（GPL-3.0）
  - [FCL / Fold Craft Launcher](https://github.com/FCL-Team/FoldCraftLauncher)（GPL-3.0）
- 运行时需自行引入 [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher)（GPL-3.0）
- 数据服务：BMCLAPI、Modrinth API、CurseForge API
- Forge 安装器包含“请勿自动化下载安装”的提示；请遵守 Forge 与 CurseForge 的使用条款

## 已知限制

- 未打包 JRE / 原生渲染库，因此“启动游戏”会提示缺少运行时，但会生成完整启动命令
- CurseForge 需要用户自备 API Key
- 部分模组作者禁止第三方下载（CurseForge `downloadUrl` 为空），应用会提示前往网页下载
- NeoForge Maven 在部分网络环境可能不可达，需要代理或镜像
