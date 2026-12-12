package org.lwjgl.glfw;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.view.Choreographer;

import androidx.annotation.Keep;

import dalvik.annotation.optimization.CriticalNative;

/**
 * GLFW event bridge required by Pojav's patched liblwjgl.so. The native library registers
 * its input functions against this exact class (names, signatures and static fields must match).
 */
public class CallbackBridge {
    public static final Choreographer sChoreographer = Choreographer.getInstance();

    public static final int CLIPBOARD_COPY = 2000;
    public static final int CLIPBOARD_PASTE = 2001;
    public static final int CLIPBOARD_OPEN = 2002;

    public static volatile int windowWidth, windowHeight;
    public static volatile int physicalWidth, physicalHeight;
    public static float mouseX, mouseY;
    public static volatile boolean holdingAlt, holdingCapslock, holdingCtrl,
            holdingNumlock, holdingShift;

    private static boolean isGrabbing = false;
    private static ClipboardManager sClipboard;

    public static void setClipboardManager(Context context) {
        if (context != null && sClipboard == null) {
            sClipboard = (ClipboardManager) context.getApplicationContext()
                    .getSystemService(Context.CLIPBOARD_SERVICE);
        }
    }

    public static void putMouseEventWithCoords(int button, float x, float y) {
        putMouseEventWithCoords(button, true, x, y);
        sChoreographer.postFrameCallbackDelayed(
                l -> putMouseEventWithCoords(button, false, x, y), 33);
    }

    public static void putMouseEventWithCoords(int button, boolean isDown, float x, float y) {
        sendCursorPos(x, y);
        sendMouseKeycode(button, getCurrentMods(), isDown);
    }

    public static void sendCursorPos(float x, float y) {
        mouseX = x;
        mouseY = y;
        nativeSendCursorPos(mouseX, mouseY);
    }

    public static void sendKeycode(int keycode, char keychar, int scancode, int modifiers, boolean isDown) {
        if (keycode != 0) nativeSendKey(keycode, scancode, isDown ? 1 : 0, modifiers);
        if (isDown && keychar != '\u0000') {
            nativeSendCharMods(keychar, modifiers);
            nativeSendChar(keychar);
        }
    }

    public static void sendChar(char keychar, int modifiers) {
        nativeSendCharMods(keychar, modifiers);
        nativeSendChar(keychar);
    }

    public static void sendKeyPress(int keyCode) {
        sendKeyPress(keyCode, getCurrentMods(), true);
        sendKeyPress(keyCode, getCurrentMods(), false);
    }

    public static void sendKeyPress(int keyCode, int modifiers, boolean status) {
        sendKeyPress(keyCode, '\u0000', 0, modifiers, status);
    }

    public static void sendKeyPress(int keyCode, char keyChar, int scancode, int modifiers, boolean status) {
        sendKeycode(keyCode, keyChar, scancode, modifiers, status);
    }

    public static void sendMouseButton(int button, boolean status) {
        sendMouseKeycode(button, getCurrentMods(), status);
    }

    public static void sendMouseKeycode(int button, int modifiers, boolean isDown) {
        nativeSendMouseButton(button, isDown ? 1 : 0, modifiers);
    }

    public static void sendMouseKeycode(int keycode) {
        sendMouseKeycode(keycode, getCurrentMods(), true);
        sendMouseKeycode(keycode, getCurrentMods(), false);
    }

    public static void sendScroll(double xoffset, double yoffset) {
        nativeSendScroll(xoffset, yoffset);
    }

    public static void sendUpdateWindowSize(int w, int h) {
        windowWidth = w;
        windowHeight = h;
        nativeSendScreenSize(w, h);
    }

    public static boolean isGrabbing() {
        return isGrabbing;
    }

    public static int getCurrentMods() {
        int currMods = 0;
        if (holdingAlt) currMods |= 4;          // GLFW_MOD_ALT
        if (holdingCapslock) currMods |= 0x10;  // GLFW_MOD_CAPS_LOCK
        if (holdingCtrl) currMods |= 2;         // GLFW_MOD_CONTROL
        if (holdingNumlock) currMods |= 0x20;   // GLFW_MOD_NUM_LOCK
        if (holdingShift) currMods |= 1;        // GLFW_MOD_SHIFT
        return currMods;
    }

    public static void setModifiers(int keyCode, boolean isDown) {
        switch (keyCode) {
            case 340: // GLFW_KEY_LEFT_SHIFT
                holdingShift = isDown;
                return;
            case 341: // GLFW_KEY_LEFT_CONTROL
                holdingCtrl = isDown;
                return;
            case 342: // GLFW_KEY_LEFT_ALT
                holdingAlt = isDown;
                return;
            case 280: // GLFW_KEY_CAPS_LOCK
                holdingCapslock = isDown;
                return;
            case 282: // GLFW_KEY_NUM_LOCK
                holdingNumlock = isDown;
                return;
            default:
        }
    }

    // Called from the JRE side
    @Keep
    public static String accessAndroidClipboard(int type, String copy) {
        if (sClipboard == null) return "";
        switch (type) {
            case CLIPBOARD_COPY:
                sClipboard.setPrimaryClip(ClipData.newPlainText("Copy", copy));
                return null;
            case CLIPBOARD_PASTE:
                ClipData clip = sClipboard.getPrimaryClip();
                if (clip != null && clip.getItemCount() > 0) {
                    CharSequence text = clip.getItemAt(0).getText();
                    return text == null ? "" : text.toString();
                }
                return "";
            default:
                return null;
        }
    }

    // Called from the JRE side
    @Keep
    private static void onGrabStateChanged(boolean grabbing) {
        isGrabbing = grabbing;
    }

    @Keep
    @CriticalNative
    public static native void nativeSetUseInputStackQueue(boolean useInputStackQueue);

    @Keep
    @CriticalNative
    private static native boolean nativeSendChar(char codepoint);

    @Keep
    @CriticalNative
    private static native boolean nativeSendCharMods(char codepoint, int mods);

    @Keep
    @CriticalNative
    private static native void nativeSendKey(int key, int scancode, int action, int mods);

    @Keep
    @CriticalNative
    private static native void nativeSendCursorPos(float x, float y);

    @Keep
    @CriticalNative
    private static native void nativeSendMouseButton(int button, int action, int mods);

    @Keep
    @CriticalNative
    private static native void nativeSendScroll(double xoffset, double yoffset);

    @Keep
    @CriticalNative
    private static native void nativeSendScreenSize(int width, int height);

    public static native void nativeSetWindowAttrib(int attrib, int value);

    static {
        System.loadLibrary("pojavexec");
    }
}
