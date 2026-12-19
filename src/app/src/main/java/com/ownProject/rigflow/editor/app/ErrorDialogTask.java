package com.ownProject.rigflow.editor.app;

import com.ownProject.rigflow.editor.ui.EditorUi;
import com.ownProject.rigflow.editor.utils.EditorErrors;
import java.awt.Desktop;
import javax.swing.JOptionPane;

public final class ErrorDialogTask implements Runnable {
    private Throwable error;
    private String message;

    public ErrorDialogTask(Throwable error, String message) {
        this.error = error;
        this.message = message;
    }

    @Override
    public void run() {
        boolean headless = false;
        try {
            headless = EditorGlobals.commandLine.headless;
        }
        catch (Throwable ignored) {
            // the command line may not exist yet: treat the session as not headless
        }
        if (!headless) {
            if (EditorGlobals.hasCause(this.error, NativeLibraryLoaderRuntimeException.class) || EditorGlobals.hasCause(this.error, NoClassDefFoundError.class)) {
                if (Desktop.isDesktopSupported()) {
                    int missingFileChoice = JOptionPane.showOptionDialog(null, "Sorry, Rigflow is missing a required file. Please disable anyantivirus or similar software and try again.", "Rigflow - Missing File", JOptionPane.YES_NO_OPTION, JOptionPane.ERROR_MESSAGE, null, new Object[]{"Open Log", "Close"}, null);
                    if (missingFileChoice == JOptionPane.YES_OPTION) {
                        EditorGlobals.openInDesktop(EditorGlobals.getUserDataFile("rigflow.log"));
                    }
                } else {
                    JOptionPane.showOptionDialog(null, "Sorry, Rigflow is missing a required file. Please disable anyantivirus or similar software and try again.", "Rigflow - Missing File", JOptionPane.YES_NO_OPTION, JOptionPane.ERROR_MESSAGE, null, new Object[]{"Close"}, null);
                }
                EditorUi.exit(1);
            } else if (this.message != null && this.message.contains("OpenGL is not supported by the video driver")) {
                JOptionPane.showMessageDialog(null, "Sorry, OpenGL is not supported by your video driver.\nPlease ensure your graphics card drivers are up to date.", "Rigflow - OpenGL Unavailable", JOptionPane.ERROR_MESSAGE);
                EditorUi.exit(1);
            } else if (this.message != null && this.message.contains("OpenGL 2.0 or higher with the FBO extension is required")) {
                JOptionPane.showMessageDialog(null, "Sorry, your video driver must support OpenGL 2.0 or higher with the FBO extension.\nPlease ensure your graphics card drivers are up to date.", "Rigflow - OpenGL 2.0 Unavailable", JOptionPane.ERROR_MESSAGE);
                EditorUi.exit(1);
            } else if (this.message != null && this.message.contains("Error compiling shader:")) {
                JOptionPane.showMessageDialog(null, "Sorry, your graphics card driver was unable to compile a shader.\nPlease ensure your graphics card drivers are up to date.", "Rigflow - Shader Compilation", JOptionPane.ERROR_MESSAGE);
                EditorUi.exit(1);
            } else {
                int errorChoice = JOptionPane.showOptionDialog(null, "Sorry, an unexpected error has occurred.", "Rigflow - Unexpected Error", JOptionPane.YES_NO_OPTION, JOptionPane.ERROR_MESSAGE, null, new Object[]{"Open Log", "Close"}, null);
                if (errorChoice == JOptionPane.YES_OPTION) {
                    if (Desktop.isDesktopSupported()) {
                        EditorGlobals.openInDesktop(EditorGlobals.getUserDataFile("rigflow.log"));
                    } else {
                        JOptionPane.showOptionDialog(null, "The Rigflow log file is available at:\n" + EditorGlobals.getUserDataFile("rigflow.log"), "Rigflow Error", JOptionPane.YES_NO_OPTION, JOptionPane.INFORMATION_MESSAGE, null, new Object[]{"Close"}, null);
                    }
                }
            }
            EditorErrors.submit(true);
        }
    }
}

