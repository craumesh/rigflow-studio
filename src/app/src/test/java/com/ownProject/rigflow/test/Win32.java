package com.ownProject.rigflow.test;

import org.lwjgl.system.JNI;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.windows.WindowsLibrary;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The few user32 calls the GUI tests need to drive a native Windows dialog of the editor's own process (the common
 * file dialog), the way an accessibility tool would: find the window, set an edit control's text, press a button.
 * <p>
 * Calls go through LWJGL's {@link JNI} with function pointers, like the editor's key mapper ({@code JNI.call*} is
 * stdcall on 32-bit Windows, which is what user32 uses), and {@code SendMessageTimeoutW} uses Java 25 FFM.
 */
public final class Win32 {
    private static final int WM_SETTEXT = 0x000C, WM_GETTEXT = 0x000D, WM_GETTEXTLENGTH = 0x000E, WM_COMMAND = 0x0111,
            WM_CHAR = 0x0102, BM_CLICK = 0x00F5;
    private static final int SMTO_BLOCK = 0x0001, SMTO_ABORTIFHUNG = 0x0002;
    private static final int SEND_TIMEOUT_MS = 5000;
    public static final int IDOK = 1, IDCANCEL = 2;
    /** The common file dialog's file name box (cmb13). */
    public static final int FILE_NAME_COMBO = 0x047C;

    private static long findWindowEx, getWindowThreadProcessId, isWindowVisible, isWindowEnabled, getDlgItem,
            postMessage, getClassName, getWindowText, currentProcessId;
    private static MethodHandle sendMessageTimeout;

    private Win32() {
    }

    private static synchronized void init() {
        if (findWindowEx != 0) return;
        WindowsLibrary user32 = new WindowsLibrary("user32");
        findWindowEx = user32.getFunctionAddress("FindWindowExW");
        getWindowThreadProcessId = user32.getFunctionAddress("GetWindowThreadProcessId");
        isWindowVisible = user32.getFunctionAddress("IsWindowVisible");
        isWindowEnabled = user32.getFunctionAddress("IsWindowEnabled");
        getDlgItem = user32.getFunctionAddress("GetDlgItem");
        long smtAddr = user32.getFunctionAddress("SendMessageTimeoutW");
        sendMessageTimeout = Linker.nativeLinker().downcallHandle(
                MemorySegment.ofAddress(smtAddr),
                FunctionDescriptor.of(
                        ValueLayout.JAVA_LONG,
                        ValueLayout.JAVA_LONG,
                        ValueLayout.JAVA_INT,
                        ValueLayout.JAVA_LONG,
                        ValueLayout.JAVA_LONG,
                        ValueLayout.JAVA_INT,
                        ValueLayout.JAVA_INT,
                        ValueLayout.ADDRESS));
        postMessage = user32.getFunctionAddress("PostMessageW");
        getClassName = user32.getFunctionAddress("GetClassNameW");
        getWindowText = user32.getFunctionAddress("GetWindowTextW");
        currentProcessId = JNI.callI(new WindowsLibrary("kernel32").getFunctionAddress("GetCurrentProcessId"));
    }

    private static long sendMessageTimeout(long hwnd, int msg, long wParam, long lParam) {
        init();
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment resultSeg = arena.allocate(ValueLayout.JAVA_LONG);
            long ok = (long)sendMessageTimeout.invokeExact(
                    hwnd, msg, wParam, lParam, SMTO_BLOCK | SMTO_ABORTIFHUNG, SEND_TIMEOUT_MS, resultSeg);
            if (ok == 0L) {
                throw new AssertionError("SendMessageTimeoutW(msg=0x" + Integer.toHexString(msg)
                        + ") timed out or failed within " + SEND_TIMEOUT_MS + " ms\n" + GuiApp.renderThreadReport());
            }
            return resultSeg.get(ValueLayout.JAVA_LONG, 0);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }
    }

    private static long findWindowEx(long parent, long after, String className) {
        ByteBuffer cls = className == null ? null : MemoryUtil.memUTF16(className, true);
        try {
            return JNI.callPPPPP(parent, after, cls == null ? 0L : MemoryUtil.memAddress(cls), 0L, findWindowEx);
        } finally {
            if (cls != null) MemoryUtil.memFree(cls);
        }
    }

    private static boolean ownProcess(long hwnd) {
        ByteBuffer pid = MemoryUtil.memCalloc(4);
        try {
            JNI.callPPI(hwnd, MemoryUtil.memAddress(pid), getWindowThreadProcessId);
            return pid.getInt(0) == (int)currentProcessId;
        } finally {
            MemoryUtil.memFree(pid);
        }
    }

    /** Visible top-level dialogs ({@code #32770}) of this process. */
    public static List<Long> ownDialogs() {
        init();
        List<Long> out = new ArrayList<>();
        for (long w = findWindowEx(0, 0, "#32770"); w != 0; w = findWindowEx(0, w, "#32770"))
            if (JNI.callPI(w, isWindowVisible) != 0 && ownProcess(w)) out.add(w);
        return out;
    }

    /** Waits (polling, without touching the editor's threads) for a visible dialog of this process. */
    public static long waitForOwnDialog(long timeoutMillis) {
        long end = System.currentTimeMillis() + timeoutMillis;
        while (true) {
            List<Long> dialogs = ownDialogs();
            if (!dialogs.isEmpty()) return dialogs.get(0);
            if (System.currentTimeMillis() > end) {
                throw new AssertionError("no native dialog appeared within " + timeoutMillis + " ms\n" + describeOwnTopWindows()
                        + "\n" + GuiApp.renderThreadReport() + fileDialogThreadReport());
            }
            sleep(100);
        }
    }

    private static String fileDialogThreadReport() {
        StringBuilder out = new StringBuilder();
        for (Map.Entry<Thread, StackTraceElement[]> e : Thread.getAllStackTraces().entrySet()) {
            Thread t = e.getKey();
            if (!"FileDialog".equals(t.getName()) || !t.isAlive()) continue;
            out.append("\nthread \"").append(t.getName()).append("\" (").append(t.getState()).append("):");
            for (StackTraceElement frame : e.getValue()) out.append("\n    at ").append(frame);
        }
        return out.toString();
    }

    /** Every top-level window of this process, visible or not, with its class and title (what a failed wait saw). */
    public static String describeOwnTopWindows() {
        init();
        StringBuilder out = new StringBuilder("top-level windows of this process:");
        int count = 0;
        for (long w = findWindowEx(0, 0, null); w != 0; w = findWindowEx(0, w, null)) {
            if (!ownProcess(w)) continue;
            count++;
            out.append("\n    ").append(className(w)).append(" \"").append(title(w)).append("\"")
                    .append(JNI.callPI(w, isWindowVisible) != 0 ? " visible" : " hidden")
                    .append(JNI.callPI(w, isWindowEnabled) != 0 ? "" : " disabled");
        }
        if (count == 0) out.append(" none");
        return out.toString();
    }

    public static void waitUntilClosed(long hwnd, long timeoutMillis) {
        long end = System.currentTimeMillis() + timeoutMillis;
        init();
        // IsWindowVisible is false once the window is gone (no enumeration, which could end early when another
        // process's dialog closes meanwhile).
        while (JNI.callPI(hwnd, isWindowVisible) != 0) {
            if (System.currentTimeMillis() > end) throw new AssertionError("the native dialog did not close within " + timeoutMillis + " ms");
            sleep(100);
        }
    }

    public static long dialogItem(long dialog, int id) {
        init();
        return JNI.callPP(dialog, id, getDlgItem);
    }

    public static String className(long hwnd) {
        init();
        ByteBuffer buf = MemoryUtil.memAlloc(512);
        try {
            int n = JNI.callPPI(hwnd, MemoryUtil.memAddress(buf), 256, getClassName);
            return MemoryUtil.memUTF16(buf, n);
        } finally {
            MemoryUtil.memFree(buf);
        }
    }

    public static String title(long hwnd) {
        init();
        ByteBuffer buf = MemoryUtil.memAlloc(1024);
        try {
            int n = JNI.callPPI(hwnd, MemoryUtil.memAddress(buf), 512, getWindowText);
            return MemoryUtil.memUTF16(buf, n);
        } finally {
            MemoryUtil.memFree(buf);
        }
    }

    /** The first descendant window of this class (depth first), or 0. */
    public static long findDescendant(long parent, String className) {
        init();
        for (long child = findWindowEx(parent, 0, null); child != 0; child = findWindowEx(parent, child, null)) {
            if (className.equals(className(child))) return child;
            long inner = findDescendant(child, className);
            if (inner != 0) return inner;
        }
        return 0;
    }

    /** The window classes under this window, nested, for failure messages. */
    public static String describe(long hwnd, int depth) {
        init();
        StringBuilder out = new StringBuilder(className(hwnd));
        if (depth <= 0) return out.toString();
        String sep = "[";
        for (long child = findWindowEx(hwnd, 0, null); child != 0; child = findWindowEx(hwnd, child, null)) {
            out.append(sep).append(describe(child, depth - 1));
            sep = ", ";
        }
        if (!sep.equals("[")) out.append(']');
        return out.toString();
    }

    public static void setText(long hwnd, String text) {
        init();
        ByteBuffer buf = MemoryUtil.memUTF16(text, true);
        try {
            sendMessageTimeout(hwnd, WM_SETTEXT, 0L, MemoryUtil.memAddress(buf));
        } finally {
            MemoryUtil.memFree(buf);
        }
    }

    /**
     * Types text into an edit control as keystrokes would (one WM_CHAR per UTF-16 unit) after clearing it. Seen on
     * Windows 11: text set with {@link #setText} shows in the save dialog's file name box, but the dialog still saves
     * under its default name; typed text is taken.
     */
    public static void typeText(long edit, String text) {
        setText(edit, "");
        for (int i = 0; i < text.length(); i++) sendMessageTimeout(edit, WM_CHAR, (long)text.charAt(i), 0L);
    }

    /** All descendant windows of this class, depth first. */
    public static List<Long> findDescendants(long parent, String className) {
        init();
        List<Long> out = new ArrayList<>();
        for (long child = findWindowEx(parent, 0, null); child != 0; child = findWindowEx(parent, child, null)) {
            if (className.equals(className(child))) out.add(child);
            out.addAll(findDescendants(child, className));
        }
        return out;
    }

    /**
     * Closes every visible dialog of this process, the innermost first: each round takes an enabled dialog (a dialog
     * that owns a modal one is disabled until that one closes) and presses its Cancel button, or, for a task dialog
     * such as the save dialog's "replace?" question (its buttons have no control IDs), its last visible button ("No").
     * Each round must leave fewer dialogs open than before or it fails, so this ends.
     */
    public static void closeOwnDialogs(long timeoutMillis) {
        init();
        for (List<Long> dialogs = ownDialogs(); !dialogs.isEmpty(); ) {
            long target = 0;
            for (long w : dialogs) if (JNI.callPI(w, isWindowEnabled) != 0) target = w;
            if (target == 0) throw new AssertionError("no enabled dialog among " + dialogs.size() + " open dialogs");
            if (dialogItem(target, IDCANCEL) != 0) {
                clickButton(target, IDCANCEL);
            } else {
                List<Long> buttons = new ArrayList<>();
                for (long b : findDescendants(target, "Button")) if (JNI.callPI(b, isWindowVisible) != 0) buttons.add(b);
                if (buttons.isEmpty()) throw new AssertionError("dialog \"" + title(target) + "\" has no visible button: " + describe(target, 6));
                JNI.callPPPP(buttons.get(buttons.size() - 1), BM_CLICK, 0L, 0L, postMessage);
            }
            waitUntilClosed(target, timeoutMillis);
            List<Long> after = ownDialogs();
            if (after.size() >= dialogs.size())
                throw new AssertionError("closing \"" + title(target) + "\" left " + after.size() + " dialogs open (was " + dialogs.size() + ")");
            dialogs = after;
        }
    }

    public static String text(long hwnd) {
        init();
        int length = (int)sendMessageTimeout(hwnd, WM_GETTEXTLENGTH, 0L, 0L);
        ByteBuffer buf = MemoryUtil.memAlloc((length + 1) * 2);
        try {
            int n = (int)sendMessageTimeout(hwnd, WM_GETTEXT, (long)(length + 1), MemoryUtil.memAddress(buf));
            return MemoryUtil.memUTF16(buf, n);
        } finally {
            MemoryUtil.memFree(buf);
        }
    }

    /**
     * Presses a dialog button: posts the button's WM_COMMAND to the dialog, as a click does (BM_CLICK can be
     * ignored while the dialog is not the active window). Posted, so this never waits on the dialog's thread.
     */
    public static void clickButton(long dialog, int id) {
        long button = dialogItem(dialog, id);
        if (button == 0) throw new AssertionError("dialog has no button " + id);
        JNI.callPPPP(dialog, WM_COMMAND, (long)id /* BN_CLICKED << 16 | id */, button, postMessage);
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }
    }
}
