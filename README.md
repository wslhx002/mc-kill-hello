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
- 运行时管理：内置 OpenJDK 21（Android/bionic 版），设置页「游戏运行时」一键安装到应用私有目录；按游戏版本自动选择 Java 8 / 17 / 21
- 进程内启动：JNI 桥 `libmineboxrt.so` 通过 `dlopen(libjli.so) → JLI_Launch` 在应用进程内拉起 JVM，规避 Android 7+ SELinux 对私有目录 exec 的限制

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

环境：JDK 17、Android SDK 35、Android NDK 26、Gradle 8.11+。

```bash
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk
gradle :app:assembleDebug
```

APK 输出：`app/build/outputs/apk/debug/app-debug.apk`。

## 运行时接入（重要）

本仓库已**内置 OpenJDK 21 运行时**（Android/bionic 版，来自 PojavLauncher 的公开 JRE binpack，采用 OpenJDK 的 GPLv2 + Classpath 例外，不污染主工程许可），随 APK 打包在 `assets/runtime/jre-21/`。

### 安装运行时

设置页 →「游戏运行时」→ 点击安装，应用会把运行时解压到私有目录 `filesDir/runtime/jre-21/`，并自动按游戏版本选择所需 Java 主版本：

- Minecraft ≥ 1.20.5 → Java 21
- Minecraft 1.17 – 1.20.4 → Java 17
- Minecraft ≤ 1.16 → Java 8

> 首次启动 Forge / NeoForge 安装器的 processors 也依赖该运行时。

### 启动机制

Android 7+ 的 SELinux 禁止执行（exec）应用私有目录中的二进制，因此不能直接 `ProcessBuilder(runtime/bin/java)`。MineBox 采用与 Pojav 相同的**进程内启动**思路，但以独立 MIT 实现的 JNI 桥完成：

- `libmineboxrt.so`（`app/src/main/cpp/mineboxrt.c`）调用隐藏符号 `android_update_LD_LIBRARY_PATH` 设置 `LD_LIBRARY_PATH`，再 `dlopen("libjli.so")` → `dlsym("JLI_Launch")` 在应用进程内拉起 JVM，stdout/stderr 重定向到 `filesDir/logs/latest.log`。
- 启动入口：`GameRepository.buildLaunchPlan()` / `GameRepository.startGame()` / `MineBoxRt.launch()`。

### 渲染限制（当前状态）

JVM 能正常启动、加载类，但**尚无法进入游戏画面**：缺少 OpenGL / EGL 渲染桥与 Android 版 LWJGL，Minecraft 会在初始化 LWJGL/GL 时退出。启动对话框与「关于」页均已明确标注此行为。

要获得完整渲染，有两条路：

1. **接受 GPL**：从 PojavLauncher 抽取 `libpojavexec.so`（EGL/GL 桥）、`libgl4es_*.so`、`liblwjgl*.so` 等原生库及 `lwjgl-glfw-classes.jar`，放入 `app/src/main/jniLibs/arm64-v8a/` 与 assets，并在启动参数注入 LWJGL 类路径与 gl4es 的 `libname`。此举会使 MineBox 成为 GPLv3 衍生作品，需相应开源。
2. **干净重写**：用 NDK 独立实现 GL 桥（工作量大）。

本仓库当前选择**不集成 GPL 代码**，仅保留 OpenJDK 运行时与自研 JNI 启动桥，保持主工程非 GPL。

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
- 内置运行时来自 PojavLauncher 的公开 JRE binpack（OpenJDK，GPLv2 + Classpath 例外）；如需完整渲染，需自行引入 PojavLauncher 的 GPL-3.0 原生渲染组件
- 数据服务：BMCLAPI、Modrinth API、CurseForge API
- Forge 安装器包含“请勿自动化下载安装”的提示；请遵守 Forge 与 CurseForge 的使用条款

## 已知限制

- 已内置 OpenJDK 21 运行时并可进程内启动 JVM，但未集成 OpenGL/LWJGL 渲染桥，JVM 启动后会在初始化图形时退出（详见「运行时接入」）
- CurseForge 需要用户自备 API Key
- 部分模组作者禁止第三方下载（CurseForge `downloadUrl` 为空），应用会提示前往网页下载
- NeoForge Maven 在部分网络环境可能不可达，需要代理或镜像
