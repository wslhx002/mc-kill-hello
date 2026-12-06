// SPDX-License-Identifier: MIT
// MineBox runtime bridge: launches an OpenJDK JVM in-process via libjli's JLI_Launch.
// This is a clean-room implementation using the public OpenJDK launcher symbol
// (covered by the OpenJDK Classpath exception). It does NOT link or bundle any
// PojavLauncher (GPL-3.0) code.
#include <jni.h>
#include <dlfcn.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <fcntl.h>
#include <unistd.h>
#include <errno.h>
#include <android/log.h>

#define TAG "MineBoxRt"

typedef int (*JLI_Launch_t)(int, char **,
                            int, const char **,
                            int, const char **,
                            const char *, const char *,
                            const char *, const char *,
                            int, int, int, int);

static void set_ld_library_path(const char *path) {
    // Android's linker ignores plain setenv("LD_LIBRARY_PATH"); the hidden
    // android_update_LD_LIBRARY_PATH must be called for the change to take
    // effect for subsequent dlopen calls (libjli.so, libjvm.so, ...).
    void *libdl = dlopen("libdl.so", RTLD_NOW | RTLD_GLOBAL);
    if (!libdl) libdl = dlopen(NULL, RTLD_NOW | RTLD_GLOBAL);
    if (!libdl) {
        __android_log_print(ANDROID_LOG_ERROR, TAG, "dlopen libdl failed: %s", dlerror());
        return;
    }
    void (*fn)(const char *) =
        (void (*)(const char *))dlsym(libdl, "__loader_android_update_LD_LIBRARY_PATH");
    if (!fn) fn = (void (*)(const char *))dlsym(libdl, "android_update_LD_LIBRARY_PATH");
    if (fn) {
        fn(path);
        __android_log_print(ANDROID_LOG_INFO, TAG, "LD_LIBRARY_PATH applied");
    } else {
        __android_log_print(ANDROID_LOG_WARN, TAG, "android_update_LD_LIBRARY_PATH not found");
    }
}

JNIEXPORT jint JNICALL
Java_com_minebox_launcher_data_runtime_MineBoxRt_launch(JNIEnv *env, jclass cls,
        jobjectArray args, jstring ldPath, jobjectArray envArray, jstring logFile) {
    (void)cls;

    // 1. Apply environment variables (JAVA_HOME, HOME, TMPDIR, ...).
    jsize envc = (*env)->GetArrayLength(env, envArray);
    for (jsize i = 0; i < envc; i++) {
        jstring s = (jstring)(*env)->GetObjectArrayElement(env, envArray, i);
        const char *c = (*env)->GetStringUTFChars(env, s, NULL);
        // putenv() does not copy the string; strdup so it outlives this frame.
        putenv(strdup(c));
        (*env)->ReleaseStringUTFChars(env, s, c);
        (*env)->DeleteLocalRef(env, s);
    }

    // 2. Make the linker search the JRE lib dirs before dlopen("libjli.so").
    const char *ld = (*env)->GetStringUTFChars(env, ldPath, NULL);
    set_ld_library_path(ld);
    (*env)->ReleaseStringUTFChars(env, ldPath, ld);

    // 3. Redirect process stdout/stderr to the game log file so the user can
    //    read Minecraft's output (android.util.Log is unaffected).
    const char *logp = (*env)->GetStringUTFChars(env, logFile, NULL);
    int logfd = open(logp, O_WRONLY | O_CREAT | O_APPEND, 0644);
    if (logfd > 0) {
        dup2(logfd, 1);
        dup2(logfd, 2);
    } else {
        __android_log_print(ANDROID_LOG_WARN, TAG, "open log %s failed: %s",
                            logp, strerror(errno));
    }
    (*env)->ReleaseStringUTFChars(env, logFile, logp);

    // 4. Build argv.
    jsize argc = (*env)->GetArrayLength(env, args);
    char **argv = (char **)calloc((size_t)argc + 1, sizeof(char *));
    for (jsize i = 0; i < argc; i++) {
        jstring s = (jstring)(*env)->GetObjectArrayElement(env, args, i);
        const char *c = (*env)->GetStringUTFChars(env, s, NULL);
        argv[i] = strdup(c);
        (*env)->ReleaseStringUTFChars(env, s, c);
        (*env)->DeleteLocalRef(env, s);
    }
    argv[argc] = NULL;

    // 5. Launch the JVM in-process (blocks until Minecraft exits).
    void *libjli = dlopen("libjli.so", RTLD_LAZY | RTLD_GLOBAL);
    if (!libjli) {
        __android_log_print(ANDROID_LOG_ERROR, TAG, "dlopen libjli.so failed: %s", dlerror());
        return -100;
    }
    JLI_Launch_t JLI_Launch = (JLI_Launch_t)dlsym(libjli, "JLI_Launch");
    if (!JLI_Launch) {
        __android_log_print(ANDROID_LOG_ERROR, TAG, "JLI_Launch symbol missing: %s", dlerror());
        return -101;
    }
    __android_log_print(ANDROID_LOG_INFO, TAG, "JLI_Launch argc=%d argv0=%s", argc, argv[0]);
    int res = JLI_Launch(argc, argv,
                         0, NULL, 0, NULL,
                         "1.0.0", "1.0",
                         argv[0], argv[0],
                         0, 0, 0, 0);
    __android_log_print(ANDROID_LOG_INFO, TAG, "JVM exited code=%d", res);
    return res;
}

JNIEXPORT jboolean JNICALL
Java_com_minebox_launcher_data_runtime_MineBoxRt_canLoad(JNIEnv *env, jclass cls,
        jstring soPath) {
    (void)cls;
    const char *p = (*env)->GetStringUTFChars(env, soPath, NULL);
    void *h = dlopen(p, RTLD_LAZY | RTLD_GLOBAL);
    (*env)->ReleaseStringUTFChars(env, soPath, p);
    return h ? JNI_TRUE : JNI_FALSE;
}
