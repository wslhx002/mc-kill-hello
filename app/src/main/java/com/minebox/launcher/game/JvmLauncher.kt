package com.minebox.launcher.game

import android.app.Activity
import android.os.Build
import android.system.Os
import android.view.Surface
import com.minebox.launcher.data.store.Settings
import com.oracle.dalvik.VMLauncher
import net.kdt.pojavlaunch.Logger
import net.kdt.pojavlaunch.utils.JREUtils
import org.lwjgl.glfw.CallbackBridge
import java.io.File
import java.util.TimeZone

/**
 * Runs Minecraft's JVM inside this app process using Pojav's libpojavexec bridge,
 * so that GLFW/OpenGL can render into our SurfaceView through EGL + GL4ES.
 */
object JvmLauncher {

    data class Config(
        val versionId: String,
        val classpath: List<String>,
        val jvmArgs: List<String>,
        val mainClass: String,
        val gameArgs: List<String>,
        val gameDir: File,
        val jreHome: File,
        val settings: Settings
    )

    data class Prepared(
        val argv: List<String>,
        val ldLibraryPath: String,
        val logFile: File,
        val resolvFile: File,
        val nativeLibDir: String
    )

    private val skipPrefixes = listOf(
        "-Xmx", "-Xms", "-Xint", "-d32", "-d64",
        "-Djava.home=", "-Djava.class.path=", "-Djava.library.path=",
        "-Dorg.lwjgl.", "-Djava.io.tmpdir=", "-Djna.",
        "-Duser.home=", "-Dos.name=", "-Dos.version=",
        "-Duser.language=", "-Duser.country=", "-Duser.timezone=",
        "-Dglfwstub.", "-XX:ActiveProcessorCount",
        "-Dext.net.resolvPath=", "-Dlog4j2.formatMsgNoLookups=",
        "-Dnet.minecraft.clientmodname=", "-Dfml.earlyprogresswindow=",
        "-Dloader.disable_forked_guis=", "-Djdk.lang.Process.launchMechanism="
    )

    fun prepare(
        activity: Activity,
        cfg: Config,
        surfaceWidth: Int,
        surfaceHeight: Int
    ): Prepared {
        val app = activity.applicationContext
        val nativeLib = app.applicationInfo.nativeLibraryDir
        val jreHome = cfg.jreHome
        val jreLib = File(jreHome, "lib")
        val jreServer = File(jreLib, "server")
        val cache = app.cacheDir
        val logFile = File(cfg.gameDir, "logs/minecraft-${System.currentTimeMillis()}.log")
        logFile.parentFile?.mkdirs()

        val resolv = File(app.filesDir, "resolv.conf")
        if (!resolv.exists()) {
            val asset = runCatching {
                app.assets.open("resolv.conf").bufferedReader().use { it.readText() }
            }.getOrDefault("nameserver 8.8.8.8\nnameserver 8.8.4.4\n")
            resolv.writeText(asset)
        }

        val ld = listOf(
            nativeLib,
            jreServer.absolutePath,
            jreLib.absolutePath,
            File(jreLib, "jli").absolutePath
        ).filter { File(it).exists() || it == nativeLib }.joinToString(":")

        val cp = cfg.classpath.joinToString(File.pathSeparator)
        val w = if (surfaceWidth > 0) surfaceWidth else 1280
        val h = if (surfaceHeight > 0) surfaceHeight else 720
        val mem = cfg.settings.memoryMb.coerceIn(512, 8192)

        val a = mutableListOf<String>()
        a += "java"
        a += "-Djava.home=$jreHome"
        a += "-Djava.class.path=$cp"
        a += "-Djava.library.path=$nativeLib"
        a += "-Dorg.lwjgl.librarypath=$nativeLib"
        a += "-Dorg.lwjgl.opengl.libname=libgl4es_114.so"
        a += "-Dorg.lwjgl.freetype.libname=$nativeLib/libfreetype.so"
        a += "-Dorg.lwjgl.vulkan.libname=libvulkan.so"
        a += "-Djava.io.tmpdir=${cache.absolutePath}"
        a += "-Djna.boot.library.path=$nativeLib"
        a += "-Duser.home=${cfg.gameDir.absolutePath}"
        a += "-Duser.language=en"
        a += "-Duser.country=US"
        a += "-Dos.name=Linux"
        a += "-Dos.version=Android-${Build.VERSION.RELEASE}"
        a += "-Duser.timezone=${TimeZone.getDefault().id}"
        a += "-Dext.net.resolvPath=${resolv.absolutePath}"
        a += "-Dlog4j2.formatMsgNoLookups=true"
        a += "-Dnet.minecraft.clientmodname=MineBox"
        a += "-Dfml.earlyprogresswindow=false"
        a += "-Dloader.disable_forked_guis=true"
        a += "-Djdk.lang.Process.launchMechanism=FORK"
        a += "-Dglfwstub.windowWidth=$w"
        a += "-Dglfwstub.windowHeight=$h"
        a += "-Dglfwstub.initEgl=false"
        a += "-Xms${mem}M"
        a += "-Xmx${mem}M"
        a += "-XX:ActiveProcessorCount=${Runtime.getRuntime().availableProcessors()}"
        a += filterJvmArgs(cfg.jvmArgs)
        a += "-cp"
        a += cp
        a += cfg.mainClass
        a += cfg.gameArgs

        return Prepared(a, ld, logFile, resolv, nativeLib)
    }

    private fun filterJvmArgs(args: List<String>): List<String> {
        val out = mutableListOf<String>()
        var i = 0
        while (i < args.size) {
            val arg = args[i]
            if (arg == "-cp" || arg == "-classpath") {
                i += 2
                continue
            }
            if (skipPrefixes.any { arg.startsWith(it) }) {
                i++
                continue
            }
            out += arg
            i++
        }
        return out
    }

    fun launch(
        activity: Activity,
        cfg: Config,
        prepared: Prepared,
        surface: Surface,
        onLog: (String) -> Unit,
        onExit: (Int) -> Unit
    ): Thread = Thread({
        try {
            val app = activity.applicationContext
            val envs = mapOf(
                "HOME" to cfg.gameDir.absolutePath,
                "TMPDIR" to app.cacheDir.absolutePath,
                "PATH" to "${cfg.jreHome.absolutePath}/bin:${System.getenv("PATH") ?: "/system/bin"}",
                "LD_LIBRARY_PATH" to prepared.ldLibraryPath,
                "LIBGL_ES" to "3",
                "LIBGL_MIPMAP" to "3",
                "LIBGL_NOERROR" to "1",
                "LIBGL_NOINTOVLHACK" to "1",
                "LIBGL_NORMALIZE" to "1",
                "MESA_GLSL_CACHE_DIR" to app.cacheDir.absolutePath,
                "FORCE_VSYNC" to "false",
                "POJAV_RENDERER" to "opengles3"
            )
            envs.forEach { (k, v) -> runCatching { Os.setenv(k, v, true) } }

            runCatching { Logger.begin(prepared.logFile.absolutePath) }
            onLog("LD_LIBRARY_PATH=${prepared.ldLibraryPath}")

            JREUtils.setLdLibraryPath(prepared.ldLibraryPath)
            JREUtils.chdir(cfg.gameDir.absolutePath)
            runCatching { JREUtils.setupExitMethod(app) }
            runCatching { JREUtils.initializeGameExitHook() }
            JREUtils.setupBridgeWindow(surface)

            val jreLib = File(cfg.jreHome, "lib")
            val server = File(jreLib, "server/libjvm.so")
            listOf(
                File(jreLib, "jli/libjli.so"),
                if (server.exists()) server else File(jreLib, "client/libjvm.so"),
                File(jreLib, "libjava.so"),
                File(jreLib, "libnet.so"),
                File(jreLib, "libnio.so"),
                File(jreLib, "libverify.so")
            ).forEach { lib ->
                if (lib.exists()) {
                    val ok = runCatching { JREUtils.dlopen(lib.absolutePath) }.getOrDefault(false)
                    onLog("dlopen ${lib.name}: $ok")
                }
            }

            onLog("启动 JVM …")
            val code = VMLauncher.launchJVM(prepared.argv.toTypedArray())
            onLog("JVM 退出: $code")
            onExit(code)
        } catch (t: Throwable) {
            onLog("启动异常: ${t.javaClass.simpleName}: ${t.message}")
            onExit(-1)
        }
    }, "minebox-jvm")
}
