# MineBox

Android 手机上的 **Minecraft Java 版启动器**。在应用进程内直接跑真实的 JVM（不是 Bedrock、不是远程串流），把 Java 版渲染到手机屏幕，并附带完整的触控方案。

界面参考 Zalith Launcher 2 / FCL 一类开源启动器的布局与交互习惯，代码为独立实现。

## 下载

- 直接下载 APK（推荐）：[Releases](https://github.com/wslhx002/mc-kill-hello/releases/latest)
- 仓库内文件：[MineBox-1.2.1-debug.apk](./MineBox-1.2.1-debug.apk)

> debug 签名，安装时需允许"未知来源"。

## 功能

- **版本安装**：原版（BMCLAPI 镜像，含依赖库与 assets 分片并发下载）、Fabric、Forge、NeoForge（走官方 installer 的 processors 流程）
- **模组**：Modrinth + CurseForge 搜索、下载、依赖解析
- **运行环境**：内置 Pojav 的 JRE17 arm64 一键下载 / 解压 / 权限修复 / `bin/java` 自检，随时可删除重装；GitHub 直连不通时自动在 3 条加速线路间回退
- **横屏界面**：启动器与游戏统一为横屏（`sensorLandscape`），左侧图标栏 + 内容区布局
- **游戏目录**：固定为 `/storage/emulated/0/mc-hello-qdq/.minecraft/`（FCL 风格，方便和别的启动器共用存档与 mods）
- **启动方式**：进程内 JVM（`VMLauncher.launchJVM`），EGL 桥接 SurfaceView，GL4ES 把 OpenGL 转到 GLES
- **触控**：右侧拖拽转视角、左下摇杆 WASD、跳 / 潜行 / 背包 / 聊天、左键右键、准星、一键退出
- **其他**：内存大小与自定义 JVM 参数、下载队列与测速、启动预检（Java / 客户端 jar / 依赖库 / assets 四项）

## 安装与上手

1. 安装 APK，授予存储权限；Android 11+ 还需在弹窗里授予「所有文件访问权限」（否则读不到 `.minecraft`）
2. **设置 → 运行环境 → 安装并测试**（下载约 38 MB，解压后约 163 MB）
3. 首页安装一个原版版本，建议先 `1.20.1`，不要一上手就装 Forge
4. 版本列表点播放键进入游戏

进不去时先看两处：游戏界面顶部状态条最后一行（会打印每个 `dlopen` 结果和 JVM 退出码），以及 `.minecraft/logs/minecraft-*.log`。

## 从源码构建

```bash
git clone https://github.com/wslhx002/mc-kill-hello.git
cd mc-kill-hello
# 需要 JDK 17 与 Android SDK 35，local.properties 里写 sdk.dir
gradle :app:assembleDebug
```

产物在 `app/build/outputs/apk/debug/app-debug.apk`。

| 项目 | 版本 |
| --- | --- |
| Kotlin / AGP / Gradle | 2.0.21 / 8.9.2 / 8.14.6 |
| compileSdk / minSdk / **targetSdk** | 35 / 26 / **28** |
| UI | Compose + Material3 |

`targetSdk` 刻意停在 28：Android 10 起只有 `targetSdk ≤ 28` 才允许执行应用数据目录内的二进制文件，FCL、PojavLauncher 都是同样做法。改高会导致 `java` 无法执行。

## 目录结构

```
app/src/main/java/com/minebox/launcher/
├── data/          # 网络、下载、安装、运行时、仓库、设置
│   ├── remote/    # BMCLAPI / Fabric / Forge / Modrinth / CurseForge
│   ├── install/   # Forge & NeoForge installer 流程
│   └── runtime/   # JRE 下载、tar.xz 解压、符号链接与权限
├── game/          # GameActivity（渲染 + 触控）、JvmLauncher（JVM 参数与启动）
└── ui/            # Compose 界面
app/src/main/jniLibs/arm64-v8a/   # 预编译原生库
```

## 说明

- 进程内 JVM / EGL / 输入注入所用的原生库取自 **PojavLauncher**（GPL-3.0）：`libpojavexec`、`liblwjgl*`、`libgl4es_114`、`libopenal` 等。自用没问题，若要上架分发需遵守 GPL 或替换实现。
- 当前构建只验证到「编译通过 + JNI 签名与 so 中 RegisterNatives 表逐一对齐」，没有在真机上跑过完整启动流程（开发环境无 KVM，无法起模拟器）。首次上机请按上面的排查路径反馈日志。
