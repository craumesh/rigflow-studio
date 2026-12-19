package com.ownProject.rigflow.editor.files;

import com.badlogic.gdx.files.FileHandle;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import java.io.File;
import java.util.Arrays;

/** Copies of the user's own files (settings, hotkeys) kept in the user data {@code backup} folder. */
public final class UserDataBackups {
    private UserDataBackups() {
    }

    /**
     * Copies {@code source} to {@code backup/<prefix>N<extension>} with the next free number N, unless the newest
     * copy already has the same bytes. Throws when the copy cannot be made, so a caller that is about to replace the
     * source can leave it alone instead.
     */
    public static void backup(FileHandle source, String prefix, String extension) {
        File backup = EditorGlobals.getUserDataFile("backup/" + prefix + "1" + extension);
        if (backup.exists()) {
            String backupDir = backup.getParent();
            int backupIndex = 1;
            while (backup.exists()) {
                backup = new File(backupDir, prefix + ++backupIndex + extension);
            }
            try {
                FileHandle lastBackup = new FileHandle(new File(backupDir, prefix + (backupIndex - 1) + extension));
                if (Arrays.equals(lastBackup.readBytes(), source.readBytes())) {
                    return;
                }
            }
            catch (Throwable ignored) {
                // unreadable backup: make a new one
            }
        }
        source.copyTo(new FileHandle(backup));
    }

    /**
     * Keeps a copy of a settings file that could not be read, before the defaults are written over it. Returns false,
     * after logging, when no copy could be made: the caller then must not write over the file.
     */
    public static boolean keepUnreadable(FileHandle file, String prefix, String extension) {
        try {
            backup(file, prefix, extension);
            EditorGlobals.logWarning("The unreadable file was copied to the backup folder: " + file.file().getAbsolutePath());
            return true;
        }
        catch (Throwable e) {
            EditorGlobals.logError("Unable to copy the unreadable file, it is left as it is and not written this session: " + file.file().getAbsolutePath(), e);
            return false;
        }
    }
}
