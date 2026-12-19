package com.ownProject.rigflow.editor.app;

import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.files.FileWatchCallback;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.UUID;

public final class SafeTempFiles {
    private static final SecureRandom secureRandom = new SecureRandom();

    private static File create(String subdirectory, String fileName, boolean useUniqueDirectory, boolean requireExecutable, FileWatchCallback fileWatchCallback) {
        String relativePath = subdirectory == null ? "/" + fileName : "/" + subdirectory + "/" + fileName;
        String tempDir = System.getProperty("java.io.tmpdir").replace('\\', '/');
        if (!tempDir.endsWith("/")) {
            tempDir += '/';
        }
        String userHome = System.getProperty("user.home").replace('\\', '/');
        if (!userHome.endsWith("/")) {
            userHome += '/';
        }
        String sharedDir = EditorGlobals.isMac ? new File(System.getProperty("home", ""), "shared").getAbsolutePath() : (EditorGlobals.isWindows ? new File(System.getenv("ALLUSERSPROFILE"), "Rigflow").getAbsolutePath() : ".rigflow");
        sharedDir = sharedDir.replace('\\', '/');
        if (!sharedDir.endsWith("/")) {
            sharedDir += '/';
        }
        String[] candidatePaths = new String[]{tempDir + ".rigflow/" + System.getProperty("user.name") + relativePath, tempDir + ".rigflow" + relativePath, tempDir + "rigflow/" + System.getProperty("user.name") + relativePath, tempDir + "rigflow" + relativePath, userHome + "Rigflow/temp" + relativePath, tempDir + ".rigflow/" + System.getProperty("user.name") + "." + SafeTempFiles.randomSuffix() + relativePath, tempDir + ".rigflow/" + SafeTempFiles.randomSuffix() + relativePath, tempDir + "rigflow/" + System.getProperty("user.name") + "." + SafeTempFiles.randomSuffix() + relativePath, tempDir + "rigflow/" + SafeTempFiles.randomSuffix() + relativePath, subdirectory != null ? null : tempDir + fileName, null, tempDir + "." + SafeTempFiles.randomSuffix() + relativePath, tempDir + SafeTempFiles.randomSuffix() + relativePath, userHome + "Rigflow/.temp" + relativePath, userHome + ".rigflow" + relativePath, userHome + ".temp" + relativePath, userHome + "temp" + relativePath, userHome + "." + SafeTempFiles.randomSuffix() + relativePath, ".temp" + relativePath, "temp" + relativePath, sharedDir + ".temp" + relativePath, sharedDir + "temp" + relativePath, sharedDir + "." + SafeTempFiles.randomSuffix() + relativePath};
        Throwable unexpectedError = null;
        Throwable pathError = null;
        Throwable callbackError = null;
        int count = candidatePaths.length;
        for (int j = 0; j < count; ++j) {
            String candidatePath = candidatePaths[j];
            try {
                if (candidatePath == null) {
                    File tempFile = EditorGlobals.canonicalFile(File.createTempFile(subdirectory != null ? subdirectory : ".rigflow", ".tmp"));
                    if (!SafeTempFiles.delete(tempFile)) continue;
                    File targetFile = new File(tempFile, fileName);
                    ArrayList<File> tempCreatedDirs = new ArrayList<>();
                    if (SafeTempFiles.checkCanCreate(targetFile, useUniqueDirectory, requireExecutable, tempCreatedDirs) == null) {
                        Throwable tempCallbackError = SafeTempFiles.runCallback(fileWatchCallback, targetFile);
                        if (tempCallbackError == null) {
                            return targetFile;
                        }
                        if (callbackError == null) {
                            callbackError = tempCallbackError;
                        }
                    }
                    SafeTempFiles.deleteCreatedDirectories(tempCreatedDirs);
                    continue;
                }
                File file = EditorGlobals.canonicalFile(new File(candidatePath));
                ArrayList<File> createdDirs = new ArrayList<>();
                Throwable validationError = SafeTempFiles.checkCanCreate(file, useUniqueDirectory, requireExecutable, createdDirs);
                if (validationError != null) {
                    if (pathError == null) {
                        pathError = validationError;
                    }
                } else {
                    Throwable callbackFailure = SafeTempFiles.runCallback(fileWatchCallback, file);
                    if (callbackFailure == null) {
                        return file;
                    }
                    if (callbackError == null) {
                        callbackError = callbackFailure;
                    }
                }
                SafeTempFiles.deleteCreatedDirectories(createdDirs);
            }
            catch (Throwable e) {
                if (unexpectedError != null) continue;
                unexpectedError = e;
            }
        }
        Throwable cause = callbackError;
        if (cause == null) {
            cause = unexpectedError;
        }
        if (cause == null) {
            cause = pathError;
        }
        throw new TemporaryFileException("Unable to create a temporary file.", cause);
    }

    private static Throwable runCallback(FileWatchCallback fileWatchCallback, File file) {
        if (fileWatchCallback == null) {
            return null;
        }
        try {
            fileWatchCallback.handleFile(file);
            return null;
        }
        catch (Throwable e) {
            if (!Editor.commandLineMode || e.getCause() == null || e.getCause().getMessage() == null || !e.getCause().getMessage().contains("already loaded in another classloader")) {
                EditorGlobals.logDebug("Temp file runnable failed: " + file, e);
            }
            SafeTempFiles.delete(file);
            return e;
        }
    }

    public static File createTempFile(String prefix, boolean requireExecutable, FileWatchCallback fileWatchCallback) {
        Throwable firstError = null;
        for (int j = 0; j < 10; ++j) {
            try {
                return SafeTempFiles.create(null, prefix + "." + SafeTempFiles.randomSuffix() + ".tmp", false, requireExecutable, fileWatchCallback);
            }
            catch (Throwable error) {
                if (firstError != null) continue;
                firstError = error;
            }
        }
        throw new TemporaryFileException("Unable to create a temporary file (" + prefix + ").", firstError);
    }

    public static File createTempFile(String subdirectory, String fileName, boolean requireExecutable, FileWatchCallback fileWatchCallback) {
        Throwable firstError = null;
        for (int j = 0; j < 10; ++j) {
            String dirName = subdirectory;
            if (j > 0) {
                dirName = subdirectory == null ? "." + SafeTempFiles.randomSuffix() : subdirectory + "." + SafeTempFiles.randomSuffix();
            }
            try {
                return SafeTempFiles.create(dirName, fileName, false, requireExecutable, fileWatchCallback);
            }
            catch (Throwable error) {
                if (firstError != null) continue;
                firstError = error;
            }
        }
        throw new TemporaryFileException("Unable to create a temporary file (" + fileName + ").", firstError);
    }

    public static File createTempDirectory(String prefix, boolean requireExecutable) {
        Throwable firstError = null;
        ArrayList<File> createdDirs = new ArrayList<>();
        for (int j = 0; j < 10; ++j) {
            try {
                File file = SafeTempFiles.create(null, prefix + "." + SafeTempFiles.randomSuffix() + ".tmp", true, requireExecutable, null);
                createdDirs.clear();
                SafeTempFiles.createParentDirectories(file, createdDirs);
                if (!file.isDirectory()) continue;
                createdDirs.clear();
                return file;
            }
            catch (Throwable error) {
                if (firstError != null) continue;
                firstError = error;
            }
            finally {
                SafeTempFiles.deleteCreatedDirectories(createdDirs);
            }
        }
        throw new TemporaryFileException("Unable to create a temporary directory.", firstError);
    }

    public static Throwable checkCanCreate(File path, boolean useUniqueDirectory, boolean requireExecutable, ArrayList<File> createdDirs) {
        File file = useUniqueDirectory ? new File(path, UUID.randomUUID().toString()) : path;
        File parent = file.getParentFile();
        boolean existed = file.exists();
        if (existed) {
            if (!file.canWrite()) {
                return new IOException("Path is not writable: " + file.getAbsolutePath());
            }
        } else {
            SafeTempFiles.createParentDirectories(parent, createdDirs);
            if (!parent.isDirectory()) {
                return new IOException("Unable to create parent directories for path: " + file.getAbsolutePath());
            }
        }
        IOException notExecutable = null;
        boolean executable;
        try {
            new FileOutputStream(file, true).close();
            executable = !requireExecutable || SafeTempFiles.ensureExecutable(file);
            if (!executable) {
                notExecutable = new IOException("Path is not executable: " + file.getAbsolutePath());
                if (existed) return notExecutable;
            }
        }
        catch (Throwable e) {
            if (!existed) {
                SafeTempFiles.delete(file);
            }
            return e;
        }
        if (!executable) {
            SafeTempFiles.delete(file);
            return notExecutable;
        }
        if (!existed) {
            SafeTempFiles.delete(file);
        }
        return null;
    }

    private static boolean ensureExecutable(File file) {
        if (EditorGlobals.isWindows) {
            String path = EditorGlobals.canonicalPath(file);
            int length = path.length();
            boolean isAscii = true;
            for (int j = 0; j < length; ++j) {
                if (path.charAt(j) > '\u007f') {
                    isAscii = false;
                    break;
                }
            }
            if (!isAscii) {
                return false;
            }
        }
        try {
            if (file.canExecute()) {
                return true;
            }
            file.setExecutable(true, false);
            return file.canExecute();
        }
        catch (Throwable e) {
            return false;
        }
    }

    private static void createParentDirectories(File file, ArrayList<File> createdDirs) {
        for (File current = file; current != null; current = current.getParentFile()) {
            if (current.exists()) continue;
            createdDirs.add(current);
        }
        file.mkdirs();
    }

    public static void deleteCreatedDirectories(ArrayList<File> createdDirs) {
        int count = createdDirs.size();
        for (int j = 0; j < count; ++j) {
            SafeTempFiles.deleteDirectory(createdDirs.get(j));
        }
    }

    private static void deleteDirectoryContents(File directory, boolean recursive) {
        if (directory.exists()) {
            File[] children = directory.listFiles();
            if (children != null) {
                for (File child : children) {
                    if (!child.isDirectory()) {
                        SafeTempFiles.delete(child);
                    } else if (recursive) {
                        SafeTempFiles.deleteDirectoryContents(child, true);
                    } else {
                        SafeTempFiles.deleteDirectory(child);
                    }
                }
            }
        }
    }

    private static boolean deleteDirectory(File file) {
        SafeTempFiles.deleteDirectoryContents(file, false);
        return SafeTempFiles.delete(file);
    }

    private static boolean delete(File file) {
        for (int j = 0; j < 10; ++j) {
            if (file.delete() || !file.exists()) {
                return true;
            }
            try {
                if (j == 5) {
                    Thread.sleep(7L);
                    continue;
                }
                if (j == 8) {
                    Thread.sleep(15L);
                    continue;
                }
                Thread.yield();
            }
            catch (InterruptedException ignored) {
                // interrupted between retries: try the next attempt right away
            }
        }
        return false;
    }

    private static String randomSuffix() {
        long value = secureRandom.nextLong();
        return Long.toHexString(value == Long.MIN_VALUE ? 0L : Math.abs(value));
    }

    public static final class TemporaryFileException extends RuntimeException {
        public TemporaryFileException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
