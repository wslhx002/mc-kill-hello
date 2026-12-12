package net.kdt.pojavlaunch.utils;

import android.content.Context;

/** JNI surface/VM helpers implemented by libpojavexec.so + libpojavexec_awt.so. */
public class JREUtils {
    static {
        System.loadLibrary("exithook");
        System.loadLibrary("pojavexec");
        System.loadLibrary("pojavexec_awt");
    }

    public static native int chdir(String path);

    public static native boolean dlopen(String libPath);

    public static native void setLdLibraryPath(String ldLibraryPath);

    /** Hands the Android Surface to the GL bridge (EGL). */
    public static native void setupBridgeWindow(Object surface);

    public static native void releaseBridgeWindow();

    public static native void initializeGameExitHook();

    public static native void setupExitMethod(Context context);

    // Obtain AWT screen pixels to render on Android SurfaceView
    public static native int[] renderAWTScreenFrame();
}
