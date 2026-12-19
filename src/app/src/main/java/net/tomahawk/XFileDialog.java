package net.tomahawk;

import com.badlogic.gdx.files.FileHandle;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.filebrowser.AwtFileDialogBackend;
import com.ownProject.rigflow.editor.ui.filebrowser.AwtSwingFileDialogBackend;
import com.ownProject.rigflow.editor.ui.filebrowser.FileChosenCallback;
import com.ownProject.rigflow.editor.ui.filebrowser.FileDialogBackend;
import com.ownProject.rigflow.editor.ui.filebrowser.NfdFileDialog;
import com.ownProject.rigflow.editor.ui.filebrowser.XFileDialogTask;
import java.awt.EventQueue;
import java.io.File;

/**
 * The editor's operating system file dialog. The class name is historical: an earlier version of this editor used the
 * 32-bit-only xfiledialog.dll here. Backends: on Windows the native dialogs through LWJGL nfd (x64 natives), on macOS
 * AwtFileDialogBackend, otherwise (or when nfd cannot load) the AWT file dialog and the Swing folder chooser.
 */
public class XFileDialog {
    public FileDialogBackend backend;

    public XFileDialog() {
        this.backend = EditorGlobals.isWindows && NfdFileDialog.isAvailable() ? new NfdFileDialog()
            : (EditorGlobals.isMac ? new AwtFileDialogBackend() : new AwtSwingFileDialogBackend());
    }

    public final boolean setInitialPath(String path) {
        if (path == null || path.length() == 0) {
            path = "";
        }
        path = path.replace("/./", "/").replace("\\.\\", "\\");
        FileHandle file = new FileHandle(path.trim());
        if (!file.exists()) {
            file = file.parent();
        }
        if (file.isDirectory()) {
            path = file.path();
            if (!path.endsWith("/")) {
                path += "/";
            }
        } else {
            path = path.replace('\\', '/');
        }
        path = path.replace('/', File.separatorChar);
        this.backend.setPath(path);
        return path.length() > 0 && file.exists();
    }

    public final void showLater(boolean directoriesOnly, boolean isSaveDialog, FileChosenCallback resultHandler) {
        EventQueue.invokeLater(new XFileDialogTask(this, resultHandler, isSaveDialog, directoriesOnly));
    }
}
