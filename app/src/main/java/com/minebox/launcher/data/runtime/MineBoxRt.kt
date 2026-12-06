package com.minebox.launcher.data.runtime

import android.util.Log

/**
 * JNI bridge to launch an OpenJDK JVM in-process via libjli's JLI_Launch.
 *
 * The native implementation (mineboxrt.c, MIT) sets LD_LIBRARY_PATH through
 * Android's hidden linker API, redirects stdout/stderr to a log file, then
 * dlopen's libjli.so from the installed runtime and calls JLI_Launch.
 *
 * This does NOT use any PojavLauncher code. Minecraft will start and run until
 * it tries to create an OpenGL window; without an Android GL bridge (Pojav's
 * GPL libpojavexec.so or a clean-room reimplementation) it cannot render.
 */
object MineBoxRt {
    private const val TAG = "MineBoxRt"

    @Volatile private var loadAttempted = false
    @Volatile private var isAvailable = false

    fun ensureLoaded(): Boolean {
        if (loadAttempted) return isAvailable
        loadAttempted = true
        isAvailable = try {
            System.loadLibrary("mineboxrt")
            true
        } catch (t: Throwable) {
            Log.e(TAG, "failed to load libmineboxrt.so", t)
            false
        }
        return isAvailable
    }

    /**
     * Launch a JVM in-process. Blocks until the JVM exits.
     *
     * @param args        full argv (argv[0] should be "java", followed by JVM
     *                    args, main class, then program args).
     * @param ldLibraryPath colon-separated search path applied via
     *                    android_update_LD_LIBRARY_PATH before dlopen(libjli).
     * @param env         "KEY=VALUE" entries applied with putenv().
     * @param logFile     absolute path; process stdout/stderr are appended here.
     * @return JVM exit code, or a negative value on bridge failure.
     */
    external fun launch(
        args: Array<String>,
        ldLibraryPath: String,
        env: Array<String>,
        logFile: String
    ): Int

    /** Probe whether a shared object can be dlopen'd from a given path. */
    external fun canLoad(soPath: String): Boolean
}
