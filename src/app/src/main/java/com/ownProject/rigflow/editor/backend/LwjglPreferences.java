package com.ownProject.rigflow.editor.backend;

import com.ownProject.rigflow.editor.app.Preferences;
import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.io.File;
import java.util.List;

public final class LwjglPreferences implements Preferences {
    @Override
    public String getContents() {
        try {
            Clipboard contents = Toolkit.getDefaultToolkit().getSystemClipboard();
            Transferable transferable = contents.getContents(null);
            if (transferable != null) {
                if (transferable.isDataFlavorSupported(DataFlavor.stringFlavor)) {
                    try {
                        return (String)transferable.getTransferData(DataFlavor.stringFlavor);
                    }
                    catch (Exception ignored) {
                        // no text on the clipboard after all: try the file list
                    }
                }
                if (transferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                    try {
                        List<File> files = (List)transferable.getTransferData(DataFlavor.javaFileListFlavor);
                        StringBuilder stringBuilder = new StringBuilder(128);
                        int fileCount = files.size();
                        for (int j = 0; j < fileCount; ++j) {
                            if (stringBuilder.length() > 0) {
                                stringBuilder.append('\n');
                            }
                            stringBuilder.append(files.get(j).toString());
                        }
                        return stringBuilder.toString();
                    }
                    catch (RuntimeException ignored) {
                        // the file list could not be read: treat the clipboard as empty
                    }
                }
            }
        }
        catch (Exception ignored) {
            // the system clipboard is unavailable: treat it as empty
        }
        return "";
    }
}

