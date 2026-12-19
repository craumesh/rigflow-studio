package com.ownProject.rigflow.editor.ui.filebrowser;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.backend.LwjglGraphics;
import java.io.File;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import org.lwjgl.PointerBuffer;
import org.lwjgl.glfw.GLFWNativeWin32;
import org.lwjgl.system.JNI;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.windows.User32;
import org.lwjgl.system.windows.WindowsLibrary;
import org.lwjgl.util.nfd.NFDFilterItem;
import org.lwjgl.util.nfd.NFDOpenDialogArgs;
import org.lwjgl.util.nfd.NFDPickFolderArgs;
import org.lwjgl.util.nfd.NFDSaveDialogArgs;
import org.lwjgl.util.nfd.NFDWindowHandle;
import org.lwjgl.util.nfd.NativeFileDialog;

/**
 * The Windows file and folder dialogs through LWJGL's nfd (nativefiledialog-extended), which is bundled with the x64
 * natives only. Used on Windows (it replaced the 32-bit-only xfiledialog.dll). The dialog is modal to the editor
 * window and blocks the calling (render) thread, like the xfiledialog one. nfd has no title parameter, so the title
 * the editor asks for is set on the dialog window right after it appears (DialogTitler). When nfd fails, the
 * AWT/Swing dialogs are used for that call.
 */
public final class NfdFileDialog implements FileDialogBackend {
    private static Boolean available;
    private final List<String[]> filters = new ArrayList<>(); // {description, "ext1,ext2"}
    private String initialPath = "";
    private String title;
    private final FileDialogBackend fallback = new AwtSwingFileDialogBackend();

    /** True on Windows when nfd's native library loads. */
    public static synchronized boolean isAvailable() {
        if (available == null) {
            available = false;
            if (EditorGlobals.isWindows) {
                try {
                    if (NativeFileDialog.NFD_Init() == NativeFileDialog.NFD_OKAY) {
                        NativeFileDialog.NFD_Quit();
                        available = true;
                    } else {
                        EditorGlobals.logWarning("Native file dialog unavailable: " + NativeFileDialog.NFD_GetError());
                    }
                }
                catch (Throwable e) {
                    EditorGlobals.logError("Unable to load the native file dialog:", e);
                }
            }
        }
        return available;
    }

    @Override
    public void setTitle(String title) {
        this.title = title;
        this.fallback.setTitle(title);
    }

    @Override
    public void setFilter(String description, String[] extensions) {
        this.filters.add(new String[]{description, String.join(",", extensions)});
        this.fallback.setFilter(description, extensions);
    }

    @Override
    public void clearFilters() {
        this.filters.clear();
        this.fallback.clearFilters();
    }

    @Override
    public void setPath(String path) {
        this.initialPath = path == null ? "" : path;
        this.fallback.setPath(path);
    }

    @Override
    public FileHandle showDialog(int dialogMode, boolean directoriesOnly) {
        // The folder to start in, and for saving the suggested file name.
        File initial = new File(this.initialPath);
        String folder = null, name = null;
        if (!this.initialPath.isEmpty()) {
            if (initial.isDirectory()) {
                folder = initial.getAbsolutePath();
            } else {
                File parent = initial.getAbsoluteFile().getParentFile();
                if (parent != null && parent.isDirectory()) folder = parent.getAbsolutePath();
                name = initial.getName();
            }
        }
        if (NativeFileDialog.NFD_Init() != NativeFileDialog.NFD_OKAY) {
            EditorGlobals.logWarning("Native file dialog failed: " + NativeFileDialog.NFD_GetError());
            return this.fallback.showDialog(dialogMode, directoriesOnly);
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer out = stack.mallocPointer(1);
            ByteBuffer defaultPath = folder == null ? null : stack.UTF8(folder);
            NFDWindowHandle parent = NFDWindowHandle.calloc(stack);
            long window = Gdx.graphics instanceof LwjglGraphics ? ((LwjglGraphics)Gdx.graphics).getWindowHandle() : 0;
            if (window != 0) {
                parent.type(NativeFileDialog.NFD_WINDOW_HANDLE_TYPE_WINDOWS).handle(GLFWNativeWin32.glfwGetWin32Window(window));
            }
            NFDFilterItem.Buffer filterList = null;
            if (!directoriesOnly && !this.filters.isEmpty()) {
                filterList = NFDFilterItem.malloc(this.filters.size(), stack);
                for (int i = 0; i < this.filters.size(); i++) {
                    filterList.get(i).name(stack.UTF8(this.filters.get(i)[0])).spec(stack.UTF8(this.filters.get(i)[1]));
                }
            }
            DialogTitler titler = null;
            if (this.title != null && !this.title.isEmpty() && parent.handle() != 0) {
                titler = new DialogTitler(parent.handle(), this.title);
                titler.start();
            }
            int result;
            try {
            if (directoriesOnly) {
                result = NativeFileDialog.NFD_PickFolder_With(out, NFDPickFolderArgs.calloc(stack).defaultPath(defaultPath).parentWindow(parent));
            } else if (dialogMode == 1) {
                result = NativeFileDialog.NFD_SaveDialog_With(out, NFDSaveDialogArgs.calloc(stack).filterList(filterList).defaultPath(defaultPath)
                    .defaultName(name == null ? null : stack.UTF8(name)).parentWindow(parent));
            } else {
                result = NativeFileDialog.NFD_OpenDialog_With(out, NFDOpenDialogArgs.calloc(stack).filterList(filterList).defaultPath(defaultPath)
                    .parentWindow(parent));
            }
            }
            finally {
                if (titler != null) titler.finish();
            }
            if (result == NativeFileDialog.NFD_OKAY) {
                long path = out.get(0);
                try {
                    return new FileHandle(MemoryUtil.memUTF8(path));
                }
                finally {
                    NativeFileDialog.NFD_FreePath(path);
                }
            }
            if (result == NativeFileDialog.NFD_CANCEL) {
                return null;
            }
            EditorGlobals.logWarning("Native file dialog failed: " + NativeFileDialog.NFD_GetError());
        }
        finally {
            NativeFileDialog.NFD_Quit();
        }
        return this.fallback.showDialog(dialogMode, directoriesOnly);
    }

    /**
     * Sets the title of the dialog nfd is about to show: waits (up to 5 s) for a visible standard dialog window (class
     * #32770) owned by the editor window, then sets its text. Runs on its own thread because the dialog call blocks.
     */
    static final class DialogTitler extends Thread {
        private static final int GW_OWNER = 4;
        private final long owner;
        private final String title;
        private volatile boolean done;

        DialogTitler(long owner, String title) {
            super("FileDialogTitle");
            this.setDaemon(true);
            this.owner = owner;
            this.title = title;
        }

        /** Stops looking (the dialog has closed) and waits briefly so it cannot title a later dialog. */
        void finish() {
            this.done = true;
            try {
                this.join(200);
            }
            catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        @Override
        public void run() {
            try {
                WindowsLibrary user32 = new WindowsLibrary("user32");
                long findWindowEx = user32.getFunctionAddress("FindWindowExW");
                long getWindow = user32.getFunctionAddress("GetWindow");
                long setWindowText = user32.getFunctionAddress("SetWindowTextW");
                ByteBuffer dialogClass = MemoryUtil.memUTF16("#32770");
                ByteBuffer text = MemoryUtil.memUTF16(this.title);
                try {
                    for (long end = System.currentTimeMillis() + 5000; !this.done && System.currentTimeMillis() < end; Thread.sleep(15)) {
                        long window = 0;
                        while ((window = JNI.callPPPPP(0L, window, MemoryUtil.memAddress(dialogClass), 0L, findWindowEx)) != 0) {
                            if (JNI.callPP(window, GW_OWNER, getWindow) == this.owner
                                && User32.IsWindowVisible(window)) {
                                JNI.callPPI(window, MemoryUtil.memAddress(text), setWindowText);
                                return;
                            }
                        }
                    }
                }
                finally {
                    MemoryUtil.memFree(dialogClass);
                    MemoryUtil.memFree(text);
                    user32.free();
                }
            }
            catch (Throwable e) {
                EditorGlobals.logDebug("Could not set the file dialog title: " + e);
            }
        }
    }
}
