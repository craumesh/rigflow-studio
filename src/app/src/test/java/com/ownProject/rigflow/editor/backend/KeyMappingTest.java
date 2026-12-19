package com.ownProject.rigflow.editor.backend;

import com.badlogic.gdx.Input.Keys;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestRunner;
import org.lwjgl.glfw.GLFW;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * GLFW key -> LWJGL 2 key code (LwjglKeyMapper) -> libGDX 1.14 key code (LwjglInput).
 * <ul>
 * <li>On Windows the mapper calls user32 MapVirtualKeyW. It is __stdcall; LWJGL's JNI.invoke* is cdecl on 32-bit
 * Windows and crashed the JVM on the first key press (32-bit Windows is no longer supported).</li>
 * <li>libGDX 1.14 renumbered ESCAPE, END, INSERT and F1..F12.</li>
 * </ul>
 */
public class KeyMappingTest {
    // LWJGL 2 key codes
    private static final int KEY_ESCAPE = 1, KEY_A = 30, KEY_F1 = 59, KEY_F10 = 68, KEY_F11 = 87, KEY_F12 = 88,
            KEY_HOME = 199, KEY_END = 207, KEY_INSERT = 210, KEY_RIGHT = 205, KEY_NUMPAD7 = 71;

    private static void windowsOnly() {
        if (!System.getProperty("os.name").contains("Windows")) throw new TestRunner.SkipException("needs user32");
    }

    @Test
    public void scancodesMapThroughUser32() {
        windowsOnly();
        // Scan codes of a US layout; the mapper ignores the GLFW key when the scan code maps.
        assertEquals("Escape", KEY_ESCAPE, LwjglKeyMapper.toLwjgl2(GLFW.GLFW_KEY_UNKNOWN, 0x01, 0));
        assertEquals("A", KEY_A, LwjglKeyMapper.toLwjgl2(GLFW.GLFW_KEY_UNKNOWN, 0x1E, 0));
        assertEquals("F1", KEY_F1, LwjglKeyMapper.toLwjgl2(GLFW.GLFW_KEY_UNKNOWN, 0x3B, 0));
        assertEquals("Right arrow (extended scan code)", KEY_RIGHT, LwjglKeyMapper.toLwjgl2(GLFW.GLFW_KEY_UNKNOWN, 0x14D, 0));
        assertEquals("Numpad 7 with NumLock", KEY_NUMPAD7, LwjglKeyMapper.toLwjgl2(GLFW.GLFW_KEY_UNKNOWN, 0x47, GLFW.GLFW_MOD_NUM_LOCK));
        for (int i = 0; i < 10000; i++) LwjglKeyMapper.toLwjgl2(GLFW.GLFW_KEY_UNKNOWN, 0x1E, 0); // a stack mismatch would crash here
    }

    @Test
    public void glfwKeysWithoutScancode() {
        assertEquals("Escape", KEY_ESCAPE, LwjglKeyMapper.toLwjgl2(GLFW.GLFW_KEY_ESCAPE, 0, 0));
        assertEquals("F12", KEY_F12, LwjglKeyMapper.toLwjgl2(GLFW.GLFW_KEY_F12, 0, 0));
        assertEquals("Insert", KEY_INSERT, LwjglKeyMapper.toLwjgl2(GLFW.GLFW_KEY_INSERT, 0, 0));
    }

    @Test
    public void renumberedLibgdxKeys() {
        assertEquals("ESCAPE", Keys.ESCAPE, LwjglInput.getGdxKeyCode(KEY_ESCAPE));
        assertEquals("ESCAPE is 111 in 1.14", 111, Keys.ESCAPE);
        assertEquals("END", Keys.END, LwjglInput.getGdxKeyCode(KEY_END));
        assertEquals("INSERT", Keys.INSERT, LwjglInput.getGdxKeyCode(KEY_INSERT));
        assertEquals("HOME", Keys.HOME, LwjglInput.getGdxKeyCode(KEY_HOME));
        assertEquals("F1", Keys.F1, LwjglInput.getGdxKeyCode(KEY_F1));
        assertEquals("F10", Keys.F10, LwjglInput.getGdxKeyCode(KEY_F10));
        assertEquals("F11", Keys.F11, LwjglInput.getGdxKeyCode(KEY_F11));
        assertEquals("F12", Keys.F12, LwjglInput.getGdxKeyCode(KEY_F12));
    }

    @Test
    public void everyMappedKeyIsAKnownLibgdxKey() {
        for (int lwjgl = 1; lwjgl < 256; lwjgl++) {
            int gdx = LwjglInput.getGdxKeyCode(lwjgl);
            if (gdx == Keys.UNKNOWN) continue;
            assertNotNull("LWJGL key " + lwjgl + " maps to libGDX code " + gdx + ", which 1.14 does not define", Keys.toString(gdx));
        }
    }
}
