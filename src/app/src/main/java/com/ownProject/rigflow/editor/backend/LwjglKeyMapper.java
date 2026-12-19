package com.ownProject.rigflow.editor.backend;

import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.JNI;
import org.lwjgl.system.windows.WindowsLibrary;

/**
 * Turns GLFW key events into the key codes the editor used with LWJGL 2.
 *
 * LWJGL 2 on Windows reported the virtual-key code of each key event, which depends on the active
 * keyboard layout (the key labelled "Z" on a German keyboard reports Z, even though it sits where Y is
 * on a US keyboard). GLFW reports physical US-layout positions instead. To keep hotkeys working exactly
 * as before on every layout, the GLFW scancode is converted to the virtual-key code with
 * {@code MapVirtualKeyW} and then mapped through LWJGL 2's virtual-key table. Codes returned here are
 * LWJGL 2 {@code Keyboard.KEY_*} values; {@link LwjglInput#getGdxKeyCode(int)} maps them to editor keys.
 */
final class LwjglKeyMapper {
    /** LWJGL 2 WindowsKeycodes.mapVirtualKeyToLWJGLCode, indexed by virtual-key code. */
    private static final int[] VK_TO_LWJGL2 = new int[256];
    /** GLFW key token -> virtual-key code, used when the scancode cannot be mapped (other platforms). */
    private static final int[] GLFW_TO_VK = new int[GLFW.GLFW_KEY_LAST + 1];

    private static final boolean isWindows = System.getProperty("os.name").contains("Windows");
    private static long mapVirtualKeyW;
    private static boolean triedUser32;

    private static final int MAPVK_VSC_TO_VK_EX = 3;

    private LwjglKeyMapper() {
    }

    /** LWJGL 2 key code for a GLFW key event, or 0 (KEY_NONE) when LWJGL 2 had no code for it. */
    static int toLwjgl2(int glfwKey, int scancode, int mods) {
        int vk = 0;
        if (isWindows && scancode > 0) {
            vk = scancodeToVirtualKey(scancode);
            if (vk != 0 && (mods & GLFW.GLFW_MOD_NUM_LOCK) != 0 && (scancode & 0x100) == 0) {
                vk = numLockVirtualKey(scancode & 0xFF, vk);
            }
        }
        if (vk == 0 && glfwKey >= 0 && glfwKey < GLFW_TO_VK.length) {
            vk = GLFW_TO_VK[glfwKey];
            if (glfwKey >= GLFW.GLFW_KEY_KP_0 && glfwKey <= GLFW.GLFW_KEY_KP_DECIMAL && (mods & GLFW.GLFW_MOD_NUM_LOCK) == 0) {
                vk = numLockOffVirtualKey(glfwKey, vk);
            }
        }
        return vk > 0 && vk < VK_TO_LWJGL2.length ? VK_TO_LWJGL2[vk] : 0;
    }

    /**
     * The character Windows would have sent with WM_CHAR for keys GLFW does not report as characters
     * (GLFW drops control characters). LWJGL 2 passed these to keyTyped, and text fields rely on them.
     */
    static char controlCharacter(int lwjgl2Key, int mods) {
        boolean ctrl = (mods & GLFW.GLFW_MOD_CONTROL) != 0;
        boolean alt = (mods & GLFW.GLFW_MOD_ALT) != 0;
        switch (lwjgl2Key) {
            case 14: return '\b';                    // KEY_BACK
            case 15: return '\t';                    // KEY_TAB
            case 28: return ctrl ? '\n' : '\r';      // KEY_RETURN
            case 1: return '\u001b';             // KEY_ESCAPE
        }
        if (ctrl && !alt) {
            int vk = lwjgl2ToLetter(lwjgl2Key);
            if (vk != 0) {
                return (char)(vk - 'A' + 1);         // Ctrl+A..Z -> 1..26
            }
        }
        return '\0';
    }

    private static int lwjgl2ToLetter(int lwjgl2Key) {
        for (int vk = 'A'; vk <= 'Z'; ++vk) {
            if (VK_TO_LWJGL2[vk] == lwjgl2Key) {
                return vk;
            }
        }
        return 0;
    }

    private static int scancodeToVirtualKey(int scancode) {
        if (!triedUser32) {
            triedUser32 = true;
            try {
                mapVirtualKeyW = new WindowsLibrary("user32").getFunctionAddress("MapVirtualKeyW");
            }
            catch (Throwable ignored) {
                mapVirtualKeyW = 0;
            }
        }
        if (mapVirtualKeyW == 0) {
            return 0;
        }
        // GLFW stores the extended-key flag in bit 8; MapVirtualKeyW expects the 0xE0 prefix.
        int code = (scancode & 0x100) != 0 ? 0xE000 | (scancode & 0xFF) : scancode & 0xFF;
        // Win32 APIs are __stdcall: on 32-bit Windows LWJGL's invoke* is cdecl and corrupts the stack, call* is stdcall.
        return JNI.callI(code, MAPVK_VSC_TO_VK_EX, mapVirtualKeyW) & 0xFF;
    }

    /** With NumLock on, Windows sends VK_NUMPAD0..9 / VK_DECIMAL for these scancodes. */
    private static int numLockVirtualKey(int scan, int vk) {
        switch (scan) {
            case 0x47: return 103;
            case 0x48: return 104;
            case 0x49: return 105;
            case 0x4B: return 100;
            case 0x4C: return 101;
            case 0x4D: return 102;
            case 0x4F: return 97;
            case 0x50: return 98;
            case 0x51: return 99;
            case 0x52: return 96;
            case 0x53: return 110;
        }
        return vk;
    }

    /** Without NumLock the keypad digits act as navigation keys (fallback path only). */
    private static int numLockOffVirtualKey(int glfwKey, int vk) {
        switch (glfwKey) {
            case GLFW.GLFW_KEY_KP_7: return 36;
            case GLFW.GLFW_KEY_KP_8: return 38;
            case GLFW.GLFW_KEY_KP_9: return 33;
            case GLFW.GLFW_KEY_KP_4: return 37;
            case GLFW.GLFW_KEY_KP_5: return 12;
            case GLFW.GLFW_KEY_KP_6: return 39;
            case GLFW.GLFW_KEY_KP_1: return 35;
            case GLFW.GLFW_KEY_KP_2: return 40;
            case GLFW.GLFW_KEY_KP_3: return 34;
            case GLFW.GLFW_KEY_KP_0: return 45;
            case GLFW.GLFW_KEY_KP_DECIMAL: return 46;
        }
        return vk;
    }

    private static void vk(int virtualKey, int lwjgl2Key) {
        VK_TO_LWJGL2[virtualKey] = lwjgl2Key;
    }

    private static void glfw(int glfwKey, int virtualKey) {
        GLFW_TO_VK[glfwKey] = virtualKey;
    }

    static {
        // LWJGL 2.9.3 WindowsKeycodes.mapVirtualKeyToLWJGLCode (after left/right modifier translation).
        int[] table = {8, 14, 9, 15, 13, 28, 19, 197, 20, 58, 21, 112, 25, 148, 27, 1, 28, 121, 29, 123, 32, 57,
            33, 201, 34, 209, 35, 207, 36, 199, 37, 203, 38, 200, 39, 205, 40, 208, 44, 183, 45, 210, 46, 211,
            48, 11, 49, 2, 50, 3, 51, 4, 52, 5, 53, 6, 54, 7, 55, 8, 56, 9, 57, 10,
            65, 30, 66, 48, 67, 46, 68, 32, 69, 18, 70, 33, 71, 34, 72, 35, 73, 23, 74, 36, 75, 37, 76, 38, 77, 50,
            78, 49, 79, 24, 80, 25, 81, 16, 82, 19, 83, 31, 84, 20, 85, 22, 86, 47, 87, 17, 88, 45, 89, 21, 90, 44,
            91, 219, 92, 220, 93, 221, 95, 223, 96, 82, 97, 79, 98, 80, 99, 81, 100, 75, 101, 76, 102, 77, 103, 71,
            104, 72, 105, 73, 106, 55, 107, 78, 108, 179, 109, 74, 110, 83, 111, 181, 112, 59, 113, 60, 114, 61,
            115, 62, 116, 63, 117, 64, 118, 65, 119, 66, 120, 67, 121, 68, 122, 87, 123, 88, 124, 100, 125, 101,
            126, 102, 144, 69, 145, 70, 160, 42, 161, 54, 162, 29, 163, 157, 164, 56, 165, 184, 186, 39, 187, 13,
            188, 51, 189, 12, 190, 52, 191, 53, 192, 41, 219, 26, 220, 43, 221, 27, 222, 40, 223, 41};
        for (int i = 0; i < table.length; i += 2) {
            vk(table[i], table[i + 1]);
        }

        // GLFW key -> US-layout virtual key, for platforms without MapVirtualKeyW.
        for (int c = GLFW.GLFW_KEY_A; c <= GLFW.GLFW_KEY_Z; ++c) glfw(c, c);
        for (int c = GLFW.GLFW_KEY_0; c <= GLFW.GLFW_KEY_9; ++c) glfw(c, c);
        for (int i = 0; i < 12; ++i) glfw(GLFW.GLFW_KEY_F1 + i, 112 + i);
        for (int i = 0; i < 10; ++i) glfw(GLFW.GLFW_KEY_KP_0 + i, 96 + i);
        glfw(GLFW.GLFW_KEY_SPACE, 32);
        glfw(GLFW.GLFW_KEY_APOSTROPHE, 222);
        glfw(GLFW.GLFW_KEY_COMMA, 188);
        glfw(GLFW.GLFW_KEY_MINUS, 189);
        glfw(GLFW.GLFW_KEY_PERIOD, 190);
        glfw(GLFW.GLFW_KEY_SLASH, 191);
        glfw(GLFW.GLFW_KEY_SEMICOLON, 186);
        glfw(GLFW.GLFW_KEY_EQUAL, 187);
        glfw(GLFW.GLFW_KEY_LEFT_BRACKET, 219);
        glfw(GLFW.GLFW_KEY_BACKSLASH, 220);
        glfw(GLFW.GLFW_KEY_RIGHT_BRACKET, 221);
        glfw(GLFW.GLFW_KEY_GRAVE_ACCENT, 192);
        glfw(GLFW.GLFW_KEY_ESCAPE, 27);
        glfw(GLFW.GLFW_KEY_ENTER, 13);
        glfw(GLFW.GLFW_KEY_KP_ENTER, 13);
        glfw(GLFW.GLFW_KEY_TAB, 9);
        glfw(GLFW.GLFW_KEY_BACKSPACE, 8);
        glfw(GLFW.GLFW_KEY_INSERT, 45);
        glfw(GLFW.GLFW_KEY_DELETE, 46);
        glfw(GLFW.GLFW_KEY_RIGHT, 39);
        glfw(GLFW.GLFW_KEY_LEFT, 37);
        glfw(GLFW.GLFW_KEY_DOWN, 40);
        glfw(GLFW.GLFW_KEY_UP, 38);
        glfw(GLFW.GLFW_KEY_PAGE_UP, 33);
        glfw(GLFW.GLFW_KEY_PAGE_DOWN, 34);
        glfw(GLFW.GLFW_KEY_HOME, 36);
        glfw(GLFW.GLFW_KEY_END, 35);
        glfw(GLFW.GLFW_KEY_CAPS_LOCK, 20);
        glfw(GLFW.GLFW_KEY_SCROLL_LOCK, 145);
        glfw(GLFW.GLFW_KEY_NUM_LOCK, 144);
        glfw(GLFW.GLFW_KEY_PRINT_SCREEN, 44);
        glfw(GLFW.GLFW_KEY_PAUSE, 19);
        glfw(GLFW.GLFW_KEY_KP_DECIMAL, 110);
        glfw(GLFW.GLFW_KEY_KP_DIVIDE, 111);
        glfw(GLFW.GLFW_KEY_KP_MULTIPLY, 106);
        glfw(GLFW.GLFW_KEY_KP_SUBTRACT, 109);
        glfw(GLFW.GLFW_KEY_KP_ADD, 107);
        glfw(GLFW.GLFW_KEY_LEFT_SHIFT, 160);
        glfw(GLFW.GLFW_KEY_RIGHT_SHIFT, 161);
        glfw(GLFW.GLFW_KEY_LEFT_CONTROL, 162);
        glfw(GLFW.GLFW_KEY_RIGHT_CONTROL, 163);
        glfw(GLFW.GLFW_KEY_LEFT_ALT, 164);
        glfw(GLFW.GLFW_KEY_RIGHT_ALT, 165);
        glfw(GLFW.GLFW_KEY_LEFT_SUPER, 91);
        glfw(GLFW.GLFW_KEY_RIGHT_SUPER, 92);
        glfw(GLFW.GLFW_KEY_MENU, 93);
    }
}
