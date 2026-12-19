package com.ownProject.rigflow.editor.app;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.CharArray;

import java.awt.Desktop;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Locale;

/** File path, I/O stream, string formatting, exception cause, and array helpers extracted from EditorGlobals. */
public final class PathFileUtils {
    private PathFileUtils() {
    }

    public static File getUserDataFile(String fileName) {
        String dirName = EditorGlobals.isLinux ? ".rigflow" : (EditorGlobals.isMac ? "Library/Application Support/Rigflow" : "Rigflow");
        String userHome = System.getProperty("user.home", "");
        File dataDir = dirName != null ? new File(userHome, dirName) : new File(userHome);
        if (!dataDir.isDirectory()) {
            dataDir.delete();
            dataDir.mkdirs();
        }
        return new File(dataDir, fileName);
    }

    public static String getNameWithoutExtension(String path) {
        int nameStart = path.lastIndexOf('/') + 1;
        if (nameStart == -1) {
            nameStart = 0;
        }
        int dotIndex = path.lastIndexOf('.');
        if (dotIndex == -1) {
            dotIndex = path.length();
        }
        return path.substring(nameStart, dotIndex);
    }

    public static String getFileName(String path) {
        int slashIndex = path.lastIndexOf('/');
        if (slashIndex == -1) {
            return path;
        }
        return path.substring(slashIndex + 1);
    }

    public static String getParentPath(String path) {
        int slashIndex = path.lastIndexOf('/');
        if (slashIndex == -1) {
            return "";
        }
        return path.substring(0, slashIndex + 1);
    }

    public static String getExtension(String path) {
        int dotIndex = path.lastIndexOf('.');
        if (dotIndex == -1) {
            return "";
        }
        return path.substring(dotIndex);
    }

    public static String removeExtension(String path) {
        int dotIndex = path.lastIndexOf('.');
        if (dotIndex == -1) {
            return path;
        }
        return path.substring(0, dotIndex);
    }

    public static String canonicalPath(File file) {
        try {
            return file.getCanonicalPath();
        }
        catch (IOException e) {
            return file.getAbsolutePath();
        }
    }

    public static File canonicalFile(File file) {
        try {
            return file.getCanonicalFile();
        }
        catch (IOException e) {
            return file.getAbsoluteFile();
        }
    }

    public static boolean isAbsolutePath(String path) {
        return path.startsWith("/") || path.startsWith("\\") || new File(path).isAbsolute();
    }

    public static boolean isAncestor(File ancestor, File descendant) {
        try {
            ancestor = ancestor.getCanonicalFile();
            while (descendant != null) {
                if (descendant.getCanonicalFile().equals(ancestor)) {
                    return true;
                }
                descendant = descendant.getParentFile();
            }
        }
        catch (IOException ignored) {
            // a path that cannot be resolved is not treated as inside the other
        }
        return false;
    }

    public static void checkWritable(String path) {
        File file = new File(path);
        ArrayList<File> createdDirs = new ArrayList<>();
        Throwable error = SafeTempFiles.checkCanCreate(new File(path), false, false, createdDirs);
        if (error != null) {
            SafeTempFiles.deleteCreatedDirectories(createdDirs);
            throw new FileWriteException(error, file.isDirectory() ? file.getAbsolutePath() : null);
        }
    }

    public static OutputStream openOutputStream(String path) {
        FileHandle file = new FileHandle(path);
        try {
            return new BufferedOutputStream(file.write(false), 4096);
        }
        catch (Throwable e) {
            throw new FileWriteException(e, file.isDirectory() ? file.path() : null);
        }
    }

    public static void openInDesktop(File file) {
        try {
            Desktop.getDesktop().open(canonicalFile(file));
        }
        catch (Throwable e) {
            String text = "Unable to open file: " + file;
            EditorLogging.logError(text, e);
        }
    }

    public static String capitalize(String text) {
        if (text.length() <= 1) {
            return text.toUpperCase();
        }
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    public static String sanitizeFileName(String name) {
        return name.replaceAll("[/:*?\"<>|\\\\]", "_");
    }

    public static String zeroPad(int value, int maxValue) {
        int digits = (int)Math.log10(Math.abs(maxValue)) + 1;
        return String.format(Locale.ROOT, "%0" + digits + "d", value);
    }

    public static int countOccurrences(String text, String search) {
        int searchLength = search.length();
        int count = 0;
        int index = 0;
        while ((index = text.indexOf(search, index)) != -1) {
            ++count;
            index += searchLength;
        }
        return count;
    }

    public static String formatBytes(long bytes) {
        if (bytes < 1000L) {
            return bytes + " B";
        }
        int exponent = (int)(Math.log(bytes) / Math.log(1000.0));
        char unitPrefix = "kMGTPE".charAt(exponent - 1);
        return String.format(Locale.ROOT, "%.1f %sB", (double)bytes / Math.pow(1000.0, exponent), unitPrefix);
    }

    public static String joinValues(Object ... values) {
        CharArray builder = new CharArray(128);
        boolean afterLabel = false;
        int count = values.length;
        for (int j = 0; j < count; ++j) {
            if (j != 0) {
                builder.append(afterLabel ? " " : ", ");
            }
            Object value = values[j];
            builder.append(value);
            afterLabel = value instanceof String && ((String)value).endsWith(":");
        }
        return builder.toString();
    }

    public static Throwable findCause(Throwable throwable, Class<?> type) {
        while (throwable != null) {
            if (type.isInstance(throwable)) {
                return throwable;
            }
            if (throwable == throwable.getCause()) {
                return null;
            }
            throwable = throwable.getCause();
        }
        return null;
    }

    public static boolean hasCause(Throwable throwable, Class<?> type) {
        while (throwable != null) {
            if (type.isInstance(throwable)) {
                return true;
            }
            if (throwable == throwable.getCause()) {
                return false;
            }
            throwable = throwable.getCause();
        }
        return false;
    }

    public static String getCauseMessage(Throwable throwable, Class<?> type) {
        Throwable cause = findCause(throwable, type);
        return cause == null || cause.getMessage() == null ? "" : cause.getMessage();
    }

    public static int indexOf(Object value, Object[] array) {
        int index = 0;
        if (value == null) {
            for (Object element : array) {
                if (element == null) {
                    return index;
                }
                ++index;
            }
        } else {
            for (Object element : array) {
                if (value.equals(element)) {
                    return index;
                }
                ++index;
            }
        }
        return -1;
    }

    public static void arrayCopy(Object src, int srcPos, Object dest, int destPos, int count) {
        if (src == null) {
            throw new IllegalArgumentException("src cannot be null.");
        }
        if (dest == null) {
            throw new IllegalArgumentException("dest cannot be null.");
        }
        try {
            System.arraycopy(src, srcPos, dest, destPos, count);
        }
        catch (ArrayIndexOutOfBoundsException e) {
            throw new ArrayIndexOutOfBoundsException("Src: " + java.lang.reflect.Array.getLength(src) + ", " + srcPos + ", dest: " + java.lang.reflect.Array.getLength(dest) + ", " + destPos + ", count: " + count);
        }
    }
}
