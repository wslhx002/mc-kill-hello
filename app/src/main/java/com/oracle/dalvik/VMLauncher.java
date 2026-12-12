package com.oracle.dalvik;

/** In-process JVM launcher provided by libpojavexec.so. */
public final class VMLauncher {
    private VMLauncher() {}

    /** Blocking call: creates the JVM in this process and runs the main class. */
    public static native int launchJVM(String[] args);
}
